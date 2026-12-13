package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.CloudTexture;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes that the game itself drew its clouds ({@link CloudTexture#gameDrew}). The hook sits at the draw call, which
 * both the normal and the Improved Transparency cloud pass end in, so a mod that stops the game's clouds earlier
 * and draws its own leaves it unreached; Sky Fade then uses the pattern instead of the cloud picture.
 * Not required: if another mod replaces this method, the smooth way simply stays off.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "render(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"),
            require = 0)
    private void skyFade$gameDrewClouds(CallbackInfo ci) {
        CloudTexture.gameDrew();
    }
}
