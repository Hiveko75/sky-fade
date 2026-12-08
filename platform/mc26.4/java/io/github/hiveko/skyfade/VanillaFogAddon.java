package io.github.hiveko.skyfade;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.hiveko.skyfade.config.SkyFadeConfig;
import net.minecraft.client.renderer.fog.FogData;

/**
 * Minecraft 26.4 fades the terrain into the sky by itself: with the video setting Improved Fog on, the terrain
 * shader (the game's and Sodium's) mixes the far end of the render distance fog towards the sky picture behind it,
 * and the last tenth of thick fog as well; with Improved Transparency also on, the clouds are part of that picture.
 * The game also covers the sky below the horizon by itself. So on 26.4 Sky Fade is an add-on to Improved Fog and
 * adds only what the game does not do:
 *
 * <ul>
 * <li>the fade width ({@link #fadeWidth}): the render distance fog starts that many blocks before its end, instead of
 * the game's tenth of the render distance. Set in the fog data the game hands to every shader, so it counts at once
 * and for everything the render distance fog is on;</li>
 * <li>the sky without its stars ({@link #patch}): faded terrain does not show the stars of the sky behind it;</li>
 * <li>clouds through the fade without Improved Transparency ({@link #patch}): pixels in the far half of the fade are
 * left out in a fine fixed pattern, so the clouds the game draws after the terrain fill them;</li>
 * <li>the haze ring ({@link SkyExtras}), drawn into the sky picture, so the terrain fades into it too.</li>
 * </ul>
 *
 * <p>Not here on 26.4: Sky Fade's own sky copy and terrain fade, the horizon cover, the thick fog blend (the game
 * does these), and the Voxy and Distant Horizons parts (no 26.4 versions of those mods yet).
 */
public final class VanillaFogAddon {
    /** Render distance fog ends above this are not a render distance (another mod's "no fog"). */
    private static final float NO_FOG = 1.0e6f;

    private static final Pattern SKY_SAMPLER = Pattern.compile("uniform\\s+sampler2D\\s+SkySampler\\s*;[^\\n]*\\n");
    private static final Pattern SKY_READ = Pattern.compile(
            "vec3\\s+skyColor\\s*=\\s*texelFetch\\(\\s*SkySampler\\s*,\\s*pixelCoords\\s*,\\s*0\\s*\\)\\.rgb\\s*;");
    private static final Pattern RENDER_FOG = Pattern.compile(
            "([ \\t]*)float\\s+renderDistanceValue\\s*=\\s*linear_fog_value\\([^;]*\\)\\s*;[^\\n]*\\n");

    private static final String HELPERS = String.join("\n",
            "// Sky Fade: the sky behind this pixel without the stars. Stars are small bright dots, so the darkest of",
            "// five samples a few pixels apart (more on bigger screens) leaves only the smooth sky colour.",
            "vec3 sf_skyAt(ivec2 p) {",
            "    ivec2 sf_max = textureSize(SkySampler, 0) - 1;",
            "    int d = max(2, sf_max.y / 240);",
            "    vec3 c = texelFetch(SkySampler, clamp(p, ivec2(0), sf_max), 0).rgb;",
            "    c = min(c, texelFetch(SkySampler, clamp(p + ivec2(d, 0), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(SkySampler, clamp(p - ivec2(d, 0), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(SkySampler, clamp(p + ivec2(0, d), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(SkySampler, clamp(p - ivec2(0, d), ivec2(0), sf_max), 0).rgb);",
            "    return c;",
            "}",
            "// Sky Fade: a fixed pattern of values from 0 to 1 over the screen (interleaved gradient noise).",
            "float sf_pattern(vec2 p) {",
            "    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));",
            "}",
            "");

    private static boolean warned;

    private VanillaFogAddon() {}

    /** The fade width setting, applied to the fog the game set up for this frame. */
    public static void fadeWidth(FogData fog) {
        int width = SkyFadeConfig.fadeWidth();
        if (width <= 0 || fog == null) return;
        float end = fog.renderDistanceEnd;
        if (!(end > 0f) || end >= NO_FOG) return;
        fog.renderDistanceStart = Math.max(0f, end - width);
    }

    /**
     * Sodium's terrain fragment shader (blocks/block_layer_opaque.fsh of Sodium 0.9.4): the sky is read without
     * its stars, and with "clouds show through the fade" on, pixels in the far half of the render distance fade are
     * left out where Improved Fog is on and the clouds are not part of the sky picture (Improved Transparency off).
     * The pixels that stay keep at least half of their colour there, so the terrain fades as fast as before on
     * average. Only where the render distance fog is the stronger fog, so close fog (water, rain, biome fog) gets
     * no gaps. A source that does not look as expected is left as it is.
     */
    public static String patch(String source) {
        if (source == null || !source.contains("SkySampler") || !source.contains("calculateFinalColor")) return source;
        Matcher sampler = SKY_SAMPLER.matcher(source);
        Matcher read = SKY_READ.matcher(source);
        Matcher fog = RENDER_FOG.matcher(source);
        if (!sampler.find() || !read.find() || !fog.find()) {
            if (!warned) {
                warned = true;
                SkyFade.LOGGER.warn("Sky Fade: Sodium's terrain shader does not look as expected; the sky without stars and "
                        + "the clouds through the fade are left out");
            }
            return source;
        }
        String out = source.substring(0, sampler.end()) + HELPERS + source.substring(sampler.end());
        out = SKY_READ.matcher(out).replaceFirst(Matcher.quoteReplacement("vec3 skyColor = sf_skyAt(pixelCoords);"));
        if (SkyFadeConfig.cloudsThroughFadeActive()) {
            Matcher m = RENDER_FOG.matcher(out);
            m.find();
            String in = m.group(1);
            String through = String.join("\n",
                    in + "#if defined(IMPROVED_FOG) && !defined(CLOUDS_IN_FOG) && !defined(OIT_ACCUMULATE)",
                    in + "// Sky Fade: clouds show through the far half of the fade (the clouds are drawn after the terrain)",
                    in + "if (renderDistanceValue > environmentalValue) {",
                    in + "    if (2.0 * renderDistanceValue - 1.0 > sf_pattern(gl_FragCoord.xy)) discard;",
                    in + "    renderDistanceValue = min(renderDistanceValue, 0.5);",
                    in + "}",
                    in + "#endif",
                    "");
            out = out.substring(0, m.end()) + through + out.substring(m.end());
        }
        return out;
    }
}
