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
 *
 * <p>{@code voxy_keep_distant_terrain} (true/false; jars with the Voxy hook): Voxy keeps drawing its
 * distant terrain when the normal fog ends inside the render distance. {@code voxy_pause}
 * (auto/always/never): whether the terrain fade pauses with Voxy: while Voxy is drawing (auto), whenever
 * Voxy is installed (always), or not at all (never). {@code sodium_fog_occlusion_off}
 * (true/false): Sodium's "Use Fog Occlusion" is kept switched off while the game runs, so close fog
 * does not stop chunks from being drawn.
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
    private static boolean voxyKeepTerrain = true;
    /** {@link #VOXY_PAUSE_AUTO}, {@link #VOXY_PAUSE_ALWAYS} or {@link #VOXY_PAUSE_NEVER}. */
    private static int voxyPause = 0;
    public static final int VOXY_PAUSE_AUTO = 0;
    public static final int VOXY_PAUSE_ALWAYS = 1;
    public static final int VOXY_PAUSE_NEVER = 2;
    private static final String[] VOXY_PAUSE_NAMES = {"auto", "always", "never"};
    private static boolean sodiumFogOcclusionOff = true;
    private static boolean dhFogFollowsRing = true;
    private static boolean dhBiomeFog = false;
    private static float dhBiomeFogMax = 1f;
    /** {@link #CLOUDS_OFF}, {@link #CLOUDS_PATTERN} or {@link #CLOUDS_SMOOTH}. */
    private static int cloudsMode = 2;
    public static final int CLOUDS_OFF = 0;
    public static final int CLOUDS_PATTERN = 1;
    public static final int CLOUDS_SMOOTH = 2;
    private static final String[] CLOUDS_NAMES = {"off", "pattern", "smooth"};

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
        return io.github.hiveko.skyfade.SkyFade.fullExtras() && thickFogBlend() && horizonCover();
    }

    public static boolean voxyKeepTerrain() {
        if (fadeWidth < 0) load();
        return voxyKeepTerrain;
    }

    public static void setVoxyKeepTerrain(boolean on) {
        if (fadeWidth < 0) load();
        voxyKeepTerrain = on;
        save();
    }

    /**
     * When the terrain fade pauses with Voxy: while Voxy is drawing ({@link #VOXY_PAUSE_AUTO}), whenever Voxy is
     * installed ({@link #VOXY_PAUSE_ALWAYS}) or never ({@link #VOXY_PAUSE_NEVER}). Counts within half a second.
     */
    public static int voxyPause() {
        if (fadeWidth < 0) load();
        return voxyPause;
    }

    public static void setVoxyPause(int mode) {
        if (fadeWidth < 0) load();
        voxyPause = mode == VOXY_PAUSE_ALWAYS || mode == VOXY_PAUSE_NEVER ? mode : VOXY_PAUSE_AUTO;
        save();
    }

    public static boolean sodiumFogOcclusionOff() {
        if (fadeWidth < 0) load();
        return sodiumFogOcclusionOff;
    }

    public static void setSodiumFogOcclusionOff(boolean on) {
        if (fadeWidth < 0) load();
        sodiumFogOcclusionOff = on;
        save();
    }

    /** Distant Horizons' fog colour follows the haze ring (jars with the ring); file setting only. */
    public static boolean dhFogFollowsRing() {
        if (fadeWidth < 0) load();
        return dhFogFollowsRing;
    }

    /**
     * Biome fog with Distant Horizons (jars with the hook; off by default): the game's normal fog is put
     * back on the real terrain and handed to Distant Horizons' own fog for the distant terrain.
     */
    public static boolean dhBiomeFog() {
        if (fadeWidth < 0) load();
        return dhBiomeFog;
    }

    public static void setDhBiomeFog(boolean on) {
        if (fadeWidth < 0) load();
        dhBiomeFog = on;
        save();
    }

    /** How thick that fog may get on Distant Horizons' terrain, 0 to 1 (1 = far terrain can vanish in it). */
    public static float dhBiomeFogMax() {
        if (fadeWidth < 0) load();
        return dhBiomeFogMax;
    }

    public static void setDhBiomeFogMax(float max) {
        if (fadeWidth < 0) load();
        dhBiomeFogMax = Math.max(0f, Math.min(1f, max));
        save();
    }

    /**
     * Clouds behind the fading terrain show through it (jars with the horizon cover: 26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1;
     * part of the terrain shader, so a change needs a resource reload). True for both ways of doing it.
     */
    public static boolean cloudsThroughFade() {
        return cloudsMode() != CLOUDS_OFF;
    }

    /**
     * How the clouds show through the fade: not at all ({@link #CLOUDS_OFF}), through pixels left out in a pattern
     * ({@link #CLOUDS_PATTERN}), or mixed into the fade from a picture of the clouds ({@link #CLOUDS_SMOOTH}). Smooth
     * is only in jars that draw that picture ({@link io.github.hiveko.skyfade.SkyFade#cloudPicture()}); in the others it
     * is stored as it is and works as the pattern.
     */
    public static int cloudsMode() {
        if (fadeWidth < 0) load();
        return cloudsMode;
    }

    public static void setCloudsMode(int mode) {
        if (fadeWidth < 0) load();
        cloudsMode = Math.max(CLOUDS_OFF, Math.min(CLOUDS_SMOOTH, mode));
        save();
    }

    /** On: the best way this jar has (smooth where it can draw the cloud picture, else the pattern). */
    public static void setCloudsThroughFade(boolean on) {
        setCloudsMode(!on ? CLOUDS_OFF : io.github.hiveko.skyfade.SkyFade.cloudPicture() ? CLOUDS_SMOOTH : CLOUDS_PATTERN);
    }

    /** True when that is built into the terrain shader: switched on, in a jar that has the setting's button. */
    public static boolean cloudsThroughFadeActive() {
        return io.github.hiveko.skyfade.SkyFade.skyExtras() && cloudsThroughFade();
    }

    /** True when the smooth way is built into the terrain shader: chosen, in a jar that draws the cloud picture. */
    public static boolean cloudsSmoothActive() {
        return cloudsThroughFadeActive() && cloudsMode() == CLOUDS_SMOOTH && io.github.hiveko.skyfade.SkyFade.cloudPicture();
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
            voxyKeepTerrain = !"false".equalsIgnoreCase(props.getProperty("voxy_keep_distant_terrain", "true").trim());
            String pause = props.getProperty("voxy_pause", "auto").trim();
            voxyPause = "always".equalsIgnoreCase(pause) ? VOXY_PAUSE_ALWAYS
                    : "never".equalsIgnoreCase(pause) ? VOXY_PAUSE_NEVER : VOXY_PAUSE_AUTO;
            sodiumFogOcclusionOff = !"false".equalsIgnoreCase(props.getProperty("sodium_fog_occlusion_off", "true").trim());
            dhFogFollowsRing = !"false".equalsIgnoreCase(props.getProperty("dh_fog_follows_ring", "true").trim());
            dhBiomeFog = "true".equalsIgnoreCase(props.getProperty("dh_biome_fog", "false").trim());
            // "true" (files of Sky Fade up to the first 1.1.0 build) counts as smooth
            String clouds = props.getProperty("clouds_through_fade", "smooth").trim();
            cloudsMode = "false".equalsIgnoreCase(clouds) || "off".equalsIgnoreCase(clouds) ? CLOUDS_OFF
                    : "pattern".equalsIgnoreCase(clouds) ? CLOUDS_PATTERN : CLOUDS_SMOOTH;
            try {
                dhBiomeFogMax = Math.max(0f, Math.min(1f, Float.parseFloat(props.getProperty("dh_biome_fog_max", "1").trim())));
            } catch (NumberFormatException e) {
                dhBiomeFogMax = 1f;
            }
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
        props.setProperty("voxy_keep_distant_terrain", Boolean.toString(voxyKeepTerrain));
        props.setProperty("voxy_pause", VOXY_PAUSE_NAMES[voxyPause]);
        props.setProperty("sodium_fog_occlusion_off", Boolean.toString(sodiumFogOcclusionOff));
        props.setProperty("dh_fog_follows_ring", Boolean.toString(dhFogFollowsRing));
        props.setProperty("dh_biome_fog", Boolean.toString(dhBiomeFog));
        props.setProperty("dh_biome_fog_max", Float.toString(dhBiomeFogMax));
        props.setProperty("clouds_through_fade", CLOUDS_NAMES[cloudsMode]);
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                props.store(writer, "Sky Fade. fade_width: blocks before the edge of the render distance where the fade into the sky starts (0 = the game's own: a tenth of the render distance, 4 to 64 blocks; at most 64). horizon_cover: hide sun, moon and stars below the horizon. haze_ring: the haze band from resource packs (assets/sky-fade/haze.json). thick_fog_blend: the last tenth of thick normal fog fades into the sky (needs horizon_cover). voxy_keep_distant_terrain: Voxy draws its distant terrain also when the fog ends inside the render distance (Overworld, camera not in a fluid). voxy_pause: the terrain fade pauses while Voxy is drawing (auto), whenever Voxy is installed (always) or never (never). sodium_fog_occlusion_off: keep Sodium's Use Fog Occlusion switched off. dh_fog_follows_ring: Distant Horizons' fog colour follows the haze ring. dh_biome_fog: biome fog on the real terrain and on Distant Horizons' terrain (dh_biome_fog_max: its strongest there, 0 to 1). clouds_through_fade: clouds behind the fading terrain show through it: smooth (mixed into the fade; Minecraft 26.3, elsewhere the same as pattern), pattern (through pixels left out) or off (reload resources after a change)");
            }
        } catch (IOException e) {
            SkyFade.LOGGER.warn("Could not save {} ({})", file, e.toString());
        }
    }
}
