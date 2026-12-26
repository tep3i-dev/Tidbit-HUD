package io.github.tep3idev.tidbithud.client;

import java.util.Arrays;

/**
 * リング: 透ける輪・内側の上の固定の印・北を指す細長いひし形の針。
 * 縁は覆う割合で薄くして斜めのギザギザをならし、文字の縁取り・影の設定に合わせた黒を図形の外側に付ける。
 */
final class RingArt extends NeedleArt {
	/** 針の影の側（右半分）の色と、南の針の透明度。 */
	private static final int NORTH_SHADE = 0xFFAD4A4A;
	private static final int SOUTH_SHADE = 0xFF7F858F;
	private static final int SOUTH_SHADE_MONO = 0xFF5F646C;
	private static final int SOUTH_ALPHA = 0xC8;
	private static final int RING_ALPHA = 0xB0;
	private static final int WHITE = 0xFFFFFFFF;

	private final Layout layout;
	private final boolean mono;
	/** 向きによらない部分: 画素ごとの、輪と印を重ねた結果と、中心の点の割合と、針が掛からないときの色。 */
	private final double[] red;
	private final double[] green;
	private final double[] blue;
	private final double[] alpha;
	private final double[] covered;
	/** 輪と印と中心の点の、縁の割合の最大。 */
	private final double[] edge;
	private final double[] pivot;
	private final int[] pixels;

	RingArt(Layout layout, boolean mono) {
		this.layout = layout;
		this.mono = mono;
		int width = layout.width();
		int pad = layout.pad();
		int count = width * width;
		red = new double[count];
		green = new double[count];
		blue = new double[count];
		alpha = new double[count];
		covered = new double[count];
		edge = new double[count];
		pivot = new double[count];
		pixels = new int[count];

		double grow = layout.grow();
		double shift = layout.shift();
		double strength = layout.strength();
		int ringColor = (RING_ALPHA << 24) | (CompassRenderer.LIGHT_GRAY & 0xFFFFFF);
		Blend blend = new Blend();
		for (int i = 0; i < count; i++) {
			// 輪の中心が原点で、右と下が正
			double x = i % width - pad + 0.5 - layout.size() / 2.0;
			double y = i / width - pad + 0.5 - layout.size() / 2.0;
			blend.red = blend.green = blend.blue = blend.alpha = blend.covered = 0;
			blend.over(ringColor, coverage(ring(x, y)));
			blend.over(WHITE, coverage(mark(x, y)));
			red[i] = blend.red;
			green[i] = blend.green;
			blue[i] = blend.blue;
			alpha[i] = blend.alpha;
			covered[i] = blend.covered;
			pivot[i] = coverage(pivot(x, y));
			if (strength > 0) {
				edge[i] = Math.max(Math.max(coverage(ring(x - shift, y - shift) - grow),
						coverage(mark(x - shift, y - shift) - grow)),
						coverage(pivot(x - shift, y - shift) - grow));
			}
			blend.over(WHITE, pivot[i]);
			pixels[i] = blend.color(edge[i], strength);
		}
	}

	// ---- 大きさ ----

	/** 輪の太さ。 */
	private double ringWidth() {
		return Math.max(1, layout.dots() / 2);
	}

	/** 印は、輪の内側の上の端から下を向く三角。 */
	private double markTop() {
		return -(layout.radius() - ringWidth());
	}

	private double markHeight() {
		return 2 * layout.dots();
	}

	private double markHalf() {
		return 1.5 * layout.dots();
	}

	/** 針の中心から先まで。印の手前で止める。 */
	private double needleLength() {
		return layout.radius() - ringWidth() - markHeight() - layout.dots();
	}

	/** 針の中心の幅の半分。 */
	private double needleHalf() {
		return 2 * layout.dots() + 0.5;
	}

	// ---- 図形 ----

	private double ring(double x, double y) {
		double r = Math.sqrt(x * x + y * y);
		return Math.max(r - layout.radius(), layout.radius() - ringWidth() - r);
	}

	private double mark(double x, double y) {
		double height = markHeight();
		double half = markHalf();
		double side = (Math.abs(x) * height + (y - markTop() - height) * half) / Math.sqrt(height * height + half * half);
		return Math.max(markTop() - y, side);
	}

	private double pivot(double x, double y) {
		return Math.sqrt(x * x + y * y) - 0.75 * layout.dots();
	}

	/** 輪と印の写しに、針の掛かる範囲だけを重ね直す。 */
	@Override
	int[] bake(int degrees) {
		int[] result = Arrays.copyOf(pixels, pixels.length);

		double north = Math.toRadians(-degrees);
		double sin = Math.sin(north);
		double cos = Math.cos(north);
		double length = needleLength();
		double half = needleHalf();
		double slant = Math.sqrt(length * length + half * half);
		double grow = layout.grow();
		double shift = layout.shift();
		double strength = layout.strength();
		// モノクロでは赤が南より暗い灰色になって見分けにくいので、北を白に、南を一段暗くする
		int northLit = mono ? WHITE : CompassRenderer.NORTH_COLOR;
		int northShade = mono ? CompassRenderer.TEXT_COLOR : NORTH_SHADE;
		int southLit = mono ? SOUTH_SHADE : CompassRenderer.LIGHT_GRAY;
		int southShade = mono ? SOUTH_SHADE_MONO : SOUTH_SHADE;

		// 針（縁と影を含む）が収まる範囲。小さすぎて針の長さが取れないときは、全体を見る
		int width = layout.width();
		double center = layout.pad() + layout.size() / 2.0;
		double reach = length + grow + 1;
		double across = length >= 1 ? half + (grow + 1) * slant / length : width;
		double spanX = reach * Math.abs(sin) + across * Math.abs(cos);
		double spanY = reach * Math.abs(cos) + across * Math.abs(sin);
		int left = Math.max(0, (int) (center - spanX) - 1);
		int right = Math.min(width, (int) (center + spanX + shift) + 2);
		int top = Math.max(0, (int) (center - spanY) - 1);
		int bottom = Math.min(width, (int) (center + spanY + shift) + 2);

		Blend blend = new Blend();
		for (int row = top; row < bottom; row++) {
			double y = row + 0.5 - center;
			for (int column = left; column < right; column++) {
				double x = column + 0.5 - center;
				int i = row * width + column;
				double cover = coverage(needle(x, y, sin, cos, length, half, slant));
				double outline = strength > 0
						? coverage(needle(x - shift, y - shift, sin, cos, length, half, slant) - grow) : 0;
				if (cover <= 0 && outline <= 0) {
					continue;
				}
				blend.red = red[i];
				blend.green = green[i];
				blend.blue = blue[i];
				blend.alpha = alpha[i];
				blend.covered = covered[i];
				if (cover > 0) {
					double north01 = Math.clamp(x * sin - y * cos + 0.5, 0, 1);
					double side = Math.clamp(x * cos + y * sin + 0.5, 0, 1);
					int northColor = mix(northLit, northShade, side);
					// 南は少し透かして控えめにする
					int southColor = (SOUTH_ALPHA << 24) | (mix(southLit, southShade, side) & 0xFFFFFF);
					blend.over(mix(southColor, northColor, north01), cover);
				}
				blend.over(WHITE, pivot[i]);
				result[i] = blend.color(Math.max(edge[i], outline), strength);
			}
		}
		return result;
	}

	/** 細長いひし形の針の縁までの距離。u は中心から北への距離、v は針の右への距離。 */
	private static double needle(double x, double y, double sin, double cos, double length, double half, double slant) {
		double u = x * sin - y * cos;
		double v = x * cos + y * sin;
		double side = (Math.abs(v) * length + Math.abs(u) * half - length * half) / slant;
		// 先の尖りは、縁を付けても長く伸びないように切る
		return Math.max(side, Math.abs(u) - length);
	}
}
