package io.github.hiveko.skyfade;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.hiveko.skyfade.config.SkyFadeConfig;

/**
 * The change to Sodium's terrain fragment shader (blocks/block_layer_opaque.fsh).
 *
 * <p>Sodium ends the fragment colour with one fog step ({@code _linearFog}). Since Minecraft 1.21.6
 * that is the stronger of the normal ("environmental") fog and the render distance fog, mixed towards
 * the fog colour. Here it becomes two steps. First {@code _linearFog} with the render distance fog left
 * out, so the normal fog is what it was, including a {@code fog.glsl} replaced by a resource pack.
 * Then the render distance fog, as a fade from that result towards the sky picture
 * ({@value #SAMPLER}) at this pixel. Before the render distance fog starts, the result is exactly
 * Sodium's.
 *
 * <p>With the thick fog blend on, the last tenth of the normal fog fades into the sky as well (what
 * Minecraft 26.4 does), so terrain hidden by rain or biome fog does not end as a flat-coloured shape
 * against the sky.
 *
 * <p>Older versions (Minecraft 1.21.1) have a single fog with one start and end. There the fog keeps
 * its strength and only its colour becomes the sky at this pixel. Clouds showing through the fade work
 * there too, but only for the fog at the edge of the render distance (see {@link #oneFogThrough}).
 *
 * <p>The sky is read without its stars (the darkest of five nearby pixels), so faded terrain does not show
 * stars through it.
 *
 * <p>While the fade is paused, a 1x1 texture is bound instead of the sky; the shader sees that from the
 * texture size and uses Sodium's original line.
 *
 * <p>Clouds behind the fading terrain show through it in one of two ways. The pattern ({@link #through}) leaves
 * pixels out so the clouds drawn afterwards fill them in. The smooth way ({@link #withClouds}, Minecraft 26.3)
 * reads a picture of the clouds drawn before the terrain ({@value #CLOUDS}, {@value #CLOUDS_DEPTH}) and makes the
 * clouds part of what the terrain fades into; while that picture is missing it falls back to the pattern.
 *
 * <p>The fade width setting ({@link SkyFadeConfig#fadeWidth()}, blocks) is written into the shader as a
 * number: the fade then starts that far before the end of the render distance fog instead of where the
 * game's render distance fog starts. With a single fog (1.21.1) it can only start earlier, never later,
 * so water, lava and other close fogs are not weakened.
 */
public final class ShaderPatch {
    /** Name of the sky texture in the shader. */
    public static final String SAMPLER = "sf_Sky";
    /** Names of the cloud picture and its depth in the shader (the smooth way of showing clouds through the fade). */
    public static final String CLOUDS = "sf_Clouds";
    public static final String CLOUDS_DEPTH = "sf_CloudsDepth";

    private static final String ARG = "\\s*([\\w.]+)\\s*";
    private static final Pattern BLOCK_TEXTURE = Pattern.compile("uniform\\s+sampler2D\\s+u_BlockTex\\s*;[^\\n]*\\n");
    /** "return _linearFog(color, distance, fogColor, environmentFog, renderFog, fade);" or "fragColor = ...". */
    private static final Pattern FOG_TWO = Pattern.compile(
            "([ \\t]*)(return\\s+|fragColor\\s*=\\s*)_linearFog\\(" + ARG + "," + ARG + "," + ARG + "," + ARG + "," + ARG + "," + ARG + "\\)\\s*;");
    /** "fragColor = _linearFog(color, distance, fogColor, fogStart, fogEnd);" (single fog). */
    private static final Pattern FOG_ONE = Pattern.compile(
            "([ \\t]*)(return\\s+|fragColor\\s*=\\s*)_linearFog\\(" + ARG + "," + ARG + "," + ARG + "," + ARG + "," + ARG + "\\)\\s*;");

    private static final String DECLARATION = String.join("\n",
            "uniform sampler2D " + SAMPLER + "; // Sky Fade: the sky as drawn this frame, before the terrain",
            "// Sky Fade: the sky behind this pixel without the stars. Stars are small bright dots, so the darkest of",
            "// five samples a few pixels apart (more on bigger screens) leaves only the smooth sky colour.",
            "vec3 sf_skyAt(ivec2 p) {",
            "    ivec2 sf_max = textureSize(" + SAMPLER + ", 0) - 1;",
            "    int d = max(2, sf_max.y / 240);",
            "    vec3 c = texelFetch(" + SAMPLER + ", clamp(p, ivec2(0), sf_max), 0).rgb;",
            "    c = min(c, texelFetch(" + SAMPLER + ", clamp(p + ivec2(d, 0), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(" + SAMPLER + ", clamp(p - ivec2(d, 0), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(" + SAMPLER + ", clamp(p + ivec2(0, d), ivec2(0), sf_max), 0).rgb);",
            "    c = min(c, texelFetch(" + SAMPLER + ", clamp(p - ivec2(0, d), ivec2(0), sf_max), 0).rgb);",
            "    return c;",
            "}",
            "// Sky Fade: a fixed pattern of values from 0 to 1 over the screen (interleaved gradient noise). In the far",
            "// half of the fade a pixel is left out when the fade there is past the value, so what is drawn behind the",
            "// terrain later (clouds) shows through.",
            "float sf_pattern(vec2 p) {",
            "    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));",
            "}",
            "");

    /**
     * For the smooth way ({@link SkyFadeConfig#cloudsSmoothActive()}): the game's clouds of this frame, drawn on
     * their own before the terrain. The colour is stored times its alpha (what the game's blending leaves on an
     * empty picture), so it is divided by the alpha again. A cloud counts where it lies behind this pixel's
     * terrain; the game's depth grows towards the camera, and where there is no cloud the depth is 0 and the alpha 0.
     * While there is no cloud picture a 1x1 texture is bound, and the pattern is used.
     */
    private static final String CLOUD_DECLARATION = String.join("\n",
            "uniform sampler2D " + CLOUDS + "; // Sky Fade: the game's clouds of this frame (colour times alpha, alpha)",
            "uniform sampler2D " + CLOUDS_DEPTH + "; // Sky Fade: their depth",
            "// Sky Fade: the sky with the clouds that lie behind this pixel's terrain drawn over it",
            "vec3 sf_withClouds(vec3 sky, ivec2 p, float depth) {",
            "    ivec2 sf_max = textureSize(" + CLOUDS + ", 0) - 1;",
            "    p = clamp(p, ivec2(0), sf_max);",
            "    vec4 c = texelFetch(" + CLOUDS + ", p, 0);",
            "    if (c.a <= 0.0) return sky;",
            "    float behind = step(texelFetch(" + CLOUDS_DEPTH + ", p, 0).r, depth);",
            "    return mix(sky, c.rgb / c.a, min(c.a, 1.0) * behind);",
            "}",
            "");

    private static boolean warned;

    private ShaderPatch() {}

    /** True for a source that looks like Sodium's terrain fragment shader. */
    public static boolean isTerrainFragment(String source) {
        return source != null && source.contains("u_BlockTex") && source.contains("_linearFog(")
                && source.contains("fragColor");
    }

    /** The shader source with the sky fade, or the source unchanged when it does not look as expected. */
    public static String apply(String source) {
        if (source == null || source.contains(SAMPLER)) return source;
        Matcher texture = BLOCK_TEXTURE.matcher(source);
        if (!texture.find()) return unexpected(source);

        String fade;
        Matcher fog = FOG_TWO.matcher(source);
        if (fog.find(texture.end())) {
            fade = twoFogs(fog.group(1), fog.group(2).trim().equals("return") ? "return " : "fragColor = ",
                    fog.group(3), fog.group(4), fog.group(5), fog.group(6), fog.group(7), fog.group(8));
        } else {
            fog = FOG_ONE.matcher(source);
            if (!fog.find(texture.end())) return unexpected(source);
            fade = oneFog(fog.group(1), fog.group(2).trim().equals("return") ? "return " : "fragColor = ",
                    fog.group(3), fog.group(4), fog.group(5), fog.group(6), fog.group(7));
        }

        StringBuilder out = new StringBuilder(source.length() + 1536);
        out.append(source, 0, texture.end());
        out.append(DECLARATION);
        // only with two fogs: the jars that draw the cloud picture all have them
        if (SkyFadeConfig.cloudsSmoothActive() && fade.contains("sf_withClouds(")) out.append(CLOUD_DECLARATION);
        out.append(source, texture.end(), fog.start());
        out.append(fade);
        out.append(source, fog.end(), source.length());
        return out.toString();
    }

    private static String twoFogs(String in, String set, String color, String distance, String fogColor,
                                  String environmentFog, String renderFog, String fade) {
        String original = "_linearFog(" + String.join(", ", color, distance, fogColor, environmentFog, renderFog, fade) + ")";
        return String.join("\n",
                in + "if (textureSize(" + SAMPLER + ", 0).x <= 1) {",
                in + "    // Sky Fade paused (a 1x1 texture is bound): Sodium's own fog",
                in + "    " + set + original + ";",
                in + "} else {",
                in + "    // Sky Fade: the normal fog as before (render distance fog left out), then fade from that into the sky",
                in + "    vec4 sf_color = _linearFog(" + String.join(", ", color, distance, fogColor, environmentFog, "vec2(1.0e30, 2.0e30)", fade) + ");",
                "#ifdef USE_FOG",
                in + "    float sf_edge = linear_fog_value(" + distance + ".x, " + start(renderFog + ".x", renderFog + ".y", false) + ", " + renderFog + ".y);",
                thick(in, distance, environmentFog),
                in + "    if (sf_edge > 0.0) {",
                in + "        float sf_mix = sf_edge * " + fogColor + ".a;",
                through(in),
                in + "        vec3 sf_sky = sf_skyAt(ivec2(gl_FragCoord.xy));",
                withClouds(in),
                "#ifdef OIT_ACCUMULATE",
                in + "        sf_sky *= " + color + ".a;",
                "#endif",
                in + "        sf_color.rgb = mix(sf_color.rgb, sf_sky, sf_mix);",
                in + "    }",
                "#endif",
                in + "    " + set + "sf_color;",
                in + "}");
    }

    private static String oneFog(String in, String set, String color, String distance, String fogColor,
                                 String fogStart, String fogEnd) {
        String start = start(fogStart, fogEnd, true);
        return String.join("\n",
                in + "// Sky Fade: the fog as before, but towards the sky at this pixel (not while a 1x1 texture is bound)",
                in + "vec4 sf_fog = " + fogColor + ";",
                in + "if (textureSize(" + SAMPLER + ", 0).x > 1 && " + distance + " > " + start + ") {",
                in + "    sf_fog.rgb = sf_skyAt(ivec2(gl_FragCoord.xy));",
                oneFogThrough(in, distance, fogColor, fogStart, fogEnd, start),
                in + "}",
                in + set + "_linearFog(" + String.join(", ", color, distance, "sf_fog", start, fogEnd) + ");");
    }

    /**
     * The thick fog blend ({@link SkyFadeConfig#thickFogBlendActive()}): the last tenth of the normal fog
     * also fades into the sky, so terrain that this fog hides completely ends as sky, not as a flat colour.
     * The normal fog uses the straight-line distance ({@code distance.y}), as in Sodium's {@code _linearFog}.
     */
    private static String thick(String in, String distance, String environmentFog) {
        if (!SkyFadeConfig.thickFogBlendActive()) return in + "    // Sky Fade: thick fog blend off";
        return in + "    sf_edge = max(sf_edge, smoothstep(0.9, 1.0, linear_fog_value(" + distance + ".y, "
                + environmentFog + ".x, " + environmentFog + ".y)));";
    }

    /**
     * Clouds show through the fade ({@link SkyFadeConfig#cloudsThroughFadeActive()}): the terrain is drawn before
     * the clouds and hides them, also where it has faded into the sky, so faded trees and hills stand as cloudless
     * shapes in front of the clouds. With this on, pixels are left out in the far half of the fade: none at the
     * middle, all at the end, so the clouds drawn afterwards fill them in. The pixels that stay keep half of the
     * terrain colour there. Counted over a few pixels, the share of terrain is then the same as without the option
     * (1 - fade): left out pixels take 2 * fade - 1, the rest shows the terrain at one half.
     *
     * <p>Not in the game's Improved Transparency passes (water, glass, ice with that setting on). Those draw a
     * surface several times: first only how much it covers, then its colour. Only the colour pass comes through
     * this code, so a pixel left out here would still count as covered and end up black.
     */
    private static String through(String in) {
        if (!SkyFadeConfig.cloudsThroughFadeActive()) return in + "        // Sky Fade: clouds show through the fade: off";
        if (SkyFadeConfig.cloudsSmoothActive()) {
            return String.join("\n",
                    "#if !defined(OIT) && !defined(OIT_ACCUMULATE)",
                    in + "        // Sky Fade: no cloud picture this frame (a 1x1 texture is bound): clouds show through the far",
                    in + "        // half of the fade by the pattern",
                    in + "        if (textureSize(" + CLOUDS + ", 0).x <= 1) {",
                    in + "            if (2.0 * sf_mix - 1.0 > sf_pattern(gl_FragCoord.xy)) discard;",
                    in + "            sf_mix = min(sf_mix, 0.5);",
                    in + "        }",
                    "#endif");
        }
        return String.join("\n",
                "#if !defined(OIT) && !defined(OIT_ACCUMULATE)",
                in + "        // Sky Fade: clouds show through the far half of the fade",
                in + "        if (2.0 * sf_mix - 1.0 > sf_pattern(gl_FragCoord.xy)) discard;",
                in + "        sf_mix = min(sf_mix, 0.5);",
                "#endif");
    }

    /**
     * The smooth way of showing clouds through the fade ({@link SkyFadeConfig#cloudsSmoothActive()}, Minecraft 26.3):
     * what the terrain fades into is the sky with the clouds behind this pixel drawn over it, as Minecraft 26.4's
     * Improved Fog does. No pixel is left out, so there is no pattern on the fading terrain. Also in the Improved
     * Transparency passes: there it only changes a colour.
     */
    private static String withClouds(String in) {
        if (!SkyFadeConfig.cloudsSmoothActive()) return in + "        // Sky Fade: clouds mixed into the fade: off";
        return String.join("\n",
                in + "        // Sky Fade: the clouds behind this pixel are part of what it fades into",
                in + "        if (textureSize(" + CLOUDS + ", 0).x > 1) sf_sky = sf_withClouds(sf_sky, ivec2(gl_FragCoord.xy), gl_FragCoord.z);");
    }

    /**
     * Clouds show through the fade with a single fog (Minecraft 1.21.1), the same way as in {@link #through}.
     * The single fog is also the water, lava, blindness and thick biome fog, and those must not get holes. They
     * all start far before their end; the fog at the edge of the render distance starts at most a tenth of the
     * render distance (64 blocks at most) before it, so only a fog whose game start lies in the last quarter
     * before its end counts. The fog weight is cut to one half through the fog colour's alpha, which
     * {@code _linearFog} uses as a weight.
     */
    private static String oneFogThrough(String in, String distance, String fogColor, String fogStart, String fogEnd,
                                        String start) {
        if (!SkyFadeConfig.cloudsThroughFadeActive()) return in + "    // Sky Fade: clouds show through the fade: off";
        return String.join("\n",
                "#ifdef USE_FOG",
                in + "    if (" + fogEnd + " - " + fogStart + " < 0.25 * " + fogEnd + ") {",
                in + "        // Sky Fade: clouds show through the far half of the fade",
                in + "        float sf_mix = (" + distance + " < " + fogEnd + " ? smoothstep(" + start + ", " + fogEnd + ", "
                        + distance + ") : 1.0) * " + fogColor + ".a;",
                in + "        if (2.0 * sf_mix - 1.0 > sf_pattern(gl_FragCoord.xy)) discard;",
                in + "        sf_fog.a *= min(sf_mix, 0.5) / max(sf_mix, 1.0e-4);",
                in + "    }",
                "#endif");
    }

    /** Where the fade starts: the game's own start, or the set width before the end. */
    private static String start(String gameStart, String end, boolean onlyEarlier) {
        int width = SkyFadeConfig.fadeWidth();
        if (width <= 0) return gameStart;
        String set = "max(0.0, " + end + " - " + width + ".0)";
        return onlyEarlier ? "min(" + gameStart + ", " + set + ")" : set;
    }

    private static String unexpected(String source) {
        if (!warned) {
            warned = true;
            SkyFade.LOGGER.warn("Sodium's terrain shader does not look as expected (a resource pack may replace it); "
                    + "Sky Fade leaves it alone");
        }
        return source;
    }
}
