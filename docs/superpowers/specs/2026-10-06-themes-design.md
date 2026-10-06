# Themes and a Settings tab: design

Approved in brainstorming on 2026-10-06. Mockups live in `.superpowers/brainstorm/10946-1791304973/content/`
(`themes-v3.html`, `settings-placement-v2.html`, `theme-picker.html`, `icons-v2.html`).

## Goal

Let owners pick a color theme for VMote. A theme changes colors only: layout, sizes, key shapes and
icons inside the app stay exactly as they are. The app's launcher icon follows the chosen theme.

## Themes

Six themes, always shown and stored in this order:

1. **Cinema**: today's look, unchanged. The default for new and existing installs.
2. **Midnight**: blue
3. **Forest**: green
4. **Crimson**: red
5. **Violet**: purple
6. **Slate**: gray

All six are dark: VMote is used in a darkened room. There is no light theme.

### Colors

Cinema is the current `ui/theme/Color.kt` set, value for value. The other themes use these anchor
values from the approved mockup (`themes-v3.html`):

| Theme    | Accent    | Accent dark (power/mute gradient end) | Key top   | Key bottom | Background | Nav bar   | Nav pill  |
|----------|-----------|----------------------------------------|-----------|------------|------------|-----------|-----------|
| Cinema   | `F08A3E`  | `D9702A` (top `F59A55`)                | `2A221C`  | `1A1510`   | `0D0D10`   | `1C1612`  | `4A2A12`  |
| Midnight | `4FA3F7`  | `2F7FD6` (top `6CB5FA`)                | `1C2533`  | `121821`   | `0A0D12`   | `121821`  | `173A5E`  |
| Forest   | `5CC98A`  | `36A367` (top `78D7A0`)                | `1D2A21`  | `131C16`   | `0A0F0C`   | `131C16`  | `1C4A30`  |
| Crimson  | `F0525A`  | `C8323B` (top `F4737A`)                | `2E1C1E`  | `1E1213`   | `100A0B`   | `1E1213`  | `5A1C21`  |
| Violet   | `A97CF5`  | `8352DA` (top `BC97F8`)                | `271F33`  | `191422`   | `0E0B12`   | `191422`  | `3E2766`  |
| Slate    | `C9CDD4`  | `9DA2AA` (top `D9DCE1`)                | `26282C`  | `18191C`   | `0E0F11`   | `18191C`  | `3A3D43`  |

Every other color in Cinema's set (text on accent, secondary "Apricot" tones, surface container
steps, outlines, OK key, D-pad edge, recess well, amber banner, glow behind the projector) is derived
for each theme the same way: keep Cinema's lightness and contrast, move its hue to the theme's hue,
and for Slate drop saturation to near zero. The derived values are written out as constants in the
implementation and checked with emulator screenshots of every theme.

**Fixed in every theme:** the error colors (`ErrorRed`, `OnErrorRed`, `ErrorContainer`,
`OnErrorContainer`) and the banner's warning variant (`BannerWarningTop`/`Bottom`), so a problem
always looks like a problem, Crimson included.

### What a theme recolors

Everything in the app drawn from the palette: keys, D-pad, power key, selected-input outline, the
muted Sound pill, tabs and rail, panels and recess wells, level steppers, the projector-off banner
(amber variant), the Find screen and setup sheets (MAC, security code), snackbars, and the glow behind
the projector on the Find screen.

Unchanged: the Play Store listing and screenshots, layout, sizes, key shapes, and in-app icons.

## Settings tab

- A fifth tab, **Settings**, with a gear icon, after Status, in both the bottom bar (folded) and
  the navigation rail (unfolded).
- **Connection** section first: the existing Connection card (connected IP, MAC address,
  security code, Change MAC / Security code / Disconnect), moved unchanged from the Status tab.
- **Theme** section second: six tiles in a 3×2 grid, in the order above. Each tile is a mini copy of
  the real D-pad (rubber disc, thin chevron arrows, a raised OK key labeled "OK") plus the power key
  with its icon, in that theme's colors on that theme's background, with the name underneath. The
  power key is inset from the tile's border. The current theme's tile has an accent outline and
  its name in the accent color. Tapping a tile applies the theme to the whole app at once; there is no
  Save button.
- The order (Connection first) and the D-pad tiles were the user's change on 2026-10-06, after seeing
  the first build.
- Unfolded, Connection (left) and Theme (right) sit side by side; folded, they stack.
- The Status tab then shows only the projector's status.
- The theme can only be changed while connected (the Find screen has no tabs), but the Find screen
  is drawn in the chosen theme.

## Saving the theme

- Stored in the existing DataStore (`ProjectorPrefs`) under a new key `app_theme`, as the theme's
  name. Missing or unknown values mean Cinema.
- Read in the same startup step as the saved address: the app already shows a blank screen until
  that is read, so the first drawn frame is already in the right theme (no orange flash).

## Launcher icon

- Six adaptive icons, one per theme: today's projector-on-a-key artwork with the key, lens and sensor
  in the theme's color and the projector body tinted toward it (approved mockup `icons-v2.html`):

  | Theme    | Key top / bottom   | Lens ring | Lens light / dark | Body top / bottom | Shadow    |
  |----------|--------------------|-----------|-------------------|-------------------|-----------|
  | Cinema   | `F59A55` / `D9702A`| `EC8A45`  | `FFC08A` / `E07A30`| `3A2616` / `140A04`| today's   |
  | Midnight | `6CB5FA` / `2F7FD6`| `4A9CF0`  | `C6E4FF` / `2F7FD6`| `1E2A3C` / `080D16`| `103A7A` / `0A2A5A` |
  | Forest   | `78D7A0` / `36A367`| `52C083`  | `C8F3D9` / `2F9A5E`| `1C3024` / `07110B`| `105A30` / `0A4020` |
  | Crimson  | `F4737A` / `C8323B`| `E8505A`  | `FFC6C9` / `C8323B`| `3A1A1D` / `140607`| `7A1018` / `5A0A10` |
  | Violet   | `BC97F8` / `8352DA`| `A07AF0`  | `E8DCFF` / `7E4FD6`| `2C2140` / `0E0917`| `3A1870` / `2A1050` |
  | Slate    | `DDE0E5` / `9DA2AA`| `BCC1C9`  | `F4F6F9` / `8F959E`| `2E3136` / `0C0D0F`| `3A4048` / `2A2E36` |

  The monochrome layer (Android's themed icons) is shared by all six.
- The manifest declares one launcher entry per theme as `<activity-alias>` entries pointing at the
  app's single activity. **The Cinema entry keeps the component name `.MainActivity`** so existing
  home-screen shortcuts keep working after the update: the activity class is renamed (e.g.
  `RemoteActivity`), and the Cinema alias takes the name `.MainActivity`. Cinema is enabled in the
  manifest; the other five are disabled.
- When the app goes to the background (activity `onStop`), if the enabled entry doesn't match the
  saved theme, the app enables the matching one and disables the rest
  (`setComponentEnabledSetting(..., DONT_KILL_APP)`). The in-app colors change immediately; the icon
  changes when the user leaves the app.
- The theme is always tied to the icon, with no separate setting, **unless the icon test below shows One UI
  handles it badly**. In that case Settings gets a "Match app icon to theme" switch, off by default.
- The Play Store icon stays orange. Debug builds switch icons the same way; the "VMote Dev" name is
  what tells them apart (the purple debug icon background is removed, since Violet is purple and the
  override can't apply to six icons).

## Icon test (done first)

Before the full build: a debug build with two icon entries (Cinema and one other) and a button that
switches between them. The user installs it on the Fold 6 and checks:

1. Does the home-screen shortcut survive the swap, or does One UI remove it?
2. Does the app close or restart when the swap happens on leaving the app?
3. How long until the launcher shows the new icon?
4. Does the existing `.MainActivity` home-screen shortcut still open the app after updating to a
   build where `.MainActivity` is an alias?

The answers decide "always tied to the theme" versus "optional switch", and confirm the shortcut-preserving name trick.

### Icon test result (2026-10-06)

Tested on the user's Galaxy Z Fold 6 (One UI launcher) with a two-icon test build, and on the emulator (Pixel launcher):

1. Updating from a build where `.MainActivity` was the activity to one where it is an alias: the existing home-screen
   shortcut still opened the app. ✅
2. Swapping on leaving the app: the icon changed in about a second. On One UI the home-screen shortcut **stayed** and took
   the new icon. On the Pixel launcher (emulator) the shortcut to the disabled entry was **removed** from the home screen.
3. The app kept running through the swap (same process); no restart.
4. Folding with the app open: the cover screen locked rather than continuing the app, so the activity really stopped and the
   icon swapped while the user wasn't looking (`isChangingConfigurations` is false then). Acceptable: it only happens when
   the app is out of view.

**Decision (user, 2026-10-06): always tied to the theme, no switch** — accepting that on some non-Samsung launchers a
home-screen shortcut is removed once when the theme (and so the icon) changes; the app stays in the app drawer.

## Testing

- **Unit tests:** every theme defines every color; the order is Cinema, Midnight, Forest, Crimson,
  Violet, Slate; Cinema's values equal today's constants; unknown or missing stored names give
  Cinema; the icon switcher picks the right entry per theme and leaves things alone when it already
  matches; the Status tab's cover-screen fit test is updated for the removed Connection card. The
  Settings tab simply scrolls (no fit logic like Status), so it is checked on the emulator/phone
  instead of with a unit test.
- **Emulator (Fold AVD, folded and unfolded):** each theme on every tab, the Find screen, MAC and
  security-code sheets, the off banner (amber and warning), and a snackbar. Screenshots go to the
  user.
- **User's Fold:** the icon test build, then the finished build. Per the phone rules, the main
  session installs it only with the user's go-ahead.

## Release

Version 1.5 (versionCode 6).

## Out of scope

Light themes, aluminum or metallic textures, per-key custom colors, changing the Play Store icon, and a
theme picker on the Find screen.
