# Changelog

## Unreleased

- **26.2 and 26.1.2 jars:** the features that were only in the 26.3 jar are now in these two as well: the thick fog
  blend, clouds showing through the fade, Voxy's terrain in close fog (Voxy 0.2.19 and 0.2.18 have the same spot
  as 0.2.20) and the Distant Horizons fog. Settings and defaults as in the 26.3 jar.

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

In the jars for Minecraft 26.3, 26.2 and 26.1.2:

- **Horizon cover:** the sky below the horizon is covered in the fog colour, so the terrain edge has something
  to fade into there (also under water and below the world).
- **Haze ring:** a band of haze at the horizon, per biome, read from resource packs (`assets/sky-fade/haze.json`):
  colours for day and night, twilight, violet, rain and thunder (with a darkening or own colours for rainy nights),
  strength and height. An example pack is in `examples/`.
- **With Atmospherics:** while Atmospherics is installed and switched on, Sky Fade only fades the terrain into the
  sky (with the horizon cover), and only while Voxy is off. The haze ring and Voxy's distant terrain are left to
  Atmospherics.

Only in the jar for Minecraft 26.3 (these belong to its terrain shader or work with Voxy and Distant Horizons there):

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

## 0.3.0

- Fade width from half a chunk to 4 chunks.
- No stars in the fade.

## 0.2.0

- Fade width setting (Mod Menu, `config/sky-fade.properties`).
- Jars for Minecraft 26.2, 26.1.2, 1.21.11 and 1.21.1 (Sodium 0.8.12 to 0.9.3).
- The fade pauses while Voxy is rendering.

## 0.1.0

First version, for Minecraft 26.3: terrain at the edge of the render distance fades into the sky behind it.
