# Changelog

## Unreleased

- **Horizon cover and haze ring also in the jars for Minecraft 26.2 and 26.1.2.** Same drawing as in the 26.3
  jar (`SkyExtras`): the game draws each part of the sky in its own render pass there, so Sky Fade adds one right
  after the sun, moon and stars. The settings screen shows the two switches in these jars too. The features that
  belong to the 26.3 terrain shader and to other mods (thick fog blend, clouds through the fade, Voxy terrain in
  close fog, Distant Horizons) stay 26.3 only (`SkyFade.fullExtras()`). Type-checked against the 26.2 and 26.1.2
  game jars; not built, not tested in game.

## 1.0.0

First release. Jars for Minecraft 26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1 (Sodium 0.8.12 to 0.9.3). The versions
below 1.0.0 were test builds only.

All jars:

- **Terrain fades into the sky:** across the render distance fog, terrain at the edge fades into the sky that is
  actually behind it (sky colour, sunset, haze, clouds) instead of one flat fog colour. Stars are left out.
- **Fade width** from half a chunk to 4 chunks (Mod Menu, `config/sky-fade.properties`).
- The fade pauses while an Iris shader pack is in use and while Voxy is rendering.
- **Sodium fog occlusion** (on by default): keeps Sodium's "Use Fog Occlusion" off while the game runs, so chunks
  behind close biome fog are still drawn.
- The settings screen's texts come from language files (`assets/sky-fade/lang`), so resource packs can translate
  them; English and Hungarian are built in. On/off values use the game's own words.
- Mod icon.

Only in the jar for Minecraft 26.3:

- **Horizon cover:** the sky below the horizon is covered in the fog colour, so the terrain edge has something
  to fade into there (also under water and below the world).
- **Haze ring:** a band of haze at the horizon, per biome, read from resource packs (`assets/sky-fade/haze.json`):
  colours for day and night, twilight, violet, rain and thunder (with a darkening or own colours for rainy nights),
  strength and height. An example pack is in `examples/`.
- **Thick fog fades into the sky** (on by default): the last tenth of the normal fog fades into the sky instead
  of the flat fog colour, as in Minecraft 26.4.
- **Voxy terrain in close fog** (on by default, Voxy 0.2.20): Voxy keeps drawing its distant terrain when the
  normal fog ends inside the render distance.
- **Distant Horizons:** its fog colour follows the haze ring; "Biome fog with DH" (off by default) puts the normal
  fog back on the real terrain and carries it on into Distant Horizons' terrain, with a slider for how thick it
  may get there.
- **Clouds show through the fade** (on by default): the terrain is drawn before the clouds and hides them, also where
  it has already faded into the sky, so faded trees and hills stood as cloudless shapes in front of the clouds. Now, in
  the far half of the fade, a growing share of the pixels is left out, so the clouds behind fill them in. Works with
  any clouds (the game's, Better Clouds). Water, glass and ice are not changed while Improved Transparency is on.
- **With Atmospherics:** while Atmospherics is installed and switched on, Sky Fade only fades the terrain into the
  sky (with the horizon cover), and only while Voxy is off. The haze ring and Voxy's distant terrain are left to
  Atmospherics.

## 0.3.0

- Fade width from half a chunk to 4 chunks.
- No stars in the fade.

## 0.2.0

- Fade width setting (Mod Menu, `config/sky-fade.properties`).
- Jars for Minecraft 26.2, 26.1.2, 1.21.11 and 1.21.1 (Sodium 0.8.12 to 0.9.3).
- The fade pauses while Voxy is rendering.

## 0.1.0

First version, for Minecraft 26.3: terrain at the edge of the render distance fades into the sky behind it.
