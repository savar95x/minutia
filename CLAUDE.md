# Minutia: handoff for AI agents

Native Android home-screen **clock widget** with a Jetpack Compose settings app. Kotlin, package
`dev.savar.minutia`, minSdk 29 · targetSdk 34 · compileSdk 37. Owner: Savar Verma (GitHub `savar95x`),
daily driver **OnePlus 13s, OxygenOS 16**. Public repo: https://github.com/savar95x/minutia

Read this file first. Then, as needed:
| Doc | For |
|---|---|
| [`docs/RECIPES.md`](docs/RECIPES.md) | Step-by-step: add a setting/style, change fonts or the icon, upgrade deps, ship, handle feedback |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Design history and **rejected ideas** (check before proposing UI changes) |
| [`CHANGELOG.md`](CHANGELOG.md) | User-facing changes per version; top entry = current version |
| [`docs/icon/DESIGN.md`](docs/icon/DESIGN.md) | App icon spec |
| [`scripts/README.md`](scripts/README.md) | Helper scripts and first-time setup (`pip install -r scripts/requirements.txt`, `gh auth status`) |
| `.claude/skills/` | `ship` (release checklist) and `owner-feedback` (screenshots/recordings) skills |

---

## Shared kit (`dev.savar.kit`, Nov 2026)
Aria, Minutia, Hiatus and Regista share byte-identical files in `app/src/main/java/dev/savar/kit/` (updater +
update card/row, top bar colours, pure black, settings rows with tonal icons, stock Material 3 text styles, app font page +
typeface picker). **Never edit them in one repo only**: change, copy to all four, ship all four. See
[`docs/KIT.md`](docs/KIT.md); `scripts/kit-check.sh` diffs against the other repos. Owner decisions (Nov 2026): icons on
every settings row; in pure black the top bar stays black when scrolled; updates only as a card, never a pop-up;
the same Font row/page in every app.

## Golden rules
1. **Never change the signing key (`app/release.jks`) or `applicationId`.** Installed copies could no
   longer update, and uninstalling wipes the owner's widget settings. `scripts/inspect-apk.py` checks the signer.
2. **Every shipped change = version bump + changelog entry in the same push** (see Versioning). CI publishes
   the release; then send the owner the APK.
3. **Commit as** `Savar Verma <102670483+savar95x@users.noreply.github.com>`. Never use his personal email:
   the repo is public. End commit messages with the co-author / session lines your harness asks for.
4. **Material 3, minimal copy.** Short labels, no explanatory paragraphs. Prefer stock Material components
   over custom ones (see UI conventions). Small, focused changes; don't redesign what the owner approved.
5. **Don't claim it works on a phone.** You can't run it. Say it built and the APK checks out, and ask for a
   screenshot or screen recording when visuals or motion matter.

## The working loop (no Android SDK needed locally)
GitHub Actions is the compiler. A typical change:
```bash
git pull --rebase
# edit code; for a release also bump version.properties + add a CHANGELOG.md section
git commit -am "…" && git push
scripts/ci-wait.sh                        # waits for CI; prints Kotlin errors on failure
scripts/fetch-apk.sh                      # latest release APK -> out/
python3 scripts/inspect-apk.py out/Minutia-X.Y.Z.apk "Some new label"   # pip install androguard
```
- A failed build publishes nothing, so it's safe to bump the version in the same push as risky code.
- To check something compiles before releasing, push **without** bumping the version: CI only build-checks.
- To try library or toolchain upgrades, push the dependency change alone first; fix, then add UI work.
- Owner feedback usually arrives as phone screenshots or `.mp4` screen recordings. Use
  `scripts/video-frames.sh rec.mp4 1` for an overview, then a higher fps and a crop to inspect motion.
- If `gh` can't reach the repo, the session's GitHub connection may need re-attaching. Creating repos,
  setting Actions secrets and deleting releases were **not** permitted through the original connection.

## Build & release
- Workflow: `.github/workflows/build.yml` runs `gradle :app:assembleRelease` on `ubuntu-latest`
  (`gradle-version: current`, Java 17). Pushes touching only `*.md`, `docs/**`, `scripts/**` skip CI.
- Toolchain: **AGP 9.5.1 with built-in Kotlin** (do *not* add `org.jetbrains.kotlin.android`), Compose
  compiler plugin `org.jetbrains.kotlin.plugin.compose` 2.4.21, **Compose BOM 2026.09.00**
  (needs AGP ≥ 9.1 and compileSdk ≥ 37), activity-compose 1.13.0, lifecycle 2.11.0.
- **Versioning**: `version.properties` → `VERSION_NAME=MAJOR.MINOR.PATCH` is the single source.
  `versionCode = major*10000 + minor*100 + patch`. Patch for fixes, minor for features. Never reuse or lower.
- **Release**: if tag `vX.Y.Z` doesn't exist yet, CI publishes a GitHub Release `Minutia X.Y.Z` with asset
  `Minutia-X.Y.Z.apk` and notes = that version's `## [X.Y.Z] - date` section of `CHANGELOG.md`.
  Otherwise it only build-checks and uploads an Actions artifact.
- R8 minify + resource shrinking are on. Config enums are stored by `name` and parsed with
  `entries.firstOrNull`, so they survive R8. Lint is not run for release builds.
- A CI step logs what Google Fonts serves per User-Agent (see Gotchas).

## Architecture (`app/src/main/java/dev/savar/minutia`)
| File | What it does |
|---|---|
| `ClockRenderer.kt` | Draws the whole widget into a Bitmap (Canvas). Each style returns a `Block` laid out at unit size 100, then scaled to fit the area × `sizePercent`. Styles: BOLD, STACKED, PILLS, ANALOG, WORDS. New style = enum in `WidgetConfig.kt` + block function + `when` branch. |
| `ClockWidgetProvider.kt` | `AppWidgetProvider`s (see two providers below), `TickScheduler` (exact alarm each minute, `USE_EXACT_ALARM`), `WidgetUpdater` (RemoteViews with one ImageView; size from widget options, capped ~1.2 MP). Re-renders on TIME_SET / TIMEZONE / LOCALE / BOOT / package replaced. |
| `WidgetConfig.kt` | Per-widget settings, JSON in SharedPreferences `widget_configs` (`w_<id>`); new widgets inherit the last edited config (`last`). `FontSpec`, `DateFontMode`, enums. |
| `FontManager.kt` | System fonts, Google Fonts download + catalogue + type-ahead, local .ttf/.otf import (`filesDir/fonts`), recent fonts. `typeface(ctx, FontSpec)` resolves any font. |
| `DateFormats.kt` | Date presets and custom patterns: SimpleDateFormat letters or strftime `%` codes (`fromStrftime`). Invalid patterns aren't saved; renderer falls back to the first preset. |
| `FontPicker.kt` | Widget fonts (Minutia only, not the kit). `WidgetFontRow` (Font page: current font named in itself → picker), `WidgetFontPicker` (page `CLOCK_FONT`/`DATE_FONT`, depth 2, pinned preview): search + category chips; when not searching: **Saved** (starred, `FontManager.savedFonts`/`toggleSaved`), **Recent** (last 5 of 10), **Suggested** (`googleSuggestions`, 12), **On this phone** (system families + font file), **All fonts**. Rows preview "12:45" via `FontManager.previewTypeface` subsets. Picking downloads + applies immediately, then `FontManager.pruneDownloads` deletes `g_*.ttf` not saved/recent/in use. Weight slider: `WidgetFontWeight` in `MainActivity.kt`. |
| `dev/savar/kit/*` | Shared kit (see above): `Updates` (on resume), `UpdateCard` on home, app font (`AppFont`, ⋮ → App font page → Typeface), rows (`Group`/`NavRow`/`SwitchRow` delegate to the kit). |
| `TapActivity.kt` | Invisible trampoline for widget taps (see Gotchas). |
| `MainActivity.kt` | Compose settings screen + widget configure/reconfigure activity. Composables: `SettingsScreen`, `PreviewCard`, `WidgetFontWeight`, `Section`, `SwitchRow`, `LabeledSlider`, `ColorPicker`, `Segmented`, `Chip`, `ChipFlow`, `Reveal`, `AppPickerDialog`. |

Fonts are `FontSpec`s: `cfg.clockFont`/`withClockFont()` and `cfg.dateFont`/`withDateFont()`; the date
font is used only when `dateFontMode == CUSTOM` (`DEFAULT` = sans-serif 500, `CLOCK` = clock font).
Old configs' `dateUsesClockFont` migrates to `CLOCK`.

App icon (1.15.2): line-drawn "m:" (8.2 stroke like the sibling apps, flat ends, flat-topped left stem), cream `#EEE7DC` "m" + accent `#E2957A` round colon on
`@color/ic_launcher_bg` (tile `#1C1C1E`). The palette is the owner's; don't change it. Adaptive vector `res/drawable/ic_launcher_foreground.xml`
+ `ic_launcher_monochrome.xml` (themed icons), **generated** by
`python3 docs/icon/make.py --write` (no font needed).
Don't hand-edit the path data; change the script's constants and regenerate. Full spec: `docs/icon/DESIGN.md`.

## UI conventions and owner preferences
- **Home list + sub-pages (1.12.0)**: `SettingsScreen` holds all state; `page: Page?` (`rememberSaveable`) picks
  home (`null`) or a sub-page (STYLE, FONT, COLOURS, TIME, LAYOUT, TAP). `AnimatedContent` gives each page its own
  Scaffold + collapsing `LargeTopAppBar` (back arrow on sub-pages, `BackHandler`), shared-axis X transition.
  Home: preview (with the placed widget's `W × H dp` pill bottom-left), `NavRow` groups with current values,
  Battery row, **About** group with the kit's `UpdateRow` (manual check; Minutia has no Settings page). **One clock (1.13.1)**: no widget chips; `commit()` saves the config to every placed id and updates all.
  Sub-pages always pin a 168dp preview.
- ⋮ menu (home only): **App font** (bottom sheet reusing `FontEditor` with `showWeight = false`), **Pin preview**
  (checkbox, `ui`/`pin_preview`, home page only), **Theme** (System/Light/Dark dialog, `ui`/`theme`), **Pure black** (checkbox, `ui`/`pure_black`, `ThemePrefs`; dark
  mode only; `ColorScheme.pureBlack()` is copied from Aria's `amoled()`: page #000, containers lerped toward black;
  app bar stays black, no scrolled tint). Menu uses the default (Aria's) shape, not a custom one,
  **Reset widget** (confirm dialog), divider, **Source code** with "Version X" under it (opens the repo).
- `Group(title) { item { } }` = Material 3 Expressive list: each row its own `surfaceContainer` tile, 2dp gaps,
  24dp outer / 6dp inner corners. Rows: `NavRow`, `SwitchRow` (optional icon/summary), `ListItem`, or `Pad { }`
  for free-form content (16dp padding). Conditional rows: `if (…) item { }` (group animates its size).
- Icons: `material-icons-extended`, **Rounded** set (AutoMirrored for arrows). `RowIcon` = icon in a 40dp
  `secondaryContainer` circle.
- `Segmented` = Material `SingleChoiceSegmentedButtonRow` with the default animated check.
  Keep labels short enough for a third of the card ("Default · Clock · Custom").
- Chips via `Chip` (FilterChip + check when selected). `SwitchRow` = whole row toggles, Switch has a check thumb.
- Style page: 2-column grid of `StyleCard`s (selected = secondaryContainer + rounder corners + check).
- Widget fonts (1.15.0): Font page = one `WidgetFontRow` + Weight per font; everything else lives on the picker
  page (see `FontPicker.kt`). Suggested is a short fixed list; the owner wants **Fragment Mono 3rd** in it.
  Never reorder it. Recents now include any picked font (max 10 stored, 5 shown, saved ones excluded).
- Conditional content inside a row appears via `Reveal(visible) { }` (expand + fade).
- Settings copy is deliberately terse ("Wallpaper colours", "Shadow", "On tap", "Battery").

## Gotchas
- **RemoteViews can't use downloaded fonts**, so the widget is a rendered bitmap updated every minute by an
  exact alarm, not a `TextClock`.
- **Google Fonts names are case-sensitive** in the CSS API (`fragment mono` → 400, `Fragment Mono` → 200).
  `FontManager` downloads `fonts.google.com/metadata/fonts` (~2.7 MB, ~1,960 families, cached weekly in
  `filesDir/fonts/catalogue2.tsv` as `name<TAB>category`, popularity order, brand fonts excluded) to map typed names to official ones and for type-ahead, then falls back
  to Title Case + known acronyms (IBM, DM, EB, PT…).
- **Google Fonts format depends on User-Agent.** `curl/8.5.0` and an Android 4 UA get TTF; IE6 gets EOT and
  Safari 5 gets WOFF, which Android can't load. Files are validated by magic bytes
  (`00010000`/`OTTO`/`true`/`ttcf`). Single-weight families (e.g. Fragment Mono) fall back to the plain URL.
- **Two widget providers**: `ClockWidgetProvider` (label U+2800, blank, so launchers like OxygenOS print no
  name under it) and `LabeledClockWidgetProvider` (label "Minutia"). A placed widget's label can't change at
  runtime, so "Show name" pins the other variant (it inherits the last-saved config). `WidgetUpdater.ids()`
  covers both; only the main provider receives TICK/system broadcasts and it updates all ids.
- **Widget taps go through `TapActivity`** (Theme.NoDisplay trampoline), which resolves the clock at tap time:
  SHOW_ALARMS → known OEM clock packages → any launchable app whose package contains "clock".
  `TapAction.APP` launches a user-picked package. Needs the MAIN/LAUNCHER `<queries>` entry.
- **Stale time after waking the phone**: the widget is a bitmap, so it's only as fresh as the last tick; the
  stock clock widget is a launcher-drawn `TextClock` and never depends on the app. `MinutiaApp` registers a
  runtime SCREEN_ON/USER_PRESENT receiver (`ScreenOnRefresher`) that redraws on wake while the process lives,
  and re-arms the alarm on every process start. OxygenOS also has its own **Allow auto-launch / Allow background
  activity** toggles (App info → Battery usage), separate from Android's Unrestricted; with auto-launch off it
  can block the alarm from restarting a killed process, so the widget freezes until the 30-min system update.
- OxygenOS kills background work aggressively. The Battery row offers "Fix"
  (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
- Material 3 `HorizontalUncontainedCarousel` jitters at its ends on device, even with overscroll disabled.
  Don't use it.

## Known issues / open items
- **Signing key is committed to a public repo**, so anyone could sign an "update". Fix: make the repo private,
  or move the keystore to Actions secrets (needs the owner, or a connection allowed to set secrets).
- Old releases `build-1`…`build-6` (pre-semver) are still on GitHub. `build-1`'s tag points at a commit that
  contains the owner's personal email. The owner should delete them (the agent connection couldn't).
- No automated tests and no emulator in the loop; verification = CI build + APK inspection + owner's device.
- Docs-only pushes skip CI, so a doc fix never needs a version bump.
- `targetSdk` is still 34. Bumping it would need a behaviour review (edge-to-edge is already on).
