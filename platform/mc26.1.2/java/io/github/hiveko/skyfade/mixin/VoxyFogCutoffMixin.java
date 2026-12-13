package io.github.hiveko.skyfade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.hiveko.skyfade.SkyExtras;
import io.github.hiveko.skyfade.SkyFade;
import io.github.hiveko.skyfade.config.SkyFadeConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps Voxy's distant terrain on screen when the normal fog ends inside the render distance.
 *
 * <p>When Voxy puts its picture on screen, it first asks whether the normal ("environmental") fog ends
 * closer than the game's render distance, and if so it does not draw its distant terrain at all. With
 * close biome fog (from a resource pack, a data pack or a fog mod) the far landscape then vanishes as a
 * whole. Here that first question gets "the fog ends infinitely far" for an answer, so the distant
 * terrain is drawn; the fog Voxy puts on it is not changed (that reads the distances a second time).
 *
 * <p>Only while the game's plain distance fog is in charge ({@link SkyExtras#plainFog()}: Overworld, camera not
 * in a fluid, no blindness or darkness) and no shader pack is in use. Under water, in the Nether and the End and
 * with blindness the question gets Voxy's own answer.
 *
 * <p>Nothing happens without Voxy, or when Voxy's code no longer looks like this; {@link SkyFade#voxyHookRan()}
 * notes the first call in the log, and Sky Fade warns there when the hook never runs while Voxy is drawing.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.NormalRenderPipeline", remap = false)
public abstract class VoxyFogCutoffMixin {
    @ModifyExpressionValue(method = "finish", require = 0, remap = false,
            at = @At(value = "INVOKE", ordinal = 0, remap = false,
                    target = "Lnet/caffeinemc/mods/sodium/client/util/FogParameters;environmentalEnd()F"))
    private float skyFade$keepDistantTerrain(float end) {
        SkyFade.voxyHookRan();
        return SkyFadeConfig.voxyKeepTerrain() && SkyExtras.plainFog() && !SkyFade.shaderPack() ? Float.MAX_VALUE : end;
    }
}
