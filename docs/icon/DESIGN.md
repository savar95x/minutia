# Minutia app icon: design spec

<p align="center"><img src="icon.png" width="160" alt="Minutia icon" /></p>

## Concept
**"m:"**: the first letter of *Minutia* followed by a clock colon. It reads as the name and as a time
display at once (minute + minutiae: *sweat the small stuff*). Two shapes and two colours, nothing else.

## Drawing
- The "m" is a **line**, drawn with the same **8.2 dp** stroke as Aria's bars, Hiatus's ring and Regista's
  whistle, so the four icons share weight and feel.
- Ends are cut **flat** (butt caps); the left stem has a flat top. This keeps a little of the Inter "m" and
  stops it looking bubbly. Joins are round.
- The colon is two **round** dots, each one stroke wide.

## Colour
| Role | Hex | Notes |
|---|---|---|
| Tile | `#1C1C1E` | Near-black. `@color/ic_launcher_bg` |
| Cream (ink) | `#EEE7DC` | The "m". Warm cream, not pure white |
| Accent | `#E2957A` | The colon. Muted terracotta, the only colour in the mark |

Themed icon (Android 13+): the monochrome layer is the same two shapes in one colour; the system tints it
to match the wallpaper.

## Geometry
The canvas is the standard **108 × 108 dp** adaptive-icon canvas. Launchers show roughly the central
72 dp and may mask it to any shape; the guaranteed-visible **safe zone** is a centred 66 dp circle.

| Measure | Value (dp, before the 0.621 scale) |
|---|---|
| Stroke | **8.2** (≈5.1 dp after scaling) |
| Stems (centre lines) | x 31.5, 48.5, 65.5 |
| Arches | radius 8.5, centre y 53.25 |
| Stem feet / left stem top | y 67.25 / 44.75 |
| Colon dots | r 4.1 at (76.5, 48.75) and (76.5, 63.25) |
| Mark bounds | x 27.4 → 80.6, y 40.65 → 67.35 (centred on 54, 54) |
| Scale | **0.621** from the centre (`SCALE`), so it renders ~85 px wide on a 180 px tile like the siblings |

The mark is centred on its bounds, so it sits in the middle in every mask
(circle, squircle, rounded square, teardrop).

## Layers and files
| Layer | File |
|---|---|
| Background | `@color/ic_launcher_bg` in `app/src/main/res/values/colors.xml` |
| Foreground (full colour) | `app/src/main/res/drawable/ic_launcher_foreground.xml` |
| Monochrome (themed icons) | `app/src/main/res/drawable/ic_launcher_monochrome.xml` |
| Adaptive icon | `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` |
| Preview for README | `docs/icon/icon.png` (256 px, squircle mask) |

The vector path data is **generated, never hand-edited**:
```bash
pip install cairosvg pillow
python3 docs/icon/make.py --write
```
Tweak the constants at the top of `make.py` (`STROKE`, `R`, `STEMS`, `BASE`, `SHOULDER`, `SPUR`, `DOTS`, `SCALE`, colours), regenerate,
and keep `BG` in sync with `@color/ic_launcher_bg`. The script also writes `icon_preview.png` (circle and
squircle masks, themed icon, 48 px) for checking at real launcher size.

## Rules
- Keep it to **two shapes, two colours** on the background. No gradients, shadows, outlines or extra marks.
- Check legibility at **48 px**: the counters inside the "m" must stay open.
- Keep the flat ends. A round-ended or chunky rounded "m" drifts toward the Meesho logo.
- Keep the stroke equal to the siblings' (8.2); don't swap in new metaphors (hands, spirals, script).
- Don't use square colon dots.

## History
| Version | Design | Outcome |
|---|---|---|
| 1.0.0 | White clock ring with hands | Too generic |
| 1.8.0 | Custom rounded-stroke "m:" (picked from five concepts) | Felt like the Meesho logo |
| 1.8.1 | Fragment Mono "m" with square colon | Disliked, especially the square colon |
| 1.8.2 | Inter Display SemiBold "m:", Material You tonal sage/peach on green | Liked the "m", not the colours |
| 1.8.3 | Inter Display ExtraBold "m:", cream + coral on ink | Bolder "m" approved |
| 1.10.1 | Same mark, owner palette: tile `#1C1C1E`, cream `#EEE7DC`, accent `#E2957A` | Felt blocky next to the siblings |
| **1.15.2** | **Line-drawn "m:", 8.2 stroke, flat ends, round colon** | **Current** (owner picked it over round ends and eased-corner Inter) |
