package io.github.hiveko.skyfade.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceHandle;
import io.github.hiveko.skyfade.CloudTexture;
import io.github.hiveko.skyfade.SkyFade;
import io.github.hiveko.skyfade.SkyTexture;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a step to the frame between the sky and the terrain: at that point the main colour buffer holds
 * the finished sky (with everything other mods drew into it) and nothing else, and it is copied.
 *
 * <p>For the smooth way of showing clouds through the fade, the clouds are also drawn into a picture of their own
 * ({@link CloudTexture}) right after the game prepared them for the frame: at the end of prepareTranslucents, which
 * the game calls at the start of its main pass, after setting the fog and before opening the render pass that draws
 * the terrain. The same conditions as the game's own cloud pass apply (clouds not off, cloud colour not invisible).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private LevelTargetBundle targets;

    @Shadow
    @Final
    private CloudRenderer cloudRenderer;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Inject(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;addMainPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Z)V"))
    private void skyFade$copySky(CallbackInfo ci, @Local FrameGraphBuilder frame) {
        if (!SkyFade.active()) return;
        FramePass pass = frame.addPass("sky_fade_copy_sky");
        this.targets.main = pass.readsAndWrites(this.targets.main);
        ResourceHandle<RenderTarget> main = this.targets.main;
        pass.executes(() -> SkyTexture.copyFrom(main.get().getColorTexture()));
    }

    @Inject(method = "prepareTranslucents", at = @At("RETURN"), require = 0)
    private void skyFade$drawClouds(CallbackInfo ci) {
        CloudTexture.newFrame();
        if (!CloudTexture.wanted()) return;
        CloudStatus status = this.optionsRenderState.cloudStatus;
        if (status == CloudStatus.OFF || ARGB.alpha(this.levelRenderState.cloudColor) <= 0) return;
        try {
            CloudTexture.draw(this.cloudRenderer, status, this.targets.main.get());
        } catch (RuntimeException e) {
            CloudTexture.fail(e);
        }
    }
}
