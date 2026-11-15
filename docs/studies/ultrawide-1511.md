# Ultrawide (Hor+) on the PC build (2026-11-15)

**Question:** can the game fill a 21:9 (or 32:9) screen without stretching: a wider view in the fights, the HUD at
its proportions, nothing cut in the menus? The game itself has no ultrawide support (WSGF lists it as "none"; no
community fix exists: see Sources), and at 2560x1080 it stretches everything and Scaleform cuts the menus.

The method is the one of the Xbox 360 port (UltraStreetFighterIVRecomp, `docs/WIDESCREEN.md` on `feature/linux-port`),
moved to the PC build: same game, same engine, same camera code.

## Before and after (2560x1080, Small Airfield)

![before (top): the game stretched; after (bottom): Hor+](../media/m11-219-before-after.jpg)

Top: the game as it is (`USF_ASPECT=16:9`): fighters and HUD stretched by 4/3. Bottom: Hor+: the same height of
stage, more of it at the sides, fighters and HUD at their proportions.

## How it works

### 1. The 3D: two values in memory (d3d9_device.c `apply_aspect`)

Found in the lifted code (each C line carries its x86 instruction as a comment):

- `.rdata 0x967220` = 16/9 is the "screen aspect": the viewport code puts it in the screen object, and the camera
  constructor (`0x6E35C0`: FOV `+0xD8`, aspect `+0xD4`, near `+0xBC`, far `+0xC0`, projection built inline:
  `m11 = 1/tan(fov/2)`, `m00 = m11/aspect`) uses it as its default.
- `.rdata 0x954A34` = 16/9 is read by the three fight-camera managers (`0x571230`, `0x571590`, `0x571ED0`), which do
  each frame `aspect = screen->GetAspect()` (virtual slot 24, as on the Xbox 360) and
  `fov = 2 atan(tan(h) * (16/9) / aspect)`: they keep the horizontal field of view (a wider aspect alone would cut the
  top and bottom).

With both set to the wide aspect A, the managers' formula gives the same vertical FOV as at 16:9 and the camera gets
aspect A: Hor+. Every camera with a fixed FOV (menus, stage select preview, intros) is Hor+ the same way. The values
change in guest memory at device creation; the game's files are not touched.

### 2. The 2D (vk_draw.c `aspect_scale`, a clip-space scale in every translated vertex shader)

Per draw on a screen-sized target (the back buffer, or the 16:9 scene target the game stretches onto it):

| Draw | What happens |
|---|---|
| Scaleform (its five vertex shaders, by bytecode hash) | It lays the 1280x720 movie out "no border": scaled to the width, cut at the top and bottom. Rescaled in clip space so the whole movie fills the screen (menus; `USF_ASPECT_2D=fit` keeps its proportions instead), and kept at its proportions over a 3D scene. |
| The game's own 2D in a frame with a 3D scene (>= 16 depth-tested draws) with an ordinary texture: HUD, K.O., subtitles | Narrowed by (16/9)/A about the centre: the HUD keeps its proportions in the middle 16:9. |
| A draw from edge to edge (its positions through c0/c3 reach both sides): vignettes, flashes | Left alone. |
| Full-screen passes reading render targets, untextured fades, 3D | Left alone. |
| Movies (anime cutscenes) | Kept at 16:9 with black bars (the movie presenter fits the picture). |

The scale is done in the vertex shader (`gl_Position.xy *= misc.zw`) and not on the viewport, because what Scaleform
puts outside [-1, 1] is clipped before the viewport: only a clip-space scale brings the cut parts back.

## Results (verified on this PC, NVIDIA RTX 3050, 2560x1080, hidden window)

| Screen | |
|---|---|
| Main menu (whole menu, nothing cut) | ![](../media/m11-219-menu.jpg) |
| Main menu with a dialog | ![](../media/m11-219-mainmenu.jpg) |
| Character select | ![](../media/m11-219-select.jpg) |
| Stage select (3D preview) | ![](../media/m11-219-stage-select.jpg) |
| Intro (Hor+, subtitle at its proportions) | ![](../media/m11-219-intro.jpg) |
| Fight (Hor+, HUD in the middle) | ![](../media/m11-219-fight.jpg) |

Fights run at 60 fps at 2560x1080 (median), no stop.

## Settings

| Variable | Values |
|---|---|
| `USF_ASPECT` | `auto` (default: the window's shape when wider than 16:9), `16:9` (the game as it was), `21:9`, `32:9`, a number |
| `USF_ASPECT_2D` | `stretch` (default: menus fill the screen), `fit` (menus at their proportions) |

The resolution is the game's own setting (`config.ini`, `[DISPLAY] Resolution=2560x1080`); 21:9 and 32:9 modes were
added to the display mode list.

## Open

- The 3D scene target stays 1920x1080 (16:9) at 2560x1080 and is stretched onto the back buffer: the picture is
  right, with 3/4 of the horizontal resolution. Making that target as wide as the screen is next.
- 32:9 and the remaining screens (Arcade art, endings, Training, Trials) not looked at yet.

## Sources

- [WSGF: Ultra Street Fighter IV](https://www.wsgf.org/dr/ultra-street-fighter-iv/en) (ultrawide: none)
- [Steam: "ultra wide support?! 21:9"](https://steamcommunity.com/app/45760/discussions/0/34094415789866526/)
- [Shoryuken archive: "Ultra-widescreen help"](https://archive.supercombo.gg/t/ultra-widescreen-help/176784)
