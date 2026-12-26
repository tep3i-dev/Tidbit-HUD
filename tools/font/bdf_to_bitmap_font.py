#!/usr/bin/env python
"""BDF のドットフォントを、Minecraft の bitmap フォント（PNG + font/*.json）に変換する。

使い方（BDF はデータとして読むだけ。BDF の中身は実行しない）:
    python -I tools/font/bdf_to_bitmap_font.py <font.bdf> <font_id> [--out src/client/resources/assets/tidbithud]
    python -I tools/font/bdf_to_bitmap_font.py <font.ttf> <font_id> --ttf-size 12
        TTF は PIL でその大きさちょうどに、アンチエイリアスなし（fontmode "1"）でラスタライズして BDF 相当にする

出力:
    <out>/textures/font/<font_id>_<n>.png   1 ページ 32x32 マスのグリフ画像（白 + 透明）
    <out>/font/<font_id>.json               Minecraft の font 定義

フォント定義の並び（先に当たったものが使われる）:
    1. minecraft:include/space      半角空白
    2. minecraft:include/default    Minecraft 標準のドット文字（英数字・ラテン文字。uniform:false のときだけ）
    3. このフォントの bitmap        日本語（かな・漢字・全角記号など）と、標準に無い記号
    4. このフォントの space         内容が空の文字（全角空白など）の送り幅
    5. minecraft:include/unifont    どちらにも無い文字は標準の unifont に任せる

基準線（ベースライン）:
    Minecraft の bitmap は「マスの上端が、文字を描く y から (7 - ascent) の位置」に来る。
    標準のドット文字は ascent 7（基準線が y + 7）。BDF の FONT_ASCENT をそのまま ascent に入れれば、
    基準線は標準の英数字と同じ y + 7 に揃う。マスの高さは FONT_ASCENT + FONT_DESCENT。
    k8x12 は 10 + 2 = 12 なので、漢字の上端が y - 3 に出る（描く側が 3 下げる）。

送り幅:
    Minecraft の bitmap は「インクの右端の列 + 1 + 1」を送り幅にする。BDF の DWIDTH に合わせるため、
    右端が足りない文字には、見えない画素（alpha 1。シェーダーが捨てる）を右端の列に置いて幅を出す。
"""
import argparse
import json
import math
import os
import sys

from PIL import Image

PAGE_COLS = 32
PAGE_ROWS = 32


def parse_bdf(path):
    props = {}
    glyphs = {}
    with open(path, "r", encoding="utf-8") as f:
        lines = f.read().split("\n")
    i = 0
    n = len(lines)
    while i < n:
        line = lines[i].strip()
        i += 1
        if line.startswith("FONT_ASCENT "):
            props["ascent"] = int(line.split()[1])
        elif line.startswith("FONT_DESCENT "):
            props["descent"] = int(line.split()[1])
        elif line.startswith("FONTBOUNDINGBOX "):
            props["bbox"] = tuple(int(v) for v in line.split()[1:5])
        elif line.startswith("STARTCHAR "):
            enc = None
            dwidth = None
            bbx = None
            rows = []
            while i < n:
                l = lines[i].strip()
                i += 1
                if l.startswith("ENCODING "):
                    enc = int(l.split()[1])
                elif l.startswith("DWIDTH "):
                    dwidth = int(l.split()[1])
                elif l.startswith("BBX "):
                    bbx = tuple(int(v) for v in l.split()[1:5])
                elif l == "BITMAP":
                    while i < n:
                        r = lines[i].strip()
                        i += 1
                        if r == "ENDCHAR":
                            break
                        rows.append(r)
                    break
            if enc is not None and enc >= 0 and bbx is not None and dwidth is not None:
                glyphs[enc] = (dwidth, bbx, rows)
    return props, glyphs


def glyph_pixels(bbx, rows):
    """BDF の BITMAP を (x, y) のリスト（BBX の左上を原点）にする。"""
    w, h, _, _ = bbx
    pixels = []
    for y, r in enumerate(rows[:h]):
        bits = bin(int(r, 16))[2:].zfill(len(r) * 4)
        for x in range(w):
            if x < len(bits) and bits[x] == "1":
                pixels.append((x, y))
    return pixels


def load_ttf(path, size):
    """TTF を size px・アンチエイリアスなしでラスタライズし、parse_bdf と同じ形（props, glyphs）で返す。"""
    from PIL import ImageDraw, ImageFont

    font = ImageFont.truetype(path, size)
    ascent, descent = font.getmetrics()
    canvas = 48
    ox, base = 16, 32

    def render(ch):
        img = Image.new("L", (canvas, canvas), 0)
        d = ImageDraw.Draw(img)
        d.fontmode = "1"
        d.text((ox, base), ch, font=font, fill=255, anchor="ls")
        return img

    notdef = render("\uffff").tobytes()
    glyphs = {}
    for cp in range(0x20, 0x10000):
        if not usable(cp):
            continue
        img = render(chr(cp))
        dwidth = int(round(font.getlength(chr(cp))))
        data = img.tobytes()
        if cp != 0x20 and data == notdef:
            continue
        box = img.getbbox()
        if box is None:
            glyphs[cp] = (dwidth, (0, 0, 0, 0), [])
            continue
        x0, y0, x1, y1 = box
        w, h = x1 - x0, y1 - y0
        rows = []
        for y in range(y0, y1):
            bits = "".join("1" if img.getpixel((x, y)) >= 128 else "0" for x in range(x0, x1))
            bits += "0" * (-len(bits) % 8)
            rows.append("%0*X" % (len(bits) // 4, int(bits, 2)))
        glyphs[cp] = (dwidth, (w, h, x0 - ox, base - y1), rows)
    props = {"ascent": ascent, "descent": descent, "bbox": (size, ascent + descent, 0, -descent)}
    return props, glyphs


def usable(cp):
    if cp < 0x20 or 0x7F <= cp <= 0x9F:
        return False
    if 0xD800 <= cp <= 0xDFFF or 0xE000 <= cp <= 0xF8FF:
        return False
    return cp <= 0xFFFF


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("bdf")
    ap.add_argument("font_id")
    ap.add_argument("--ttf-size", type=int, help="TTF を読むときの大きさ（px）")
    ap.add_argument("--charset-from", help="この BDF にある文字だけを入れる（k8x12.bdf を渡すと、かな・漢字・記号の同じ範囲に揃う）")
    ap.add_argument("--own-latin", action="store_true",
                    help="英数字もこのフォントの字形にする（標準のドット文字より前に置く）。既定は標準のまま")
    ap.add_argument("--out", default=os.path.join("src", "client", "resources", "assets", "tidbithud"))
    args = ap.parse_args()

    if args.bdf.lower().endswith(".ttf"):
        props, glyphs = load_ttf(args.bdf, args.ttf_size)
    else:
        props, glyphs = parse_bdf(args.bdf)
    ascent = props["ascent"]
    cell_h = ascent + props["descent"]
    cell_w = props["bbox"][0]

    only = None
    if args.charset_from:
        only = set(parse_bdf(args.charset_from)[1])

    inked = []  # (cp, pixels, advance)
    ink_up, ink_down = [], []  # 漢字（U+4E00〜9FFF）の、基準線より上・下の画素の段数
    spaces = {}
    too_wide = []
    clipped = []
    for cp in sorted(glyphs):
        if not usable(cp) or (only is not None and cp not in only):
            continue
        dwidth, bbx, rows = glyphs[cp]
        w, h, bx, by = bbx
        pixels = glyph_pixels(bbx, rows)
        if not pixels:
            if cp != 0x20 and dwidth > 0:
                spaces[cp] = dwidth
            continue
        top = ascent - (by + h)
        placed = []
        for (x, y) in pixels:
            px, py = bx + x, top + y
            if 0 <= px < cell_w and 0 <= py < cell_h:
                placed.append((px, py))
            else:
                clipped.append(cp)
        if not placed:
            continue
        inked.append((cp, placed, dwidth))
        if 0x4E00 <= cp <= 0x9FFF:
            ink_up.append(ascent - min(py for _, py in placed))
            ink_down.append(max(py for _, py in placed) + 1 - ascent)

    pages = []
    for start in range(0, len(inked), PAGE_COLS * PAGE_ROWS):
        pages.append(inked[start:start + PAGE_COLS * PAGE_ROWS])

    out_tex = os.path.join(args.out, "textures", "font")
    out_font = os.path.join(args.out, "font")
    os.makedirs(out_tex, exist_ok=True)
    os.makedirs(out_font, exist_ok=True)
    # 前に生成したページを消す
    for name in os.listdir(out_tex):
        if name.startswith(args.font_id + "_") and name.endswith(".png"):
            os.remove(os.path.join(out_tex, name))

    default_ref = {"type": "reference", "id": "minecraft:include/default", "filter": {"uniform": False}}
    providers = [{"type": "reference", "id": "minecraft:include/space"}]
    if not args.own_latin:
        providers.append(default_ref)
    for index, page in enumerate(pages):
        img = Image.new("RGBA", (PAGE_COLS * cell_w, PAGE_ROWS * cell_h), (0, 0, 0, 0))
        grid = [["\u0000"] * PAGE_COLS for _ in range(PAGE_ROWS)]
        for slot, (cp, placed, dwidth) in enumerate(page):
            col, row = slot % PAGE_COLS, slot // PAGE_COLS
            grid[row][col] = chr(cp)
            ox, oy = col * cell_w, row * cell_h
            right = -1
            for (px, py) in placed:
                img.putpixel((ox + px, oy + py), (255, 255, 255, 255))
                right = max(right, px)
            # 送り幅 = 右端の列 + 2。足りなければ見えない画素で右端の列を伸ばす
            want = dwidth - 2
            if right < want:
                img.putpixel((ox + want, oy), (255, 255, 255, 1))
            elif right > want:
                too_wide.append(cp)
        name = "%s_%d.png" % (args.font_id, index)
        img.save(os.path.join(out_tex, name), optimize=True)
        providers.append({
            "type": "bitmap",
            "file": "tidbithud:font/" + name,
            "height": cell_h,
            "ascent": ascent,
            "chars": ["".join(r) for r in grid],
        })
    if args.own_latin:
        providers.append(default_ref)
    if spaces:
        providers.append({"type": "space", "advances": {chr(cp): w for cp, w in sorted(spaces.items())}})
    providers.append({"type": "reference", "id": "minecraft:include/unifont"})

    with open(os.path.join(out_font, args.font_id + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"providers": providers}, f, ensure_ascii=True, indent="\t")
        f.write("\n")

    print("%s: cell %dx%d ascent %d, %d glyphs, %d pages, %d spaces" % (
        args.font_id, cell_w, cell_h, ascent, len(inked), len(pages), len(spaces)))
    if ink_up:
        ink_up.sort()
        ink_down.sort()
        q = lambda v: v[min(len(v) - 1, int(len(v) * 0.99))]
        print("  漢字のインク: 基準線の上 最大 %d（99%% %d）、下 最大 %d（99%% %d）" % (
            ink_up[-1], q(ink_up), ink_down[-1], q(ink_down)))
    if too_wide:
        print("  送り幅が DWIDTH より 1 広くなる文字: %d 個" % len(too_wide), file=sys.stderr)
    if clipped:
        print("  マスからはみ出して切った画素のある文字: %d 個" % len(set(clipped)), file=sys.stderr)


if __name__ == "__main__":
    main()
