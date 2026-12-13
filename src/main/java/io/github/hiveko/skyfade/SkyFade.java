package io.github.hiveko.skyfade;

import java.lang.reflect.Method;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sky Fade: terrain at the edge of the render distance fades into the sky behind it.
 *
 * <p>How it works: after the sky has been drawn and before the terrain is, the picture of the sky is
 * copied into a texture. Sodium's terrain shader then applies the normal fog first (fog colour and
 * distances exactly as the game or another mod set them) and, across the render distance fog, fades
 * from that result into the copied sky at the same pixel. Without this mod the same stretch fades into
 * one flat fog colour, which shows as a silhouette against a sky of another colour.
 *
 * <p>The idea is the "fog override" of Chunks Fade In by kerudion (GPLv3). That one replaces the fog
 * colour with the sky from the start of the render distance fog on, also for the normal fog that is
 * already there at that distance, so the colour jumps when another mod uses a strong fog colour.
 *
 * <p>The fade is paused ({@link #active()}) while an Iris shader pack is in use and while Voxy is
 * rendering; the terrain shader then does exactly what Sodium's does.
 *
 * <p>On Minecraft 26.3, 26.2 and 26.1.2 the mod also draws two things into the sky itself (class SkyExtras): a cover
 * below the horizon in the fog colour, which hides sun, moon and stars there, and a haze ring around
 * the horizon whose colour, strength and height per biome come from resource packs. Those stay on
 * with Voxy and are off with a shader pack.
 *
 * <p>With Atmospherics switched on ({@link #atmospherics()}) Sky Fade works like its older versions: it
 * only fades the terrain into the sky, and only while Voxy is off. The horizon cover goes with the fade
 * (it is what the edge fades into below the horizon), the haze ring is left to Atmospherics, which draws
 * its own, and so is Voxy's distant terrain.
 */
public class SkyFade implements ClientModInitializer {
    public static final String MOD_ID = "sky-fade";
    public static final Logger LOGGER = LoggerFactory.getLogger("Sky Fade");

    private static final long CHECK_MS = 500;
    private static long checkedAt;
    private static boolean active = true;
    private static boolean shaderPack;

    private static boolean irisChecked;
    private static Object irisApi;
    private static Method irisPackInUse;

    private static boolean atmosphericsChecked;
    private static Method atmosphericsConfig;
    private static java.lang.reflect.Field atmosphericsMaster;
    private static boolean atmospherics;

    private static boolean voxyChecked;
    private static Object voxyConfig;
    private static Method voxyRendering;

    @Override
    public void onInitializeClient() {
        if (vanillaFog()) {
            // Minecraft 26.4: an add-on to the game's Improved Fog (class VanillaFogAddon)
            if (SodiumCheck.matches()) {
                LOGGER.info("Sky Fade for Minecraft 26.4 active (Sodium {}): fade width, haze ring, sky without stars and "
                        + "clouds through the fade on top of the game's Improved Fog", SodiumCheck.installed());
            } else {
                LOGGER.warn("Sky Fade for Minecraft 26.4: fade width and haze ring active; the change to Sodium's terrain "
                        + "shader (sky without stars, clouds through the fade) is off: made for Sodium {}, found {}",
                        SodiumCheck.expected(), SodiumCheck.installed());
            }
            return;
        }
        if (SodiumCheck.matches()) {
            LOGGER.info("Sky Fade active (Sodium {}); it pauses while a shader pack is in use or Voxy is rendering",
                    SodiumCheck.installed());
        } else {
            LOGGER.warn("Sky Fade's terrain fade is off: made for Sodium {}, found {}", SodiumCheck.expected(), SodiumCheck.installed());
        }
        if (FabricLoader.getInstance().isModLoaded("atmospherics")) {
            LOGGER.info("Atmospherics found: while it is on, Sky Fade only fades the terrain into the sky (with the "
                    + "horizon cover) while Voxy is off, and leaves the haze ring and Voxy to Atmospherics");
        }
        // Distant Horizons (jars with the haze ring): its fog colour follows the ring. The class is only
        // touched when Distant Horizons is installed, because it extends one of its classes.
        if (fullExtras() && FabricLoader.getInstance().isModLoaded("distanthorizons")) {
            try {
                Class.forName("io.github.hiveko.skyfade.compat.DhFog").getMethod("register").invoke(null);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                LOGGER.warn("Sky Fade could not hook Distant Horizons' fog ({}); its fog colour stays its own", e.toString());
            }
        }
    }

    private static Boolean skyExtras;

    /**
     * True in the jars that also draw into the sky: the horizon cover and the haze ring
     * (the class SkyExtras: Minecraft 26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1).
     */
    public static boolean skyExtras() {
        if (skyExtras == null) {
            skyExtras = SkyFade.class.getResource("/io/github/hiveko/skyfade/SkyExtras.class") != null;
        }
        return skyExtras;
    }

    private static Boolean cloudPicture;

    /**
     * True in the jars that draw the game's clouds into a picture of their own before the terrain, for the smooth
     * way of showing clouds through the fade (the class CloudTexture: Minecraft 26.3).
     */
    public static boolean cloudPicture() {
        if (cloudPicture == null) {
            cloudPicture = SkyFade.class.getResource("/io/github/hiveko/skyfade/CloudTexture.class") != null;
        }
        return cloudPicture;
    }

    private static Boolean vanillaFog;

    /**
     * True in the Minecraft 26.4 jar: the game fades the terrain into the sky by itself there (Improved Fog), and
     * Sky Fade only adds the fade width, the haze ring, the sky without stars and the clouds through the fade
     * (the class VanillaFogAddon).
     */
    public static boolean vanillaFog() {
        if (vanillaFog == null) {
            vanillaFog = SkyFade.class.getResource("/io/github/hiveko/skyfade/VanillaFogAddon.class") != null;
        }
        return vanillaFog;
    }

    private static Boolean fullExtras;

    /**
     * True in the jar with the features that go with the horizon cover in the terrain shader and with other
     * mods: the thick fog blend, Voxy's terrain in close fog and the Distant Horizons fog (the class
     * compat.DhFog: Minecraft 26.3, 26.2, 26.1.2 and 1.21.11; not 1.21.1, which has a single fog).
     */
    public static boolean fullExtras() {
        if (fullExtras == null) {
            fullExtras = skyExtras() && SkyFade.class.getResource("/io/github/hiveko/skyfade/compat/DhFog.class") != null;
        }
        return fullExtras;
    }

    /**
     * True when the fade should be drawn: not while an Iris shader pack is in use (the shader pack draws
     * the terrain) and not while Voxy is rendering (its distant terrain continues behind the edge of the
     * world, so there is no sky to fade into; the setting {@code voxy_pause} can make that "always" or "never").
     * Checked again every {@value #CHECK_MS} ms, so switching shaders or Voxy on and off in game is picked up.
     */
    public static boolean active() {
        refresh();
        return active;
    }

    /**
     * True while Atmospherics is installed and switched on (its master switch). It draws its own haze ring
     * and sky and takes care of Voxy's distant terrain, so Sky Fade then keeps to the terrain fade and the
     * horizon cover, and only while Voxy is off. Read from Atmospherics' settings object through its public
     * {@code getConfig()}; if that cannot be read, an installed Atmospherics counts as on.
     */
    public static boolean atmospherics() {
        refresh();
        return atmospherics;
    }

    /** True while an Iris shader pack is in use: Sodium's terrain shader is not the one drawing then. */
    public static boolean shaderPack() {
        refresh();
        return shaderPack;
    }

    private static final long STALE_NANOS = 1_000_000_000L;
    private static long skyCopiedAt;

    /** Called each time the sky was copied. */
    public static void skyCopied() {
        skyCopiedAt = System.nanoTime();
    }

    /** True when the fade is on and there is a sky picture from within the last second to fade into. */
    public static boolean skyReady() {
        return active() && skyCopiedAt != 0 && System.nanoTime() - skyCopiedAt < STALE_NANOS;
    }

    private static void refresh() {
        long now = System.currentTimeMillis();
        if (now - checkedAt >= CHECK_MS) {
            checkedAt = now;
            shaderPack = shaderPackInUse();
            boolean voxyDrawing = voxyRendering();
            active = !shaderPack && !voxyPaused(voxyDrawing);
            watchVoxyHook(voxyDrawing && !shaderPack);
            atmospherics = atmosphericsOn();
            keepSodiumFogOcclusionOff();
        }
    }

    private static boolean sodiumOptionsFailed;
    private static java.lang.reflect.Method sodiumOptions;
    private static java.lang.reflect.Field sodiumPerformance;
    private static java.lang.reflect.Field sodiumFogOcclusion;
    private static boolean fogOcclusionLogged;

    /**
     * Keeps Sodium's "Use Fog Occlusion" off while the setting is on. With it on, Sodium does not draw
     * chunks behind the end of the fog, which shows as missing terrain when a biome's fog is close and
     * fades into the sky. Sodium reads the option every frame, so setting the value is enough; Sodium's
     * own settings file is only changed when Sodium saves its settings itself.
     */
    private static void keepSodiumFogOcclusionOff() {
        if (sodiumOptionsFailed || !io.github.hiveko.skyfade.config.SkyFadeConfig.sodiumFogOcclusionOff()) return;
        try {
            if (sodiumOptions == null) {
                sodiumOptions = Class.forName("net.caffeinemc.mods.sodium.client.SodiumClientMod").getMethod("options");
            }
            Object options;
            try {
                options = sodiumOptions.invoke(null);
            } catch (java.lang.reflect.InvocationTargetException notReadyYet) {
                return;
            }
            if (options == null) return;
            if (sodiumFogOcclusion == null) {
                sodiumPerformance = options.getClass().getField("performance");
                sodiumFogOcclusion = sodiumPerformance.getType().getField("useFogOcclusion");
            }
            Object performance = sodiumPerformance.get(options);
            if (sodiumFogOcclusion.getBoolean(performance)) {
                sodiumFogOcclusion.setBoolean(performance, false);
                if (!fogOcclusionLogged) {
                    fogOcclusionLogged = true;
                    LOGGER.info("Sky Fade switched Sodium's Use Fog Occlusion off (setting sodium_fog_occlusion_off)");
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            sodiumOptionsFailed = true;
            LOGGER.warn("Sky Fade could not reach Sodium's Use Fog Occlusion option; it is left as it is ({})", e.toString());
        }
    }

    private static boolean shaderPackInUse() {
        if (!irisChecked) {
            irisChecked = true;
            if (FabricLoader.getInstance().isModLoaded("iris")) {
                try {
                    Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    irisApi = api.getMethod("getInstance").invoke(null);
                    irisPackInUse = api.getMethod("isShaderPackInUse");
                } catch (ReflectiveOperationException | LinkageError e) {
                    LOGGER.warn("Could not reach Iris; Sky Fade will not notice shader packs", e);
                }
            }
        }
        if (irisPackInUse == null) return false;
        try {
            return (Boolean) irisPackInUse.invoke(irisApi);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static boolean atmosphericsOn() {
        if (!FabricLoader.getInstance().isModLoaded("atmospherics")) return false;
        if (!atmosphericsChecked) {
            atmosphericsChecked = true;
            try {
                atmosphericsConfig = Class.forName("com.beash.atmospherics.AtmosphericsClient").getMethod("getConfig");
                atmosphericsMaster = atmosphericsConfig.getReturnType().getField("masterEnabled");
            } catch (ReflectiveOperationException | LinkageError e) {
                LOGGER.warn("Could not read Atmospherics' on/off switch; Sky Fade treats it as always on ({})", e.toString());
            }
        }
        if (atmosphericsConfig == null || atmosphericsMaster == null) return true;
        try {
            Object config = atmosphericsConfig.invoke(null);
            return config == null || atmosphericsMaster.getBoolean(config);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    /** The pause with Voxy, by the setting {@code voxy_pause}: auto follows Voxy's own "rendering" switch. */
    private static boolean voxyPaused(boolean voxyDrawing) {
        if (!FabricLoader.getInstance().isModLoaded("voxy")) return false;
        int mode = io.github.hiveko.skyfade.config.SkyFadeConfig.voxyPause();
        if (mode == io.github.hiveko.skyfade.config.SkyFadeConfig.VOXY_PAUSE_ALWAYS) return true;
        if (mode == io.github.hiveko.skyfade.config.SkyFadeConfig.VOXY_PAUSE_NEVER) return false;
        return voxyDrawing;
    }

    /** How long Voxy may be drawing before a hook that never ran is reported. */
    private static final long VOXY_HOOK_WAIT_MS = 15_000;
    private static volatile boolean voxyHookSeen;
    private static boolean voxyHookReported;
    private static Boolean voxyHookInJar;
    private static long voxyHookWaited;

    /** Called by the Voxy hook ("Voxy terrain in close fog") every time Voxy asks its question. */
    public static void voxyHookRan() {
        if (!voxyHookSeen) {
            voxyHookSeen = true;
            LOGGER.info("Sky Fade: the Voxy hook is in place (Voxy terrain in close fog, setting voxy_keep_distant_terrain)");
        }
    }

    /**
     * Says once in the log when the Voxy hook cannot work with the installed Voxy: its class is gone, or Voxy has
     * been drawing for {@value #VOXY_HOOK_WAIT_MS} ms (no shader pack) and the hook was never called. Only in the
     * jars that have the hook, and not with Atmospherics, which takes that spot in Voxy itself.
     */
    private static void watchVoxyHook(boolean voxyDrawing) {
        if (voxyHookSeen || voxyHookReported || !voxyDrawing) return;
        if (voxyHookInJar == null) {
            voxyHookInJar = SkyFade.class.getResource("/io/github/hiveko/skyfade/mixin/VoxyFogCutoffMixin.class") != null
                    && !FabricLoader.getInstance().isModLoaded("atmospherics");
            if (voxyHookInJar && SkyFade.class.getClassLoader()
                    .getResource("me/cortex/voxy/client/core/NormalRenderPipeline.class") == null) {
                voxyHookReported = true;
                LOGGER.warn("Sky Fade: this Voxy version has no class me.cortex.voxy.client.core.NormalRenderPipeline, so "
                        + "the Voxy hook cannot apply; voxy_keep_distant_terrain does nothing (Voxy decides whether it "
                        + "draws its distant terrain in close fog)");
                return;
            }
        }
        if (!voxyHookInJar) {
            voxyHookReported = true;
            return;
        }
        voxyHookWaited += CHECK_MS;
        if (voxyHookWaited < VOXY_HOOK_WAIT_MS) return;
        voxyHookReported = true;
        LOGGER.warn("Sky Fade: Voxy has been drawing for {} s and the Voxy hook was never called. If Voxy's distant "
                + "terrain is on screen, this Voxy version is drawn by code the hook does not fit, and "
                + "voxy_keep_distant_terrain does nothing (Voxy decides whether it draws its distant terrain in close fog)",
                VOXY_HOOK_WAIT_MS / 1000);
    }

    private static boolean voxyRendering() {
        if (!voxyChecked) {
            voxyChecked = true;
            if (FabricLoader.getInstance().isModLoaded("voxy")) {
                try {
                    Class<?> config = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
                    voxyConfig = config.getField("CONFIG").get(null);
                    voxyRendering = config.getMethod("isRenderingEnabled");
                } catch (ReflectiveOperationException | LinkageError e) {
                    LOGGER.warn("Could not reach Voxy's settings; Sky Fade stays off while Voxy is installed", e);
                }
            }
        }
        if (!FabricLoader.getInstance().isModLoaded("voxy")) return false;
        if (voxyRendering == null || voxyConfig == null) return true;
        try {
            return (Boolean) voxyRendering.invoke(voxyConfig);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }
}
