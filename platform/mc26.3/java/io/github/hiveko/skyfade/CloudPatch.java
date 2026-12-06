package io.github.hiveko.skyfade;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.hiveko.skyfade.config.SkyFadeConfig;

/**
 * The change to the game's cloud fragment shader (core/clouds.fsh, Minecraft 26.3).
 *
 * <p>The game fades its clouds only towards the end of the cloud distance; the normal fog does not touch them.
 * In thick fog (rain, a sandstorm, a foggy biome) the terrain is gone after a short distance while clouds much
 * farther away stay sharp down to the horizon. With this change the far part of the clouds fades out as the
 * normal fog gets thick: nothing while the fog ends 512 blocks away or more, fully once it ends within 256
 * blocks. The fade starts at half the cloud distance ({@link SkyFadeConfig#cloudFadeStart()}) and is complete at
 * its end, so the clouds overhead stay.
 *
 * <p>The thickness is taken from the fog's end distance in blocks and not compared with the render distance
 * fog, because Voxy pushes that one out of reach while it renders. Works with Voxy and with Atmospherics; a
 * shader pack draws its own clouds. Better Clouds and other mods that draw clouds themselves are not affected.
 */
public final class CloudPatch {
    private static final Pattern VANILLA_FADE = Pattern.compile(
            "([ \\t]*)color\\.a\\s*\\*=\\s*1\\.0f?\\s*-\\s*linear_fog_value\\(\\s*vertexDistance\\s*,\\s*0(?:\\.0f?)?\\s*,\\s*FogCloudsEnd\\s*\\)\\s*;");

    private static boolean warned;

    private CloudPatch() {}

    /** The cloud shader source with the thick fog fade, or the source unchanged when it does not look as expected. */
    public static String apply(String source) {
        if (source == null || source.contains("sf_thick") || !SkyFadeConfig.cloudFade()) return source;
        Matcher fade = VANILLA_FADE.matcher(source);
        if (!fade.find()) {
            if (!warned) {
                warned = true;
                SkyFade.LOGGER.warn("Sky Fade: the game's cloud shader does not look as expected; far clouds are not faded in thick fog");
            }
            return source;
        }
        String indent = fade.group(1);
        String start = String.format(Locale.ROOT, "%.3f", SkyFadeConfig.cloudFadeStart());
        String added = "\n" + indent + "// Sky Fade: in thick fog (the normal fog ends within 256 to 512 blocks) the far clouds fade out"
                + "\n" + indent + "float sf_thick = clamp((512.0 - FogEnvironmentalEnd) / 256.0, 0.0, 1.0);"
                + "\n" + indent + "color.a *= 1.0 - sf_thick * smoothstep(" + start + ", 1.0, vertexDistance / max(FogCloudsEnd, 1.0));";
        return source.substring(0, fade.end()) + added + source.substring(fade.end());
    }
}
