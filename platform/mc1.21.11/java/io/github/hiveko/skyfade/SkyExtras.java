package io.github.hiveko.skyfade;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.hiveko.skyfade.config.SkyFadeConfig;
import io.github.hiveko.skyfade.haze.HazeSettings;
import io.github.hiveko.skyfade.haze.HazeState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The two things Sky Fade draws into the sky itself, right after the game's sun, moon and stars:
 *
 * <ul>
 * <li>the horizon cover: the sky from just below the horizon downwards in the fog colour, with a soft
 * edge, so sun, moon and stars do not show below the horizon (higher under water and below the world,
 * where the sky should not shine through);</li>
 * <li>the haze ring: a soft band of colour around the horizon, per biome, from the resource packs'
 * {@code assets/sky-fade/haze.json} ({@link HazeSettings}).</li>
 * </ul>
 *
 * <p>Both are part of the sky picture the terrain fades into. They are drawn with the game's own
 * pipeline for the sunrise glow (coloured triangles, blended, no depth), as small fans on a cylinder
 * around the camera; the band heights are set with the transform, so the meshes are made once.
 * Not drawn while an Iris shader pack is in use (the shader pack draws its own sky); Voxy does not
 * matter here.
 *
 * <p>Minecraft 1.21.11 (like 26.1.2): the game draws each part of the sky in its own render pass, so this opens one more
 * on the main render target, right after the sun, moon and stars (SkyRendererMixin). Same drawing as in
 * the 26.3 jar, Distant Horizons parts included.
 */
public final class SkyExtras {
    private static final int SEGMENTS = 16;
    private static final int ROWS = 3;
    private static final int FANS = SEGMENTS * ROWS;
    private static final float RADIUS = 50f;
    private static final float BOWL_DEPTH = 4f;
    private static final long BIOME_MS = 250;
    private static final long PACKS_MS = 1000;

    private static final HazeState STATE = new HazeState();
    private static HazeSettings settings = new HazeSettings();
    private static int packsKey;
    private static long packsCheckedAt;

    private static float fogR = 0.7f, fogG = 0.8f, fogB = 1f;
    private static boolean underWater;
    private static boolean belowWorld;
    private static String biome;
    private static long biomeCheckedAt;
    /** Time of day in ticks, 0 to 24000 (0 = sunrise). */
    private static float dayTicks;
    private static float rain;
    private static float thunder;
    private static Object lastLevel;
    private static long lastFrame;

    /** Band going up from y = 0 (clear) to y = 1 (solid), and the same going down to y = -1. */
    private static GpuBuffer bandUp;
    private static GpuBuffer bandDown;
    /** The same two bands, strongest towards +x and fading to nothing at the sides (for the twilight side). */
    private static GpuBuffer sideUp;
    private static GpuBuffer sideDown;
    /** Solid bowl below y = 0. */
    private static GpuBuffer bowl;
    private static boolean failed;

    private SkyExtras() {}

    /**
     * For the Voxy hook: true while the game's plain distance fog is in charge, that is in the Overworld, with the
     * camera out of water, lava and powder snow, and the viewer not blinded or in darkness. Also true when this has
     * not been looked at for two seconds (the fog hook did not run), so the hook then works as it did before.
     */
    public static boolean plainFog() {
        return plainFog || System.nanoTime() - plainFogAt > 2_000_000_000L;
    }

    private static volatile boolean plainFog = true;
    private static volatile long plainFogAt;

    private static void notePlainFog(Camera camera, ClientLevel level) {
        if (camera == null || level == null) return;
        boolean plain = camera.getFluidInCamera() == FogType.NONE && level.dimension() == Level.OVERWORLD;
        if (plain) {
            Entity viewer = Minecraft.getInstance().getCameraEntity();
            plain = viewer instanceof LivingEntity living
                    && !living.hasEffect(MobEffects.BLINDNESS) && !living.hasEffect(MobEffects.DARKNESS);
        }
        plainFog = plain;
        plainFogAt = System.nanoTime();
    }

    /** Called with the fog the game set up for this frame. */
    public static void fog(Camera camera, ClientLevel level, FogData fog, org.joml.Vector4f color) {
        notePlainFog(camera, level);
        if (camera == null || level == null || fog == null || color == null) return;
        restoreBiomeFog(fog);
        fogR = color.x();
        fogG = color.y();
        fogB = color.z();
        underWater = camera.getFluidInCamera() == FogType.WATER;
        dayTicks = (float) (level.getDayTime() % 24000L);
        rain = Math.max(0f, Math.min(1f, level.getRainLevel(1f)));
        thunder = Math.max(0f, Math.min(1f, level.getThunderLevel(1f)));
        belowWorld = camera.position().y < level.getMinY();
        if (level != lastLevel) {
            lastLevel = level;
            biome = null;
            biomeCheckedAt = 0;
            STATE.reset();
        }
        long now = System.currentTimeMillis();
        if (now - biomeCheckedAt >= BIOME_MS) {
            biomeCheckedAt = now;
            biome = level.getBiome(camera.blockPosition()).unwrapKey()
                    .map(key -> key.identifier().toString()).orElse(null);
        }
    }

    /** Draws the horizon cover and the haze ring onto the sky. {@code sunAngle} in radians, 0 at noon. */
    public static void draw(float sunAngle) {
        if (failed || SkyFade.shaderPack()) return;
        // With Atmospherics on: no ring (it draws its own), and the cover only together with the terrain
        // fade, which runs while Voxy is off (the cover is what the edge fades into below the horizon).
        boolean atmospherics = SkyFade.atmospherics();
        boolean cover = SkyFadeConfig.horizonCover() && (!atmospherics || SkyFade.active());
        boolean ring = SkyFadeConfig.hazeRing() && !atmospherics;
        if (!cover && !ring) return;
        try {
            long now = System.nanoTime();
            float seconds = lastFrame == 0 ? 0f : (now - lastFrame) / 1.0e9f;
            lastFrame = now;

            if (ring) {
                reloadIfPacksChanged();
                float day = settings.nightStart >= 0
                        ? 1f - HazeSettings.window(dayTicks, settings.nightStart, settings.nightEnd)
                        : Math.max(0f, Math.min(1f, (float) Math.cos(sunAngle) * 2f + 0.5f));
                HazeSettings.Tint violet = settings.violet;
                STATE.ring(settings.isEmpty() ? null : settings.look(biome), day, fogR, fogG, fogB, seconds,
                        violet == null ? -1 : violet.color, violet == null ? 0f : violet.at(dayTicks),
                        violet == null ? Float.NaN : violet.top, rain, thunder);
            }
            if (belowWorld) STATE.cover(15f, 10f, seconds);
            else if (underWater) STATE.cover(40f, 20f, seconds);
            else STATE.cover(-1f, -8f, seconds);

            boolean drawRing = ring && STATE.strength > 0.003f;
            ringDrawnAt = drawRing ? now : 0;
            if (!cover && !drawRing) return;
            if (bandUp == null) build();

            Matrix4f base = new Matrix4f(RenderSystem.getModelViewMatrix()).scale(RADIUS);
            RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
            // Minecraft 1.21.11 and 26.1.2 do not allow writing uniforms while a render pass is open ("Close the existing
            // render pass before performing additional commands"), so every transform is written first and the
            // pass only draws.
            List<Fan> fans = new ArrayList<>();
            {
                if (cover) {
                    float start = tan(STATE.coverStart);
                    float end = tan(STATE.coverEnd);
                    Vector4f fog = new Vector4f(fogR, fogG, fogB, 1f);
                    fans(fans, bandDown, FANS, 4,
                            new Matrix4f(base).translate(0f, start, 0f).scale(1f, Math.max(1.0e-4f, start - end), 1f), fog);
                    fans(fans, bowl, 1, SEGMENTS + 2, new Matrix4f(base).translate(0f, end, 0f), fog);
                }
                if (drawRing) {
                    float[] angles = STATE.ringAngles();
                    float bottom = tan(angles[0]);
                    float middle = tan(angles[1]);
                    float top = tan(angles[2]);
                    Vector4f color = new Vector4f(STATE.r, STATE.g, STATE.b, STATE.strength);
                    fans(fans, bandUp, FANS, 4,
                            new Matrix4f(base).translate(0f, bottom, 0f).scale(1f, middle - bottom, 1f), color);
                    fans(fans, bandDown, FANS, 4,
                            new Matrix4f(base).translate(0f, top, 0f).scale(1f, top - middle, 1f), color);
                    // Twilight: the ring turned towards the twilight colour on the side of the sun. The sun is in
                    // the east (+x) at sunrise and in the west at sunset; the side bands fade out to both sides.
                    HazeSettings.Tint twilight = settings.twilight;
                    float glow = twilight == null ? 0f : twilight.at(dayTicks);
                    if (glow > 0.01f) {
                        float sunX = (float) -Math.sin(dayTicks / 24000.0 * Math.PI * 2.0 - Math.PI / 2.0);
                        float amount = Math.min(1f, glow * (1f - rain) * Math.abs(sunX) * 1.57f) * 0.85f;
                        if (amount > 0.01f) {
                            Matrix4f side = new Matrix4f(base);
                            if (sunX < 0f) side.rotateY((float) Math.PI);
                            Vector4f tint = new Vector4f(((twilight.color >> 16) & 255) / 255f,
                                    ((twilight.color >> 8) & 255) / 255f, (twilight.color & 255) / 255f,
                                    amount * Math.min(1f, STATE.strength));
                            fans(fans, sideUp, FANS, 4,
                                    new Matrix4f(side).translate(0f, bottom, 0f).scale(1f, middle - bottom, 1f), tint);
                            fans(fans, sideDown, FANS, 4,
                                    new Matrix4f(side).translate(0f, top, 0f).scale(1f, top - middle, 1f), tint);
                        }
                    }
                }
            }
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Sky Fade horizon",
                    target.getColorTextureView(), OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(RenderPipelines.SUNRISE_SUNSET);
                RenderSystem.bindDefaultUniforms(pass);
                for (Fan fan : fans) {
                    pass.setUniform("DynamicTransforms", fan.transform());
                    pass.setVertexBuffer(0, fan.buffer());
                    for (int i = 0; i < fan.count(); i++) {
                        pass.draw(i * fan.vertices(), fan.vertices());
                    }
                }
            }
        } catch (RuntimeException e) {
            failed = true;
            SkyFade.LOGGER.error("Sky Fade could not draw the horizon cover and haze ring; both are off until the game restarts", e);
        }
    }

    /** Fog distances above this are another mod's "no fog" (Distant Horizons uses about 4e14). */
    private static final float NO_FOG = 1.0e10f;
    private static boolean biomeFogNoted;
    private static float biomeFogStart, biomeFogEnd;
    private static float dhFogStart, dhFogEnd;
    private static long dhFogAt;

    /** The normal fog distances for the open air, as the game worked them out this frame. */
    public static void biomeFog(float start, float end) {
        biomeFogStart = start;
        biomeFogEnd = end;
        biomeFogNoted = true;
    }

    /**
     * Distant Horizons removes all of the game's fog while it renders. With "biome fog with Distant
     * Horizons" on, the normal fog is put back on the real terrain here (the render distance fog stays
     * removed) and the same distances are kept for Distant Horizons' own fog ({@link #dhBiomeFog()}),
     * so the fog runs on from the real terrain into the distant terrain.
     */
    private static void restoreBiomeFog(FogData fog) {
        boolean noted = biomeFogNoted;
        biomeFogNoted = false;
        if (!noted || !SkyFadeConfig.dhBiomeFog()) return;
        if (fog.environmentalStart < NO_FOG || biomeFogStart >= NO_FOG || biomeFogEnd >= NO_FOG) return;
        if (!(biomeFogEnd > biomeFogStart)) return;
        fog.environmentalStart = biomeFogStart;
        fog.environmentalEnd = biomeFogEnd;
        dhFogStart = biomeFogStart;
        dhFogEnd = biomeFogEnd;
        dhFogAt = System.nanoTime();
    }

    /** Start and end (blocks) of the biome fog to give to Distant Horizons, or null when there is none right now. */
    public static float[] dhBiomeFog() {
        if (dhFogAt == 0 || System.nanoTime() - dhFogAt > 1_000_000_000L) return null;
        return new float[] {dhFogStart, dhFogEnd};
    }

    private static long ringDrawnAt;

    /**
     * The colour at the horizon while a haze ring is being drawn: the ring over the game's fog colour, as
     * strong as the ring is. Null when there is no ring (off, strength 0, shader pack, not drawn lately).
     */
    public static float[] horizonColor() {
        if (ringDrawnAt == 0 || System.nanoTime() - ringDrawnAt > 1_000_000_000L) return null;
        float a = Math.min(1f, STATE.strength);
        return new float[] {fogR + (STATE.r - fogR) * a, fogG + (STATE.g - fogG) * a, fogB + (STATE.b - fogB) * a};
    }

    private record Fan(GpuBuffer buffer, int count, int vertices, GpuBufferSlice transform) {}

    private static void fans(List<Fan> fans, GpuBuffer buffer, int count, int vertices, Matrix4f transform, Vector4f color) {
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().writeTransform(transform, color, new Vector3f(), new Matrix4f());
        fans.add(new Fan(buffer, count, vertices, slice));
    }

    private static float tan(float degrees) {
        return (float) Math.tan(Math.toRadians(degrees));
    }

    /** Opacity across a band: 0 at one edge, 1 at the other, flat at both ends. */
    private static float ease(float u) {
        return u * u * (3f - 2f * u);
    }

    private static void build() {
        bandUp = band(true, false);
        bandDown = band(false, false);
        sideUp = band(true, true);
        sideDown = band(false, true);
        bowl = bowl();
    }

    /**
     * A band on a cylinder of radius 1 as one small fan (a quad) per piece. The corners are ordered so
     * that each piece faces the camera in the middle, as the game's sunrise fan does.
     */
    private static GpuBuffer band(boolean up, boolean oneSide) {
        int vertices = FANS * 4;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            for (int row = 0; row < ROWS; row++) {
                float u0 = row / (float) ROWS;
                float u1 = (row + 1) / (float) ROWS;
                float e0 = ease(u0);
                float e1 = ease(u1);
                float y0 = up ? u0 : -u0;
                float y1 = up ? u1 : -u1;
                for (int i = 0; i < SEGMENTS; i++) {
                    double a = (up ? i : i + 1) * (Math.PI * 2.0 / SEGMENTS);
                    double b = (up ? i + 1 : i) * (Math.PI * 2.0 / SEGMENTS);
                    float ax = (float) Math.cos(a), az = (float) Math.sin(a);
                    float bx = (float) Math.cos(b), bz = (float) Math.sin(b);
                    // One-sided bands: full towards +x (where cos is 1), nothing from the sides on.
                    float wa = oneSide ? Math.max(0f, ax) : 1f;
                    float wb = oneSide ? Math.max(0f, bx) : 1f;
                    builder.addVertex(ax, y0, az).setColor(ARGB.white(e0 * wa));
                    builder.addVertex(bx, y0, bz).setColor(ARGB.white(e0 * wb));
                    builder.addVertex(bx, y1, bz).setColor(ARGB.white(e1 * wb));
                    builder.addVertex(ax, y1, az).setColor(ARGB.white(e1 * wa));
                }
            }
            return upload(builder, (up ? "Sky Fade band up" : "Sky Fade band down") + (oneSide ? " (one side)" : ""));
        }
    }

    /** A solid fan from straight below up to a rim at y = 0. */
    private static GpuBuffer bowl() {
        int vertices = SEGMENTS + 2;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            int solid = ARGB.white(1f);
            builder.addVertex(0f, -BOWL_DEPTH, 0f).setColor(solid);
            for (int i = SEGMENTS; i >= 0; i--) {
                double a = i * (Math.PI * 2.0 / SEGMENTS);
                builder.addVertex((float) Math.cos(a), 0f, (float) Math.sin(a)).setColor(solid);
            }
            return upload(builder, "Sky Fade bowl");
        }
    }

    private static GpuBuffer upload(BufferBuilder builder, String name) {
        try (MeshData mesh = builder.buildOrThrow()) {
            return RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
        }
    }

    /** Reads the haze files again when the list of loaded resource packs is not the one it was read from. */
    private static void reloadIfPacksChanged() {
        long now = System.currentTimeMillis();
        if (now - packsCheckedAt < PACKS_MS) return;
        packsCheckedAt = now;
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        int key = resources.listPacks().mapToInt(System::identityHashCode).reduce(17, (a, b) -> a * 31 + b);
        if (key == packsKey) return;
        packsKey = key;
        HazeSettings read = new HazeSettings();
        List<Resource> files = resources.getResourceStack(Identifier.fromNamespaceAndPath("sky-fade", "haze.json"));
        for (Resource file : files) {
            try (BufferedReader reader = file.openAsReader()) {
                read.add(reader, file.sourcePackId());
            } catch (IOException e) {
                SkyFade.LOGGER.warn("Sky Fade: could not open haze.json from {} ({})", file.sourcePackId(), e.toString());
            }
        }
        settings = read;
        if (read.isEmpty()) {
            SkyFade.LOGGER.info("Sky Fade: no resource pack has assets/sky-fade/haze.json; no haze ring");
        } else {
            SkyFade.LOGGER.info("Sky Fade: haze ring settings for {} biomes from {} resource pack file(s)",
                    read.biomeCount(), files.size());
        }
    }
}
