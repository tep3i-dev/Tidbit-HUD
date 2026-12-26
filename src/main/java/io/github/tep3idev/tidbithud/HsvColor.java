package io.github.tep3idev.tidbithud;

/**
 * 文字の色を、色合い hue（0 以上 360 未満の度）・鮮やかさ saturation・明るさ value（どちらも 0〜1）で表したもの。
 * 端数のまま持つので、RGB から作って {@link #rgb()} で戻すと元の色になる。
 */
public record HsvColor(double hue, double saturation, double value) {
	/** 色合いのつまみの最大（360 度は 0 度と同じ色なので含めない）。 */
	public static final int HUE_MAX = 359;

	/**
	 * RGB（0xRRGGBB）から作る。灰色では色合いが、黒では色合いと鮮やかさが決まらないので、previous の値を引き継ぐ
	 * （previous が null なら 0）。
	 */
	public static HsvColor of(int rgb, HsvColor previous) {
		int r = rgb >> 16 & 0xFF;
		int g = rgb >> 8 & 0xFF;
		int b = rgb & 0xFF;
		int max = Math.max(r, Math.max(g, b));
		int delta = max - Math.min(r, Math.min(g, b));
		double hue = previous == null ? 0 : previous.hue;
		if (max == 0) {
			return new HsvColor(hue, previous == null ? 0 : previous.saturation, 0);
		}
		if (delta != 0) {
			double sector;
			if (max == r) {
				sector = (g - b) / (double) delta + (g < b ? 6 : 0);
			} else if (max == g) {
				sector = (b - r) / (double) delta + 2;
			} else {
				sector = (r - g) / (double) delta + 4;
			}
			hue = sector * 60;
		}
		return new HsvColor(hue, delta / (double) max, max / 255.0);
	}

	/** RGB（0xRRGGBB）。 */
	public int rgb() {
		return channel(5) << 16 | channel(3) << 8 | channel(1);
	}

	/** n は赤 5・緑 3・青 1。 */
	private int channel(int n) {
		double k = (n + hue / 60) % 6;
		double factor = 1 - saturation * Math.max(0, Math.min(1, Math.min(k, 4 - k)));
		return (int) Math.round(value * factor * 255);
	}

	public int hueDegrees() {
		return (int) Math.min(HUE_MAX, Math.round(hue));
	}

	public int saturationPercent() {
		return (int) Math.round(saturation * 100);
	}

	public int valuePercent() {
		return (int) Math.round(value * 100);
	}

	public HsvColor withHue(int degrees) {
		return new HsvColor(degrees, saturation, value);
	}

	public HsvColor withSaturation(int percent) {
		return new HsvColor(hue, percent / 100.0, value);
	}

	public HsvColor withValue(int percent) {
		return new HsvColor(hue, saturation, percent / 100.0);
	}
}
