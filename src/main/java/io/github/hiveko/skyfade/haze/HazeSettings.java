package io.github.hiveko.skyfade.haze;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.hiveko.skyfade.SkyFade;

/**
 * The haze ring settings read from resource packs: {@code assets/sky-fade/haze.json}.
 *
 * <pre>
 * {
 *   "default": { "strength": 0.0, "bottom": -6, "middle": 0, "top": 10 },
 *   "biomes": {
 *     "minecraft:plains": { "day_color": "#EAF4FF", "night_color": "#2D2284", "strength": 0.6,
 *                           "bottom": -8, "middle": -1, "top": 12,
 *                           "night_strength": 0.5, "night_bottom": -8, "night_middle": -1, "night_top": 20 }
 *   }
 * }
 * </pre>
 *
 * <p>Angles are degrees above the horizon (negative: below). The ring is clear at {@code bottom},
 * strongest at {@code middle} and clear again at {@code top}. {@code strength} is its opacity at the
 * middle: 0 means no ring, 1 a middle that is just solid; up to 4 makes the solid part wider and the
 * edges steeper. A colour that is left out follows the game's fog colour, a little
 * lighter. Every {@code night_} value that is left out takes the day value. Anything a biome leaves out
 * comes from {@code "default"}, and what that leaves out from the values above.
 *
 * <p>Several packs can have the file: they are read from the lowest pack to the highest; a higher
 * pack's {@code "default"} values replace the lower ones value by value, and a biome entry replaces
 * the lower pack's entry for that biome as a whole.
 */
public final class HazeSettings {
    /** One biome's haze as written in the file; NaN and -1 mean "not given". */
    public static final class Look {
        public int dayColor = -1;
        public int nightColor = -1;
        public float strength = Float.NaN, bottom = Float.NaN, middle = Float.NaN, top = Float.NaN;
        public float nightStrength = Float.NaN, nightBottom = Float.NaN, nightMiddle = Float.NaN, nightTop = Float.NaN;
    }

    /** The highest strength: above 1 the ring is solid over a wider part of the band. */
    public static final float MAX_STRENGTH = 4f;

    private static final String[] KEYS = {"day_color", "night_color", "strength", "bottom", "middle", "top",
            "night_strength", "night_bottom", "night_middle", "night_top"};

    private final JsonObject defaults = new JsonObject();
    private final Map<String, JsonObject> biomes = new HashMap<>();
    private final Map<String, Look> resolved = new HashMap<>();
    private int files;

    /** Adds one pack's file on top of what was read so far. A file that cannot be read is skipped with a warning. */
    public void add(Reader reader, String from) {
        try {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) throw new JsonParseException("not a JSON object");
            JsonObject object = root.getAsJsonObject();
            if (object.has("default") && object.get("default").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : object.getAsJsonObject("default").entrySet()) {
                    defaults.add(e.getKey(), e.getValue());
                }
            }
            if (object.has("biomes") && object.get("biomes").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : object.getAsJsonObject("biomes").entrySet()) {
                    if (e.getValue().isJsonObject()) biomes.put(e.getKey(), e.getValue().getAsJsonObject());
                }
            }
            files++;
        } catch (RuntimeException e) {
            SkyFade.LOGGER.warn("Sky Fade: could not read haze.json from {} ({}); skipped", from, e.toString());
        }
    }

    /** True when no pack has a haze file: then there is no ring anywhere. */
    public boolean isEmpty() {
        return files == 0;
    }

    public int biomeCount() {
        return biomes.size();
    }

    /** The haze of a biome ("minecraft:plains"); for a biome that is not listed, the defaults. */
    public Look look(String biome) {
        return resolved.computeIfAbsent(biome == null ? "" : biome, this::resolve);
    }

    private Look resolve(String biome) {
        JsonObject own = biomes.get(biome);
        Look look = new Look();
        look.dayColor = color(own, "day_color");
        look.nightColor = color(own, "night_color");
        look.strength = clamp(number(own, "strength", 0f), 0f, MAX_STRENGTH);
        look.bottom = number(own, "bottom", -6f);
        look.middle = number(own, "middle", 0f);
        look.top = number(own, "top", 10f);
        look.nightStrength = clamp(number(own, "night_strength", look.strength), 0f, MAX_STRENGTH);
        look.nightBottom = number(own, "night_bottom", look.bottom);
        look.nightMiddle = number(own, "night_middle", look.middle);
        look.nightTop = number(own, "night_top", look.top);
        if (look.nightColor < 0) look.nightColor = look.dayColor < 0 ? -1 : look.dayColor;
        return look;
    }

    private JsonElement value(JsonObject own, String key) {
        if (own != null && own.has(key)) return own.get(key);
        return defaults.has(key) ? defaults.get(key) : null;
    }

    private float number(JsonObject own, String key, float fallback) {
        JsonElement e = value(own, key);
        try {
            if (e != null && e.isJsonPrimitive()) {
                float f = e.getAsFloat();
                if (!Float.isNaN(f) && !Float.isInfinite(f)) return f;
            }
        } catch (RuntimeException ignored) {
            // not a number: use the fallback
        }
        return fallback;
    }

    /** "#RRGGBB", "RRGGBB" or a number; -1 when not given or not readable. */
    private int color(JsonObject own, String key) {
        JsonElement e = value(own, key);
        if (e == null || !e.isJsonPrimitive()) return -1;
        try {
            if (e.getAsJsonPrimitive().isNumber()) return e.getAsInt() & 0xFFFFFF;
            String s = e.getAsString().trim();
            if (s.startsWith("#")) s = s.substring(1);
            if (s.length() != 6) return -1;
            return Integer.parseInt(s, 16) & 0xFFFFFF;
        } catch (RuntimeException ignored) {
            return -1;
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    /** The keys a biome entry or "default" can have (for documentation and tools). */
    public static String[] keys() {
        return KEYS.clone();
    }
}
