package io.github.tep3idev.tidbithud.client;

/**
 * フラット: 平らな塗りのアイコン風。太い茶色の縁、斜めに明暗の分かれる薄い水色の盤、上下左右の固定の短い印と、
 * 向きに合わせて回る太めのひし形の針（北が赤、南がこげ茶）と中心の丸。
 */
final class FlatArt extends DiscArt {
	private final Shape needle;
	private final Shape pivot;

	FlatArt(Layout layout, boolean mono) {
		super(layout);
		double r = layout.radius();
		// モノクロにすると赤とこげ茶がほぼ同じ灰色になるので、盤を中間の灰色にして、北を白、南を黒に近くする
		int rimLight = mono ? 0xFF585858 : 0xFF8D7D73;
		int rimDark = mono ? 0xFF484848 : 0xFF75665E;
		int faceLight = mono ? 0xFFA0A0A0 : 0xFFB1D4DC;
		int faceDark = mono ? 0xFF929292 : 0xFFA2C3CB;
		int mark = mono ? 0xFFEDEDED : 0xFFF7EEE2;
		int north = mono ? 0xFFFFFFFF : 0xFFD4505A;
		int northShade = mono ? 0xFFDCDCDC : 0xFFB53F4A;
		int south = mono ? 0xFF343434 : 0xFF7A6C64;
		int southShade = mono ? 0xFF222222 : 0xFF63564F;

		double half = Math.max(0.75, 0.062 * r);
		// 印は縁寄りに置く（針が北などを指すときは、針先が印の内側の端に少し重なる）
		double from = 0.56 * r + half;
		double to = 0.79 * r - half;
		base(0.17 * r, rimLight, rimDark, faceLight, faceDark,
				Shape.line(mark, half, 0, -to, 0, -from),
				Shape.line(mark, half, to, 0, from, 0),
				Shape.line(mark, half, 0, to, 0, from),
				Shape.line(mark, half, -to, 0, -from, 0));

		double round = 0.04 * r;
		double length = 0.64 * r - 2 * round;
		double wide = 0.33 * r - round;
		needle = new Shape(new double[] {0, -length, wide, 0, 0, length, -wide, 0}, true, round, (x, y) -> {
			double side = Math.clamp(x + 0.5, 0, 1);
			return mix(mix(north, northShade, side), mix(south, southShade, side), Math.clamp(y + 0.5, 0, 1));
		});
		pivot = Shape.dot(mono ? 0xFFA0A0A0 : mark, 0.12 * r);
	}

	@Override
	int[] bake(int degrees) {
		int[] pixels = copy();
		paint(pixels, needle, -degrees);
		paint(pixels, pivot, 0);
		return pixels;
	}
}
