package io.github.tep3idev.tidbithud;

/** 全体の見た目の値の範囲。設定ファイルの読み込みと、プリセットの読み込みで同じものを使う。 */
public final class LookRanges {
	public static final int OPACITY_MAX = 100;

	private LookRanges() {
	}

	/** 板の濃さ（%）を範囲に収める。 */
	public static int opacity(int value) {
		return Math.max(0, Math.min(value, OPACITY_MAX));
	}

	/** 色を RGB（0xRRGGBB）にする。 */
	public static int rgb(int value) {
		return value & 0xFFFFFF;
	}
}
