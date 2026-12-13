package io.github.hiveko.skyfade;

import java.util.Optional;
import java.util.OptionalDouble;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.hiveko.skyfade.config.SkyFadeConfig;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * The picture of the clouds for the smooth way of showing clouds through the fade (Minecraft 26.3).
 *
 * <p>The game draws the clouds after the terrain, so the terrain shader cannot know what cloud lies behind a
 * pixel. Here the game's own cloud renderer is run once more, before the terrain, into a colour and depth texture
 * of the size of the main picture ({@link #draw}). The terrain shader reads both and makes the clouds behind a
 * fading pixel part of what it fades into (ShaderPatch.withClouds). It is the game's renderer with the game's
 * cloud pipeline and shader, so resource packs that change the clouds and mods that change their colour or
 * shape apply to the picture as well.
 *
 * <p>The picture is only drawn while the game itself draws its clouds: the game's cloud draw call is watched
 * ({@link #gameDrew}), and without one in the last second nothing is drawn here. So when another mod draws the
 * clouds in its own way, or the clouds are off, there is no picture, a 1x1 texture is bound instead and the
 * shader uses the pattern. The same happens if drawing fails once (logged).
 */
public final class CloudTexture {
    private static final long RECENT_NANOS = 1_000_000_000L;
    private static final Vector4fc EMPTY = new Vector4f(0f, 0f, 0f, 0f);

    private static TextureTarget target;
    private static GpuFormat colorFormat;
    private static GpuFormat depthFormat;
    /** True from the moment this frame's clouds were drawn until the next frame starts its terrain. */
    private static boolean drawn;
    private static boolean drawing;
    private static long gameDrewAt;
    private static boolean failed;

    private CloudTexture() {}

    /** Called once per frame before the terrain is drawn: the picture of the frame before no longer counts. */
    public static void newFrame() {
        drawn = false;
    }

    /** Called at the game's own cloud draw call (not for the one made here). */
    public static void gameDrew() {
        if (!drawing) gameDrewAt = System.nanoTime();
    }

    /** True when the smooth way is switched on and the fade is drawing. */
    public static boolean wanted() {
        return !failed && SkyFadeConfig.cloudsSmoothActive() && SkyFade.skyReady();
    }

    /**
     * Draws this frame's clouds into the picture. To be called after the game prepared its clouds for the frame
     * and set the fog, while no render pass is open.
     */
    public static void draw(CloudRenderer renderer, CloudStatus status, RenderTarget main) {
        if (failed || renderer == null || main == null) return;
        if (gameDrewAt == 0 || System.nanoTime() - gameDrewAt > RECENT_NANOS) return;
        GpuTexture color = main.getColorTexture();
        GpuTexture depth = main.getDepthTexture();
        if (color == null || depth == null || color.isClosed() || depth.isClosed()) return;
        try {
            if (!ensure(color.getWidth(0), color.getHeight(0), color.getFormat(), depth.getFormat())) return;
            drawing = true;
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "Sky Fade clouds", target.getColorTextureView(), Optional.of(EMPTY),
                    target.getDepthTextureView(), OptionalDouble.of(0.0))) {
                renderer.render(status, pass);
            } finally {
                drawing = false;
            }
            drawn = true;
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    /** Switches the cloud picture off for this session after an error (logged once); the shader then uses the pattern. */
    public static void fail(RuntimeException e) {
        drawn = false;
        if (!failed) {
            failed = true;
            SkyFade.LOGGER.error("Could not draw the clouds for Sky Fade's smooth cloud fade; the pattern is used instead", e);
        }
    }

    /** The cloud colours of this frame (colour times alpha, alpha), or null when there is no picture. */
    public static GpuTextureView color() {
        return drawn && target != null ? target.getColorTextureView() : null;
    }

    /** The cloud depth of this frame, or null when there is no picture. */
    public static GpuTextureView depth() {
        return drawn && target != null ? target.getDepthTextureView() : null;
    }

    private static boolean ensure(int width, int height, GpuFormat color, GpuFormat depth) {
        if (width <= 1 || height <= 1) return false;
        if (target != null && (target.width != width || target.height != height || colorFormat != color || depthFormat != depth)) {
            target.destroyBuffers();
            target = null;
        }
        if (target == null) {
            target = new TextureTarget("Sky Fade clouds", width, height, color, depth);
            colorFormat = color;
            depthFormat = depth;
        }
        return target.getColorTextureView() != null && target.getDepthTextureView() != null;
    }
}
