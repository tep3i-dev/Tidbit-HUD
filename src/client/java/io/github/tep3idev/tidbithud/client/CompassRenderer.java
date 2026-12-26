package io.github.tep3idev.tidbithud.client;

import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import io.github.tep3idev.tidbithud.CompassDesign;
import io.github.tep3idev.tidbithud.HudMath;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudMath.Heading;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.NeedleStyle;

/**
 * 方角のコンパス（4 つのデザイン）。
 * 座標はすべて「設計上の px」で、文字の大きさの倍率は呼ぶ側が pose で掛ける。
 * 方角の表記（日本語・英語・XZ）はどのデザインにも効く。北を 0 度とし、角度は時計回り。
 */
final class CompassRenderer {
	/** シンプルの帯の幅。中央から左右 90 度ぶんを映す。 */
	static final int BAND_WIDTH = 150;
	/** 目盛り・ラインの幅。 */
	static final int WIDE_WIDTH = 182;
	static final int MARKER_COLOR = 0xFFE6C35C;
	static final int TICK_COLOR = 0xFFA0A8B4;
	static final int NORTH_COLOR = 0xFFE57373;
	static final int TEXT_COLOR = 0xFFE8E8E8;
	/** 目盛り・ライン・方位磁針の薄い灰色（これらの色は、白・この灰色・北の赤と、その影の側の濃い色だけ）。 */
	static final int LIGHT_GRAY = 0xFFBCC0C6;

	/** パーツごとの切り替え（デザイン・方角の表記・方位磁針の横の文字の有無と見た目）。 */
	record Spec(CompassDesign design, CompassNotation notation, boolean headingLabel, NeedleStyle needle) {
		static Spec of(HudPart part) {
			return new Spec(part.design(), part.notation(), part.headingLabel(), part.needleStyle());
		}
	}

	private CompassRenderer() {
	}

	// ---- 大きさ ----

	static int width(Font font, TidbitHudConfig config, Spec spec) {
		return switch (spec.design()) {
			case BAND -> BAND_WIDTH;
			case TICKS, LINE -> WIDE_WIDTH;
			// 方角の文字を出さないときは盤だけ（置き場所の寄せも盤だけで効く）
			case NEEDLE -> dialDiameter(config, spec.needle())
					+ (spec.headingLabel() ? NEEDLE_GAP + widestHeading(font, config, spec) : 0);
		};
	}

	/** k は画面で見た画素の倍率（フォントの 1 ドット = 画面の k 画素）。目盛りの文字の大きさで高さが変わる。 */
	static int height(Font font, TidbitHudConfig config, Spec spec, float k) {
		int lh = config.text.font.lineHeight;
		return switch (spec.design()) {
			case BAND -> lh + 6;
			case TICKS -> (int) Math.ceil(TicksText.of(lh, k).bottom()) + 1;
			case LINE -> LINE_LETTER_TOP + lh;
			case NEEDLE -> dialDiameter(config, spec.needle());
		};
	}

	/** (x, y) を左上に描く。yaw は Minecraft の向き。 */
	static void draw(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, Spec spec, int x, int y, float yaw) {
		CompassDesign design = spec.design();
		switch (design) {
			case BAND -> drawBand(g, font, config, spec, x, y, height(font, config, spec, 1f), yaw);
			case TICKS -> drawTicks(g, font, config, spec, x, y, yaw);
			case LINE -> drawLine(g, font, config, spec, x, y, yaw);
			case NEEDLE -> drawNeedle(g, font, config, spec, x, y, yaw);
		}
	}

	// ---- 共通 ----

	/** 端に寄るほど薄くする（0〜255）。relative は中央からの角度（-90〜90）。 */
	private static int edgeAlpha(float relative) {
		float edge = Math.abs(relative) / 90f;
		return Math.max(40, Math.round(255 * (1f - edge * edge * 0.85f)));
	}

	/**
	 * 中央から distance（px）の位置の濃さ（0〜1）。full まではそのまま、そこから end に向かって
	 * なめらかに floor まで薄くする。
	 */
	private static float fade(float distance, float full, float end, float floor) {
		float t = Math.clamp((distance - full) / (end - full), 0f, 1f);
		return 1f - (1f - floor) * t * t * (3f - 2f * t);
	}

	/** 帯の端の文字の濃さの下限。これより薄くすると、文字の黒い縁が勝って黒ずんで見える。 */
	private static final float FADED_TEXT = 0.55f;

	/** 板以外の色つきの図形（印・目盛り・線・針）。モノクロ設定なら灰色にする。 */
	private static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		g.fill(x0, y0, x1, y1, HudText.hudColor(color));
	}

	/**
	 * 板の無い図形に、文字の縁取り・影の設定に合わせた黒を付けて描く。shape は渡された関数で色を変えて塗る
	 * （黒を少しずらして先に描き、最後に元の色で描く）。細い縁は画面の 1 画素、太い縁と影は設計上の 1 px。
	 */
	private static void edged(GuiGraphicsExtractor g, TidbitHudConfig config, Consumer<IntUnaryOperator> shape) {
		HudText.Shade shade = HudText.shade(config);
		if (shade != HudText.Shade.NONE) {
			float step = shade == HudText.Shade.THIN ? 1f / pixelScale(g) : 1f;
			int strength = shade == HudText.Shade.THIN ? 0x80 : 0xA0;
			shadowed(g, shade, step, strength, shape);
		}
		shape.accept(IntUnaryOperator.identity());
	}

	/** shape の黒を step（描く座標）ずらして描く。strength は黒の濃さ（0〜255。元の色の透明度に掛ける）。 */
	private static void shadowed(GuiGraphicsExtractor g, HudText.Shade shade, float step, int strength,
			Consumer<IntUnaryOperator> shape) {
		IntUnaryOperator black = color -> ((color >>> 24) * strength / 255) << 24;
		// 影は右下だけ、縁は左上と右下（丸や斜めの形でも、ほぼ全周に出る）
		for (int side = shade == HudText.Shade.SHADOW ? 1 : -1; side <= 1; side += 2) {
			g.pose().pushMatrix();
			g.pose().translate(side * step, side * step);
			shape.accept(black);
			g.pose().popMatrix();
		}
	}

	/** 行ごとの幅（widths。奇数）で、centerX の列を中心にした左右対称の形を top から塗る（三角・ひし形）。 */
	private static void stack(GuiGraphicsExtractor g, int centerX, int top, int color, int... widths) {
		for (int row = 0; row < widths.length; row++) {
			int half = widths[row] / 2;
			fill(g, centerX - half, top + row, centerX + half + 1, top + row + 1, color);
		}
	}

	private static int withAlpha(int rgb, int alpha) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	/** 8 方位の名前の色（北は赤、東西南は白、斜めは灰色）。 */
	private static int headingColor(Heading heading) {
		return heading == Heading.N ? NORTH_COLOR : (heading.bearing % 90 == 0 ? TEXT_COLOR : TICK_COLOR);
	}

	/** いまの方角を大きく出すときの色（北は赤、ほかは設定の文字の色）。 */
	private static int currentColor(TidbitHudConfig config, Heading heading) {
		return heading == Heading.N ? NORTH_COLOR : 0xFF000000 | config.text.color;
	}

	/** label の中央を centerX に、行の上端を top にして描く（onPlate は板の上かどうか。縁取り・影は設定で決まるので描き方は同じ）。 */
	private static void drawCentered(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, String label,
			int centerX, int top, int color, boolean onPlate) {
		HudText.draw(g, font, config.text.font, label, centerX - HudText.width(font, config.text.font, label) / 2, top,
				color, HudText.shade(config));
	}

	/**
	 * 幅 width の文字のドットが、列 centerX を中心にそろう左端。幅には字の後ろの 1 px の空きが入っているので、
	 * そのぶんを除いて中央を取る（目盛りや三角などの 1 px の図形とそろえる）。
	 */
	private static int textLeft(int centerX, int width) {
		return centerX - (width - 1) / 2;
	}

	/** いまの画素の倍率（描く座標の 1 = 画面の何画素か）。 */
	private static float pixelScale(GuiGraphicsExtractor g) {
		return HudRenderer.guiScale() * Math.max(0.01f, g.pose().m00());
	}

	/** 描く座標の value を、画面の画素の境目にそろえる（scale・shift はその軸の pose の倍率と移動）。 */
	private static float snap(float value, float scale, float shift) {
		int guiScale = HudRenderer.guiScale();
		return (Math.round((value * scale + shift) * guiScale) / (float) guiScale - shift) / scale;
	}

	/**
	 * 文字のドットの中央（字の後ろの 1 ドットの空きを除く）を列 centerX の中央に、行の上端を top にして、
	 * 描く座標の scale 倍の大きさで描く。位置は画面の画素にそろえる。
	 */
	private static void drawScaledCentered(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, String label,
			int centerX, float top, float scale, int color) {
		float left = centerX + 0.5f - (HudText.width(font, config.text.font, label) - 1) * scale / 2f;
		float x = snap(left, g.pose().m00(), g.pose().m20());
		float y = snap(top, g.pose().m11(), g.pose().m21());
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		HudText.draw(g, font, config.text.font, label, 0, 0, color, HudText.shade(config));
		g.pose().popMatrix();
	}

	/** 全方位の長い名前のうち、いちばん幅があるもの。 */
	private static int widestHeading(Font font, TidbitHudConfig config, Spec spec) {
		int widest = 0;
		for (Heading heading : Heading.values()) {
			widest = Math.max(widest, HudText.width(font, config.text.font, heading.label(spec.notation())));
		}
		return widest;
	}

	// ---- A シンプル ----

	/** 北を 0 度とし、いま向いている方向を中央に、左右 90 度ぶんを 15 度ごとの目盛りと 8 方位の文字で映す。 */
	private static void drawBand(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, Spec spec, int x, int y, int height,
			float yaw) {
		HudBlock.drawPlate(g, x, y, BAND_WIDTH, height, HudRenderer.plateAlpha(config));
		float playerBearing = HudMath.bearing(yaw);
		int centerX = x + BAND_WIDTH / 2;
		int halfSpan = BAND_WIDTH / 2 - 3;
		Heading[] headings = Heading.values();
		for (int step = 0; step < 24; step++) {
			int bearing = step * 15;
			float relative = HudMath.relativeBearing(bearing, playerBearing);
			if (Math.abs(relative) > 90f) {
				continue;
			}
			int px = centerX + Math.round(relative / 90f * halfSpan);
			int alpha = edgeAlpha(relative);
			if (bearing % 45 == 0) {
				Heading heading = headings[bearing / 45];
				drawCentered(g, font, config, heading.shortLabel(spec.notation()), px,
						y + HudText.centerTop(config.text.font, height) + 1, withAlpha(headingColor(heading), alpha), true);
			} else {
				fill(g, px, y + height / 2 - 1, px + 1, y + height / 2 + 2, withAlpha(TICK_COLOR, alpha * 6 / 10));
			}
		}
		// 中央の印（上の縁に下向きの三角）
		fill(g, centerX - 1, y, centerX + 2, y + 1, MARKER_COLOR);
		fill(g, centerX, y + 1, centerX + 1, y + 2, MARKER_COLOR);
	}

	// ---- B 目盛り ----

	/** 中央から左右に映る角度と、その px。 */
	private static final float TICKS_SPAN = 45f;
	private static final int TICKS_HALF = 88;
	/** 上端からの、目盛りの上端・下端（文字の行はその下）と、いまの方角の文字の上端の下限。 */
	private static final int TICKS_MARK_TOP = 6;
	private static final int TICKS_MARK_BOTTOM = 9;
	private static final int TICKS_CURRENT_TOP = 7;
	/** 端の文字が幅からはみ出してよい px（8 方位を向いたとき、45 度隣の方角名まで出す）。 */
	private static final int TICKS_OVERHANG = 5;

	/**
	 * 目盛りの文字の大きさ（描く座標の倍率）と上端。画面の画素で見たフォントの 1 ドットは、いまの方角が k 画素（等倍）、
	 * ほかの方角名と角度の数字が k - 1 画素（k が 2 以下なら k 画素）。文字の行は下端（bottom）をそろえる。
	 */
	private record TicksText(float currentScale, float otherScale, float currentTop, float otherTop, float bottom) {
		static TicksText of(int lh, float k) {
			int dots = Math.max(1, Math.round(k));
			float current = dots / k;
			float other = (dots >= 3 ? dots - 1 : dots) / k;
			int ink = lh - 1;
			float bottom = Math.max(TICKS_CURRENT_TOP + ink * current, TICKS_MARK_BOTTOM + 1 + ink * other);
			return new TicksText(current, other, bottom - ink * current, bottom - ink * other, bottom);
		}
	}

	/**
	 * 板の無い帯。上の中央に白いひし形、15 度ごとの短い目盛りの下に角度の数字（45 度の倍数は方角名）。
	 * いまの方角は少し大きく設定の文字の色で出し、その目盛りは描かない。両端は薄くする。
	 */
	private static void drawTicks(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, Spec spec, int x, int y, float yaw) {
		int centerX = x + WIDE_WIDTH / 2;
		float playerBearing = HudMath.bearing(yaw);
		Heading[] headings = Heading.values();
		TicksText text = TicksText.of(config.text.font.lineHeight, pixelScale(g));

		Heading current = HudMath.heading(yaw);
		int currentX = centerX
				+ Math.round(HudMath.relativeBearing(current.bearing, playerBearing) / TICKS_SPAN * TICKS_HALF);
		drawScaledCentered(g, font, config, current.shortLabel(spec.notation()), currentX, y + text.currentTop(),
				text.currentScale(), currentColor(config, current));

		edged(g, config, paint -> stack(g, centerX, y, paint.applyAsInt(0xFFFFFFFF), 1, 3, 5, 3, 1));

		for (int step = 0; step < 24; step++) {
			int bearing = step * 15;
			float relative = HudMath.relativeBearing(bearing, playerBearing);
			if (Math.abs(relative) > TICKS_SPAN || bearing == current.bearing) {
				continue;
			}
			int px = centerX + Math.round(relative / TICKS_SPAN * TICKS_HALF);
			float strength = fade(Math.abs(px - centerX), TICKS_HALF * 0.5f, TICKS_HALF, FADED_TEXT);
			int markColor = withAlpha(LIGHT_GRAY, Math.round(230 * strength));
			edged(g, config, paint -> fill(g, px, y + TICKS_MARK_TOP, px + 1, y + TICKS_MARK_BOTTOM,
					paint.applyAsInt(markColor)));
			boolean named = bearing % 45 == 0;
			Heading heading = named ? headings[bearing / 45] : null;
			String label = named ? heading.shortLabel(spec.notation()) : Integer.toString(bearing);
			float half = (HudText.width(font, config.text.font, label) - 1) * text.otherScale() / 2f;
			if (Math.abs(px - centerX) + half > WIDE_WIDTH / 2 + TICKS_OVERHANG) {
				continue;
			}
			int rgb = !named ? LIGHT_GRAY : heading == Heading.N ? NORTH_COLOR : TEXT_COLOR;
			drawScaledCentered(g, font, config, label, px, y + text.otherTop(), text.otherScale(),
					withAlpha(rgb, Math.round(255 * strength)));
		}
	}

	// ---- C ライン ----

	/** 中央から左右 90 度ぶんが映る px。 */
	private static final int LINE_HALF = 86;
	/** 上端からの、方角の文字の行の上端（その上に中央の三角）。 */
	private static final int LINE_LETTER_TOP = 5;

	/**
	 * 両端がなめらかに消える細い横線（太さは {@link #linePixels}）。東西南北は線の高さに文字を置いて線を切り、斜めの 4 方位は小さなひし形。
	 * 中央の上に下向きの三角。
	 */
	private static void drawLine(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, Spec spec, int x, int y, float yaw) {
		int lh = config.text.font.lineHeight;
		int centerX = x + WIDE_WIDTH / 2;
		int letterTop = y + LINE_LETTER_TOP;
		int lineY = letterTop + (lh - 1) / 2;
		float playerBearing = HudMath.bearing(yaw);
		Heading[] headings = Heading.values();

		// 線を切る列（文字の左右 3 px、5x5 のひし形の左右 2 px）と、ひし形の濃さ
		boolean[] cut = new boolean[WIDE_WIDTH];
		int[] diamondAlpha = new int[WIDE_WIDTH];
		for (Heading heading : headings) {
			float relative = HudMath.relativeBearing(heading.bearing, playerBearing);
			if (Math.abs(relative) > 90f) {
				continue;
			}
			int px = centerX + Math.round(relative / 90f * LINE_HALF);
			float strength = fade(Math.abs(px - centerX), LINE_HALF * 0.5f, LINE_HALF, FADED_TEXT);
			if (heading.bearing % 90 != 0) {
				diamondAlpha[px - x] = Math.round(255 * strength);
				cut(cut, px - x - 4, px - x + 4);
				continue;
			}
			String label = heading.shortLabel(spec.notation());
			int width = HudText.width(font, config.text.font, label);
			int left = textLeft(px, width);
			if (left < x || left + width - 1 > x + WIDE_WIDTH) {
				continue;
			}
			cut(cut, left - x - 3, left - x + width + 1);
			int rgb = heading == Heading.N ? NORTH_COLOR : TEXT_COLOR;
			HudText.draw(g, font, config.text.font, label, left, letterTop, withAlpha(rgb, Math.round(255 * strength)),
					HudText.shade(config));
		}

		int[] lineAlpha = new int[WIDE_WIDTH];
		for (int column = 0; column < WIDE_WIDTH; column++) {
			float distance = Math.abs(column + 0.5f - WIDE_WIDTH / 2f);
			lineAlpha[column] = cut[column] ? 0 : Math.round(0xE0 * fade(distance, 36, WIDE_WIDTH / 2f, 0f));
		}
		thinEdged(g, config, lineY, paint -> {
			// 同じ濃さの列はまとめて塗る（y は 0 から太さぶん）
			int start = 0;
			for (int column = 1; column <= WIDE_WIDTH; column++) {
				if (column == WIDE_WIDTH || lineAlpha[column] != lineAlpha[start]) {
					if (lineAlpha[start] > 0) {
						fill(g, x + start, 0, x + column, linePixels(pixelScale(g)),
								paint.applyAsInt(withAlpha(0xFFFFFF, lineAlpha[start])));
					}
					start = column;
				}
			}
		});
		edged(g, config, paint -> {
			for (int column = 0; column < WIDE_WIDTH; column++) {
				if (diamondAlpha[column] > 0) {
					stack(g, x + column, lineY - 2, paint.applyAsInt(withAlpha(LIGHT_GRAY, diamondAlpha[column])),
							1, 3, 5, 3, 1);
				}
			}
			stack(g, centerX, y, paint.applyAsInt(0xFFFFFFFF), 5, 3, 1);
		});
	}

	/** 倍率 k の画面での横線の太さ（画面の画素）。 */
	private static int linePixels(float k) {
		return Math.max(1, Math.round(k) / 2);
	}

	/**
	 * 横線用の {@link #edged}。行 lineY（描く座標の 1 px の行）の縦の中央に、画面の画素を単位にして shape を描く
	 * （shape の y は画素）。縁を他の図形と同じ濃さ・ずれにすると黒い線に見えるので、薄くして、ずらしは線の太さまでにする。
	 */
	private static void thinEdged(GuiGraphicsExtractor g, TidbitHudConfig config, int lineY,
			Consumer<IntUnaryOperator> shape) {
		float k = pixelScale(g);
		int pixels = linePixels(k);
		float pixel = 1f / k;
		float top = snap(lineY + (1f - pixels * pixel) / 2f, g.pose().m11(), g.pose().m21());
		Consumer<IntUnaryOperator> inPixels = paint -> {
			g.pose().pushMatrix();
			g.pose().translate(0f, top);
			g.pose().scale(1f, pixel);
			shape.accept(paint);
			g.pose().popMatrix();
		};
		HudText.Shade shade = HudText.shade(config);
		if (shade != HudText.Shade.NONE) {
			float step = (shade == HudText.Shade.THIN ? 1 : pixels) * pixel;
			int strength = shade == HudText.Shade.THIN ? 0x50 : 0x80;
			shadowed(g, shade, step, strength, inPixels);
		}
		inPixels.accept(IntUnaryOperator.identity());
	}

	private static void cut(boolean[] columns, int from, int to) {
		for (int i = Math.max(0, from); i <= Math.min(columns.length - 1, to); i++) {
			columns[i] = true;
		}
	}

	// ---- D 方位磁針 ----

	private static final int NEEDLE_GAP = 4;

	/**
	 * 盤の直径（奇数）。リングとフラットは行の高さ 2 つぶん + 1、文字盤は文字を読めるように行の高さの 2.5 倍
	 * （画素の倍率 2 で N と E が見分けられる大きさ）。
	 */
	private static int dialDiameter(TidbitHudConfig config, NeedleStyle style) {
		int lh = config.text.font.lineHeight;
		return style == NeedleStyle.DIAL ? (int) Math.ceil(lh * 2.5) | 1 : lh * 2 + 1;
	}

	/** 方位磁針の盤（見た目は 3 種）。横に、いまの方角の文字（消せる）。 */
	private static void drawNeedle(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, Spec spec, int x, int y, float yaw) {
		int d = dialDiameter(config, spec.needle());
		drawDial(g, config, spec.needle(), x, y, d, HudMath.bearing(yaw));
		if (!spec.headingLabel()) {
			return;
		}

		// 横に、いまの方角（幅は、どの方角でも変わらないよう左寄せで描く）
		String now = HudMath.heading(yaw).label(spec.notation());
		HudText.draw(g, font, config.text.font, now, x + d + NEEDLE_GAP, y + HudText.centerTop(config.text.font, d),
				0xFF000000 | config.text.color, HudText.shade(config));
	}

	/** (x, y) を左上にした直径 d の盤を、bearing（プレイヤーの方位）に合わせて画面の画素で描く。 */
	private static void drawDial(GuiGraphicsExtractor g, TidbitHudConfig config, NeedleStyle style, int x, int y, int d,
			float bearing) {
		float k = pixelScale(g);
		int dots = Math.max(1, Math.round(k));
		// 直径は奇数の画素にして、中心と上下左右の端を画素にそろえる
		int size = Math.round(d * k);
		size -= 1 - size % 2;

		g.pose().pushMatrix();
		g.pose().translate(snap(x, g.pose().m00(), g.pose().m20()), snap(y, g.pose().m11(), g.pose().m21()));
		g.pose().scale(1f / k, 1f / k);
		NeedleDial.draw(g, config, style, size, dots, Math.round(bearing));
		g.pose().popMatrix();
	}
}
