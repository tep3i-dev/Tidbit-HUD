package io.github.tep3idev.tidbithud;

/** 文字色のモノクロ変換（輝度で灰色にする。アルファは保つ）。 */
public final class Monochrome {
	private Monochrome() {
	}

	/** ARGB を、輝度（ITU-R BT.601: 0.299 R + 0.587 G + 0.114 B）の灰色の ARGB にする。アルファはそのまま。 */
	public static int gray(int argb) {
		int r = argb >> 16 & 0xFF;
		int g = argb >> 8 & 0xFF;
		int b = argb & 0xFF;
		int y = (299 * r + 587 * g + 114 * b + 500) / 1000;
		return (argb & 0xFF000000) | y << 16 | y << 8 | y;
	}

	/** monochrome が true のときだけ灰色にする。 */
	public static int apply(boolean monochrome, int argb) {
		return monochrome ? gray(argb) : argb;
	}
}
