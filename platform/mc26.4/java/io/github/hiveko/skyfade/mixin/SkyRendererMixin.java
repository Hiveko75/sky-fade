package io.github.hiveko.skyfade.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4: the haze ring goes into the sky pass after everything the game draws there, the game's own cover below the
 * horizon included, so the ring lies over that cover as it did over Sky Fade's own cover. The sky pass draws into the
 * sky picture that Improved Fog fades the terrain into, so the far terrain fades into the ring as well.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void skyFade$hazeRing(SkyRenderState state, RenderPass pass, Vector4f fogColor, CallbackInfo ci) {
        if (state.skybox != DimensionType.Skybox.OVERWORLD) return;
        SkyExtras.draw(pass, state.sunAngle);
    }
}
