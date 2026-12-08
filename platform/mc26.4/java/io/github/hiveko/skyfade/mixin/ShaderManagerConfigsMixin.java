package io.github.hiveko.skyfade.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.hiveko.skyfade.VanillaFogAddon;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 26.4: Sodium's terrain fragment shader gets the sky without stars and, if set, the clouds through the fade. */
@Mixin(ShaderManager.Configs.class)
public abstract class ShaderManagerConfigsMixin {
    @ModifyReturnValue(method = "getShader", at = @At("RETURN"))
    private String skyFade$patchTerrainShader(String source, @Local(argsOnly = true) Identifier id, @Local(argsOnly = true) ShaderType type) {
        if (source == null || type != ShaderType.FRAGMENT || !"sodium".equals(id.getNamespace())) return source;
        String path = id.getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.startsWith("block_layer_opaque") ? VanillaFogAddon.patch(source) : source;
    }
}
