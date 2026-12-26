"""README に使う画像を、gametest の撮影から切り抜き・縮小して JPEG にする。

使い方（リポジトリのルートで。Pillow が要る）:
    ./gradlew runClientGameTest -Pgametest=Readme
    python -I tools/readme/make_images.py [撮影フォルダ]

撮影フォルダの既定は build/run/clientGameTest/screenshots。TidbitHudReadmeScreenshotTest が撮る
readme_ja_* / readme_en_*（1920x1080）を読み、日本語は docs/images/、英語は docs/images/en/ に書く。

- hero と設定画面（config_*）は全体を 1280x720 に縮める
- プリセット（preset_*）は上端か下端の 1920x300 を切り抜いて 1280x200 に縮める（下端は BOTTOM のもの）
- JPEG は品質 85 のプログレッシブ
"""
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
FULL = ("hero", "config_parts", "config_look", "config_presets")
PRESETS = ("default", "cards", "subtle", "field", "slowlife", "compass", "build", "stream")
BOTTOM = ("subtle", "field")


def find(shots, name):
    found = sorted(shots.glob(f"[0-9]*_{name}.png"))
    if len(found) != 1:
        sys.exit(f"撮影が 1 枚に決まらない: {name} ({len(found)} 枚)")
    image = Image.open(found[0]).convert("RGB")
    if image.size != (1920, 1080):
        sys.exit(f"撮影が 1920x1080 ではない: {found[0].name} {image.size}")
    return image


def save(image, path):
    image.save(path, quality=85, progressive=True)
    print(path.relative_to(ROOT).as_posix())


def main():
    shots = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build/run/clientGameTest/screenshots"
    for language, out in (("ja", ROOT / "docs/images"), ("en", ROOT / "docs/images/en")):
        out.mkdir(parents=True, exist_ok=True)
        for name in FULL:
            image = find(shots, f"readme_{language}_{name}")
            save(image.resize((1280, 720), Image.LANCZOS), out / f"{name}.jpg")
        for preset in PRESETS:
            image = find(shots, f"readme_{language}_preset_{preset}")
            box = (0, 780, 1920, 1080) if preset in BOTTOM else (0, 0, 1920, 300)
            save(image.crop(box).resize((1280, 200), Image.LANCZOS), out / f"preset_{preset}.jpg")


if __name__ == "__main__":
    main()
