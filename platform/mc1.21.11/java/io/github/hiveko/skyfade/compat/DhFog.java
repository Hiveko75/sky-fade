package io.github.hiveko.skyfade.compat;

import java.awt.Color;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiFogFalloff;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeFogRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiMutableFogRenderParam;
import io.github.hiveko.skyfade.SkyExtras;
import io.github.hiveko.skyfade.SkyFade;
import io.github.hiveko.skyfade.config.SkyFadeConfig;

/**
 * Distant Horizons: its far terrain fades into one flat fog colour. While Sky Fade draws a haze ring,
 * that colour is replaced by the ring's colour at the horizon (the ring over the game's fog colour,
 * as strong as the ring is), so the farthest terrain ends in the colour of the haze behind it instead
 * of standing as a band of another colour. Uses Distant Horizons' own "before fog render" event; only
 * the colour is changed. One colour for the whole view, so it matches the ring, not the sky above it.
 *
 * <p>With "biome fog with Distant Horizons" on, the same event also gives Distant Horizons the game's
 * normal fog distances ({@link #biomeFog}).
 */
public final class DhFog extends DhApiBeforeFogRenderEvent {
    private DhFog() {}

    /** Called once at start when Distant Horizons is installed. */
    public static void register() {
        DhApi.events.bind(DhApiBeforeFogRenderEvent.class, new DhFog());
        SkyFade.LOGGER.info("Sky Fade: hooked Distant Horizons' fog (settings dh_fog_follows_ring, dh_biome_fog)");
    }

    @Override
    public void beforeRender(DhApiCancelableEventParam<DhApiBeforeFogRenderEvent.EventParam> event) {
        biomeFog(event);
        if (!SkyFadeConfig.dhFogFollowsRing()) return;
        float[] rgb = SkyExtras.horizonColor();
        if (rgb == null) return;
        Color before = event.value.getFogRenderParam().getFogColor();
        int alpha = before == null ? 255 : before.getAlpha();
        event.value.getFogRenderParam().setFogColor(new Color(
                Math.round(clamp(rgb[0]) * 255f), Math.round(clamp(rgb[1]) * 255f), Math.round(clamp(rgb[2]) * 255f), alpha));
    }

    /**
     * Biome fog on the distant terrain: Distant Horizons' far fog becomes a straight (linear) fog with the
     * game's normal fog distances, which Sky Fade also put back on the real terrain. Distant Horizons
     * measures its fog as a share of its own render distance, so blocks are divided by that.
     */
    private static void biomeFog(DhApiCancelableEventParam<DhApiBeforeFogRenderEvent.EventParam> event) {
        float[] fog = SkyExtras.dhBiomeFog();
        if (fog == null) return;
        Integer chunks = DhApi.Delayed.configs == null ? null : DhApi.Delayed.configs.graphics().chunkRenderDistance().getValue();
        if (chunks == null || chunks <= 0) return;
        float blocks = chunks * 16f;
        DhApiMutableFogRenderParam far = event.value.getFogRenderParam();
        far.setFarFogFalloff(EDhApiFogFalloff.LINEAR);
        far.setFarFogStartPercent(fog[0] / blocks);
        far.setFarFogEndPercent(fog[1] / blocks);
        far.setFarFogMinThickness(0f);
        far.setFarFogMaxThickness(SkyFadeConfig.dhBiomeFogMax());
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }
}
