package io.github.hiveko.skyfade;

import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies the terrain mixins only with a Sodium version this jar was made for ({@link SodiumCheck}).
 * The sky mixins (horizon cover and haze ring) do not touch Sodium and always apply; the Voxy hook
 * applies unless Atmospherics is installed.
 */
public class MixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".SkyRendererMixin") || mixinClassName.endsWith(".FogRendererMixin")
                || mixinClassName.endsWith(".AtmosphericFogMixin")) return true;
        // The Voxy hook: Atmospherics changes the same spot in Voxy, so with Atmospherics it is left to that mod.
        if (mixinClassName.endsWith(".VoxyFogCutoffMixin")) {
            return !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("atmospherics");
        }
        return SodiumCheck.matches();
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
