package io.github.tep3idev.tidbithud.client;

import java.util.ArrayList;
import java.util.List;

/**
 * 文字盤: 太い黒い縁の白い盤。N・E・S・W の文字（外側が上）・15 度ごとの目盛り・北の赤い三角は盤ごと回り、
 * 縁と、縁の上の固定の印（向いている方向）は動かない。文字はフォントでなく太さのある折れ線で描く。
 */
final class DialArt extends DiscArt {
	private static final int INK = 0xFF18191C;

	/** 回る図形と、盤の上での角度（北から時計回り）。 */
	private record Turning(Shape shape, int bearing) {
	}

	private final List<Turning> turning = new ArrayList<>();

	DialArt(Layout layout, boolean mono) {
		super(layout);
		double r = layout.radius();
		double rim = 0.16 * r;
		double face = r - rim;
		// 固定の印は、縁の上の端から下を向く白い三角
		base(rim, 0xFF222429, 0xFF121316, 0xFFF6F6F3, 0xFFEAEAE6,
				Shape.polygon(0xFFFFFFFF, 0, -0.13 * r, -r + 0.5, 0.13 * r, -r + 0.5, 0, -face + 0.5),
				Shape.dot(INK, 0.11 * r));

		// 文字の中心の半径と、線の太さの半分・文字の半分の高さと幅（どれも線の中心で測る）
		double middle = 0.455 * r;
		double half = Math.max(0.9, 0.042 * r);
		double h = 0.14 * r;
		double w = 0.095 * r;
		double top = -middle - h;
		double bottom = -middle + h;

		// 北の三角は、文字の外側で外を向く
		turning.add(new Turning(Shape.polygon(mono ? 0xFF808080 : 0xFFE5322D, 0,
				0, -face, 0.17 * r, top - half - 0.5, -0.17 * r, top - half - 0.5), 0));
		// N
		turning.add(new Turning(Shape.line(INK, half, -w, bottom, -w, top, w, bottom, w, top), 0));
		// E
		turning.add(new Turning(Shape.line(INK, half, w, top, -w, top, -w, -middle, 0.6 * w, -middle, -w, -middle,
				-w, bottom, w, bottom), 90));
		// S
		turning.add(new Turning(Shape.line(INK, half, w, top + 0.3 * h, 0.5 * w, top, -0.5 * w, top, -w, top + 0.3 * h,
				-w, -middle - 0.3 * h, -0.5 * w, -middle, 0.5 * w, -middle, w, -middle + 0.3 * h,
				w, bottom - 0.3 * h, 0.5 * w, bottom, -0.5 * w, bottom, -w, bottom - 0.3 * h), 180));
		// W
		turning.add(new Turning(Shape.line(INK, half, -1.45 * w, top, -0.72 * w, bottom, 0, -middle - 0.3 * h,
				0.72 * w, bottom, 1.45 * w, top), 270));
		// 目盛り（北は三角が代わり）。文字の無い斜めの 4 方位だけ長くする
		double tick = Math.max(0.5, 0.022 * r);
		for (int bearing = 15; bearing < 360; bearing += 15) {
			double length = bearing % 90 == 45 ? 0.16 * r : 0.10 * r;
			turning.add(new Turning(Shape.line(INK, tick, 0, -face + 0.8, 0, -face + 0.8 + length), bearing));
		}
	}

	@Override
	int[] bake(int degrees) {
		int[] pixels = copy();
		for (Turning part : turning) {
			paint(pixels, part.shape(), part.bearing() - degrees);
		}
		return pixels;
	}
}
