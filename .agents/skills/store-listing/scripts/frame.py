"""Frames raw screenshots with a caption and draws the feature graphic, as .github/store/shots.json lists.

Usage: frame.py <work dir> <out dir>
Screens come from <work dir>/raw/<name>.png and wallpapers from <work dir>/wallpapers/<name>.jpg.
Writes <out dir>/screenshots/<shot name>.png at 1080x1920 and <out dir>/feature-graphic.png at 1024x500.
"""
import json
import subprocess
import sys
import urllib.parse
from pathlib import Path

HERE = Path(__file__).resolve().parent
STORE = HERE.parents[3] / ".github" / "store"
TEMPLATE = STORE / "frame" / "template.html"
FEATURE = STORE / "frame" / "feature.html"
LOGO = STORE.parent / "logo.svg"


def render(shell: str, url: str, out: Path, size: str) -> None:
    subprocess.run(
        [shell, "--no-sandbox", "--hide-scrollbars", f"--window-size={size}", "--virtual-time-budget=8000",
         f"--screenshot={out}", url],
        check=True, capture_output=True, timeout=90,
    )


def page(template: Path, data: dict) -> str:
    return template.as_uri() + "#" + urllib.parse.quote(json.dumps(data))


def main(work: Path, out: Path) -> None:
    shell = subprocess.run([HERE / "shell.sh"], check=True, capture_output=True, text=True).stdout.strip()
    listing = json.loads((STORE / "shots.json").read_text())
    raw, wallpapers, screenshots = work / "raw", work / "wallpapers", out / "screenshots"
    screenshots.mkdir(parents=True, exist_ok=True)

    feature = listing["feature"]
    art = dict(feature, light=(wallpapers / f"{feature['light']}.jpg").as_uri(),
               dark=(wallpapers / f"{feature['dark']}.jpg").as_uri(), logo=LOGO.as_uri())
    render(shell, page(FEATURE, art), out / "feature-graphic.png", "1024,500")
    print(out / "feature-graphic.png")

    for shot in listing["shots"]:
        missing = [s for s in shot["screens"] if not (raw / f"{s}.png").exists()]
        if missing:
            sys.exit(f"{shot['name']}: no raw screenshot for {', '.join(missing)}")
        data = dict(shot, screens=[(raw / f"{s}.png").as_uri() for s in shot["screens"]])
        render(shell, page(TEMPLATE, data), screenshots / f"{shot['name']}.png", "1080,1920")
        print(screenshots / f"{shot['name']}.png")


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve())
