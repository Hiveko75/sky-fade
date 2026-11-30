package io.github.hiveko.skyfade.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Sky Fade's settings screen (Mod Menu → Sky Fade → Configure), made of Minecraft's own widgets: the fade
 * width slider and Done. When the width changed, Done saves it and reloads resources, so Sodium's terrain
 * shader is made again with the new width. In the jars that draw into the sky there are also two
 * buttons for the horizon cover and the haze ring, saved and counting at once, and one for the thick fog
 * blend, which is part of the terrain shader and so also needs the reload on Done.
 */
public class SkyFadeScreen extends Screen {
    private static final int MAX_STEPS = SkyFadeConfig.MAX_BLOCKS / SkyFadeConfig.STEP_BLOCKS;
    private final Screen parent;
    private final int before;
    private final boolean blendBefore;
    /** Fade width in half chunks (8 blocks each); 0 = game default. */
    private int steps;

    public SkyFadeScreen(Screen parent) {
        super(Component.literal("Sky Fade"));
        this.parent = parent;
        this.before = SkyFadeConfig.fadeWidth();
        this.blendBefore = SkyFadeConfig.thickFogBlendActive();
        this.steps = Math.min(MAX_STEPS, (before + SkyFadeConfig.STEP_BLOCKS / 2) / SkyFadeConfig.STEP_BLOCKS);
    }

    @Override
    protected void init() {
        int w = 310;
        int x = (this.width - w) / 2;
        int y = this.height / 6;
        addRenderableWidget(new StringWidget(x, y, w, 9, this.title, this.font));
        addRenderableWidget(new WidthSlider(x, y + 20, w));
        addRenderableWidget(new MultiLineTextWidget(x, y + 48, Component.literal(
                "How far before the edge of your render distance the terrain starts fading into the sky. "
                        + "Game default: a tenth of the render distance (4 to 64 blocks). Otherwise half a chunk to 4 chunks. "
                        + "A wider fade hides the edge more softly. Done reloads the resources once to apply a change."),
                this.font).setMaxWidth(w).setCentered(true));
        if (io.github.hiveko.skyfade.SkyFade.skyExtras()) {
            int half = (w - 6) / 2;
            int by = this.height - 64;
            addRenderableWidget(Button.builder(coverLabel(), b -> {
                SkyFadeConfig.setHorizonCover(!SkyFadeConfig.horizonCover());
                b.setMessage(coverLabel());
            }).bounds(x, by, half, 20).build());
            Button ringButton = addRenderableWidget(Button.builder(ringLabel(), b -> {
                SkyFadeConfig.setHazeRing(!SkyFadeConfig.hazeRing());
                b.setMessage(ringLabel());
            }).bounds(x + half + 6, by, half, 20).build());
            if (ATMOSPHERICS) {
                ringButton.active = false;
                ringButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "Atmospherics draws its own haze ring. Sky Fade's ring is used when Atmospherics is switched off.")));
            }
            addRenderableWidget(Button.builder(blendLabel(), b -> {
                SkyFadeConfig.setThickFogBlend(!SkyFadeConfig.thickFogBlend());
                b.setMessage(blendLabel());
            }).bounds(x, by - 24, w, 20).build());
        }
        boolean extras = io.github.hiveko.skyfade.SkyFade.skyExtras();
        int oy = extras ? this.height - 112 : this.height - 64;
        if (extras && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("distanthorizons")) {
            addRenderableWidget(Button.builder(dhLabel(), b -> {
                SkyFadeConfig.setDhBiomeFog(!SkyFadeConfig.dhBiomeFog());
                b.setMessage(dhLabel());
            }).bounds(x, oy - 24, (w - 6) / 2, 20).build());
            addRenderableWidget(new DhMaxSlider(x + (w - 6) / 2 + 6, oy - 24, (w - 6) / 2));
        }
        int ow = extras ? (w - 6) / 2 : w;
        addRenderableWidget(Button.builder(occlusionLabel(), b -> {
            SkyFadeConfig.setSodiumFogOcclusionOff(!SkyFadeConfig.sodiumFogOcclusionOff());
            b.setMessage(occlusionLabel());
        }).bounds(x, oy, ow, 20).build());
        if (extras) {
            Button voxyButton = addRenderableWidget(Button.builder(voxyLabel(), b -> {
                SkyFadeConfig.setVoxyKeepTerrain(!SkyFadeConfig.voxyKeepTerrain());
                b.setMessage(voxyLabel());
            }).bounds(x + ow + 6, oy, ow, 20).build());
            if (ATMOSPHERICS) {
                voxyButton.active = false;
                voxyButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "With Atmospherics installed, Voxy's distant terrain is left to Atmospherics.")));
            }
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds((this.width - 200) / 2, this.height - 36, 200, 20).build());
    }

    @Override
    public void onClose() {
        int after = steps * SkyFadeConfig.STEP_BLOCKS;
        Minecraft mc = Minecraft.getInstance();
        ScreenSwitch.open(parent);
        boolean reload = SkyFadeConfig.thickFogBlendActive() != blendBefore;
        if (after != before) {
            SkyFadeConfig.setFadeWidth(after);
            reload = true;
        }
        if (reload) mc.reloadResourcePacks();
    }

    /** Hides sun, moon and stars below the horizon. */
    private static Component coverLabel() {
        return Component.literal("Horizon cover: " + (SkyFadeConfig.horizonCover() ? "On" : "Off"));
    }

    /** Atmospherics draws its own haze ring and handles Voxy; those settings do nothing then. */
    private static final boolean ATMOSPHERICS = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("atmospherics");

    /** The haze band around the horizon, from resource packs. */
    private static Component ringLabel() {
        if (ATMOSPHERICS) return Component.literal("Haze ring: Atmospherics");
        return Component.literal("Haze ring: " + (SkyFadeConfig.hazeRing() ? "On" : "Off"));
    }

    /** The last tenth of thick normal fog fades into the sky; only with the horizon cover. */
    private static Component blendLabel() {
        return Component.literal("Thick fog fades into the sky: " + (SkyFadeConfig.thickFogBlend() ? "On" : "Off")
                + (SkyFadeConfig.thickFogBlend() && !SkyFadeConfig.horizonCover() ? " (needs Horizon cover)" : ""));
    }

    /** Shown only with Distant Horizons: biome fog on the real terrain and on its distant terrain. */
    private static Component dhLabel() {
        return Component.literal("Biome fog with DH: " + (SkyFadeConfig.dhBiomeFog() ? "On" : "Off"));
    }

    /** Sodium's Use Fog Occlusion is kept off while this is on. */
    private static Component occlusionLabel() {
        return Component.literal("Sodium fog occlusion: " + (SkyFadeConfig.sodiumFogOcclusionOff() ? "Kept off" : "Not touched"));
    }

    /** Voxy keeps drawing its distant terrain when the fog ends inside the render distance. */
    private static Component voxyLabel() {
        if (ATMOSPHERICS) return Component.literal("Voxy terrain in close fog: Atmospherics");
        return Component.literal("Voxy terrain in close fog: " + (SkyFadeConfig.voxyKeepTerrain() ? "Shown" : "Voxy decides"));
    }

    private static Component label(int steps) {
        if (steps == 0) return Component.literal("Fade width: Game default");
        int blocks = steps * SkyFadeConfig.STEP_BLOCKS;
        String chunks = steps % 2 == 0 ? String.valueOf(steps / 2) : (steps / 2) + ".5";
        return Component.literal("Fade width: " + chunks + (steps == 2 ? " chunk" : " chunks") + " (" + blocks + " blocks)");
    }

    /** In 5 % steps: the thickest the biome fog may get on Distant Horizons' terrain. */
    private static final int DH_MAX_STEPS = 20;

    private static Component dhMaxLabel(int steps) {
        return Component.literal("Thickest on distant terrain: " + (steps * 100 / DH_MAX_STEPS) + "%");
    }

    /** Saved when the slider is let go of or moved; counts at once. */
    private static class DhMaxSlider extends AbstractSliderButton {
        private int steps;

        DhMaxSlider(int x, int y, int w) {
            super(x, y, w, 20, dhMaxLabel(Math.round(SkyFadeConfig.dhBiomeFogMax() * DH_MAX_STEPS)),
                    Math.round(SkyFadeConfig.dhBiomeFogMax() * DH_MAX_STEPS) / (double) DH_MAX_STEPS);
            this.steps = Math.round(SkyFadeConfig.dhBiomeFogMax() * DH_MAX_STEPS);
        }

        @Override
        protected void updateMessage() {
            setMessage(dhMaxLabel(steps));
        }

        @Override
        protected void applyValue() {
            int now = (int) Math.round(this.value * DH_MAX_STEPS);
            if (now != steps) {
                steps = now;
                SkyFadeConfig.setDhBiomeFogMax(steps / (float) DH_MAX_STEPS);
            }
        }
    }

    private class WidthSlider extends AbstractSliderButton {
        WidthSlider(int x, int y, int w) {
            super(x, y, w, 20, label(steps), steps / (double) MAX_STEPS);
        }

        @Override
        protected void updateMessage() {
            setMessage(label(steps));
        }

        @Override
        protected void applyValue() {
            steps = (int) Math.round(this.value * MAX_STEPS);
        }
    }
}
