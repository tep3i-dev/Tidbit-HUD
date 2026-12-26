Tidbit HUD のフォント

HUD と設定画面の文字は、設定の「フォント」で次の 3 つから選べます（既定は PixelMplus 10）。

- PixelMplus 10 ... M+ FONTS PROJECT の PixelMplus（2013-06-02 版、TrueType）を、PIL で 10px ちょうどに
  アンチエイリアスなしでラスタライズして変換したもの。M+ FONT LICENSE（自由に使える・無保証）。
  license_pixelmplus_j.txt / license_pixelmplus_e.txt
  出典: http://itouhiro.hatenablog.com/entry/20130602/font
- k8x12 ゴシック ... 門真なむ氏の k8x12（8×12 ドット、2021-05-05 版、BDF）を変換したもの。字間の詰まったゴシック体。
  フリーソフトウェア（自由に利用・複製・再配布できる・無保証）。license_k8x12.txt
  出典: https://littlelimit.net/k8x12.htm
- Minecraft 標準 ... 標準のフォント（日本語は unifont）

英数字は、どれを選んでも Minecraft 標準のドット文字のままです（日本語だけを差し替えています）。
フォント定義（pmplus10.json・k8x12.json）は、先に Minecraft 標準（minecraft:include/default）を参照し、次にこのフォントのかな・漢字・記号、
最後に minecraft:include/unifont の順です。どちらにも無い文字は標準の unifont で出ます。

作り直すとき（TTF は配布元から入手して、パスを引数に渡す。ファイルの中身は実行しない。--charset-from には、
かな・漢字・記号の範囲を揃えるための k8x12.bdf（littlelimit.net 配布。BDF そのものは同梱していない）を渡す）:
    python -I tools/font/bdf_to_bitmap_font.py <PixelMplus10-Regular.ttf のパス> pmplus10 --ttf-size 10 --charset-from <k8x12.bdf のパス>

k8x12 を作り直すとき（BDF は配布元の k8x12_bdf_2021-05-05.zip から取り出す）:
    python -I tools/font/bdf_to_bitmap_font.py <k8x12.bdf のパス> k8x12
