package io.github.hiveko.skyfade.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.hiveko.skyfade.ShaderPatch;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Rewrites Sodium's terrain fragment shader ({@link ShaderPatch}) and the game's cloud fragment shader
 * ({@link io.github.hiveko.skyfade.CloudPatch}) as they are handed out for compiling.
 */
@Mixin(ShaderManager.Configs.class)
public abstract class ShaderManagerConfigsMixin {
    @ModifyReturnValue(method = "getShader", at = @At("RETURN"))
    private String skyFade$patchTerrainShader(String source, @Local(argsOnly = true) Identifier id, @Local(argsOnly = true) ShaderType type) {
        if (source == null || type != ShaderType.FRAGMENT) return source;
        String path = id.getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        if ("minecraft".equals(id.getNamespace())) {
            // the game's clouds: far clouds fade out in thick fog
            return name.equals("clouds") || name.equals("clouds.fsh") ? io.github.hiveko.skyfade.CloudPatch.apply(source) : source;
        }
        if (!"sodium".equals(id.getNamespace())) return source;
        return name.startsWith("block_layer_opaque") ? ShaderPatch.apply(source) : source;
    }
}
