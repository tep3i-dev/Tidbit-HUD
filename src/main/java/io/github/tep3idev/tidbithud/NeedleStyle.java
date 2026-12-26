package io.github.tep3idev.tidbithud;

import java.util.Locale;

/** 方位磁針の見た目（コンパスのデザインが方位磁針のときに選ぶ。パーツの options の needleStyle）。 */
public enum NeedleStyle {
	/** リング（既定）。透ける輪の中の針。 */
	RING,
	/** フラット。平らな塗りのアイコン風。 */
	FLAT,
	/** 文字盤。黒い縁の白い盤が、文字と目盛りごと回る。 */
	DIAL;

	/** 保存された名前から。知らない名前・null は既定（RING）。 */
	public static NeedleStyle parse(String name) {
		if (name != null) {
			try {
				return valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない名前は既定
			}
		}
		return RING;
	}

	/** 言語ファイルのキーの末尾。 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
