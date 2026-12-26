package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * 文字の大きさの計算（Minecraft に依らない純粋な関数）。
 *
 * <p>設定には大きさを % で保存する（標準 = 100%。GUI スケールがいくつでも、標準は等倍）。描くときは「画素の倍率 k」
 * （フォントの 1 ドットを画面の何画素にするか）= % × GUI スケール / 100 で描く。k が整数のときはドットが画素にぴったり
 * そろって「くっきり」、整数でないときはドットの幅が 1 画素ずつ不揃いになる（大きいほど目立たない）。
 * 選べる大きさは 5% 刻み（{@link #SLIDER_MIN_PERCENT}〜{@link #SLIDER_MAX_PERCENT}）に、いまの GUI スケールで k が整数になる値
 * （GUI スケール 3 なら 33%・67% …）を足したもの。k が整数に近い（% で 0.5 以内）値は、k をその整数に合わせる。
 */
public final class TextScale {
	/** 標準の大きさ（%）。GUI スケールがいくつでも、k = GUI スケール（等倍）になる。 */
	public static final int NORMAL_PERCENT = 100;
	/** 保存してよい % の範囲（壊れた設定を防ぐ）。 */
	public static final int MIN_PERCENT = 1;
	public static final int MAX_PERCENT = 400;
	/** スライダーで選べる範囲と刻み（%）。 */
	public static final int SLIDER_MIN_PERCENT = 25;
	public static final int SLIDER_MAX_PERCENT = 300;
	public static final int STEP_PERCENT = 5;
	/** k の下限（これより小さい文字は読めない）。 */
	private static final float MIN_DOTS = 0.25f;
	/** k が整数に近いと見なす % の幅。 */
	private static final double CRISP_TOLERANCE = 0.5;

	private TextScale() {
	}

	/** k を画面に出す % にしたもの（k / GUI スケール × 100 を整数に丸める）。 */
	public static int percentOf(int pixelScale, int guiScale) {
		return (int) Math.round(pixelScale * 100.0 / Math.max(1, guiScale));
	}

	/** 画素の倍率 k。整数に近ければぴったり整数にする。 */
	public static float dots(int percent, int guiScale) {
		int gs = Math.max(1, guiScale);
		double exact = clampPercent(percent) * gs / 100.0;
		long nearest = Math.round(exact);
		if (nearest >= 1 && Math.abs(percent - percentOf((int) nearest, gs)) <= CRISP_TOLERANCE) {
			return nearest;
		}
		return (float) Math.max(exact, MIN_DOTS);
	}

	/** この大きさで、ドットが画素にぴったりそろうか（k が整数）。 */
	public static boolean isCrisp(int percent, int guiScale) {
		float k = dots(percent, guiScale);
		return k == Math.rint(k);
	}

	/**
	 * スライダーで選べる大きさ（%）を小さい順に。5% 刻みに、いまの GUI スケールで k が整数になる値と、
	 * extra（いまの値。5% 刻みでなくても選べる形で残す）を足す。
	 */
	public static List<Integer> sliderSteps(int guiScale, int extra) {
		int gs = Math.max(1, guiScale);
		TreeSet<Integer> steps = new TreeSet<>();
		for (int p = SLIDER_MIN_PERCENT; p <= SLIDER_MAX_PERCENT; p += STEP_PERCENT) {
			steps.add(p);
		}
		for (int k = 1; percentOf(k, gs) <= SLIDER_MAX_PERCENT; k++) {
			steps.add(percentOf(k, gs));
		}
		steps.add(clampPercent(extra));
		return new ArrayList<>(steps);
	}

	/** steps の中で percent にいちばん近い値の番号。 */
	public static int nearestIndex(List<Integer> steps, int percent) {
		int best = 0;
		for (int i = 1; i < steps.size(); i++) {
			if (Math.abs(steps.get(i) - percent) < Math.abs(steps.get(best) - percent)) {
				best = i;
			}
		}
		return best;
	}

	/** プリセットの大きさを、いまの GUI スケールのくっきりの値に寄せる幅（%）の上限。 */
	public static final int SNAP_MAX_SHIFT = 10;

	/**
	 * percent に近い、GUI スケール guiScale でくっきり（k が整数）になる大きさ（%）に寄せる。
	 * すでにくっきりなら、または maxShift（%）以内にくっきりの値が無ければそのまま。同じ近さなら小さい方。
	 */
	public static int snapToCrisp(int percent, int guiScale, int maxShift) {
		int gs = Math.max(1, guiScale);
		if (isCrisp(percent, gs)) {
			return percent;
		}
		int best = percent;
		int bestShift = maxShift + 1;
		for (int k = 1; percentOf(k, gs) <= MAX_PERCENT; k++) {
			int candidate = percentOf(k, gs);
			int shift = Math.abs(candidate - percent);
			if (shift < bestShift || (shift == bestShift && candidate < best)) {
				best = candidate;
				bestShift = shift;
			}
		}
		return bestShift <= maxShift ? best : percent;
	}

	/** 保存してよい範囲に収める。 */
	public static int clampPercent(int percent) {
		return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent));
	}

	/**
	 * 段 4 までの設定（SMALL / NORMAL / LARGE）を % にする。当時の倍率は GUI スケールで変わったが、
	 * GUI スケール 3 のとき（小 = 2/3、大 = 4/3）に合わせる。読めない値は標準。
	 */
	public static int legacyPercent(String legacyName) {
		if (legacyName == null) {
			return NORMAL_PERCENT;
		}
		return switch (legacyName) {
			case "SMALL" -> 67;
			case "LARGE" -> 133;
			default -> NORMAL_PERCENT;
		};
	}
}
