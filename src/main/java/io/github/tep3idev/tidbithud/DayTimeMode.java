package io.github.tep3idev.tidbithud;

/** ゲーム内の「日数と時刻」の出し方（パーツの options の dayTime）。 */
public enum DayTimeMode {
	/** 日数と時刻の両方（既定）。 */
	BOTH,
	/** 日数だけ。 */
	DAY,
	/** 時刻だけ。 */
	TIME;

	/** 保存された名前から。知らない名前・null は既定（BOTH）。 */
	public static DayTimeMode parse(String name) {
		if (name != null) {
			try {
				return valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない名前は既定
			}
		}
		return BOTH;
	}

	public String id() {
		return name();
	}
}
