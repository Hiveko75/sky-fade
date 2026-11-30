package io.github.hiveko.skyfade.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import io.github.hiveko.skyfade.SkyFade;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Sky Fade's settings, in config/sky-fade.properties.
 *
 * <p>{@code fade_width}: how many blocks before the edge of the render distance the fade into the sky
 * starts. 0 means the game's own render distance fog, which is a tenth of the render distance, between
 * 4 and 64 blocks. At most 64 blocks (4 chunks). The value is built into Sodium's terrain shader, so a change counts after the
 * shaders are made again (a resource reload, done by the settings screen).
 *
 * <p>{@code horizon_cover} (true/false): the sky below the horizon is covered in the fog colour, so sun,
 * moon and stars do not show there. {@code haze_ring} (true/false): the band of haze around the horizon
 * that resource packs describe per biome. Both only in the jars that draw into the sky
 * ({@link io.github.hiveko.skyfade.SkyFade#skyExtras()}); they count at once.
 *
 * <p>{@code thick_fog_blend} (true/false): where the normal fog (rain, a foggy biome, water, another
 * mod's fog) hides terrain almost completely, its last tenth fades into the sky instead of the flat
 * fog colour. Only together with the horizon cover ({@link #thickFogBlendActive()}), because under
 * water the cover is what keeps the real sky out of that picture. Built into the terrain shader like
 * the fade width.
 */
public final class SkyFadeConfig {
    /** The widest fade: 4 chunks. The slider goes in half chunks (8 blocks). */
    public static final int MAX_BLOCKS = 64;
    public static final int STEP_BLOCKS = 8;
    private static final String FILE = "sky-fade.properties";
    private static int fadeWidth = -1;
    private static boolean horizonCover = true;
    private static boolean hazeRing = true;
    private static boolean thickFogBlend = true;

    private SkyFadeConfig() {}

    /** The fade width in blocks; 0 for the game's own. */
    public static int fadeWidth() {
        if (fadeWidth < 0) load();
        return fadeWidth;
    }

    public static void setFadeWidth(int blocks) {
        fadeWidth = Math.max(0, Math.min(MAX_BLOCKS, blocks));
        save();
    }

    public static boolean horizonCover() {
        if (fadeWidth < 0) load();
        return horizonCover;
    }

    public static boolean hazeRing() {
        if (fadeWidth < 0) load();
        return hazeRing;
    }

    public static void setHorizonCover(boolean on) {
        if (fadeWidth < 0) load();
        horizonCover = on;
        save();
    }

    public static void setHazeRing(boolean on) {
        if (fadeWidth < 0) load();
        hazeRing = on;
        save();
    }

    public static boolean thickFogBlend() {
        if (fadeWidth < 0) load();
        return thickFogBlend;
    }

    public static void setThickFogBlend(boolean on) {
        if (fadeWidth < 0) load();
        thickFogBlend = on;
        save();
    }

    /** True when the thick fog blend is built into the terrain shader: switched on, in a jar with the horizon cover, cover on. */
    public static boolean thickFogBlendActive() {
        return io.github.hiveko.skyfade.SkyFade.skyExtras() && thickFogBlend() && horizonCover();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE);
    }

    private static void load() {
        fadeWidth = 0;
        Path file = file();
        if (!Files.exists(file)) return;
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
            horizonCover = !"false".equalsIgnoreCase(props.getProperty("horizon_cover", "true").trim());
            hazeRing = !"false".equalsIgnoreCase(props.getProperty("haze_ring", "true").trim());
            thickFogBlend = !"false".equalsIgnoreCase(props.getProperty("thick_fog_blend", "true").trim());
            fadeWidth = Math.max(0, Math.min(MAX_BLOCKS, Integer.parseInt(props.getProperty("fade_width", "0").trim())));
        } catch (IOException | NumberFormatException e) {
            SkyFade.LOGGER.warn("Could not read {} ({}); using the game's own fade width", file, e.toString());
        }
    }

    private static void save() {
        Path file = file();
        Properties props = new Properties();
        props.setProperty("fade_width", Integer.toString(fadeWidth));
        props.setProperty("horizon_cover", Boolean.toString(horizonCover));
        props.setProperty("haze_ring", Boolean.toString(hazeRing));
        props.setProperty("thick_fog_blend", Boolean.toString(thickFogBlend));
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                props.store(writer, "Sky Fade. fade_width: blocks before the edge of the render distance where the fade into the sky starts (0 = the game's own: a tenth of the render distance, 4 to 64 blocks; at most 64). horizon_cover: hide sun, moon and stars below the horizon. haze_ring: the haze band from resource packs (assets/sky-fade/haze.json). thick_fog_blend: the last tenth of thick normal fog fades into the sky (needs horizon_cover)");
            }
        } catch (IOException e) {
            SkyFade.LOGGER.warn("Could not save {} ({})", file, e.toString());
        }
    }
}
