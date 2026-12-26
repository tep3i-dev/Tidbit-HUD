"""icon.svg を大きく描いた PNG から、mod のアイコン（128x128）と CurseForge のロゴ（400x400）を作る。

使い方（リポジトリの一番上で）:
  1. Chrome か Edge で icon.svg を 1600x1600 の PNG にする
     chrome --headless --force-device-scale-factor=4 --window-size=400,400 --screenshot=<大きい PNG> <icon.svg の file:// の URL>
  2. python -I tools/icon/make_icon.py <大きい PNG>
"""
import sys

from PIL import Image

OUTPUTS = {
    "src/main/resources/assets/tidbithud/icon.png": 128,
    "docs/curseforge/logo.png": 400,
}


def main():
    big = Image.open(sys.argv[1]).convert("RGB")
    if big.size != (1600, 1600):
        sys.exit(f"1600x1600 の PNG を渡してください（今は {big.size}）")
    for path, size in OUTPUTS.items():
        big.resize((size, size), Image.LANCZOS).save(path, optimize=True)
        print(path, size)


if __name__ == "__main__":
    main()
