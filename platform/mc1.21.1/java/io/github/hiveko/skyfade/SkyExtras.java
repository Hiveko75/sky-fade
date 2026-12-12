package io.github.hiveko.skyfade;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.hiveko.skyfade.config.SkyFadeConfig;
import io.github.hiveko.skyfade.haze.HazeSettings;
import io.github.hiveko.skyfade.haze.HazeState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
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
 * shader for the sunrise glow (coloured triangles, blended, no depth), as small pieces on a cylinder
 * around the camera; the band heights are set with the transform, so the meshes are made once.
 * Not drawn while an Iris shader pack is in use (the shader pack draws its own sky); Voxy does not
 * matter here.
 *
 * <p>Minecraft 1.21.1: the sky is drawn straight into the main framebuffer, so this draws there too, right
 * after the sun, moon and stars (SkyRendererMixin, inside LevelRenderer.renderSky), with the game's
 * position-colour shader and one static vertex buffer per shape. Same shapes and colours as in the 26.x
 * jars. The Distant Horizons parts are not in this jar.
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
    private static VertexBuffer bandUp;
    private static VertexBuffer bandDown;
    /** The same two bands, strongest towards +x and fading to nothing at the sides (for the twilight side). */
    private static VertexBuffer sideUp;
    private static VertexBuffer sideDown;
    /** Solid bowl below y = 0. */
    private static VertexBuffer bowl;
    private static boolean failed;

    private SkyExtras() {}

    /** Called with the fog colour the game set up for this frame (FogRenderer.setupColor). */
    public static void fog(Camera camera, ClientLevel level, float red, float green, float blue) {
        if (camera == null || level == null) return;
        fogR = red;
        fogG = green;
        fogB = blue;
        underWater = camera.getFluidInCamera() == FogType.WATER;
        dayTicks = (float) (level.getDayTime() % 24000L);
        rain = Math.max(0f, Math.min(1f, level.getRainLevel(1f)));
        thunder = Math.max(0f, Math.min(1f, level.getThunderLevel(1f)));
        belowWorld = camera.getPosition().y < level.getMinBuildHeight();
        if (level != lastLevel) {
            lastLevel = level;
            biome = null;
            biomeCheckedAt = 0;
            STATE.reset();
        }
        long now = System.currentTimeMillis();
        if (now - biomeCheckedAt >= BIOME_MS) {
            biomeCheckedAt = now;
            biome = level.getBiome(camera.getBlockPosition()).unwrapKey()
                    .map(key -> key.location().toString()).orElse(null);
        }
    }

    /**
     * Draws the horizon cover and the haze ring onto the sky. {@code modelView} is the camera rotation the sky
     * is drawn with, {@code sunAngle} in radians, 0 at noon.
     */
    public static void draw(Matrix4f modelView, Matrix4f projection, float sunAngle) {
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
            if (!cover && !drawRing) return;
            if (bandUp == null) build();

            Matrix4f base = new Matrix4f(modelView).scale(RADIUS);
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
            // Blended over the sky, both sides of each piece; the game keeps depth writing off for the sky.
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            ShaderInstance shader = GameRenderer.getPositionColorShader();
            try {
                for (Fan fan : fans) {
                    Vector4f c = fan.color();
                    RenderSystem.setShaderColor(c.x(), c.y(), c.z(), c.w());
                    fan.buffer().bind();
                    fan.buffer().drawWithShader(fan.transform(), projection, shader);
                }
            } finally {
                VertexBuffer.unbind();
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                RenderSystem.enableCull();
            }
        } catch (RuntimeException e) {
            failed = true;
            SkyFade.LOGGER.error("Sky Fade could not draw the horizon cover and haze ring; both are off until the game restarts", e);
        }
    }

    private record Fan(VertexBuffer buffer, Matrix4f transform, Vector4f color) {}

    /** One shape with its transform and colour ({@code count} and {@code vertices} only matter in the 26.x jars). */
    private static void fans(List<Fan> fans, VertexBuffer buffer, int count, int vertices, Matrix4f transform, Vector4f color) {
        fans.add(new Fan(buffer, transform, color));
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
     * A band on a cylinder of radius 1 as one quad per piece (the 26.x jars draw the same four corners as a
     * small fan). The corners are ordered so that each piece faces the camera in the middle.
     */
    private static VertexBuffer band(boolean up, boolean oneSide) {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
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
                builder.addVertex(ax, y0, az).setColor(1f, 1f, 1f, e0 * wa);
                builder.addVertex(bx, y0, bz).setColor(1f, 1f, 1f, e0 * wb);
                builder.addVertex(bx, y1, bz).setColor(1f, 1f, 1f, e1 * wb);
                builder.addVertex(ax, y1, az).setColor(1f, 1f, 1f, e1 * wa);
            }
        }
        return upload(builder);
    }

    /** A solid fan from straight below up to a rim at y = 0. */
    private static VertexBuffer bowl() {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        builder.addVertex(0f, -BOWL_DEPTH, 0f).setColor(1f, 1f, 1f, 1f);
        for (int i = SEGMENTS; i >= 0; i--) {
            double a = i * (Math.PI * 2.0 / SEGMENTS);
            builder.addVertex((float) Math.cos(a), 0f, (float) Math.sin(a)).setColor(1f, 1f, 1f, 1f);
        }
        return upload(builder);
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(builder.buildOrThrow());
        VertexBuffer.unbind();
        return buffer;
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
        List<Resource> files = resources.getResourceStack(ResourceLocation.fromNamespaceAndPath("sky-fade", "haze.json"));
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
