# Sky Fade

Terrain at the edge of the render distance fades into the sky that is actually behind it, instead of
into one flat fog colour.

- The normal fog is applied first, exactly as the game or another mod (for example Atmospherics) set
  its colour and distance.
- Across the render distance fog, the result then fades into the sky at the same place on screen:
  sky colour, sunset, haze, clouds. Stars are left out (the sky is read a few pixels around, darkest
  wins), so they don't shine through faded terrain.
- Closer than the render distance fog, nothing changes.
- It pauses while an Iris shader pack is in use and while Voxy is rendering (Voxy's distant terrain
  continues behind the edge, so there is no sky to fade into).  Switching either off in game turns
  the fade back on. The pause with Voxy can also be set to always or never (**Terrain fade with Voxy**, below).

Client-side Fabric mod for [Sodium](https://modrinth.com/mod/sodium).

## Minecraft 26.4: an add-on to Improved Fog

Minecraft 26.4 does Sky Fade's main job by itself. With the video setting **Improved Fog** on, the terrain at the
edge of the render distance fades into the sky picture behind it, and the last tenth of thick fog too; with
**Improved Transparency** also on, the clouds are part of that picture. The game also covers the sky below the
horizon. The 26.4 jar therefore leaves the terrain fade, the horizon cover and the thick fog blend to the game and
adds only:

- **Fade width** (as below). On 26.4 it moves the start of the render distance fog in the fog data the game hands to
  every shader, so it counts at once. Without Improved Fog the terrain then fades into the fog colour over that width.
- **Haze ring** (as below), drawn after everything the game draws into the sky, its cover included. Improved Fog fades
  the far terrain into it.
- **Sky without stars**: Sodium's terrain shader reads the sky as the darkest of five nearby pixels, as Sky Fade's own
  fade does, so stars do not shine through faded terrain.
- **Clouds show through the fade** (as below) while Improved Transparency is off. With it on, the game puts the clouds
  into the fade itself and this changes nothing.

The last two are a change to Sodium's terrain shader and are made for Sodium 0.9.4 (and its beta.2); with another
Sodium version they are left out (one line in the log). Improved Fog has to be switched on in the game's video settings. The 26.4
settings screen has the fade width, the haze ring, the clouds and Sodium fog occlusion; the other settings do nothing
on 26.4.

## Horizon cover and haze ring (all jars)

Every jar (26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1) also draws two things into the sky itself, right after the game's sun, moon and
stars.
Both are part of the sky the terrain fades into. They stay on with Voxy, are off while an Iris shader
pack is in use (the shader pack draws its own sky), and do not need a matching Sodium version.

**With Atmospherics.** While Atmospherics is installed and switched on, Sky Fade works like its older
versions: it only fades the terrain into the sky, and only while Voxy is off. The horizon cover goes with
the fade (below the horizon it is what the edge fades into); the haze ring is left to Atmospherics, which
draws its own, and so is Voxy's distant terrain. When Atmospherics' master switch is off, Sky Fade draws
everything again.

**Horizon cover.** The sky from 1° below the horizon downwards is covered in the fog colour, with a
soft edge that is solid from 8° below. Sun, moon and stars no longer show below the horizon. Under
water the cover rises (solid up to 20° above the horizon, gone at 40°) and below the bottom of the
world too (10° and 15°), so the sky does not shine through there. This is what Minecraft 26.4 does
by itself.

**Haze ring.** A soft band of colour around the horizon, per biome. Resource packs describe it in
`assets/sky-fade/haze.json`; without such a file there is no ring.

```json
{
  "default": { "strength": 0, "bottom": -6, "middle": 0, "top": 10 },
  "biomes": {
    "minecraft:plains": {
      "day_color": "#D5E8FF", "night_color": "#211E61",
      "strength": 1.0, "bottom": -30, "middle": -2, "top": 11,
      "night_top": 8
    },
    "minecraft:desert": { "day_color": "#FFEAAB", "strength": 0.8, "top": 20 }
  }
}
```

- `bottom`, `middle`, `top`: degrees above the horizon (negative: below). The ring is clear at
  `bottom`, strongest at `middle`, clear again at `top`.
- `strength`: opacity at the middle. 0 = no ring, 1 = the middle is just solid; up to 4 makes the
  solid part wider and the edges steeper.
- `day_color`, `night_color`: `"#RRGGBB"`. Left out, the ring follows the game's fog colour, a little
  lighter.
- `rain_color`: the colour the ring turns towards while it rains. Left out, rain changes nothing.
  Rain also holds the violet and twilight colours back.
- `thunder_color`: the same for a thunderstorm, on top of the rain colour.
- `weather_night_darkening`: 0 to 1. By night the ring is darkened by this share while it rains or
  thunders, so a light rain or thunder colour does not glow in the dark. Left out: no darkening.
- `rain_night_color`: the ring's colour on rainy nights. With it, `weather_night_darkening` is not used.
  `thunder_night_color`: the same for stormy nights; left out, the rainy night colour is used.
- `night_strength`, `night_bottom`, `night_middle`, `night_top`: the same for the night; left out, the
  day value is used. Day and night blend with the height of the sun.
- Anything a biome leaves out comes from `"default"`. A biome that is not listed gets the defaults
  (strength 0 unless the pack says otherwise).
- With several packs, a higher pack's `"default"` values replace lower ones one by one, and a biome
  entry replaces the lower pack's entry for that biome as a whole.
- When the camera enters another biome, colour, strength and height glide to the new values over a
  few seconds.
- Optional, next to `"default"` and `"biomes"`, for all biomes (times are ticks of the day, 0 to
  24000: 0 sunrise, 6000 noon, 12000 sunset, 18000 midnight; a window may run past 24000):
  - `"night": [11700, 23100]`: when the night values are used; they fade in and out at the ends of
    the window. Without it, day and night follow the height of the sun.
  - `"violet": { "color": "#D55246", "sunset": [12000, 13300], "sunrise": [23000, 24000], "top": 30 }`: during
    these windows the whole ring turns towards this colour. With `top` (degrees, optional) the ring's top also
    rises to that height as far as the colour has turned, so the sunset colours reach higher up the sky; a ring
    that is already higher keeps its height. Rain holds the rise back as it holds back the colour.
  - `"twilight": { "color": "#FF9B00", "sunset": [11800, 13300], "sunrise": [22800, 300] }`: during
    these windows the ring turns towards this colour on the side of the sun, fading out to both
    sides.
- The file is read again after a resource reload (F3+T or changing packs).

## Settings

**Fade width** (Mod Menu → Sky Fade → Configure, or `fade_width` in `config/sky-fade.properties`): how
far before the edge of the render distance the fade into the sky starts, from half a chunk to 4 chunks
(8 to 64 blocks, in half-chunk steps), or
**Game default** (a tenth of the render distance, 4 to 64 blocks: the game's own render distance fog).
A wider fade hides the edge more softly. The width is built into Sodium's terrain shader, so Done
reloads the resources once when it changed. On Minecraft 1.21.1 (one fog for everything) a width can
only make the fog start earlier, never later, so water and lava fog stay as they are. Mod Menu is
optional.

**Horizon cover** and **Haze ring** (same screen, or `horizon_cover` and `haze_ring` in the same file,
`true`/`false`; all jars): switch the two off or on. They count at once.

**Thick fog fades into the sky** (same screen, or `thick_fog_blend`; all jars except 1.21.1, on by default):
where the normal fog (rain, a foggy biome, water, another mod's fog) hides terrain almost completely,
its last tenth fades into the sky instead of the flat fog colour, as in Minecraft 26.4. Without it,
terrain lost in thick fog can stand as a flat-coloured shape against the sky. It only works while the
horizon cover is on, because under water the cover is what keeps the real sky out. It is part of the
terrain shader, so Done reloads the resources once when it changed.

**Clouds show through the fade** (same screen, or `clouds_through_fade`; all jars, on by default): the game
draws the terrain before the clouds, and terrain hides the clouds behind it, also where it has already faded into the
sky. Faded trees and hills then stand as cloudless shapes in front of the clouds. With this on, pixels in the
far half of the fade are not drawn at all (none at the middle of the fade, all at its end), in a fixed fine pattern, so
the clouds drawn afterwards fill them in and the clouds run on behind the fading terrain. The pixels that are drawn
there keep half of the terrain colour, so the terrain fades as fast as with the option off. It works with any clouds
(the game's own, Better Clouds). Water, glass and ice are left as they are while the game's Improved Transparency is
on: they still fade into the sky, but the clouds do not show through them. The pattern can be seen as a fine grain in
the far half of the fade at low resolutions. It adds a `discard` to Sodium's terrain shader, which can cost a little
speed. It is part of the terrain shader, so Done
reloads the resources once when it changed. On Minecraft 1.21.1 it only works on the fog at the edge of the
render distance; water, lava, blindness and thick biome fog get no gaps.

On Minecraft 26.3 the setting has three values: **Smooth** (default), **Pattern** (the way described above) and
**Off** (`clouds_through_fade=smooth`, `pattern` or `off`). Smooth does what Minecraft 26.4's Improved Fog does: the
clouds behind the fading terrain become part of what the terrain fades into. No pixel is left out, so there is no
grain, and it also works on water, glass and ice with Improved Transparency on. For that Sky Fade lets the game draw
its clouds a second time, before the terrain, into a picture of their own; it is the game's cloud renderer with its
pipeline and shader, so resource packs and mods that change the game's clouds apply to it. While another mod draws
the clouds in its own way, or the clouds are off, there is no such picture and Sky Fade uses the pattern by itself.
The cost is that the game's clouds are drawn twice per frame. In the other jars a stored `smooth` works as the
pattern.

**Sodium fog occlusion** (same screen, or `sodium_fog_occlusion_off`; all jars, on by default): keeps
Sodium's "Use Fog Occlusion" switched off while the game runs. With that Sodium option on, chunks
behind the end of the fog are not drawn, which shows as missing terrain when a biome's fog is close.
Sky Fade only sets the value in the running game; switching this setting off later does not switch
Sodium's option back on.

**Voxy terrain in close fog** (same screen, or `voxy_keep_distant_terrain`; all jars except 1.21.1, on by
default): Voxy stops drawing its distant terrain altogether when the normal fog ends inside the
render distance, so with close biome fog the far landscape vanishes. With this on, Voxy draws it anyway;
the fog Voxy puts on that terrain is not changed. This only counts while the game's plain distance fog is in
charge: in the Overworld, with the camera out of water, lava and powder snow, without blindness or darkness and
without a shader pack. Otherwise Voxy decides as it does by itself. Made for Voxy 0.2.20 (0.2.16 on Minecraft
1.21.11); left to Atmospherics when that mod is installed (it does the same). The hook is optional: with a Voxy
version it does not fit, it is left out and the game starts as usual. The log then says so, either at once (Voxy's
class is gone) or after Voxy has been drawing for 15 seconds without the hook being called; when the hook works,
the log has the line "the Voxy hook is in place".

**Terrain fade with Voxy** (same screen, shown with Voxy installed, or `voxy_pause` = `auto`, `always` or
`never`; all jars, `auto` by default): when the terrain fade pauses with Voxy. `auto`: while Voxy is drawing,
read from Voxy's own rendering switch (if that cannot be read, the fade stays paused). `always`: whenever Voxy is
installed. `never`: no pause. The last two are for a Voxy version whose switch Sky Fade cannot read. Counts within
half a second, without a reload.

**Distant Horizons** (`dh_fog_follows_ring` in the file; all jars except 1.21.1, on by default): Distant
Horizons fades its far terrain into one flat fog colour. While a haze ring is drawn, Sky Fade hands
it the ring's colour at the horizon instead, through Distant Horizons' own fog event, so the farthest
terrain ends in the colour of the haze behind it. It is one colour for the whole view. Sky Fade's
terrain fade does not pause for Distant Horizons: with Distant Horizons' default (the game's fog
removed) there is nothing to fade; with its "Enable Vanilla Fog" on, the real terrain's edge fades
into the sky in front of Distant Horizons' terrain.

**Biome fog with Distant Horizons** (button "Biome fog with DH", shown when Distant Horizons is installed, or
`dh_biome_fog`; all jars except 1.21.1, **off** by default): Distant Horizons removes all of the game's fog
while it renders, also biome fog set by a resource pack, a data pack or a fog mod. With this on,
leave Distant Horizons' "Enable Vanilla Fog" off: Sky Fade puts the normal fog back on the real
terrain (the fog at the edge of the render distance stays removed) and gives the same start and end
to Distant Horizons' own fog as a straight fog, so the fog runs on from the real terrain into the
distant terrain. Mind that the game's normal fog ends somewhere: distant terrain beyond that end is
fully fogged. The slider next to the button, **Thickest on distant terrain** (`dh_biome_fog_max`, 0 to 1,
default 1 = 100 %), limits how thick the fog may get on Distant Horizons' terrain, so the far
landscape stays visible. It only affects Distant Horizons' terrain; where the biome fog is already
thicker than that at the edge of the render distance, the distant terrain behind it is clearer than
the real terrain in front of it.

**Languages:** the settings screen is in English and Hungarian; its texts are in `assets/sky-fade/lang`, so a
resource pack can add other languages.

## Supported versions

One jar per Minecraft version; each works with these Sodium versions (pre-releases in between included):

| Minecraft | Sodium |
|---|---|
| 26.4 | 0.9.4-beta.2, 0.9.4 (only for the sky without stars and the clouds through the fade) |
| 26.3 | 0.9.2 – 0.9.3 |
| 26.2 | 0.9.0 – 0.9.2 |
| 26.1.2 | 0.8.12 – 0.9.2 |
| 1.21.11 | 0.8.12 – 0.8.15-beta.1 |
| 1.21 – 1.21.1 | 0.8.12 – 0.8.13 |

The mod hooks into Sodium's terrain renderer and shader, which change between Sodium versions. Each jar
lists the exact Sodium versions it was checked against (`sky-fade.versions.properties`); with any other
Sodium version the mod stays off and writes one line to the log.

On Minecraft 1.21.1 the game has a single fog (no separate render distance fog), so there the fog
keeps its strength and its colour becomes the sky behind it. The thick fog blend, Voxy terrain in close
fog and the Distant Horizons parts are therefore not in the 1.21.1 jar.

## Credit

The idea and the approach come from the "fog override" option of
[Chunks Fade In](https://github.com/kerudion/chunksfadein) by kerudion (GPLv3). Chunks Fade In swaps
the fog colour for the sky from the start of the render distance fog; with a strong fog colour from
another mod that shows as a line where the swap starts. Sky Fade keeps the normal fog and fades from
it into the sky, and does only that.

## Building

26.x: `./gradlew build -Pmc=26.3` (or `26.4`, `26.2`, `26.1.2`; JDK 25), jar in `build/libs`.
1.21.x: `./gradlew -p mc1.21.11 build` (or `mc1.21.1`; JDK 21), jar in `mc1.21.11/build/libs`.

## License

GPL-3.0-only, see [LICENSE](LICENSE).
