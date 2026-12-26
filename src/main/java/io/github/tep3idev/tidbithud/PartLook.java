package io.github.tep3idev.tidbithud;

import java.util.Locale;

/** パーツの描き方（コンパスは見た目の代わりにデザインを持つ）。 */
public enum PartLook {
	/** 半透明の板にアイコンと値を並べる。 */
	CARD,
	/** 文字だけ（縁取りつき）。 */
	TEXT,
	/** 「│」区切りで 1 行。 */
	LINE;

	/** 言語ファイルのキーの末尾。 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
