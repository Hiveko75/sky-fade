package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells Sky Fade the fog colour of this frame and where the camera is (biome, under water, below the world),
 * for the horizon cover and the haze ring.
 */
@Mixin(value = FogRenderer.class, priority = 900)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"), require = 0)
    private void skyFade$fog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkness,
                             ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        SkyExtras.fog(camera, level, cir.getReturnValue());
    }
}
