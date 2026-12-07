package io.github.hiveko.skyfade.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws Sky Fade's horizon cover and haze ring into the Overworld sky, right after the game's sun, moon
 * and stars (so the cover can hide them below the horizon). On 26.2 each part of the sky has its own render
 * pass on the sky renderer's target; Sky Fade adds one more there.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Shadow
    @Final
    private RenderTarget renderTarget;

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"), require = 0)
    private void skyFade$horizon(PoseStack poseStack, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase,
                                 float rainBrightness, float starBrightness, CallbackInfo ci) {
        SkyExtras.draw(this.renderTarget, sunAngle);
    }
}
