package io.github.hiveko.skyfade.compat;

import java.awt.Color;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeFogRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import io.github.hiveko.skyfade.SkyExtras;
import io.github.hiveko.skyfade.SkyFade;
import io.github.hiveko.skyfade.config.SkyFadeConfig;

/**
 * Distant Horizons: its far terrain fades into one flat fog colour. While Sky Fade draws a haze ring,
 * that colour is replaced by the ring's colour at the horizon (the ring over the game's fog colour,
 * as strong as the ring is), so the farthest terrain ends in the colour of the haze behind it instead
 * of standing as a band of another colour. Uses Distant Horizons' own "before fog render" event; only
 * the colour is changed. One colour for the whole view, so it matches the ring, not the sky above it.
 */
public final class DhFog extends DhApiBeforeFogRenderEvent {
    private DhFog() {}

    /** Called once at start when Distant Horizons is installed. */
    public static void register() {
        DhApi.events.bind(DhApiBeforeFogRenderEvent.class, new DhFog());
        SkyFade.LOGGER.info("Sky Fade: Distant Horizons' fog colour follows the haze ring (setting dh_fog_follows_ring)");
    }

    @Override
    public void beforeRender(DhApiCancelableEventParam<DhApiBeforeFogRenderEvent.EventParam> event) {
        if (!SkyFadeConfig.dhFogFollowsRing()) return;
        float[] rgb = SkyExtras.horizonColor();
        if (rgb == null) return;
        Color before = event.value.getFogRenderParam().getFogColor();
        int alpha = before == null ? 255 : before.getAlpha();
        event.value.getFogRenderParam().setFogColor(new Color(
                Math.round(clamp(rgb[0]) * 255f), Math.round(clamp(rgb[1]) * 255f), Math.round(clamp(rgb[2]) * 255f), alpha));
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }
}
