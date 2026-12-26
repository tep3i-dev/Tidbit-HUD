package io.github.tep3idev.tidbithud;

import java.util.Locale;

/** コンパスのデザイン（設定の「見た目」タブで選ぶ）。方角の表記はどれにも効く。 */
public enum CompassDesign {
	/** A シンプル（既定）。板の帯に 8 方位の名前。 */
	BAND,
	/** B 目盛り（背景なし）。15° ごとの目盛りと角度の数字、いまの方角を少し大きく。 */
	TICKS,
	/** C ライン（背景なし）。細い線の高さの東西南北。 */
	LINE,
	/** D 方位磁針（背景なし）。細い輪の中の針が回り、横にいまの方角。 */
	NEEDLE;

	/** 言語ファイルのキーの末尾。 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
