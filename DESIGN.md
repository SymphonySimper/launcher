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
| Settings rows in dark mode | Darker than the page | Lighter than the page (`surfaceBright`, one step calmer, see below) |
| Launcher search bar | `surfaceContainerHigh` | The plate colors (`plateColors`), to suit the wallpaper |
| Bottom sheets | `surfaceContainerLow` | `pageBackground` |
| One-of-two choices | Connected button group | `SlidingToggle` |
| Notification dot | `error` red | `primary` |

## Principles

1. **Nothing has a sharp corner.** Every surface, button, highlight, menu arrow and drag shadow is
   rounded. If a shape has a point, round it (`SharpShape`).
2. **Thumb first.** Things people tap often sit near the bottom. Search results grow upwards from
   the search bar, floating bottom controls are lifted above the gesture bar, and the result that
   Enter would open is the one nearest the thumb.
3. **Follow the system.** Colors come from the phone's wallpaper palette and dark mode. Never
   hard-code a UI color (`HardcodedColor`).
4. **Calm surfaces.** Flat by default. Shadows only where something floats over content that could
   be the same color as it.
5. **Fast.** Opening the drawer, dragging and launching must stay smooth. Animated values are read
   while drawing, not during composition.

## Color

Use `MaterialTheme.colorScheme` roles only. `ui/theme/Theme.kt` sets them up from the system's
dynamic colors. Where a role doesn't fit, use `LocalTones`, never `android.R.color.system_*` in a
component.
The roles have fixed jobs. `accent`, `highlight`, `raised` and `plateColors()` live in `ui/theme/Roles.kt`, and lint (`RawColorRole`) rejects the raw Material colors behind them anywhere else, so one job can't drift to two colors:

| Role | Used for |
|---|---|
| `pageBackground` (extension in `Theme.kt`) | The page behind everything: drawer, settings pages. Tinted in light (`surfaceContainer`), `surfaceContainerLowest` in dark: the deepest black that rows and plates still stand out from. |
| `raised` (`surfaceBright`) | Anything sitting on the page: list rows, the settings search bar, menu cards, result segments, floating controls. Used as `raised`, which in dark mode is `surfaceContainerHigh`: the stock tone glared at night, and the icon plates on rows read better on the calmer one. |
| `highlight` / `onHighlight` (`secondaryContainer` in dark, `secondaryFixedDim` / `onSecondaryFixed` in light) | Selected or highlighted: the result Enter will open, the row being dragged. Also every plate (`plateColors`): `Lead`s, contact initials, themed app icons and the launcher search bar. Light mode takes the deeper fixed tone because `secondaryContainer` was barely 1.1:1 against the page. |
| `mainAction` / `onMainAction` | A page's wide main button (`BottomButton`): `primary` in light, `primaryContainer` in dark, where a wide `primary` bar glared. |
| `accent` / `onAccent` (`primary`) | Toggles that are on, selection ticks and badges. The single main action on a screen (Welcome's Done) or a done mark (the check on a done setup row). Use sparingly. |
| `onSurface` | Main text and icons. |
| `onSurfaceVariant` | Secondary text and icons: section headers, unselected toggles, the search icon. |
| `surfaceContainerHighest` | The track of a sliding toggle (`SlidingToggle`), so it shows on both the page and a row. |

**Exception: the launcher's search bar** (home and drawer, `SearchField` in `MainActivity.kt`) is
the plate colors (`plateColors`), so it matches the dock's themed icons in both modes.
It sits straight on the wallpaper, where `surfaceBright` vanishes on a white image. Home provides `LocalOnWallpaper`, and in light mode on a wallpaper with `HINT_SUPPORTS_DARK_THEME` the dock and closed search bar take `darkPlate` / `onDarkPlate` (`accent2_700` / `accent2_100` from `LocalTones`), so pale plates don't glare on a dark photo. The colors
follow Material You, so they suit any photo. As the drawer opens it fades to `raised`, with the
sheet's progress, so on the search page the highlighted result is the only tinted thing and it's
clear what Enter opens. Search bars on settings pages stay
on the default colors.

**Exception: the home clock and date** sit straight on the wallpaper, so their color follows the
wallpaper, not dark mode. A dark photo in light mode would otherwise hide them. They're
`neutral10` (dark) or `neutral99` (light) from `LocalTones`, and always shielded: light text gets two `scrim` shadows (a soft wide one and a tight one), dark text a `neutral99` halo. The clock sits in an offscreen layer.
Drawn straight, its glyphs are kept once per scale while home moves, which cost 1.4 MB.

One rule picks the clock's look and both bars' icons (`Wallpaper.kt`). Android hides the
wallpaper's pixels, so the system's `HINT_SUPPORTS_DARK_THEME` picks the tone: light text when it's
set, dark text otherwise (`WallpaperText`). `HINT_SUPPORTS_DARK_TEXT` was tried first, but it rarely
fires, which left white clocks on pale photos; mid and dark photos all carry the dark-theme hint. Before the colors arrive, the tone
follows dark mode.

Never change or cover the wallpaper for this: no baked contrast, no scrims. Both were tried and
looked worse. Some pictures will read poorly, and that's accepted.

`ColorScheme.isDark` tells you which mode you're in. The app has no hard-coded colors.

## Type

- Weights come from Material's type scale: titles and labels are medium (500), body text is
  regular. Never set a `FontWeight` (`TextWeight`). For regular text where Material uses a label,
  pick a body style instead.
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
| `RowLead` | 40dp | What leads a list row: app icons in settings rows, a row's `Lead` plate, a contact's avatar. |

These sizes are before the user's **Home & drawer size** (75–110%, `Prefs.layoutScale`). `Scaled` in
`Theme.kt` multiplies the density under home and the drawer only. Settings stays at the system size.
Anything sized in pixels outside Compose must use the scaled size too, like the icon renders in
`AppRepository`.

The drawer is roomy, matched to Lawnchair's: 60dp icons, a 10dp gap to the label, 12dp padding above
the icon and 8dp below the label in each cell, and 12dp between rows (about 124dp a row). A highlighted
cell has 32dp corners, about the icon's squircle corner plus the 12dp above it, so the two curves run
alongside. Labels keep 8dp clear of each side (`AppLabel`), so a long name ends before the corners, with 24dp above the first row. It has four
columns, or more on wide screens, where each cell gets at least 100dp.

Spacing that keeps coming up: 12dp side padding for lists and groups, 16dp padding inside rows,
`SplitGap` (2dp) between joined pieces, `ListItemDefaults.SegmentedGap` between settings rows.

## Shapes

| Shape | Where | Defined in |
|---|---|---|
| Pill (`CircleShape`) | Buttons, the search field, button groups, toggles, round icon buttons. | Compose |
| `splitShape(top, bottom, start, end)` | Pieces of a group of rows or a split row: 24dp outer corners, 4dp where pieces meet. Menus and search results. | `ui/Common.kt` |
| `ListItemDefaults.segmentedShapes(i, n)` | Settings list rows: round at the ends of a group, tighter in the middle. | Material 3 |
| `IconShape` (a squircle) | Everything that stands for a thing: app icons and their themed plate, `IconPlate` and `Lead`, contact avatars, `SelectedMark`. See the icon shape rule below. | `ui/Icons.kt` |
| 20dp rounded rect | Highlight behind an app cell in the drawer. | `ui/Drawer.kt` |
| 28dp top corners → 0 | The drawer sheet while it moves; square once fully open. Clipped in `graphicsLayer`. | `MainActivity.kt` |
| 16dp rounded rect | Text fields, the shadow of a dragged row. | |

**Plate rule.** Every plate behind an icon or initial takes its colors from `plateColors()` in `Roles.kt`, so a color change happens in one place. Draw new plates with `IconPlate`, never a color of their own.

**Icon shape rule.** Squircles are things, pills are controls. Anything that stands for an app, a
contact or a setting sits in `IconShape`: app icons (the mask in `IconRenderer` uses the same
`addIconOutline`), themed icon plates, `IconPlate` and `Lead` behind a symbol, contact photos and
letters, and the check that replaces a chosen lead. Buttons, toggles, the search field and badges
stay round. Reuse `IconShape` and `IconPlate` for anything new of the same kind, never a
`CircleShape` or a fresh squircle. To change the icon shape, change `addIconOutline` and the whole
launcher follows.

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
  Used for Search only | Hidden on each Hidden apps row. One toggle style everywhere: don't add a tonal one.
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
| Long-press menu (M3 menu) | `Level2`, 3dp |
| Snackbar pill | `Level3`, 6dp, as M3's snackbar |
| A row being dragged (M3 dragged list item) | `Level4`, 8dp, animated in with the lift |

Icon buttons and bottom buttons are flat, as in Material 3.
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
- **Contacts match names only, not numbers.** Someone who knows a number rarely needs the name for
  it, and caller ID already names saved numbers (`ContactIndex` in `Contacts.kt`).
- **Contact rows lead with the contact's photo** in `IconShape`, like app icons. Contacts
  without a photo keep the first letter on an `IconPlate`. Photos load only for
  shown results, and the last 16 stay cached so frequent ones appear at once (`ContactAvatar`).
- **Contacts rank by match, then by use.** Up to four show. Among equal matches, the contact opened,
  called, messaged or WhatsApp'd most in the last 100 from the launcher comes first. Starred
  contacts come next, then the alphabet. Counts are keyed by lookup key and stay off the backup,
  since keys don't carry over to another phone. Apps and contacts share one ranking
  (`bestNameMatches` in `Search.kt`) and one use history (`Prefs.RecentUses`).
- **Settings are found by name.** From two letters, a query that starts a word or matches the
  initials of any setting's name ("badges", "portrait") shows one Launcher settings row. It opens
  the main settings page, never a single setting. It's the least likely result, so it sits at the top and Enter never opens it. The settings are few, so one row is clearer than
  a row per setting. The names are in `SettingNames` (`settings/Searchable.kt`), and a new setting
  adds its name there. The row has the tune icon in a `Lead`.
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
- **Status and navigation bar icons** follow what's behind them, through `SystemBarIcons()`
  (`ui/SystemBars.kt`). On home they take the clock's tone (see [Color](#color)). There's no scrim
  behind them. Once the
  drawer sheet reaches a bar, its icons follow dark mode again (`HomeBarIcons` in `MainActivity.kt`).
- **The navigation bar is always transparent**, 3-button navigation included. Call
  `WindowCompat.enableEdgeToEdge(window)`, not androidx.activity's `enableEdgeToEdge()`. That one
  asks Android for a scrim behind the buttons, and asks again on every configuration change.
  (`ActivityEdgeToEdge`)

## Components

Reuse these before building anything new.

**Shared (`ui/`)**
- `SearchField` (`Common.kt`): pill search bar, `Control` high, search icon always, so text never shifts
  as you type. A clear button shows once there is text.
- `LauncherMenu` + `MenuEntry` (`Common.kt`): long-press menu. Each entry is its own `splitShape`
  card with a 2dp gap. With `arrow = true` it points at the item it belongs to. It springs out of
  the arrow. Entries run from the far end to the item, and the order flips when the menu opens
  below it, so the last entry always sits next to the finger. Put the most used entry last. An
  entry that can't act right now stays in place, disabled (`onSurface` at 38%), so the menu keeps
  its shape and shows the action exists. Home's
  menu (long-press empty space) is System settings, then Launcher settings. An app icon's last entry is App info. On the dock the menu is Edit dock then
  App info (Edit dock opens settings on the Dock page). In the drawer and in search results it's
  Hide, Search only, App info. Hide takes the app out of the drawer and search. Search only keeps it
  in search. For an app that's already search only, that entry is Show in drawer. The strongest
  action sits furthest from the finger. The words match the Hidden apps page.
- `AppIcon` (`Common.kt`): an app icon. On home and in the drawer (`badge = true`) apps with
  notifications get a `primary` dot at the top-end corner, with a thin notch cut into the icon around
  it instead of an outline, so it reads on any background. The dot stays inside the icon's bounds.
  Put clips and clicks in `iconModifier` so they never clip the dot. No counts, no red.
  The dot and its notch pop in on `fastSpatialSpec` and shrink away on `fastEffectsSpec`.
  It's the only way to draw an app icon (`RawAppIcon` flags `App.icon` anywhere else), so every
  icon we draw (home, drawer, search, the dock, hidden apps and app picker pages, the size preview)
  follows the Themed icons switch by itself. Callers never pass it. When it's on, it shows the app's
  monochrome layer in `plateColors()`, the same as every `Lead`. Pixel's accent 1 turned loud on vivid wallpapers once the search
  bar shared it, and its near-black dark plate glared on settings pages. On a highlighted cell the
  plate steps to `surfaceBright`, like a `Lead`, so it never melts into the highlight (`highlight`).
  Apps without one use their Lawnicons glyph when Lawnicons is installed, and keep their normal
  icon otherwise. Installing or removing Lawnicons is the switch. One switch, Themed icons, covers every app icon we draw, and it's off by default. Only the icons that are shown themed are loaded themed. When
  Lawnicons changes, the new glyphs replace the old ones in place, so nothing flashes.
  Themed glyphs and legacy icons are centred and scaled so their longer side spans 60% and 66% of
  the icon, since their padding varies. Adaptive icons stay as shipped, like on Pixel, and so does
  artwork that runs off its canvas. No app gets special sizes.
  Icons come from the app's own resources, the icon its developer shipped. Phone icon themes
  (Samsung's at least) only change what `LauncherApps` returns, so they can't wrap or recolor
  them. There's no switch to use the phone's theme: our own style already sets the look.
- `rememberLaunchSource()` (`Common.kt`): put its modifier on the icon itself, so the app opens with
  a clip reveal from that icon.
- **Profiles.** Work apps mix into the drawer and search, with the badge Android gives them. The
  badge sits in a notch cut into the icon, like the notification dot, and without Android's shadow.
  Private space apps never mix in. The drawer ends with a `PrivateSpaceRow` (lock icon, "Private
  space", then "Unlock" or "Lock" in `primary`), and its apps follow it while it's unlocked. While
  it's locked its apps aren't loaded, so they're in neither the drawer nor search.
- Split rows (`Segment`, `IconSegment` in `Drawer.kt`): result rows. Actions lead with an `Ic`
  symbol, not the app that handles them, in a `Lead` (`highlight` follows the row): `Ic.travelExplore` for web search, `Ic.openInNew` for a link, phone and message glyphs on contacts. Only WhatsApp, a brand
  action, shows its app glyph, with an `Ic` fallback if it isn't installed.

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
- A row about a brand leads with an outlined mark of that brand in its `Lead`. WhatsApp uses
  its app's monochrome layer (`Lead(pkg, fallback)` in `Common.kt`), since that's already a line
  drawing. An app without a monochrome layer gets the fallback glyph. A row about an action, like
  Message or Call, leads with our outlined symbol.
- Settings that only matter inside one feature get their own page behind a `NavRow`, with the
  feature's switch first.
- A row gets a description only when its title alone doesn't say what it does or why, like
  Lawnicons or the welcome checklist. No descriptions that list what's inside a page or sum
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
- A row that asks Android for something (`SetupRow`, the welcome checklist) is not a `NavRow`. It has a one-line description and nothing
  at the end, like Android's own rows that open a dialog, and the whole row adds it. Once it's
  added, the row stops being tappable and its lead gets a check badge (`BadgeLead`). The lead keeps
  its icon, so a done row still says what it is. Rows never end in a bare check, add or download
  icon: the end is only for a switch, a chevron, open-in-new or copy.
- **Welcome** (`WelcomePage`): shows once, the first time home opens on a new install. It's a
  checklist of `SetupRow`s (default launcher, contacts, badges). Done is the page's one `primary` button, full width in the bottom bar. Done or
  back closes it. Android brings up the
  new home app as soon as it gets the role, so home reopens the welcome page once after that.
  System screens open in the page's own task, so back returns to it.
- `Lead` (`Common.kt`): an `IconPlate` in `secondaryContainer` behind a row's icon. With
  `highlight = true` the plate is `surfaceBright` instead, so it still shows on a highlighted
  `secondaryContainer` row. `BadgeLead` adds a small
  badge at its bottom corner, ringed in the row colour: a filled `primary` check for something done or
  installed.
- `MonoSwitch`: a Material switch with a check icon in the thumb when on. Rows use plain `onClick`,
  because the "checked" list item tints the whole row.
- **Style** (`StylePage`) holds what changes how home and the drawer look: **Icons** (Themed icons
  and Lawnicons), then **Home & drawer size** with its slider right on the page. It opens from the
  Home & drawer group.
- The Lawnicons row ends the Icons group, since it only changes themed icons. Its lead is the Lawnicons logo, filled to match the other leads, with the check
  badge while Lawnicons is installed. Its description is "For apps without a themed icon". It opens
  Lawnicons (to request missing icons) when installed and its Play listing when not. Both leave the
  launcher, so it ends in open-in-new.
- **Home & drawer size** (`SizeGroup`) is the last group of Style, not a page of its own,
  since it's one preview and one slider. Right under the Icons group, its preview shows a themed
  icons change at once. Its preview uses the mode the phone is in. A card holds a preview of the dock apps with their
  labels. The stepped slider sits below it, its track lined up with the card's edges. A short line on the track marks 100%, the default, in place of a
  reset button. The preview is laid out at the largest size and shrunk in `graphicsLayer`, so dragging
  doesn't relayout. It reuses the icons in memory. They're rendered again once, when the finger lifts.
- Add app searches its list from the bottom bar. Hidden apps doesn't, since it holds only a few
  apps and selection covers acting on many.
- **A page's main action sits in the bottom bar**, never as the last item of a list, so it's in
  reach however long the list is. `PageScaffold`'s `bottom` slot is that bar: a row with 12dp sides
  and 16dp top on a `BarBacking`, at `bottomGap()`. It floats over the page. It holds full-width `Control` high buttons, or Add app's search field.
  Pages put only the controls in it, never padding. A `BottomButton` is a filled `mainAction` button with a
  leading icon. In light it matches the toggles that are on; in dark it steps to the calmer container tone, since a wide bar carries more color than a toggle. The bar slides away (`bottomShown`) while the page
  is full or has a selection. The settings have no FABs. A floating button over the list hid its last
  row.
- A page that collects apps lists only the apps it holds. Add app opens `AddAppPage`, a picker of
  the apps it can still take. Each held app has a leading remove button.
- **Selecting.** Lists whose items share actions (Hidden apps) select like Android's own
  apps. A long press selects a row. Then taps add or drop rows, and back or the close button clears
  the selection. A row that has no tap of its own (Hidden apps) selects on a tap too. While
  selecting, the title says "N selected", the back arrow becomes a close button, and the title
  bar's actions act on the selection only, and show only then. A page-wide action without a selection
  is too easy to tap by mistake. Select all comes first among them. A control repeated from the rows,
  like Hidden apps' visibility toggle, lines up with the rows' controls below it. A chosen row turns
  `secondaryContainer` and its lead becomes a `primary` check in the lead's own shape
  (`SelectedMark`, in `IconShape`). Rows keep their other controls,
  except a leading remove button, which shrinks away while selecting. Build it with `Selection`, `rememberSelection` and `selectableRow`
  (`Selection.kt`), and pass the selection to `PageScaffold`.
- `HiddenRow`: one segmented list row (`surfaceBright`, 16dp outer corners): the remove button, the
  app, then a `SlidingToggle` (Search only | Hidden) at the end, `MinTouch` high. The leading remove
  button is `onSurfaceVariant`, like the Dock page's. While selecting, the title bar holds the same toggle
  for the selected apps. Its pill shows only when all of them have that state. While selecting, a remove button before it shows them all in the drawer again.
- A new settings page is a `Page` enum entry with its parent and a case in `SettingsRoot`. Back
  returns to the page you came from. A page opened straight from home goes up to its parent.
- The main page groups by what a setting changes: **Home & drawer**
  (dock, hidden apps, style, badges, orientation), **Search**. A one-off action that fits no group stands alone without a header: Set as
  default launcher at the top (only while it isn't). Backup & reset and About close the page. No catch-all "More" or "General" group, and
  no two rows with the same title.

**Feedback.** In settings, messages go through `LocalNotify` (a snackbar), not a toast. Toasts are
only for failures in `Actions.kt`, which runs outside Compose. (`Toast`)
- The snackbar (`NoticeHost`) is a dark pill in `inverseSurface`, only as wide as its text, with a
  check for something done or an error mark when `failed = true`. It goes away by itself after 4 seconds. It sits at `bottomGap()`, or just above a page's bottom controls when
  they're wrapped in `SnackbarAnchor` (`PageScaffold`'s `bottom` does this), so
  it never covers a button.

## Icons

- All icons live in the `Ic` object (`ui/Icons.kt`) as Material Symbols Rounded path data, weight
  400, 24dp. To add one, paste the symbol's path into `symbol()`. Don't add an icon library.
- `Ic.dock` is our own drawing, because Material's `dock` shows a charging stand. It is the
  `mobile_2` frame with three app squircles along the bottom, in the `addIconOutline` curve.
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
  hidden apps, size, search and switches. Permissions and launch history stay.
  Restore replaces all settings. Permissions and launch history stay. It then asks for the access the backup
  turned on.

## Orientation

The launcher and its settings stay upright by default ("Portrait only", on unless turned off), on
every device. Turned off, they follow auto-rotate like any app. Layouts must still work sideways.

## Writing

- Sentence case everywhere: "Hidden apps", "Set as default launcher".
- Short, plain labels. Buttons and menu items are verbs: "Add app", "Hide", "Turn off". Toggles keep
  one label (the thing they switch) and show whether it's on with their fill, and an outlined icon
  that fills in.
- Messages say what happened in a few words: "Backup saved", "That isn't a launcher backup". No "successfully", no error codes.
- Name things the way the system does (Quick Settings, Notification badges).

## Backup

A backup is one plain JSON file of settings (`Backup.kt`, `Prefs.toJson`). It's `version` 4, and
any other version, or none, is "not a backup". Old files are rejected, never converted: when the
format changes, the version goes up. It has three groups: `home` (dock, hidden and search-only apps,
badges, portrait only), `style` (size, themed icons) and `search` (engine, custom URL, `contacts`).

Inside the version, a missing key keeps its default, and unknown keys and values are ignored (an unknown engine is
Google). Badges and contacts are saved as their toggles show them: on only with access granted. Work
profile apps keep their `#serial` suffix.

Restore needs the version and the `home` and `search` groups, and reads at most 1 MB, since the file can come from
anyone. The whole file is read first, then settings go back to their defaults and the backup applies
over them. Afterwards it asks for what the backup turned on: Android's contacts dialog, then
notification access. Launch history and permissions aren't part of a backup. Over adb,
`just backup` and `just restore` move the same file through the app's external files folder, and
never ask for permissions.

## Checking UI work

- Install the dev build (`just install`, optimized like release) and look at the change on the
  phone. Debug builds are much slower and misjudge smoothness.
- Check light and dark mode, and an empty and a full state where there is one.
- Check nothing tappable is under 48dp and nothing has a sharp corner.
