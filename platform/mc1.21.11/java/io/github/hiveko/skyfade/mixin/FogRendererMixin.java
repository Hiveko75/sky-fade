package io.github.hiveko.skyfade.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells Sky Fade the fog colour of this frame and where the camera is (biome, under water, below the world),
 * for the horizon cover and the haze ring. Minecraft 1.21.11 keeps the fog distances in a local FogData and
 * returns only the colour, so this runs after the fog environments have filled the distances and before they
 * are written into the fog buffer; the biome fog that Distant Horizons removed can be put back there
 * ({@link SkyExtras#fog}).
 */
@Mixin(value = FogRenderer.class, priority = 900)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", require = 0,
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"))
    private void skyFade$fog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkness,
                             ClientLevel level, CallbackInfoReturnable<Vector4f> cir,
                             @Local FogData fog, @Local Vector4f color) {
        SkyExtras.fog(camera, level, fog, color);
    }
}
