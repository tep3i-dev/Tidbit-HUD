package io.github.tep3idev.tidbithud;

/** バイオーム名の出し方（パーツの options の biomeName）。 */
public enum BiomeNameMode {
	/** ゲームの言語での名前（既定）。 */
	JA,
	/** 英語の名前（ゲームの言語に関係なく en_us の名前）。 */
	EN,
	/** コード名（minecraft:plains の形）。 */
	ID;

	/** 保存された名前から。知らない名前・null は既定（JA）。 */
	public static BiomeNameMode parse(String name) {
		if (name != null) {
			try {
				return valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない名前は既定
			}
		}
		return JA;
	}

	/** 言語ファイルのキーの末尾。 */
	public String id() {
		return name();
	}
}
