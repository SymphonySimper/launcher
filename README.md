<p align="center">
  <img src=".github/logo.svg" width="112" alt="">
</p>

<h1 align="center">Launcher</h1>

<p align="center">
  A small, fast Android home screen where search is how you open things.<br>
  Material 3 Expressive, Material You colors, built for one hand.
</p>

## Features

- **Search first.** One search bar at the bottom finds apps and contacts as you type, and Enter opens
  the best match. Apps you open often come first. Contacts come with WhatsApp and Call buttons, and
  you can search the web from the same bar.
- **A quiet home screen.** A clock, the date and a dock of up to four apps. Tap the clock to open
  your alarms, or the date to open today in your calendar.
- **App drawer.** Swipe up anywhere and it follows your finger. Swipe down for notifications.
- **Notification dots** on apps that have notifications, with no counts and no red.
- **Themed icons** in the dock and the drawer, the way Pixel does them. Install
  [Lawnicons](https://github.com/LawnchairLauncher/lawnicons) and apps without a themed icon of
  their own get one from it. The theme editor shows whether it's installed and links to it.
- **Work and private apps.** Work profile apps sit in the drawer with the system's work badge.
  Private space has its own section at the end of the drawer, with a button to lock or unlock it.
- **Hidden apps**, kept out of the drawer. Each one can still show up in search, or stay out of it too.
- **Stay awake,** a Quick Settings tile that keeps the screen on until you lock the phone. A
  notification shows while it's on, with a button to turn it off.
- **Themes.** A theme is a wallpaper with its colors and icon style. Give it one image for light mode
  and one for dark, and home swaps them when the mode changes. The lock screen can match home or have
  its own light and dark images. Keep as many themes as you like, share one as a file, and let
  Shuffle change theme every hour or day.
- **Back up and restore** everything to one file: settings and all themes.
- **No internet access.** The launcher doesn't have the permission, so it can't track you or show ads.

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

Download the APK from the [latest release](https://github.com/SymphonySimper/launcher/releases/latest),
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

## License

[MIT](LICENSE)
