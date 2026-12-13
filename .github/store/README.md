# Store assets

Everything on the Google Play listing, made from files in this folder. `just store-images`
remakes the images. The `store-listing` skill in `.agents/skills/` rebuilds and uploads the listing.

- `listing/`: the title, short description and full description, as they appear on Play.
- `shots.json`: which screens to capture, their titles and colors, and the feature graphic's tagline.
- `frame/`: HTML templates for the framed screenshots (1080×1920) and the feature graphic (1024×500).
- `wallpapers/wallpaper.html`: draws the wallpapers in the screenshots. Scenes are `dunes`, `bloom`,
  `tide` and `moss`, each in light and dark. They're made here, so they need no credit.
- `screenshots/`, `feature-graphic.png` and `icon-512.png`: what was last uploaded.
