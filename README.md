<p align="center">
  <img src=".github/logo.svg" width="112" alt="">
</p>

<h1 align="center">Launcher</h1>

<p align="center">
  A small, fast Android home screen where search is how you open things.<br>
  Material 3 Expressive, Material You colors, built for one hand.
</p>

<p align="center">
  <img src=".github/store/screenshots/1-home.png" width="200" alt="Home screen">
  <img src=".github/store/screenshots/2-search.png" width="200" alt="Search">
  <img src=".github/store/screenshots/3-drawer.png" width="200" alt="App drawer">
</p>

## Features

- **Search first.** One search bar finds apps, contacts and the web, and does quick sums. Enter
  opens the best match.
- **Contacts** with call and message buttons, the ones you use most first.
- **Pick a search engine** for web searches, or set your own.
- **A quiet home screen.** A clock, the date and a dock of up to four apps.
- **App drawer.** Swipe up anywhere to open it.
- **Notification dots** on apps with notifications.
- **Themed icons,** Pixel style. [Lawnicons](https://github.com/LawnchairLauncher/lawnicons) fills in
  apps that have none.
- **Work profile and private space** apps in the drawer.
- **Hidden apps**, kept out of the drawer and, if you like, out of search.
- **Stay awake,** a Quick Settings tile that keeps the screen on.
- **Themes.** Home and lock screen wallpapers with matching colors, for light and dark. Shuffle them
  every hour or every day, and share them as a file.
- **One size slider** for home and the drawer.
- **Back up and restore** settings and themes to one file.
- **No internet access,** so no tracking and no ads.

Needs Android 13 or newer.

## Won't be added

These are left out on purpose, to keep the launcher fast, light and simple:

- Widgets
- App icons or shortcuts on the home screen, beyond the dock
- Folders
- More than one home page
- Icon packs (Lawnicons can fill in themed icons for apps that have none)
- A news feed or a Google Discover page
- App shortcuts, in the long-press menu or in search
- Notification counts on icons

## Install

<a href="https://play.google.com/store/apps/details?id=com.symphonysimper.launcher"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="80" alt="Get it on Google Play"></a>

Launcher is in closed testing on [Google Play](https://play.google.com/store/apps/details?id=com.symphonysimper.launcher)
for now, so its page opens only for testers.

Or download the APK from the [latest release](https://github.com/SymphonySimper/launcher/releases/latest),
install it, then choose Launcher as your home app. Each release installs over the last one.

Google Play and GitHub builds are signed with different keys, so one can't install over the other.
To switch, use Back up to a file in the launcher's settings, uninstall it, install the other build,
then use Restore from a file.

To build it yourself, see [CONTRIBUTING.md](CONTRIBUTING.md).

## Thanks

This launcher borrows ideas from these open-source apps:

- [Lawnchair](https://github.com/LawnchairLauncher/lawnchair): the home screen and long-press menus
- [KISS](https://github.com/Neamar/KISS): search as the main way to open apps and contacts
- [Coffee](https://github.com/mueller-ma/Coffee): the Stay awake tile and its notification
- [Doodle](https://github.com/patzly/doodle-android): the light and dark live wallpaper
- [Lawnicons](https://github.com/LawnchairLauncher/lawnicons): themed icons for apps that have none, and its logo in settings
- [Tabler Icons](https://github.com/tabler/tabler-icons): the outlined GitHub and Google Play marks

Google Play and the Google Play logo are trademarks of Google LLC.

## License

[MIT](LICENSE)
