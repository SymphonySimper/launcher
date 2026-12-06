# DESIGN.md

How the launcher looks and behaves, so new UI matches what's already built. Read this before
touching anything visible. When it doesn't cover a case, copy the nearest existing screen rather
than inventing something, and add the new rule here.

The look is **Material 3 Expressive with Material You colors**: soft, rounded, flat surfaces on a
tinted page, with controls sized and placed for one-handed use.

Material 3 is the guideline, not the rule. Where a side-by-side on the phone showed ours looking
better, ours stays. Before a visible change toward M3, compare before and after screenshots. Where
we differ on purpose:

| What | Material 3 | Ours |
|---|---|---|
| Long-press menu | Vertical menu | Split cards with an arrow (`LauncherMenu`) |
| Snackbar | Full-width bar, 4dp corners | Pill with a check or error mark |
| Split rows, search results, menu cards | 16dp outer corners | 24dp (`splitShape`) |
| Text fields | 4dp corners | 16dp |
| Settings rows in dark mode | Darker than the page | Lighter than the page (`surfaceBright`) |
| Launcher search bar | `surfaceContainerHigh` | `secondaryContainer`, to suit the wallpaper |
| Bottom sheets | `surfaceContainerLow` | `pageBackground` |
| Framing chips | 8dp chip, label weight | Pill, body weight, `Level2` shadow |
| One-of-two choices | Connected button group | `SlidingToggle` |
| Notification dot | `error` red | `primary` |

## Principles

1. **Nothing has a sharp corner.** Every surface, button, highlight, menu arrow and drag shadow is
   rounded. If a shape has a point, round it (`SharpShape`).
2. **Thumb first.** Things people tap often sit near the bottom. Search results grow upwards from
   the search bar, floating bottom controls are lifted above the gesture bar, and the result that
   Enter would open is the one nearest the thumb.
3. **Follow the system.** Colors come from the phone's wallpaper palette and dark mode, unless the
   user picks a color. Never hard-code a UI color (`HardcodedColor`).
4. **Calm surfaces.** Flat by default. Shadows only where something floats over content that could
   be the same color as it.
5. **Fast.** Opening the drawer, dragging and launching must stay smooth. Animated values are read
   while drawing, not during composition.

## Color

Use `MaterialTheme.colorScheme` roles only. `ui/theme/Theme.kt` sets them up: dynamic color by
default, or a scheme built from the color the user picked (`seedScheme` in `Seed.kt`). Where a role
doesn't fit, use `LocalTones`, never `android.R.color.system_*`: it follows the picked color too.
The roles have fixed jobs:

| Role | Used for |
|---|---|
| `pageBackground` (extension in `Theme.kt`) | The page behind everything: drawer, settings pages. Tinted in light, near-black in dark. |
| `surfaceBright` | Anything sitting on the page: list rows, the settings search bar, menu cards, result segments, floating controls. |
| `secondaryContainer` / `onSecondaryContainer` | Selected or highlighted: the result Enter will open, the row being dragged, the circle behind a settings row icon. Also the launcher's search bar (see below). |
| `primary` / `onPrimary` | The single main action on a screen (the Done tick when framing a picture, the edit badge on the theme preview, Welcome's Done) or a done mark (the check on a done setup row). Use sparingly. |
| `primaryContainer` / `onPrimaryContainer` | Contact initial avatars. A page's main bottom button (`BottomButton`): Add app, New theme, Use theme, Set wallpaper. Calmer than `primary`, so it doesn't outshine the list's selected toggles. |
| `onSurface` | Main text and icons. |
| `onSurfaceVariant` | Secondary text and icons: section headers, unselected toggles, the search icon. |
| `surfaceContainerHighest` | The track of a sliding toggle (`SlidingToggle`), so it shows on both the page and a row. Also the placeholder behind a picture that's still loading. |

**Exception: the launcher's search bar** (home and drawer, `SearchField` in `MainActivity.kt`) is
tonal: `secondaryContainer` with its icon, text and clear button in `onSecondaryContainer`. It sits
straight on the wallpaper, where `surfaceBright` vanishes on a white image. Tonal follows Material
You, so it suits any photo. Search bars on settings pages stay
on the default colors.

**Exception: the home clock and date** sit straight on the wallpaper, so their color follows the
wallpaper, not dark mode. A dark photo in light mode would otherwise hide them. They're
`neutral10` (dark) or `neutral90` (light) from `LocalTones`. The clock sits in an offscreen layer.
Drawn straight, its glyphs are kept once per scale while home moves, which cost 1.4 MB.

- A photo the launcher set: `Wallpaper` bakes the contrast into the home copy of the image
  (`Legibility.kt`), so no scrim covers the photo. It picks the text color that needs the least
  change, then lifts (dark text) or lowers (light text) only the CIELAB lightness of the pixels
  behind the time (3:1) and the date (4.5:1), keeping their hue and chroma. The change is a smooth
  field, grown and blurred around whichever pixels fall short, so it reads as soft light or shade
  rather than a box, and a photo that's readable already isn't touched. The lock screen gets the
  clean image as its own copy.
  Home reports where the clock and date ink can reach (`ClockPlace.kt`, the widest digit, month and
  weekday in the locale) as screen fractions in `clockPlace`, mapped through the 110% home zoom. A
  new place re-bakes once layout settles. Don't use a text shadow or a scrim here: a shadow reads as
  a smudge around the letters, and a scrim fogs a bright photo or darkens a dark one.
- Any other wallpaper: Android doesn't let the launcher read its pixels, so the system's
  `HINT_SUPPORTS_DARK_TEXT` picks the color. It judges the whole image, so it's only a fallback.
  Without the hint a soft scrim, 55% at the top edge and gone 300dp down, lies behind the clock
  (`ClockScrim`). Dark text gets a `neutral90` scrim and light text a black one
  (`colorScheme.scrim`). It's one gradient that stays put while home moves, with no blur.

`ColorScheme.isDark` tells you which mode you're in. The only hard-coded colors in the app are the
seeds of the basic colors (`ColorSheet.kt`).

A picked color is only a seed: its hue sets every palette, with Material's tonal spot chroma. The
solver (`Hct.kt`) matches material-color-utilities to one step per channel. A scheme is built once
per color and mode. A mode without a chosen color uses its home picture's first color while the
launcher's wallpaper is set, and the system's colors otherwise.

## Type

- Weights come from Material's type scale: titles and labels are medium (500), body text is
  regular. Never set a `FontWeight` (`TextWeight`). For regular text where Material uses a label,
  pick a body style instead. Hints over a picture stay quiet: the framing page's chips and pills
  use `bodyMedium`, and the theme preview's chip `bodySmall`.
- Row and result text: `bodyLarge`. App labels under icons: `bodyMedium` with no letter spacing,
  so names like "HDFC Bank App" fit. Section headers: `labelLarge` in `onSurfaceVariant`.
- Settings row titles wrap; never cut them to one line, so they stay readable at large font sizes.
  A page title may wrap at full size. Collapsed into the bar it's one line. A title too wide for the
  bar then shows the bar's own one-line title with an ellipsis.
- The home clock is the one custom style (84sp, tight letter spacing). Don't add more.

## Sizes

Always use the tokens in `ui/theme/Sizes.kt`, never a literal dp for something tappable
(`LiteralTouchSize`). If a size is missing, add a token there.

| Token | Size | For |
|---|---|---|
| `MinTouch` | 48dp | Smallest anything tappable can be; inline icon buttons (`InlineIconButton`: clear, back, remove). |
| `Control` | 56dp | Buttons, toggles, menu rows, the search field. |
| `ControlLarge` | 64dp | Search result rows and controls floating over content. |
| `Icon` | 24dp | Icons. |
| `AppIcon` | 60dp | App icons in the dock and the drawer, the same size in both so nothing jumps when the drawer opens. Icons are rendered at this size. |
| `RowLead` | 40dp | What leads a list row: app icons in settings rows, a settings row's `Lead` circle, a contact's avatar. |

These sizes are before the user's **Home & drawer size** (75–110%, `Prefs.layoutScale`). `Scaled` in
`Theme.kt` multiplies the density under home and the drawer only. Settings stays at the system size.
Anything sized in pixels outside Compose must use the scaled size too, like the icon renders in
`AppRepository`.

The drawer is roomy, matched to Lawnchair's: 60dp icons, a 10dp gap to the label, 8dp padding inside
each cell and 12dp between rows (about 120dp a row), with 24dp above the first row. It has four
columns, or more on wide screens, where each cell gets at least 100dp.

Spacing that keeps coming up: 12dp side padding for lists and groups, 16dp padding inside rows,
`SplitGap` (2dp) between joined pieces, `ListItemDefaults.SegmentedGap` between settings rows.

## Shapes

| Shape | Where | Defined in |
|---|---|---|
| Pill (`CircleShape`) | Buttons, the search field, button groups, toggles, round icon buttons. | Compose |
| `splitShape(top, bottom, start, end)` | Pieces of a group of rows or a split row: 24dp outer corners, 4dp where pieces meet. Menus and search results. | `ui/Common.kt` |
| `ListItemDefaults.segmentedShapes(i, n)` | Settings list rows: round at the ends of a group, tighter in the middle. | Material 3 |
| `SquircleShape` | The plate behind themed icons, matching the icon shape. | `ui/Icons.kt` |
| 20dp rounded rect | Highlight behind an app cell in the drawer. | `ui/Drawer.kt` |
| 28dp top corners → 0 | The drawer sheet while it moves; square once fully open. Clipped in `graphicsLayer`. | `MainActivity.kt` |
| 16dp rounded rect | Text fields, the shadow of a dragged row. | |

Buttons use Material's expressive press shapes so they squish when pressed: pass
`shapes = IconButtonDefaults.shapes()` / `ButtonDefaults.shapes()`, and `ToggleButton` with
`PillShapes`. App icons have no ripple. They squish instead (see Motion).

A `Control` high button is Material's medium button. Give it `ControlButton.shapes`,
`ControlButton.contentPadding` and wrap its label in `ControlButton.Label`: 16sp text, 24dp side
padding, a 16dp corner when pressed.

### Vocabulary

The user describes UI with these names:

- **Split button** ("split thingy"): pieces joined by a 2dp gap, round on the outside and 4dp where
  they meet. The search result rows (contact | WhatsApp | Call) are the reference.
- **Sliding toggle** (`SlidingToggle`): a pill track in `surfaceContainerHighest` with one option
  per segment. A `primary` pill inset 4dp sits behind the chosen one and slides to the next on
  `defaultSpatialSpec`. Its label turns `onPrimary` once the pill is more than halfway under it.
  There's no ripple: a dark ripple over the moving pill looked like a smudge, and the slide is the
  feedback.
  With nothing chosen there's no pill. It fades in on the first pick, then slides from there.
  Material's connected buttons left the unchosen options without a fill, so they read as loose text.
  Used for light | dark and Home | Lock in the theme editor, and Search only | Hidden on each Hidden
  apps row. One toggle style everywhere: don't add a tonal one.
- **A split is only for pieces that each do something.** A row whose label does nothing is one card
  with its control inside, not a split. Check which pieces act before splitting things apart.

## Elevation

Flat by default: surfaces are told apart by color (`surfaceBright` on `pageBackground`), not
shadow. Add a shadow only when something floats over content that might match it. Its height is
a Material 3 level from `Elevation` (`ui/theme/Elevation.kt`), never a literal dp
(`LiteralElevation`). Start from the component's token in the Material 3 source. Go a level higher
only where a side-by-side shows it reads better, and note it below.

| What | Level |
|---|---|
| Controls over a full-screen picture while framing | `Level2`, 3dp. M3's `Level1` got lost on busy photos. |
| Long-press menu (M3 menu) | `Level2`, 3dp |
| Snackbar pill | `Level3`, 6dp, as M3's snackbar |
| A row being dragged (M3 dragged list item) | `Level4`, 8dp, animated in with the lift |

Icon buttons, bottom buttons and the edit badge on the theme preview are flat, as in Material 3.
Material 3 components keep their own default elevation.

The drawer sheet has no shadow. It's told apart from home by its solid color and the flat black scrim
it pulls over home (up to 28%).

The shadow's shape must be the exact outline that's drawn. For a shape with extra parts (the menu
card and its arrow), join them into one path (`Path.combine(PathOperation.Union, …)`) so the shadow
covers both with no seam.

## Layout

- **Edge to edge.** Every screen draws behind the system bars and pads with window insets. Lists run
  to the screen edge and scroll behind floating bars, with bottom padding so the last item can
  scroll clear of them (see `Drawer` and `searchBarSpace()`). Every bar at the bottom stands on a
  `BarBacking` (`ui/Fade.kt`): solid page color from 16dp (`BarPadding`) above the control down to
  the screen edge. A control never sits in a fade, and content never shows below the bar or
  between the navigation buttons. In the drawer it stays at the screen bottom while the sheet
  moves. The backing takes taps, so content scrolled under it can't be opened by accident.
- **Settings keylines.** Cards and bottom bars sit 12dp from the screen edges, and the page title
  16dp. A row's lead starts 16dp inside its card, on the same line as section headers (28dp). Its
  trailing control ends 16dp inside the card. A control that fills most of the row's height, like
  `SlidingToggle`, ends 8dp in, the same as its inset above and below. A title bar action that
  repeats a row control sits right above it.
- **Bottom-anchored search.** The launcher's one search bar floats at the bottom over both home and
  the drawer (`MainActivity.kt`). It sits at `bottomGap()`, level with the settings' bottom bars.
- **Results grow upwards.** Order from the top: Launcher settings, web search, contacts, apps, then a
  link or an answer nearest the thumb. Contacts run best match last, so the best one sits nearest
  the thumb. The best
  match is highlighted with `secondaryContainer`, because Enter opens it. A link or an answer takes
  the highlight when there is one. When nothing else matches, the web search row lights up, since
  Enter searches the web.
- **Apps rank by match, then by use.** Matches rank in this order: the start of a word ("maps",
  or "app" in WhatsApp), initials ("gm" for Google Maps), inside a word, then letters in order from
  a word start ("whtsp", only for three letters or more). Accents and case don't matter. Among
  equal matches, the app opened most in the last 100 launches comes first (`rankApps` in
  `Search.kt`).
- **Contacts match names and numbers.** A query of 3 or more digits also finds a contact whose
  number holds those digits anywhere: start, end, then middle (`ContactIndex` in `Contacts.kt`). The
  row then shows that number under the name in `bodyMedium` `onSurfaceVariant`, and Call dials it.
- **Contacts rank by match, then by use.** Up to four show. Among equal matches, the contact opened,
  called, messaged or WhatsApp'd most in the last 100 from the launcher comes first. Starred
  contacts come next, then the alphabet. Counts are keyed by lookup key and stay off the backup,
  since keys don't carry over to another phone. Apps and contacts share one ranking
  (`bestNameMatches` in `Search.kt`) and one use history (`Prefs.RecentUses`).
- **Settings are found by name.** From two letters, a query that starts a word or matches the
  initials of any setting's name ("wallpaper", "portrait") shows one Launcher settings row. It opens
  the main settings page, never a single setting. It's the least likely result ("wallpaper" may mean
  new wallpapers), so it sits at the top and Enter never opens it. The settings are few, so one row is clearer than
  a row per setting. The names are in `SettingNames` (`settings/Searchable.kt`), and a new setting
  adds its name there. The row has the tune icon in the round settings lead.
- **Sums get an answer.** A query like "9 divided by 4 plus 2" shows "= 4.25" as the last row
  (`calculate` in `Calc.kt`). Enter or a tap copies it. Android shows its own "copied" popup. The
  drawer stays open, so the search can go on to an app or a contact. The phone's calculator can't
  take an expression, so nothing opens it.
- **Muscle memory.** Things stay in the same place. A contact row is always contact | WhatsApp |
  Message | Call, in that order, and pieces that are off or missing just drop out. WhatsApp and
  Call are on by default, and Message is off. Message opens the default SMS app. All of it
  lives on the Contacts settings page.
- **Contact buttons are glyphs in `onSurface`, with no tile.** WhatsApp is a brand, so it shows
  WhatsApp's own monochrome layer (`AppGlyph` in `Common.kt`). Message and Call are actions, so they
  use our outlined `Ic.sms` and `Ic.phone`. Phone apps often ship solid glyphs that clash with them.
  The Contacts settings rows use the same glyphs, so a button looks the same in both places.
- **No hard cuts.** Scrolling content fades into the page at an edge it's cut by, never a sharp line.
  The fade is short, 12dp (`EdgeFade`), so it's there when you look but doesn't catch the eye. It
  shows only while content is past that edge, easing in and out with the fast effects spring. Bars
  stay solid and the fade lies just outside them, over the content. Every fade comes from
  `ui/Fade.kt`, drawn in the page color over the content, so none costs a layer (`RawFade`):
  - `fadingEdges` on a list, at each edge with more content past it. Sheets, the drawer grid and
    search results use it. Search results stop at the top of the search bar's backing.
  - `barFade` on a solid bar, on the side facing the content. The caller only says when content
    is under the bar, and `barFade` eases the fade in and out. The drawer grid scrolls under the
    search bar, which stays put while the sheet slides, so its fade follows the grid's rows on
    screen.
  - `fadedBackground` for anything else: solid, with one edge fading out over a given length.
  - `softScrim` for a scrim over the wallpaper: a color that fades out along a list of stops. The
    clock's and the bars' scrims use it.

  Settings pages get theirs from `PageScaffold` or `ListPageScaffold`, never by hand
  (`UnfadedScroll`). Content scrolls under both bars. The top bar is solid to its bottom edge, and
  its fade below appears once the page is scrolled. The bottom bar's fade above appears while
  there's more below, so the last row is never dimmed. Without a bottom bar, the page ends in a
  12dp fade.
- **One bottom gap everywhere.** Every control at the bottom of a screen sits `bottomGap()` above
  the navigation bar (`ui/Common.kt`). That's 40dp above the gesture bar for thumb reach. Above
  3-button navigation or the keyboard it's 12dp, since those already lift it. Never pad the bottom
  of a screen by hand. A settings page passes its controls to `PageScaffold`'s `bottom` slot. A
  sheet is a `PageSheet` (`RawBottomSheet`). Anything else calls `bottomGap()`.
- **Floating controls** (framing a picture): top row under the status bar, bottom row at
  `bottomGap()`.
- **Status and navigation bar icons** follow what's behind them, through `SystemBarIcons()`
  (`ui/SystemBars.kt`). On home and on the framing page they follow the picture's top and bottom
  strips (`SystemBar` in `BarLook.kt`), measured with the clock (see [Color](#color)). SystemUI draws
  light bar icons white and dark ones 60% black over what's behind, so they're judged that way. When
  neither reaches 3:1 across a strip, as on a photo half dark and half bright, the icons go light
  over a soft black scrim behind that bar (`BarScrims`): 45%, enough for white icons over white,
  flat over the bar and gone at 2.5 times its height. Under the clock's scrim the status bar icons take the clock's tone. Once the
  drawer sheet reaches a bar, its icons follow dark mode again (`HomeBarIcons` in `MainActivity.kt`).
- **The navigation bar is always transparent**, 3-button navigation included. Call
  `WindowCompat.enableEdgeToEdge(window)`, not androidx.activity's `enableEdgeToEdge()`. That one
  asks Android for a scrim behind the buttons, and asks again on every configuration change.
  (`ActivityEdgeToEdge`)
- An activity that only asks Android for something uses `Theme.Launcher.Invisible`. The platform's
  translucent theme paints black bars that slide with the window.

## Components

Reuse these before building anything new.

**Shared (`ui/`)**
- `SearchField` (`Common.kt`): pill search bar, `Control` high, search icon always, so text never shifts
  as you type. A clear button shows once there is text.
- `IconLabel` (`Common.kt`): the icon and text inside a button. When the text doesn't fit, only the
  icon shows, and the text becomes its label for screen readers. Buttons in one group pass all their
  labels as `group`, so they drop text together and never mix icon-only and labelled pieces. Use it
  for every button that has both an icon and a text.
- `LauncherMenu` + `MenuEntry` (`Common.kt`): long-press menu. Each entry is its own `splitShape`
  card with a 2dp gap. With `arrow = true` it points at the item it belongs to. It springs out of
  the arrow. Entries run from the far end to the item, and the order flips when the menu opens
  below it, so the last entry always sits next to the finger. Put the most used entry last. An
  entry that can't act right now stays in place, disabled (`onSurface` at 38%), so the menu keeps
  its shape and shows the action exists. Home's
  menu (long-press empty space) is System settings, Launcher settings, then Wallpaper & style
  (opens settings on that page, like Pixel's own home menu). An app icon's last entry is App info. On the dock the menu is Edit dock then
  App info (Edit dock opens settings on the Dock page). In the drawer and in search results it's
  Hide, Search only, App info. Hide takes the app out of the drawer and search. Search only keeps it
  in search. For an app that's already search only, that entry is Show in drawer. The strongest
  action sits furthest from the finger. The words match the Hidden apps page.
- `AppIcon` (`Common.kt`): an app icon. On home and in the drawer (`badge = true`) apps with
  notifications get a `primary` dot at the top-end corner, with a thin notch cut into the icon around
  it instead of an outline, so it reads on any background. The dot stays inside the icon's bounds.
  Put clips and clicks in `iconModifier` so they never clip the dot. No counts, no red.
  The dot and its notch pop in on `fastSpatialSpec` and shrink away on `fastEffectsSpec`.
  With `themed = true` it shows the app's monochrome layer the way Pixel does: `primary90`
  behind `neutralVariant30` in light, `neutral20` behind `primary90` in dark (`LocalTones`).
  Apps without one use their Lawnicons glyph when Lawnicons is installed, and keep their normal
  icon otherwise. Installing or removing Lawnicons is the switch. The dock is themed by default
  and the drawer (and search) is not. Only the icons that are shown themed are loaded themed. When
  Lawnicons changes, the new glyphs replace the old ones in place, so nothing flashes.
  Themed glyphs and legacy icons are centred and scaled so their longer side spans 60% and 66% of
  the icon, since their padding varies. Adaptive icons stay as shipped, like on Pixel, and so does
  artwork that runs off its canvas. No app gets special sizes.
  Icons come from the app's own resources, the icon its developer shipped. Phone icon themes
  (Samsung's at least) only change what `LauncherApps` returns, so a theme can't wrap or recolor
  them. There's no switch to use the phone's theme: our own style already sets the look.
- `rememberLaunchSource()` (`Common.kt`): put its modifier on the icon itself, so the app opens with
  a clip reveal from that icon.
- **Profiles.** Work apps mix into the drawer and search, with the badge Android gives them. The
  badge sits in a notch cut into the icon, like the notification dot, and without Android's shadow.
  Private space apps never mix in. The drawer ends with a `PrivateSpaceRow` (lock icon, "Private
  space", then "Unlock" or "Lock" in `primary`), and its apps follow it while it's unlocked. While
  it's locked its apps aren't loaded, so they're in neither the drawer nor search.
- Split rows (`Segment`, `IconSegment` in `Drawer.kt`): result rows. Where a piece opens another app
  (WhatsApp, Messages, Phone, browser), show that app's own icon, with an `Ic` fallback if it
  isn't installed.

**Settings (`settings/`)**
- `PageScaffold` (`PageScaffold.kt`): page background, a one-row top bar with the back button and
  actions, a large title, an optional bottom bar. Its content scrolls in a column.
  `ListPageScaffold` is the same frame around a `LazyColumn` with 12dp sides. Every settings page
  uses one of them, so it gets the title, both bars and the fades for free. Pages never add their
  own scroll, fades or title.
- A page keeps its state while it's in the back trail (`SettingsRoot`'s `SaveableStateHolder`).
  Back from a sub-page lands on the same scroll and tab. A page that leaves the trail starts fresh.
- `PageSheet`: every bottom sheet. Page background, a `headlineSmall` title, scrolling content with
  12dp sides, opening fully expanded.
- `Group(header)`: rows stacked with `SegmentedGap` and a `labelLarge` header.
- `NavRow` (icon, title, chevron), `SwitchRow` (title, `MonoSwitch`), `AppRow`: built on
  `SegmentedListItem` with `itemColors` (`surfaceBright`).
- A row about a brand leads with an outlined mark of that brand in the round `Lead`. WhatsApp uses
  its app's monochrome layer (`Lead(pkg, fallback)` in `Rows.kt`), since that's already a line
  drawing. An app without a monochrome layer gets the fallback glyph. A row about an action, like
  Message or Call, leads with our outlined symbol.
- Settings that only matter inside one feature get their own page behind a `NavRow`, with the
  feature's switch first.
- A row gets a description only when its title alone doesn't say what it does or why, like Stay
  awake, Lawnicons or the welcome checklist. No descriptions that list what's inside a page or sum
  up its state.
- A `NavRow` that opens something outside the launcher (a web page, the Play Store) ends in an
  open-in-new icon instead of the chevron. The Version row ends in a copy icon and copies the version.
  Android shows its own copy confirmation, so it gets no snackbar.
- The Backup group has two rows: Back up to a file and Restore from a file. There's no Google
  account backup or device transfer (`res/xml/no_backup.xml`). A backup happens only when the user saves one, so it's
  always clear when and what.
- The main page ends with one headerless group, set apart by 24dp: Backup & reset, then About with
  the version as its description. Rarely used and destructive actions live a page deeper.
  `BackupPage` holds Back up to a file, Restore from a file and Reset settings. `AboutPage` holds
  Version (copies it), Google Play, GitHub with the GitHub mark, and Report a bug.
- A row that adds something outside the app or asks Android for something (`SetupRow`: the Stay
  awake tile, the welcome checklist) is not a `NavRow`. It has a one-line description and nothing
  at the end, like Android's own rows that open a dialog, and the whole row adds it. Once it's
  added, the row stops being tappable and its lead gets a check badge (`BadgeLead`). Until then,
  Stay awake's lead has a plus badge, since the tap adds a tile. The lead keeps
  its icon, so a done row still says what it is. Rows never end in a bare check, add or download
  icon: the end is only for a switch, a chevron, open-in-new or copy. Stay awake gives every result
  a snackbar, except the user saying no, on the main page and the welcome page alike.
- **Welcome** (`WelcomePage`): shows once, the first time home opens on a new install. It's a
  checklist of `SetupRow`s (default launcher, contacts, badges, Stay awake) and a Themes row
  with a chevron. Done is the page's one `primary` button, full width in the bottom bar. Done or
  back closes it. It takes the place of home's one-time Stay awake tile prompt. Android brings up the
  new home app as soon as it gets the role, so home reopens the welcome page once after that.
  System screens open in the page's own task, so back returns to it.
- `Lead`: `RowLead` circle in `secondaryContainer` behind a row's icon. `BadgeLead` adds a small
  badge at its bottom corner, ringed in the row colour: a filled `primary` check for something done or
  installed, a plus for something a tap adds, in the lead's own `secondaryContainer` tint
  with an `onSecondaryContainer` plus, so it reads as part of the icon. Only done gets the theme color.
- `MonoSwitch`: a Material switch with a check icon in the thumb when on. Rows use plain `onClick`,
  because the "checked" list item tints the whole row.
- **Themes** (`ThemesPage`) is the one place for how the launcher looks. It lists every theme as one
  card: a square collage of the theme's pictures (one to four tiles, each a place with its own
  picture), its name and a chevron. The whole card opens the editor, as every row with a chevron
  does. There's no split: a chevron never gets a piece of its own. The theme in use gets the
  `primary` check badge on its collage. Once any theme is archived, the title bar holds an icon
  `SlidingToggle` (palette | archive), sized like the editor's light | dark one. It shows one shelf
  at a time, and the page title names the shelf ("Themes" or "Archived"). The bar never scrolls,
  so the switch is in reach anywhere in a long list. Switching starts the new shelf at its top. It
  hides, and the page goes back to Themes, when the last archived theme leaves.
- **Using a theme** is the editor's Use theme bottom button. It uses
  the theme and goes home. It doesn't stay in settings: on Moto, the system re-theme that follows a
  wallpaper change can leave recents stuck if a gesture lands while settings is up.
- **Archived** themes stay on the phone and can still be used, but Shuffle skips them. Archive is in
  the selection bar and the editor's ⋮ menu, but not for the theme in use. Unarchive is in the
  selection bar and the archived theme's editor bottom bar. An archived theme can't be used until
  it's unarchived. Both keep the theme's place in the list,
  so unarchiving puts it back where it was. The selection bar's Archive and Unarchive show a
  snackbar with Undo, since the themes leave the shelf on screen.
- Shuffle is a `SwitchRow` at the top of the Themes shelf: a new theme each day, or off. Nothing
  more often, since every change makes Android rework its colors. It's disabled, saying why, until
  two themes have pictures and aren't archived. It's never on the Archived shelf, since Shuffle
  skips those. Themes shown lately wait their turn.
- Import theme (outlined) and New theme (main) share the bottom bar, side by side. The bar
  hides while themes are selected. New theme opens an empty "Theme N" in the editor. Leaving it without a picture drops it.
  Import theme takes a theme zip (or a full backup, whose themes are added and settings ignored). A
  name that's taken gets " 2", " 3" and so on.
- **Theme editor** (`ThemeEditorPage`) is titled with the theme's name. The title bar ends in a
  light | dark sliding toggle and a ⋮ menu: Rename (a dialog), Duplicate (opens the copy), Share
  (the share sheet with `<name>.zip`), Archive (not on an archived theme), and Delete. Archive is
  disabled for the theme in use. Delete is disabled for the theme in use or the only theme. Delete goes back to Themes with an Undo snackbar. Below it is a phone-shaped
  preview of the place being edited, half the page wide, with the clock and, for home, the dock and
  search bar. It's a scaled copy of the real layout (`MiniScreen`) in that mode's colors, so dark mode
  can be checked from a light phone. On home the clock takes the tone home would bake (`previewTones`).
  With no picture yet the preview is the mode's plain surface with "Choose a picture" in the middle.
  A `primary` badge at its corner (add, then edit) opens the photo picker or framing. The whole
  preview takes the tap too. A place that borrows another's picture says so in a chip ("Same picture
  as home"). A theme with a picture has one bottom button. It says Use theme when the theme isn't
  in use. For the theme in use it says Set wallpaper while another app set the wallpaper, and stays
  on the page. Otherwise it's a disabled "Active theme" in `secondaryContainer` with a check circle,
  so the editor always tells whether this is the theme in use. An archived theme's only button
  is Unarchive. Use theme comes back once it's unarchived. Under the preview come Home | Lock,
  then Color (opens the color sheet). Color is per mode. Nothing on the page applies to both modes,
  so the light | dark toggle covers all of it.
- **Wallpaper & style** (`StylePage`) holds what changes how home looks: Themes (the theme in use
  under the title), then **Icons**: Themed dock icons, Themed drawer icons and Lawnicons, then
  **Home & drawer size** with its slider right on the page. Themed icons are one pair for every theme and both modes. They're
  a taste, not part of a picture, so a shuffle or a dark switch never changes them.
- The Lawnicons row ends the Icons group, since it only changes themed icons. Its lead is the Lawnicons logo, filled to match the other leads, with the check
  badge while Lawnicons is installed. Its description is "For apps without a themed icon". It opens
  Lawnicons (to request missing icons) when installed and its Play listing when not. Both leave the
  launcher, so it ends in open-in-new.
- **Framing** (`FramingPage`) is the picture full screen, with only the clock over it, where home or
  the lock screen draws it. Its bar icons and scrims are the ones that screen would get. Top row:
  Back, a chip naming the place ("Dark · Lock") and, while the place has its own picture or
  framing, Use home (or Use light). Bottom: a hint chip, then a wide Change pill and a round `primary` Done tick. Change picks a new picture. Done keeps the framing.
- **Color sheet** (`ColorSheet`), a bottom sheet: a card of the picture's colors, a card of basic colors
  and a custom color card. Swatches sit four to a row. A swatch is a `Control` circle in three pieces with a `SplitGap` between them: primary at tone
  50 on top, secondary and tertiary at tone 80 below. Pieces that touch, or share a tone, read as a
  glitch. Draw nothing on top of a swatch. The chosen one shrinks inside a 3dp `primary` ring on
  `fastSpatialSpec`. Picture colors with nearly the same hue are shown once, since they'd make the
  same scheme. Near grays are left out, since they have no hue to build one from. Choosing the first
  picture color stores no color, so the theme follows its picture.
- The basic colors are 12 hues spread around the circle, not shades. A seed keeps only its hue, so
  brown would match orange and navy would match indigo. Add a basic color only where the hue circle
  has a gap.
- The custom card is a swatch in the first column and a hue slider across the other three. The track
  is a rainbow of the swatch's top color at each hue, so it shows what you'll get. It's cut around the
  thumb like Material's track. The slider follows whatever color is chosen. Letting go of it, or
  tapping its swatch, chooses that hue. A chosen color that isn't among the picture or basic colors
  shows here, e.g. a picture color after the picture changed.
  The swatch and track read the slider in the draw phase, so dragging doesn't recompose.
- **Home & drawer size** (`SizeGroup`) is the last group of Wallpaper & style, not a page of its own,
  since it's one preview and one slider. Right under the Icons switches, its preview shows a themed
  dock change at once. It applies to both modes, so it stays off the theme editor
  and its preview uses the mode the phone is in. A card holds a preview of the dock apps with their
  labels. The stepped slider sits below it, its track lined up with the card's edges. A short line on the track marks 100%, the default, in place of a
  reset button. The preview is laid out at the largest size and shrunk in `graphicsLayer`, so dragging
  doesn't relayout. It reuses the icons in memory. They're rendered again once, when the finger lifts.
- Add app searches its list from the bottom bar. Hidden apps doesn't, since it holds only a few
  apps and selection covers acting on many.
- **A page's main action sits in the bottom bar**, never as the last item of a list, so it's in
  reach however long the list is. `PageScaffold`'s `bottom` slot is that bar: a row with 12dp sides
  and 16dp top on a `BarBacking`, at `bottomGap()`. It floats over the page. It holds full-width `Control` high buttons, or Add app's search field.
  Pages put only the controls in it, never padding. Two buttons share the row equally. Each `BottomButton` has a leading icon. `Main` is `primaryContainer`, `Other` is
  outlined, `State` is a disabled `secondaryContainer` status. The bar slides away (`bottomShown`) while the page
  is full or has a selection. The settings have no FABs. A floating button over the list hid its last
  row, and a FAB menu hid Import behind a tap.
- A page that collects apps lists only the apps it holds. Add app opens `AddAppPage`, a picker of
  the apps it can still take. Each held app has a leading remove button.
- **Selecting.** Lists whose items share actions (Hidden apps, Themes) select like Android's own
  apps. A long press selects a row. Then taps add or drop rows, and back or the close button clears
  the selection. A row that has no tap of its own (Hidden apps) selects on a tap too. While
  selecting, the title says "N selected", the back arrow becomes a close button, and the title
  bar's actions act on the selection only, and show only then. A page-wide action without a selection
  is too easy to tap by mistake. Select all comes first among them. A control repeated from the rows,
  like Hidden apps' visibility toggle, lines up with the rows' controls below it. A chosen row turns
  `secondaryContainer` and its lead becomes a `primary` check in the lead's own shape
  (`SelectedMark`): a squircle for apps, `ThumbShape` for themes. Rows keep their other controls,
  except a leading remove button, which shrinks away while selecting. Build it with `Selection`, `rememberSelection` and `selectableRow`
  (`Selection.kt`), and pass the selection to `PageScaffold`.
- Themes' selection actions are Share (one zip of all the chosen themes), Archive (on the Themes
  shelf, not with the theme in use chosen) or Unarchive (on the Archived shelf) and Delete. Delete shows only when no chosen
  theme is in use. It deletes them all at once, with one Undo.
- `HiddenRow`: one segmented list row (`surfaceBright`, 16dp outer corners): the remove button, the
  app, then a `SlidingToggle` (Search only | Hidden) at the end, `MinTouch` high. The leading remove
  button is `onSurfaceVariant`, like the Dock page's. While selecting, the title bar holds the same toggle
  for the selected apps. Its pill shows only when all of them have that state. While selecting, a remove button before it shows them all in the drawer again.
- A photo preview moves under the finger and zooms with a pinch, up to 4x (`FramedImage`). It zooms
  around the fingers and never past the image's edges. There are no zoom or crop handles. Screen
  readers get the same as actions. Each image keeps its own `Framing` (position and zoom). A new
  image starts centered, without zoom.
  Nothing over a full-screen photo takes a tap. A ripple there doubled the GPU time of every drag
  frame.
- A new settings page is a `Page` enum entry with its parent and a case in `SettingsRoot`. Back
  returns to the page you came from. A page opened straight from home goes up to its parent.
- The main page leads with Wallpaper & style alone, then groups by what a setting changes: **Home & drawer**
  (dock, hidden apps, badges, orientation), **Search**, **Quick Settings**
  (the Stay awake tile). A one-off action that fits no group stands alone without a header: Set as
  default launcher at the top (only while it isn't). Backup & reset and About close the page. No catch-all "More" or "General" group, and
  no two rows with the same title.

**Feedback.** In settings, messages go through `LocalNotify` (a snackbar), not a toast. Toasts are
only for failures in `Actions.kt`, which runs outside Compose. (`Toast`)
- The snackbar (`NoticeHost`) is a dark pill in `inverseSurface`, only as wide as its text, with a
  check for something done or an error mark when `failed = true`. It goes away by itself. It may
  carry one `NoticeAction` (Undo after a delete, Use after an import) in `inversePrimary`. A
  snackbar with an action stays 10 seconds, one without stays 4. It sits at `bottomGap()`, or just above a page's bottom controls when
  they're wrapped in `SnackbarAnchor` (`PageScaffold`'s `bottom` and the framing page do this), so
  it never covers a button.

## Icons

- All icons live in the `Ic` object (`ui/Icons.kt`) as Material Symbols Rounded path data, weight
  400, 24dp. To add one, paste the symbol's path into `symbol()`. Don't add an icon library.
- `Ic.dock` is our own drawing, because Material's `dock` shows a charging stand. It is the
  `mobile_2` frame with three app squircles along the bottom, in the `addSquircle` curve.
- **Outlined by default, filled only for a chosen or on state.** `SlidingToggle` passes `chosen` to
  its content, so the option under the pill shows its `…Filled` icon. The private space padlock fills
  when locked.
- Brand marks are outlined too. GitHub and Google Play are Tabler Icons outlines, drawn with
  `line()` at a 2dp stroke. The Lawnicons logo is stroked without a fill.
- If a symbol's outlined style is still solid, pick an outlined sibling: `language` for the globe,
  `chat_bubble` for the WhatsApp bubble.
- Icon-only buttons need a content description. Decorative icons next to text get `null`.

## Motion

- The theme uses `MotionScheme.expressive()`. Take springs from `MaterialTheme.motionScheme` (the
  drawer uses `defaultSpatialSpec`) rather than writing timings by hand.
- **A sliding toggle's pill slides.** It moves to the chosen option on `defaultSpatialSpec`, drawn
  in `drawBehind` so only the draw phase runs per frame.
- **Home ↔ drawer is a sheet, not a crossfade.** The drawer is a solid `pageBackground` sheet that
  rises from under the search bar and moves 1:1 with the finger: a drag across the whole screen opens
  it. On release, a fling or passing halfway decides where it springs. Its top corners go from 28dp
  when closed to square as it reaches the top. Home doesn't fade: it lifts 40dp and shrinks 4% as the
  sheet covers it, under a flat black scrim that rises to 28%. Don't fade home or the drawer's
  contents: fading a layer of content shows the wallpaper through every icon and looks muddy. A flat
  single-color scrim is the only fade allowed (`LauncherRoot` in `MainActivity.kt`).
- The drawer's progress is read only inside `graphicsLayer` and draw lambdas, so following the finger
  never recomposes. Do the same for anything animated every frame. Closed, the sheet sits fully off
  screen so it can't catch touches meant for home.
- Swiping down on home pulls down the notification shade as soon as the swipe is known to be
  downward (past the touch slop). Android lets only the system drag the shade with the finger, so
  starting it early is as close as a launcher can get. A swipe that has moved the drawer at all never
  opens the shade.
- Tapping the home clock opens the clock app; tapping the date opens the calendar on today. Both grow
  out of the text, like apps from their icons.
- Only animate what people see. Record the real path on the phone before adding motion. The system
  owns the home gesture: over home it shrinks the launcher's window and fades it out within about
  150ms, then fades it back in with its own spring. Anything the launcher animates in that gap is
  invisible, so there it only makes sure the window comes back in the right state.
- Small things can overshoot: icons, menus, badge dots. Surfaces as big as the screen never do. A
  full-screen sheet that rises past its rest and drops back reads as a layout shift, not a spring.
- **The drawer lands with a stretch.** The sheet's spring stops where it reaches the top. Its speed
  there goes into the grid's overscroll stretch at the bottom edge, so the grid stretches up and
  relaxes, as any Android list does when a fling hits its end. Pixel's launcher does the same with
  its app list. The grid uses `DrawerState.overscroll` as its `overscrollEffect`.
- Going home with the drawer open closes it the way back does, with the same spring. The system takes
  over a swipe from the bottom gesture area: it cancels the launcher's touch, then takes window focus.
  The drawer closes on that, while the finger still moves, so it slides down inside the window the
  system shrinks. With the keyboard up, the gesture's touches go to the keyboard instead, and the
  drawer waits for the home intent. That intent only comes on release, as the window fades back in.
  Springing there showed a ghost drawer and keyboard, so that intent only snaps a drawer that is
  still open. The home key only sends that intent, so it snaps too.
- Known flash: after the home gesture with the keyboard up, the keyboard is still fading out as home
  fades in. It shows faintly over the dock for about 2 frames (40 ms). Hiding the keyboard in
  `MainActivity.onWindowFocusChanged` when focus goes removes it. But focus also goes for the icon
  long-press menu and the notification shade, and dropping the keyboard there looked bad. So the
  flash stays unless it starts to bother.
- Apps open with a clip reveal from their icon.
- **App icons squish when pressed.** The icon and its badge shrink to 90% on a fast spatial spring
  and spring back on release. Use `rememberSquish()` (`ui/Squish.kt`) as the indication on the
  icon, with `indication = null` on the clickable, so a drawer cell's label stays still. No ripple
  or grey overlay on icons.
- **A held icon lifts.** When a long-press opens an icon's menu, the icon springs up to 110% and
  stays there until the menu closes. Send `MenuInteraction.Open` and `Close` to the icon's
  interaction source. Many people turn touch feedback off, so a hold must show on screen as well as
  vibrate.
- Every hold that opens a menu gives the system's long-press haptic. `combinedClickable` does it for
  icons. Home's empty-space hold calls `performHapticFeedback(LongPress)` itself. There's no Haptics
  setting. Android skips the haptic when Touch feedback is off, so the system setting decides.
- Holding an app icon never opens the app when the finger lifts. Use `combinedClickable` with an
  `onLongClick`.
- **Home settles in.** Each time home comes back on screen, its layer springs from 94% to full size
  with `defaultSpatialSpec`, while the system shrinks the app away. Scale only, no fade.
- Menus spring out of where the arrow points: scale from 80% on `fastSpatialSpec`, fading in on
  `fastEffectsSpec`. They close the same way in reverse, on `fastEffectsSpec` only, so they don't
  bounce on the way out. `LauncherMenu` takes `open` and stays composed while it closes.
- Typing the first letter of a search crossfades the app grid into the results, which rise 24dp
  from the search bar. Clearing the search crossfades back. This happens on the opaque sheet, so
  the fade never shows wallpaper.
- Apps in the drawer grid glide to their new places with `animateItem` when an app is hidden,
  installed or removed.
- The launcher's own screens open with `startWithPlainSplash`, on a plain window in the page's color, not the
  splash screen with the launcher's icon that Android shows for app launches. Android draws that
  first window from resources, so it keeps the system tint.
- Settings pages crossfade over the window, which takes the page's color when an accent is chosen.
- **The page title travels into the bar.** At rest it's `displaySmall` under the bar. Scrolling
  shrinks it and slides it next to the back button, tied to the scroll offset, not a timer. It
  lands when its baseline meets the bar title's and stays there. Scrolling back reverses it. A page
  that can't scroll that far doesn't morph. Its title scrolls with the content, so a few pixels of
  scroll never flicker its size. It's
  one text drawn above the bar, moved in `graphicsLayer` only, so it costs no layout. An invisible
  copy keeps its space in the list. Never crossfade two titles: the system font's optical sizing
  makes a scaled title and a smaller one differ, so a swap pops.
- Rows that join or leave a list (Dock, Hidden apps) fade in or out with `animateItem`, and the
  rows around them glide to make room.
- **An added row shows where it landed.** After Add app returns, the list waits for the keyboard to
  close. Then it scrolls the new row to the middle, unless it's already in full view. The row glows
  `secondaryContainer`, holds for 2 seconds and fades back. The add flow calls `Arrivals.land`. The
  list page uses `rememberArrival` and `arrivalGlow` (`settings/Arrival.kt`). The glow is drawn in
  `drawBehind`.
- Reordering a list: other rows glide to their places with `animateItem`. The dragged row follows
  the finger exactly, grows 3% and gains a shadow.

- A destructive action that can't be undone asks in a bottom sheet, not a dialog (`ConfirmSheet`). It
  has a title, rows for what changes and what stays, then Cancel (outlined) and the action (filled
  `error`) side by side, `Control` high. It's a `PageSheet`, so they sit at `bottomGap()`. Reset settings puts back the dock,
  hidden apps, size, search and switches. Themes, permissions, Stay awake and launch history stay.
  An "Also delete themes" switch under the rows, off each time the sheet opens, deletes every theme
  and its pictures too, leaving one empty theme. The rows above it update to say so.
  Restore replaces settings and all themes. Stay awake stays. It then asks for the access the backup
  turned on.
- A destructive action that can be undone (deleting themes) happens at once, with Undo on the
  snackbar. Deleting several gives one snackbar ("3 themes deleted") whose Undo brings them all back.

## Orientation

The launcher and its settings stay upright by default ("Portrait only", on unless turned off), on
every device. Turned off, they follow auto-rotate like any app. Layouts must still work sideways.

## Writing

- Sentence case everywhere: "Hidden apps", "Set as default launcher".
- Short, plain labels. Buttons and menu items are verbs: "Add app", "Hide", "Turn off". Toggles keep
  one label (the thing they switch) and show whether it's on with their fill, and an outlined icon
  that fills in.
- Messages say what happened in a few words: "Backup saved", "Couldn't use that image",
  "That isn't a launcher backup". No "successfully", no error codes.
- Name things the way the system does (Quick Settings, Notification badges).

## Backup

Backups and shared themes are one zip format (`LauncherZip.kt`): `settings.json`, then
`themes/<id>/theme.json` and `themes/<id>/<place>.jpg` per theme (`homeLight`, `homeDark`,
`lockLight`, `lockDark`). The folder is the theme's own id. Ids never clash, since reading gives every
theme a new one. The zip streams the JPEGs as they are, with no base64 and no whole file in memory.
Reading caps the entry count and sizes, since the file can come from anyone. Pictures are stored
under new ids, with the same size rule as a picked photo. A JPEG that already fits is checked by a
small decode, then copied byte for byte, so restores never lose quality. Only a bigger one is shrunk
and saved again. A shrunk picture is exactly the size that fits, so the next restore copies it.
Colors aren't in the file. They're worked out again from the pictures.

`settings.json` is version 3, and any other version is "not a backup". A backup has four groups:
`home` (dock, hidden and search-only apps, badges, portrait only), `style` (size, themed dock and
drawer), `themes` (the active folder, shuffle) and `search` (engine, custom URL, `contacts`). A shared
theme's `settings.json` holds only the version. `theme.json` holds the name, archived, framing
(`{x, y, zoom}` per place) and each mode's chosen color (`light`, `dark`).

Reading is lenient inside a known version. A missing key keeps its default, and unknown keys and values
are ignored (an unknown engine is Google, an unknown shuffle is off). So older backups of the same
version always restore. Badges and contacts are saved as their toggles show them: on only with
access granted. Work profile apps keep their `#serial` suffix.

Restore needs the `home` and `search` groups. A shared theme gets "That's a theme file", pointing to
Import theme. The whole file is read first, then settings go back to their defaults and the backup
applies over them. Afterwards it asks for what the backup turned on: Android's contacts dialog, then
notification access. Import theme takes either kind and only adds themes. Stay awake, launch history
and permissions aren't part of a backup. Over adb, `just backup` and `just restore` move the same zip
through the app's external files folder, and never ask for permissions.

## Themes and wallpaper

A theme (`Theme.kt`) has a name, up to four pictures and, per mode, a color. Its pictures fill four places: Home and Lock, each Light and Dark. Home · Light is the
first picture and the others are optional. Lock · Light and Home · Dark fall back to Home · Light.
Lock · Dark falls back to Lock · Light when that has its own picture, and to Home · Dark otherwise. A
place that borrows a picture also borrows its framing. "Use home" or "Use light" drops a place's own
picture and framing. Color applies whoever set the wallpaper. Without our wallpaper
only a chosen color applies, since the picture's colors wouldn't match.

The themes are one JSON pref, plus the id of the one in use (`ThemeLibrary.kt`). There's always at
least one. Theme and picture ids come from one counter in `Prefs`. Pictures live in `filesDir/theme`
(`ThemePictures.kt`), named by id. They're stored as JPEG, shrunk only past what still covers the
screen at 2× zoom. Measure that by covering, not by the short side: a landscape photo is
limited by the screen's height. A picked photo is always saved again as JPEG, which drops its
location and other metadata. Edits save at once. Pictures no theme uses are pruned when Themes closes, except those of
a theme that can still be undone.

Shuffle (`Shuffler.kt`) listens for the screen turning off, only while it's on and two themes that
aren't archived have pictures. When a day has passed and home's wallpaper is still ours, it
moves to another theme. `Prefs.recentThemes` keeps the order themes were last shown in, by shuffle
or by hand. Shuffle picks at random from the least recently shown half of the other themes, and a
theme never shown counts as oldest (`nextTheme`). So a theme just shown waits at least half the
themes before it can return, while the order stays unpredictable. It holds a 30 second wake lock
while the wallpaper is set.

The launcher sets the theme in use as an ordinary still wallpaper (`Wallpaper.kt`). It sets the place
for the current mode on each screen, and swaps them when the mode changes. Each screen swaps only
while its wallpaper is still the one the launcher set. If another app sets a wallpaper, the launcher
leaves it alone until the user taps Set wallpaper, uses a theme or finishes framing, which claims both
screens. Using a theme sets the wallpaper at once, as home opens. Every other change made in settings
reaches the wallpaper only when settings stops. So a color change doesn't re-bake the picture on every
tap, and the system re-theme never runs while settings is on screen. A lock screen with no wallpaper id of its
own shares home's. When both screens show the same picture they're set in one call. Clock and bar
tones are measured for home only. Photos switch without a fade. The system then takes Material You
colors from the image itself, which works the same with every maker's theming.

A photo is set already framed: `Wallpaper` decodes it at screen size with its `Framing` and gives the
system that, with no crop hint. Android 13 fails to apply a crop hint that's a fraction of a pixel
narrower than the screen. It shows the phone's stock wallpaper instead, while the wallpaper id still
says ours. `ImageDecoder` also turns sideways camera photos upright and reads HEIC. The preview frames
the image with the same math, so what the user frames is what home shows. Test a change here with
everyday photos too: phone snapshots, old scans, sideways and HEIC files, tiny and 50 MP images.

## Checking UI work

- Install the dev build (`just install`, optimized like release) and look at the change on the
  phone. Debug builds are much slower and misjudge smoothness.
- Check light and dark mode, and an empty and a full state where there is one.
- Check nothing tappable is under 48dp and nothing has a sharp corner.
