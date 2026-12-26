package io.github.tep3idev.tidbithud.client;

import io.github.tep3idev.tidbithud.NeedleStyle;

/**
 * 方位磁針の見た目ごとの絵。画面の画素を単位に 1 画素ずつ色を計算する（焼いて貼るのは {@link NeedleDial}）。
 * 座標は盤の中心が原点で、右と下が正。
 */
abstract class NeedleArt {
	/** 大きさと縁の付け方。size は直径の画素（奇数）、dots はフォントの 1 ドットの画素。長さはどれも画面の画素。 */
	record Layout(NeedleStyle style, int size, int dots, HudText.Shade shade) {
		double radius() {
			return size / 2.0;
		}

		/** 縁の黒を図形から太らせる量。 */
		double grow() {
			return switch (shade) {
				case THIN -> 1;
				case THICK -> dots;
				case SHADOW, NONE -> 0;
			};
		}

		/** 影を右下へずらす量。 */
		double shift() {
			return shade == HudText.Shade.SHADOW ? dots : 0;
		}

		/** 縁の黒の濃さ。 */
		double strength() {
			return switch (shade) {
				case THIN -> 0x80 / 255.0;
				case THICK, SHADOW -> 0xA0 / 255.0;
				case NONE -> 0;
			};
		}

		/** 図形の外側に、縁のぶんとして足す余白。 */
		int pad() {
			return (int) Math.ceil(grow() + shift()) + 1;
		}

		/** 画像の 1 辺。 */
		int width() {
			return size + 2 * pad();
		}
	}

	/** 大きさ・縁の組の絵。向きによらない部分はここで計算して覚える（モノクロで色を変える絵は mono も見る）。 */
	static NeedleArt create(Layout layout, boolean mono) {
		return switch (layout.style()) {
			case RING -> new RingArt(layout, mono);
			case FLAT -> new FlatArt(layout, mono);
			case DIAL -> new DialArt(layout, mono);
		};
	}

	/** 画像の画素（ARGB。モノクロの灰色への変換は呼ぶ側がする）。degrees は北を指す向き（0〜359。画面の上から反時計回り）。 */
	abstract int[] bake(int degrees);

	/** 1 画素に図形を下から順に重ねた結果。色は黒の上に掛けた形（乗算済み）。covered は図形が覆う割合の最大。 */
	static final class Blend {
		double red;
		double green;
		double blue;
		double alpha;
		double covered;

		void over(int color, double cover) {
			if (cover <= 0) {
				return;
			}
			double a = (color >>> 24) / 255.0 * cover;
			red = ((color >> 16) & 0xFF) * a + red * (1 - a);
			green = ((color >> 8) & 0xFF) * a + green * (1 - a);
			blue = (color & 0xFF) * a + blue * (1 - a);
			alpha = a + alpha * (1 - a);
			covered = Math.max(covered, cover);
		}

		/** 画素の色。縁の割合 edge の黒を、図形の外側にだけ敷く（透ける図形の下にまで敷くと、色が濁る）。 */
		int color(double edge, double strength) {
			double total = alpha + strength * Math.max(0, edge - covered) * (1 - alpha);
			// 濃さは 32 段にまるめる
			int steps = (int) Math.round(total * 32);
			if (steps == 0) {
				return 0;
			}
			return (Math.min(255, steps * 8) << 24) | ((int) Math.round(red / total) << 16)
					| ((int) Math.round(green / total) << 8) | (int) Math.round(blue / total);
		}
	}

	/** 図形の縁までの距離が distance の画素を、図形が覆う割合（0〜1）。 */
	static double coverage(double distance) {
		return Math.clamp(0.5 - distance, 0, 1);
	}

	/** 2 つの色を混ぜる（t = 0 で from、1 で to。透明度も混ぜる）。 */
	static int mix(int from, int to, double t) {
		int result = 0;
		for (int bit = 0; bit < 32; bit += 8) {
			int a = (from >>> bit) & 0xFF;
			int b = (to >>> bit) & 0xFF;
			result |= (int) Math.round(a + (b - a) * t) << bit;
		}
		return result;
	}
}
