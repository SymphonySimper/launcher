---
name: store-listing
description: Rebuild the Google Play store listing (screenshots, feature graphic, title and descriptions) from the current app and upload it through the user's browser. Use after a major update, or when asked to update, refresh or redo the listing, store page, Play page or screenshots.
---

# Store listing

Everything on the listing lives in `.github/store/`. Its README says what each file is. The scripts
here do the mechanical parts. Your job is to judge what the listing should say and show, then upload it.

## 1. Decide what changed

- Read `git log` since the last `store:` or `repo: … listing` commit, and the README features.
- Each screenshot sells one thing a user gets, said in its title. No claims without a screen, like
  "No ads" over a blank phone. Put those in the description instead.
- Order shots by what a new user cares about first: home, search, drawer, then extras.
- Edit `.github/store/shots.json` when a feature earns a shot or a shot no longer matches the app.
  `screens` names raw captures. `layout` is `duo` (two phones, split background with `bg2`) or `pair`.
- If a shot needs a screen that isn't captured yet, add it to `scripts/capture.sh`. It uses the
  helpers in `scripts/device.sh` (`home`, `settings_page`, `tap_text`, `night`). Themes come from
  `scripts/seed.py`.

## 2. Make the images

Run `.agents/skills/store-listing/scripts/run.sh <scratchpad dir>` with the sandbox off. It:

- builds the dev APK and boots the `test36` emulator if needed (see memory on emulator on NixOS),
- draws the wallpapers from `.github/store/wallpapers/wallpaper.html`,
- seeds themes and settings, hides work-profile apps, and captures every raw screen,
- frames them with `.github/store/frame/*.html` and copies the result into `.github/store/`,
- writes `<dir>/sheet.jpg`, every screenshot side by side.

Read `sheet.jpg` and `feature-graphic.png`. Check that nothing overlaps or runs off, the captions fit
in two lines, and no screen shows personal data, notifications or a work-profile duplicate. Fix the
template or `shots.json` and run `frame.py <dir> <dir>/out` again for framing-only changes.

The emulator holds fake contacts only. Never capture on the user's phone. Stop an emulator you booted
with `adb -s emulator-5554 emu kill`.

## 3. Write the text

`.github/store/listing/` holds `title.txt` (30 characters at most), `short.txt` (80) and `full.txt`
(4000). Keep the full description short:

- one line saying what it is, a short paragraph on search, then a few bullets,
- sentence case, no all-caps headings, no essay,
- privacy and "Needs Android 13 or newer" in one line,
- end with the README link for everything else.

Update `README.md` in the same pass when a feature is missing or out of date there.

## 4. Get approval

The listing is public. Before uploading, show the user the exact title, short and full description,
and the images (`html_preview` and `html_render` of a local page, never an artifact). Wait for a yes.

## 5. Upload

Do it yourself through the `browse` MCP. Never ask the user to upload, or who should.

- Open `https://play.google.com/console/u/1/developers/5726196621167642001/app/4974564694648216681/store-listings/default/edit`.
- Fill "App name", "Short description" and "Full description" with `locator.fill`.
- Remove the old feature graphic and phone screenshots with their `Remove <file>` buttons.
- Open the slot's "Open asset library" button. The panel's upload button feeds a hidden
  `input[type=file]` (multiple). Call `setInputFiles` on it with paths under `/tmp`. The browse
  `files.roots` only reaches `/tmp`, so copy the images there first (the scratchpad already is).
- Pick the new files for the slot in screenshot order, then check the slot's order and count.
- "Save as draft", then "Next" and send the change for review if Play asks.
- Verify on a fresh load of the edit page, then close the tab you opened.

`scripts/upload.md` notes the console's quirks found so far. Add to it when the console changes.

## 6. Commit

Commit `.github/store/`, `README.md` and any script changes as `store: <what changed>`, and push.
