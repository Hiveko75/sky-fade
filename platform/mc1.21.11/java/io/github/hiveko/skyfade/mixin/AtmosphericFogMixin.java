package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes the normal fog distances the game worked out for the open air (biome fog, rain, whatever a
 * resource pack or fog mod set), before another mod such as Distant Horizons replaces them.
 */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class AtmosphericFogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private void skyFade$note(FogData fog, Camera camera, ClientLevel level, float viewDistance,
                              DeltaTracker deltaTracker, CallbackInfo ci) {
        SkyExtras.biomeFog(fog.environmentalStart, fog.environmentalEnd);
    }
}
