# DESIGN.md

How the launcher looks and behaves, so new UI matches what's already built. Read this before
touching anything visible. When it doesn't cover a case, copy the nearest existing screen.

**These are defaults with reasons, not laws.** If following one makes the launcher harder to use or
understand, say so and propose a change instead of working around it or applying it blindly.

**Keep this file short.** It holds current rules and the values behind them. How a component works
belongs in its code, and history belongs in git. Replace a rule when it changes; don't append to it.
When an idea was tried and looked worse, add one line to [Tried and dropped](#tried-and-dropped).

The look is **Material 3 Expressive with Material You colors**: soft, rounded, flat surfaces on a
tinted page, with controls sized and placed for one-handed use. Material 3 is the guideline. Where a
side-by-side on the phone showed ours looking better, ours stays. Compare before and after
screenshots before a visible change toward M3. Where we differ on purpose:

| What | Material 3 | Ours |
|---|---|---|
| Long-press menu | Vertical menu | Split cards: with an arrow for an icon or the clock (`ItemMenu`), without one for home (`HomeMenu`) |
| Snackbar | Full-width bar, 4dp corners | Pill with a check or error mark |
| Text fields | 4dp corners | 16dp |
| Settings rows in dark mode | Darker than the page | Lighter than the page |
| Search bars | `surfaceContainerHigh` | `plateColors()` at rest, to suit the wallpaper; `raised` in a page-colored ring while in use |
| Bottom sheets | `surfaceContainerLow` | `pageBackground` |
| Notification dot | `error` red | `primary` |

## Principles

1. **Nothing has a sharp corner.** Surfaces, highlights, menu arrows and drag shadows are rounded.
2. **Thumb first.** Things people tap often sit near the bottom. Results grow upwards from the search
   bar, and the one Enter opens is nearest the thumb.
3. **Follow the system.** Colors come from the wallpaper palette and dark mode, never hard-coded
   (`HardcodedColor`). Settings the system has (haptics, animation scale) need no copy here.
4. **Calm surfaces.** Flat by default, told apart by color.
5. **Fast.** Values that change every frame are read while drawing, not during composition.
6. **For everyone.** Screen readers get what the eye gets. A control drawn by hand, or a row that acts
   as a switch or a choice, sets its role, state and name with `semantics`. A button that repeats on
  every row names its row ("Remove Chrome"). Anything dragged also moves by custom actions. Section
  headers are headings. Check with TalkBack.

## Color

Use the roles in `ui/theme/Roles.kt` and `MaterialTheme.colorScheme`. Lint (`RawColorRole`) rejects the
raw colors behind our roles, so one job can't drift to two colors. Where no role fits, use
`LocalTones`, never `android.R.color.system_*` in a component.

| Role | Used for |
|---|---|
| `pageBackground` | The page behind everything: drawer, settings pages, sheets. |
| `raised` | Anything sitting on the page: rows, a search bar in use, menu, results, floating controls. In dark mode it sits between the page and the plate tone, so both edges show. |
| `highlight` / `onHighlight` | Selected: the result Enter opens, a row being dragged, a row that was just added, the chosen button in a `ChoiceRow`. |
| `mainAction` / `onMainAction` | A page's wide main button. |
| `accent` / `onAccent` | Small marks only: toggles that are on, the slider, badges, a done check, Unlock. Never a large surface. |
| `plateColors()` | Every plate behind an icon or initial, themed app icons, the dock and every search bar at rest. Follows dark mode, never the wallpaper's brightness. On a highlighted row the plate steps to `raised`. |
| `onSurface` / `onSurfaceVariant` | Main text and icons / secondary ones: section headers, the search icon. |

The same element has the same color on every page.

- **Search bars** take `plateColors()` at rest, like the one on the wallpaper. In use (focused or
  holding text) they turn `raised` inside a 4dp `pageBackground` ring, so rows behind them never touch
  the bar. Typed text and the clear button are `onSurface`.
- **The home clock and date** follow the wallpaper, not dark mode. They're near-black or near-white
  from `LocalTones`, each with a tight three-shadow contour (`WallpaperText`). `Wallpaper.kt` picks the
  tone once for the clock and both bars' icons: the system's dark-text hint, then its dark-theme hint,
  then the mean luminance of the wallpaper's main colors. The 0.38 cut was tuned on real photos:
  sunflowers get dark text, a red shrine gets light.
- **Clock color** (Auto, Light, Dark) on Clock & date overrides that guess. Apps can't read the wallpaper's
  pixels, so no rule gets every picture right. It also sets the status bar icons, which share the
  clock's backdrop. The navigation bar keeps the guess. The choice stays when the wallpaper changes.
- **Never change or cover the wallpaper** to make the clock readable. Some pictures will read poorly,
  and that's accepted.

## Type

- Weights come from Material's type styles. Never set a `FontWeight` (`TextWeight`). For regular text
  where Material uses a label, pick a body style.
- Row and result text is `bodyLarge`. App labels are `bodyMedium`. `LauncherTheme` drops the letter
  spacing from both, so rows match the labels and names like "HDFC Bank App" fit. Section headers are
  `labelLarge` in `onSurfaceVariant`.
- An app label is one line. At 130% font or more, a name with a space can take two lines.
  A single long word ends in an ellipsis rather than breaking.
- Settings row titles wrap, so they stay readable at large font sizes. A page title is one line.
- The home clock is the one custom style. Don't add more.

## Sizes

Size anything tappable with a token from `ui/theme/Sizes.kt` (`LiteralTouchSize`). Add one if it's
missing.

| Token | Size | For |
|---|---|---|
| `MinTouch` | 48dp | Smallest anything tappable can be; `InlineIconButton`. |
| `Control` | 56dp | Buttons, toggles, menu rows, the search field. |
| `ControlLarge` | 64dp | Result rows and every row that holds an app. |
| `Icon` | 24dp | Icons. |
| `AppIcon` | 60dp | App icons in the dock and the drawer, the same in both so nothing jumps. |
| `RowLead` | 40dp | What leads a list row: app icons, a `Lead` plate, a contact's avatar. |

**Home & drawer size** (75–110%) scales home and the drawer through `Scaled`, never settings or menus.
Anything sized in pixels outside Compose must use the scaled size too.

Spacing that keeps coming up: one side gap, `PageSide` (12dp, `ui/Bars.kt`), for every list, group,
sheet, the drawer grid, search results and every bottom bar, the launcher's included; 16dp inside rows
and beside page titles, `SplitGap` (2dp) between joined pieces, `ListItemDefaults.SegmentedGap` between
settings rows, and `LeadGap` (12dp) between a row's lead and its text. A row's lead and the section
header share a 28dp keyline. The dock's icons stand over the drawer's columns. The drawer is roomy on
purpose: four columns, more only when each cell keeps 100dp.

## Shapes

| Shape | Where |
|---|---|
| Pill (`CircleShape`) | Controls: buttons, the search field, toggles, round icon buttons, badges. |
| `IconShape` (a squircle) | Things: app icons, `IconPlate`, `Lead`, contact photos and letters. To change it, change `addIconOutline`. |
| `splitShape(…)` | Pieces of a split row and home's menu: 16dp outside, 4dp where pieces meet. |
| `ListItemDefaults.segmentedShapes(i, n)` | Settings rows. |
| 16dp rounded rect | Text fields, the menu card, the shadow of a dragged row. |
| 32dp rounded rect | Highlight behind a drawer cell, so its curve runs alongside the icon's. |

Buttons pass `ButtonDefaults.shapes()` / `IconButtonDefaults.shapes()`, so they squish when pressed.

**Split button** ("split thingy" to the user): pieces joined by a 2dp gap, like a contact's result row
(contact | WhatsApp | Call). **A split is only for pieces that each do something.** A row whose label
does nothing is one card with its control inside.

## Elevation

Flat unless something floats over content that could be the same color. Heights are Material levels
from `Elevation`, never a literal dp: the menu is `Level2`, the snackbar `Level3`, a dragged row
`Level4`. The drawer sheet and buttons have none. A shadow follows the exact outline drawn, so join
extra parts like the menu's arrow into one path.

## Layout

- **Edge to edge.** Every screen draws behind the system bars and pads with insets. Call
  `WindowCompat.setDecorFitsSystemWindows(window, false)`. `Theme.Launcher` makes the bars transparent
  without a contrast scrim and lets content into the display cutout. Never call either
  `enableEdgeToEdge`. Both set bar colors in code, which Android 15 deprecated and Play flags.
  androidx.activity's also puts a scrim behind 3-button navigation (`EnableEdgeToEdge`).
- **One bottom edge.** Every control at the bottom, on every screen, sits on `bottomFloor()`
  (`ui/Bars.kt`): the higher of 12dp above the keyboard and the gap above the system bar, 40dp over
  the gesture bar for thumb reach or 12dp over 3-button navigation. It's read every frame, so bars
  ride the keyboard with no dip or pop. It holds still while the app is paused, so an opening app
  doesn't watch the screen slide down. `LauncherTheme` provides it. Never pad a bottom by hand with
  keyboard or system bar insets (`RawBottomInset`). A settings page uses `PageScaffold`'s `bottom`
  slot, and a sheet is a `PageSheet` (`RawBottomSheet`).
- **Lists end in a straight cut**, halfway down the bottom control: `barCut()` is the cut and
  `barTop()` is where the last row ends. A settings page uses `pageCut()`, which also covers one with no bar. The top is cut straight at the status bar.
  No fades or gradients over content.
- **System bar icons** follow what's behind them (`SystemBarIcons`).
- **Orientation.** Upright by default ("Portrait only"), but Android ignores that on wide screens, so
  layouts must work sideways.

## Home and the drawer

- Home holds the clock, the date, the dock and the search bar. The clock opens the clock app and the
  date opens the calendar: the system's, or the ones chosen on Clock & date. Swiping down opens the notification shade.
- Holding empty space on home opens `HomeMenu`: System settings, Launcher settings and Change
  wallpaper. Change wallpaper, likely the most used, sits nearest the finger, whichever side the menu
  opens on. Launcher settings also opens from Android's App info page.
  Screen readers can't hold empty space, so the clock offers the same entries as actions.
- `AppMenu` is an icon's long-press menu: App info nearest the finger, then one other entry. In the dock
  that's Edit dock, on a shortcut Remove shortcut, on any other app Hide app or Unhide app. The clock and the
  date share one `ClockMenu` below them both, with Clock settings alone. These menus hug their items and centre on the arrow.
- **A menu entry never changes anything itself**, so a stray tap can't make an app vanish. The entry
  opens the settings page, scrolled to the app, whose row glows, and the change is made there. All of them work this way. Never make one act directly.
- **Menus draw inside the launcher's window** (`WithMenus`, `ui/Menus.kt`), never in a `Popup`. A popup is
  a window of its own, and opening one costs several frames. It also takes focus from the search
  field. One menu shows at a time, and back, a touch outside or going home closes it.
- Hidden apps never show in the drawer grid. With Hidden apps in search on, search finds them, unmarked.
- Work apps mix into the drawer and search with Android's badge. Private space apps never mix in: they
  follow the `PrivateSpaceRow` at the drawer's end, and aren't loaded while it's locked.
- **A pinned shortcut is an app** to every screen. `App` is either an `InstalledApp` or a `Shortcut`,
  both in `AppRepository.all`, so the drawer, dock, search and pickers show it with no code of their
  own. What differs lives in the class, or in the `Art` that says how to draw its icon. Never add a
  second list for shortcuts.
- A shortcut shows its own picture. With Themed icons on that picture is redrawn in the theme's two
  colors (`inkOf`). A plain background becomes the plate, and so does a
  filled square behind a logo. The rule reads only the picture. Never add a list of apps or sites. A photo keeps its light and shade. Its app's
  icon (`App.owner`) sits in a notch as a badge and is that app's own live picture. It shows no
  notification dot. Its App info is for the app it came from. It can't be hidden, only removed, on the Shortcuts page. Hiding its app leaves it.
  A work shortcut is gone while work apps are paused, and gets its dock place back after.
- `PinShortcutActivity` asks before adding one, in an `ActionSheet`. The name can be changed there and nowhere
  else. Its icon sits left of the field, centred on the box. The field keeps its Name label, because without one
  it looks like a button. The name stays with the shortcut: Reset leaves it, backups skip it, and removing the shortcut drops it.
- **`AppIcon` is the only way to draw an app icon** (`RawAppIcon`), so every icon follows Themed icons by
  itself. The icon comes from the app's own resources, not the phone's icon theme, and follows dark
  mode when the app has a dark one. Themed icons is one switch, off by default. Without a monochrome
  layer an app uses its Lawnicons glyph, then its normal icon. No app gets special sizes. After a cold
  start the dock's icons load first, then the drawer's from the top. One that isn't drawn yet shows its
  empty plate, so names and search never wait for icons.
- Work apps keep Android's badge in both looks. Themed, its disc is the plate and its symbol the ink. The
  notch around any corner badge comes from `IconRenderer.Badge`, never from the screen drawing it.
- The notification dot is an `accent` dot in a notch at the icon's corner. No counts, no red. It follows
  Android's own dot setting for each app. Put clips
  and clicks in `iconModifier` so they never clip it.

## Search

- **Order from the top:** web search, contacts, apps, then a link or an answer nearest the thumb. Best
  matches sit lowest: results are a grid laid out from the bar up, so the best app is bottom-left,
  beside the bar. When the best contact is Enter's pick, contacts move below the apps. `topResult` picks the one result that's highlighted and that Enter opens: a link, a sum,
  then the best app, unless the best contact matched more strongly. With no other match, that's the
  web search.
- **Apps and contacts rank by match, then by use** in the last 100 launches (`rankApps`,
  `bestNameMatches`): the whole name, start of a word, initials, inside a word, the start of each word
  ("fu2" for Fu 2, "laudev" for Launcher Dev), then letters in order.
- **Contacts** match names, not numbers, and never from inside a word. Up to four show.
  Starred ones break ties. One that only matched by the start of each word never takes Enter from an app.
- Results are keyed items with `animateItem`, so tiles that stay slide to their new places as you type.
- **A contact row is always contact | WhatsApp | Message | Call**, in that order, and pieces that are off
  or missing drop out. Its buttons are our outlined glyphs in `onSurface` with no tile.
- **Sums show an answer.** Enter or a tap copies it, and the drawer stays open. Phone calculators can't
  take an expression, so nothing opens one.
- Actions lead with an `Ic` symbol in a `Lead`, not the icon of the app that handles them.
- `SearchField` has no placeholder: the icon says enough. Screen readers hear "Search".

## Settings

Reuse these before building anything new.

- `PageScaffold` / `ListPageScaffold`: every page's frame, with the collapsing title, the back button and
  an optional bottom bar. Pages never add their own scroll or title. A new page is a `Page` entry with
  its parent and a case in `SettingsRoot`.
- `Group(header) { row { … } }` gives each `NavRow`, `SwitchRow`, `RadioRow` or `SetupRow` its shape from its
  place. Never number rows by hand. `Section(header)` holds anything that isn't rows. `AppListPage`: apps in
  groups with search, for picking (`PickAppPage`) or switching (`HiddenPage`). `EditRow`: a row in an editable app list,
  with the remove button leading. `SetupRow`: asks Android for something, and gets a check badge on its
  lead once done.
- `ChoiceRow`: connected toggle buttons for two or three short choices, like Clock color. Longer or
  more choices are `RadioRow`s.
- `IconSwitch`: a sliding switch for two or three icon choices in a title bar, like the view on Hidden apps.
  A `highlight` circle slides behind the chosen icon on a `raised` pill. It has no ripple: the slide is
  the feedback.
- `BottomButton`: a page's main action, always in the bottom bar, never the last item of a list. There
  are no FABs.
- `PageSheet`: every bottom sheet. `ActionSheet`: a `note` under the title for what to know, rows for what
  to choose, then Cancel and the action side by side, like Back up settings. Never put the note in a card.
  Next to switches it looks tappable. `ConfirmSheet`: an `ActionSheet` with an `error` button, before a
  destructive action that can't be undone. It lists what changes and what stays. `notes` puts warnings
  first, like a backup from another phone.
- `LocalNotify`: messages, as a snackbar that never covers a button. Toasts are only for failures in
  `Actions.kt` (`Toast`). Where Android confirms by itself, like a copy, add nothing.

Rules:

- **Rows end in** a switch, a chevron, open-in-new (it leaves the launcher), copy, or nothing. Never a
  bare check, add or download icon. Dock rows end in a drag handle.
- **A row gets a description only when its title doesn't say what it does or why.** Never to list what's
  inside a page, sum up its state or warn. Keep it to a few words. A warning goes in a sheet, like Back up
  settings has. Version's number is the one exception.
- **Rows lead with** an `Ic` symbol in a `Lead`. A brand gets an outlined mark, like `Ic.whatsApp`.
- **The main page groups by what a setting changes:** Home & drawer, then Search. Set as default launcher
  stands at the top while it isn't. Backup & reset and About, two pages, close it as a pair with no
  header, set apart by 24dp. No "More" or "General" group, and no two rows with the same title. A
  destructive action asks first in a `ConfirmSheet`.
- A feature with several settings gets its own page, with its switch first. While it's off, the rows that
  need it stay in place, greyed out and keeping their state, so people can see what they'd get.
- **Grey out what can't be used now. Never make it come and go**, like Add app on a full dock. Only a step
  that's done goes away, like Set as default launcher.
- **Shortcuts** lists every pinned shortcut as an `EditRow` with Remove. It has no bottom button, since
  only other apps can add one. When empty, it says how.
- **Hidden apps** lists every app with a switch, on when hidden, in one A to Z list. Two
  icons in the title bar switch between that and hidden ones first, and the rows glide to their new places. The order holds still after a flip, so a
  row never moves from under the finger.
- Other pages that collect apps list only those they hold. Add app opens `PickAppPage`, the picker.
  Each row acts on its own: there's no multi-select. Its search ranks like the drawer's (`rankApps`),
  and results rise from the bar (`ListPageScaffold(fromBottom)`) with the best one lowest,
  highlighted. Enter picks it. A setting that holds one app uses the same picker. It leaves out the
  current choice and starts with System default once an app is chosen. The setting's row leads with the
  chosen app's icon.
- **Welcome** shows once, on a new install. It's a checklist of `SetupRow`s and Done.

## Icons

- All icons live in `Ic` (`ui/Icons.kt`): Material Symbols Rounded, weight 400, 24dp. Paste the path into
  `symbol()`. Don't add an icon library.
- Outlined by default, brand marks too. Filled only for a chosen or on state. If an outlined symbol still
  looks solid, pick an outlined sibling.
- Icons that point somewhere (`back`, `chevron`, `openInNew`) pass `autoMirror = true`, so they flip in
  right-to-left languages.
- Icon-only buttons need a content description. Icons next to text get `null`.

## Motion

- Take springs from `MaterialTheme.motionScheme`, or `LauncherMotion` outside composition. Don't write
  timings by hand.
- **Small things can overshoot** (icons, menus, dots). Surfaces as big as the screen never do.
- **Home ↔ drawer is a sheet, not a crossfade.** It follows the finger 1:1, and home shrinks behind it
  under a flat scrim. Never fade the sheet or home: the wallpaper shows through. On the opaque sheet,
  the app grid and the results fade through: one is gone before the other shows, and results rise as
  they come in. Never crossfade them, which draws both at once. The sheet's spring ends in the grid's
  overscroll stretch.
- **Going home** with the drawer open closes it on losing window focus, while the finger still moves. The
  home intent arrives later, so it only snaps a drawer that's still open.
- **Icons** squish to 90% when pressed (`rememberSquish`), with no ripple. A held icon lifts to 110% until
  its menu closes, because many people turn haptics off. Apps open with a clip reveal from the icon
  (`rememberLaunchSource`, on the icon itself). Enter opens the best app from its highlighted tile
  (`EnterTile`).
- A hold uses `combinedClickable` with `onLongClick`, which gives the system haptic and never opens the
  app on release. Home's empty space has nothing to tap, so it uses `detectTapGestures` and asks for the
  same haptic itself.
- Menus spring out of their arrow, or from the finger's side on home, and close without a bounce.
- Rows and apps that join, leave or move use `animateItem` with the default spatial spring. The fast
  one overshoots, so search results bounced on every keystroke. The row that a menu entry
  leads to glows (`settings/Arrival.kt`).
- The launcher's own screens open with `startWithPlainSplash`, so no splash icon shows.
- Only animate what people see. During the home gesture the system fades the launcher out within about
  150 ms, then back in. Anything animated in between is invisible. Record the real path on the phone
  before adding motion.

## Writing

- Sentence case: "Hidden apps", "Set as default launcher".
- Short, plain labels. Buttons and menu items are verbs: "Add app", "Unhide app". A toggle keeps one label.
- Messages say what happened in a few words: "Settings reset". No "successfully", no error codes.
- Name things the way the system does (Quick Settings, Notification badges).

## Stored settings

- A backup is one JSON file, saved only when the user asks. There's no Google account backup or device
  transfer, for privacy: it's always clear when a copy is made and where it is.
- Each setting is declared once in `Prefs.kt`. Marking it `.setting()` puts it in backups and in Reset
  settings. Launch history is in both too. Only permissions stay out, and Restore asks for them again.
- **A backup holds everything, even what may not suit another phone.** The restore sheet says so
  instead: which phone it came from when that's another one, and how many apps are missing.
- Most used apps and Most used contacts are in it by default, and the backup sheet can leave each one out.
  Restoring keeps this phone's own when the file has none.
- Old backups must keep opening. `PrefsTest` pins one. Raise `VERSION` only when an old file would be
  misread, and convert the old one. A missing or bad value goes back to its default.
- Missing apps stay in the dock and hidden lists, so they return once installed. They give up their dock
  place when a new app needs it. Change the dock through `AppRepository.dock`.

## Tried and dropped

Don't bring these back without a new reason.

| Idea | Why not |
|---|---|
| Contrast or scrims baked onto the wallpaper | Looked worse than a clock that's sometimes hard to read. |
| One wide soft shadow behind the clock | Too thin to define digits over pale photos. |
| Light clock unless dark is hinted, or the reverse | White on bright yellow photos, black on mid-tone ones. |
| `primary90` or `secondary80` plates | Glowed on vivid photos; too grey on the drawer. |
| `secondaryFixedDim` as `highlight`, a `primary` main button in dark | Too heavy; glared. |
| The clock drawn outside an offscreen layer | Its glyphs were cached per scale, costing 1.4 MB. |
| Fades at list edges | Nothing else fades, so they looked out of place. |
| The drawer in a rounded card, or the search bar in a tinted tray | Boxed the page in. |
| A shadow on the search bar | Too heavy at 6dp and wrong even at 1dp; the top edge stays bare. |
| A tinted or grey search bar in use | `tertiaryContainer` brought in a new hue; greys looked disabled. |
| FABs in settings | Hid the last row. |
| Icon menu entries that hide or remove right away | Rare, and easy to hit by accident. |
| Launcher settings in search results, as one row or one per setting | Home's long-press menu already opens them. |
| A placeholder in the search bar | Noise. |
| Contact buttons with the phone and messaging apps' own icons | Often solid, so they clash with our outlined glyphs. |
| Springing the drawer shut on the home intent | It arrives as the window fades back in, so it showed a ghost drawer and keyboard. |
| The `checked` variant of list items | Tints the whole row. |
| Editable rows from `SegmentedListItem` | Its padding made them taller and inset further. |
| Hiding the keyboard when focus goes, to stop its 40 ms flash after the home gesture | It also dropped the keyboard behind the shade. |
| A switch to use the phone's icon theme | Our own style already sets the look. |

## Checking UI work

- Look at the change on the dev build (`just install`). Debug builds misjudge smoothness.
- Check light and dark, an empty and a full state, and a large font size.
- Walk changed controls with TalkBack.
