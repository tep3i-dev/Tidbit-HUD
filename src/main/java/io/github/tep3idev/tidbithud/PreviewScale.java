package io.github.tep3idev.tidbithud;

/**
 * 設定画面のプレビューで、HUD の 1 ドット（フォントの 1 ドット）を画面の何画素で描くか。
 * 実際の画面と同じ割合なら 1 画素（文字が小さい）になるので、枠に余裕があれば 2 画素（くっきり 2 倍）にする。
 * 2 画素にすると、仮の画面は実際より小さくなる（置き場所の重なりは実際より出やすい）。
 */
public final class PreviewScale {
	/** 2 画素で描くとき、仮の画面（GUI の座標）の幅がこれ以上になること。これより狭いと置き場所が窮屈すぎる。 */
	public static final int MIN_VIRTUAL_WIDTH = 240;

	private PreviewScale() {
	}

	/**
	 * @param frameW 枠の幅（GUI の座標）
	 * @param guiScale 画面の GUI スケール（GUI の 1 = 画面の何画素か）
	 * @param screenWidth 画面の幅（GUI の座標）
	 * @return 1 ドットを描く画面の画素数（1 または 2）
	 */
	public static int dots(int frameW, int guiScale, int screenWidth) {
		int faithful = Math.max(1, Math.round(frameW * guiScale / (float) screenWidth));
		if (faithful >= 2) {
			return faithful;
		}
		// 2 画素: 仮の画面の幅 = 枠の幅 * guiScale / 2
		return frameW * guiScale / 2 >= MIN_VIRTUAL_WIDTH ? 2 : 1;
	}

	/**
	 * {@link #dots(int, int, int)} の、重なりを避ける版。割合どおりより大きい画素数（2）にすると仮の画面が狭くなり、
	 * 実際の画面では重ならない置き場所がプレビューで重なることがある。そのときは割合どおりの画素数に戻す。
	 * 実際の画面でも重なる配置（realOverlaps）は、どちらにしても重なるので大きい方のままにする。
	 *
	 * @param overlapsAt 画素数 d で描いたときの仮の画面で、置き場所が重なるか
	 * @param realOverlaps 実際の画面で、置き場所が重なるか
	 */
	public static int dots(int frameW, int guiScale, int screenWidth, java.util.function.IntPredicate overlapsAt,
			boolean realOverlaps) {
		int preferred = dots(frameW, guiScale, screenWidth);
		int faithful = Math.max(1, Math.round(frameW * guiScale / (float) screenWidth));
		if (preferred > faithful && !realOverlaps && overlapsAt.test(preferred)) {
			return faithful;
		}
		return preferred;
	}

	/** 外枠 {x, y, 幅, 高さ} のどれか 2 つが重なるか（接するだけは重ならない）。 */
	public static boolean anyOverlap(java.util.List<int[]> boxes) {
		for (int i = 0; i < boxes.size(); i++) {
			for (int j = i + 1; j < boxes.size(); j++) {
				int[] a = boxes.get(i);
				int[] b = boxes.get(j);
				if (a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3]) {
					return true;
				}
			}
		}
		return false;
	}
}
