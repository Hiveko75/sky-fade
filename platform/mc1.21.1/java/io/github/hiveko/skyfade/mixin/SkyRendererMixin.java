package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws Sky Fade's horizon cover and haze ring into the Overworld sky, right after the game's sun, moon and
 * stars (so the cover can hide them below the horizon). Minecraft 1.21.1 draws the whole sky in
 * LevelRenderer.renderSky; this runs where the stars are finished and blending is about to be switched off
 * (the first disableBlend call, which the End and the no-sky dimensions never reach).
 */
@Mixin(LevelRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "renderSky", require = 0,
            at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableBlend()V"))
    private void skyFade$horizon(Matrix4f frustumMatrix, Matrix4f projectionMatrix, float partialTick, Camera camera,
                                 boolean isFoggy, Runnable skyFogSetup, CallbackInfo ci) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        SkyExtras.draw(frustumMatrix, projectionMatrix, level.getSunAngle(partialTick));
    }
}
