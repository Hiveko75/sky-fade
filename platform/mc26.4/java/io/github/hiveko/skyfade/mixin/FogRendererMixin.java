package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.SkyExtras;
import io.github.hiveko.skyfade.VanillaFogAddon;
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
 * 26.4: the fog the game set up for this frame. The haze ring reads its colour and the weather from it, and the
 * fade width moves the start of the render distance fog. setupFog only fills the fog data; the game hands it to
 * the shaders afterwards (updateBuffer), so a change here reaches every shader of the frame.
 */
@Mixin(value = FogRenderer.class, priority = 900)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void skyFade$fog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkness,
                             ClientLevel level, boolean flag, CallbackInfoReturnable<FogData> cir) {
        FogData fog = cir.getReturnValue();
        SkyExtras.fog(camera, level, fog);
        VanillaFogAddon.fadeWidth(fog);
    }
}
