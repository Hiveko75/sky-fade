# Changelog

## 1.1.0

- **Languages:** the texts are now in Czech, German, Spanish, French, Italian, Japanese, Korean, Dutch, Polish,
  Brazilian Portuguese, Russian, Turkish, Ukrainian and Simplified and Traditional Chinese too, using the game's own
  words for its settings (Render Distance, Improved Fog, Improved Transparency, Done). (Added on 18 Dec; the 1.1.0 files were replaced.)

- **Clouds show through the fade, smooth (Minecraft 26.3):** the setting now has three values there, Smooth, Pattern
  and Off (`clouds_through_fade=smooth|pattern|off`; an old `true` counts as smooth, `false` as off). Smooth does what
  Minecraft 26.4's Improved Fog does: the clouds that lie behind the fading terrain become part of what the terrain
  fades into, so no pixel is left out and there is no grain in the far half of the fade. For that the game's clouds
  are drawn a second time, before the terrain, into a picture of their own (colour and depth) with the game's own
  cloud renderer, pipeline and shader, so resource packs and mods that change the game's clouds count there too. It
  also works on water, glass and ice with Improved Transparency on, where the pattern cannot be used.
  - It falls back to the pattern by itself while there is no cloud picture: when another mod draws the clouds in its
    own way (the game's own cloud draw call is watched; without one in the last second nothing is drawn), when the
    clouds are off, or if drawing the picture fails once (logged).
  - The two new hooks into the game (the end of `LevelRenderer.prepareTranslucents` and the draw call in
    `CloudRenderer`) are optional: if another mod replaces those methods, the smooth way stays off and the rest of
    Sky Fade works as before.
  - Cost: the game's clouds are drawn twice per frame.
  - The other jars keep the pattern (26.2, 26.1.2, 1.21.11, 1.21.1) or the game's own blending (26.4); a stored
    `smooth` works as the pattern there.
- **Haze ring higher at sunrise and sunset:** the `"violet"` entry of `haze.json` takes an optional `"top"`
  (degrees). In the violet windows the ring's top rises to that height, by the same share as the ring turns violet,
  and sinks back afterwards; rain holds it back like the colour. A ring that is already higher keeps its height.
  Without `"top"` nothing changes. All jars.
- **Voxy terrain in close fog** now only steps in while the game's plain distance fog is in charge: in the
  Overworld, with the camera out of water, lava and powder snow, without blindness or darkness and without a shader
  pack. Under water, in the Nether and the End Voxy decides by itself again whether it draws its distant terrain.
  Jars 26.3, 26.2, 26.1.2 and 1.21.11.
- **The log says whether the Voxy hook works:** "the Voxy hook is in place" the first time Voxy calls it; a warning
  when Voxy's class is gone, or when Voxy has been drawing for 15 seconds and the hook was never called (a Voxy
  version the hook does not fit). Not with Atmospherics, which takes that spot in Voxy itself.
- **Terrain fade with Voxy** (new setting, `voxy_pause`): the pause of the terrain fade with Voxy can be `auto`
  (while Voxy is drawing, as before), `always` or `never`. A button on the settings screen when Voxy is installed.
- **Minecraft 26.4:** new jar `sky-fade-*+mc26.4.jar`, an add-on to the game's own **Improved Fog**. On 26.4 the game
  fades the terrain into the sky by itself (and the clouds with Improved Transparency), covers the sky below the
  horizon and lets thick fog fade into the sky. Sky Fade adds what the game does not do:
  - **Fade width**: the render distance fog starts half a chunk to 4 chunks before its end, or at the game's tenth
    of the render distance. Set in the fog data of each frame, so it counts at once (no reload).
  - **Haze ring**, from the resource packs' `haze.json` as before, drawn into the sky picture, so the far terrain
    fades into it too. It lies over the game's own cover below the horizon.
  - **Sky without stars**: faded terrain does not show the stars of the sky behind it.
  - **Clouds show through the fade** while Improved Transparency is off (with it on, the game does this itself).
  Sky without stars and clouds through the fade change Sodium's terrain shader and are made for Sodium 0.9.4 (and
  0.9.4-beta.2); with another Sodium they are left out and the fade width and haze ring still work. Not in the 26.4 jar: Sky Fade's
  own terrain fade, the horizon cover, the thick fog blend, and the Voxy and Distant Horizons parts.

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

All jars, from 26.3 down to 1.21.1:

- **Horizon cover:** the sky below the horizon is covered in the fog colour, so the terrain edge has something
  to fade into there (also under water and below the world).
- **Haze ring:** a band of haze at the horizon, per biome, read from resource packs (`assets/sky-fade/haze.json`):
  colours for day and night, twilight, violet, rain and thunder (with a darkening or own colours for rainy nights),
  strength and height. An example pack is in `examples/`.
- **With Atmospherics:** while Atmospherics is installed and switched on, Sky Fade only fades the terrain into the
  sky (with the horizon cover), and only while Voxy is off. The haze ring and Voxy's distant terrain are left to
  Atmospherics.
- **Clouds show through the fade** (on by default): the terrain is drawn before the clouds and hides them, also where
  it has already faded into the sky, so faded trees and hills stood as cloudless shapes in front of the clouds. Now, in
  the far half of the fade, a growing share of the pixels is left out, so the clouds behind fill them in. Works with
  any clouds (the game's, Better Clouds). Water, glass and ice are not changed while Improved Transparency is on. On
  1.21.1 only the fog at the edge of the render distance gets this, not water, lava or thick biome fog.

Also in the jars for Minecraft 26.3, 26.2, 26.1.2 and 1.21.11 (they belong to the terrain shader or work with Voxy
and Distant Horizons; 1.21.1 has a single fog, so they do not apply there):

- **Thick fog fades into the sky** (on by default): the last tenth of the normal fog fades into the sky instead
  of the flat fog colour, as in Minecraft 26.4.
- **Voxy terrain in close fog** (on by default, Voxy 0.2.20; Voxy 0.2.16 on 1.21.11): Voxy keeps drawing its distant terrain when the
  normal fog ends inside the render distance.
- **Distant Horizons:** its fog colour follows the haze ring; "Biome fog with DH" (off by default) puts the normal
  fog back on the real terrain and carries it on into Distant Horizons' terrain, with a slider for how thick it
  may get there.

## 0.3.0

- Fade width from half a chunk to 4 chunks.
- No stars in the fade.

## 0.2.0

- Fade width setting (Mod Menu, `config/sky-fade.properties`).
- Jars for Minecraft 26.2, 26.1.2, 1.21.11 and 1.21.1 (Sodium 0.8.12 to 0.9.3).
- The fade pauses while Voxy is rendering.

## 0.1.0

First version, for Minecraft 26.3: terrain at the edge of the render distance fades into the sky behind it.
