package io.github.hiveko.skyfade.mixin;

import io.github.hiveko.skyfade.SkyExtras;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells Sky Fade the fog colour of this frame and where the camera is (biome, under water, below the world),
 * for the horizon cover and the haze ring. Minecraft 1.21.1 works the colour out once per frame in
 * FogRenderer.setupColor and keeps it in three static fields; this reads them when it has finished.
 */
@Mixin(value = FogRenderer.class, priority = 900)
public abstract class FogRendererMixin {
    @Shadow private static float fogRed;
    @Shadow private static float fogGreen;
    @Shadow private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"), require = 0)
    private static void skyFade$fog(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                    float darkenWorldAmount, CallbackInfo ci) {
        SkyExtras.fog(camera, level, fogRed, fogGreen, fogBlue);
    }
}
