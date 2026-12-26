package io.github.tep3idev.tidbithud;

import java.util.List;
import java.util.Locale;

/**
 * パーツの種類。パーツ = 画面に置く 1 つのかたまりで、1 つの情報（COORDS〜FPS）か、コンパス（COMPASS）か、
 * 複数の情報を 1 枚にまとめた GROUP。宣言の順が「追加」の一覧の順。
 */
public enum PartKind {
	COORDS,
	FACING,
	BIOME,
	/** ゲーム内の日数と時刻。 */
	TIME,
	/** 次の日没 / 夜明けまで（近い方を 1 行で）。 */
	SUN,
	/** PC の時計の時刻。 */
	REAL,
	/** 足もとのブロック光（0 のとき「敵が湧く」）。 */
	LIGHT,
	FPS,
	/** 方角のコンパス（デザインは options の design）。 */
	COMPASS,
	/** いくつかの情報を 1 枚（カード・文字だけ・1 行）にまとめたもの。まとめる情報は items。 */
	GROUP;

	/** 1 つの情報を出すパーツの種類（グループの中身にできるもの）。 */
	public static final List<PartKind> INFO = List.of(COORDS, FACING, BIOME, TIME, SUN, REAL, LIGHT, FPS);

	/** 言語ファイルのキーの末尾（coords, sun, ...）。 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** 1 つの情報を出す種類か（コンパス・グループではない）。 */
	public boolean isInfo() {
		return this != COMPASS && this != GROUP;
	}

	/** 段 5 までの項目名（COORDINATES, SUNSET, ...）に当たる種類。日没まで・夜明けまでは SUN。知らない名前は null。 */
	public static PartKind fromLegacyItem(String legacyName) {
		if (legacyName == null) {
			return null;
		}
		return switch (legacyName) {
			case "COORDINATES" -> COORDS;
			case "FACING" -> FACING;
			case "COMPASS" -> COMPASS;
			case "BIOME" -> BIOME;
			case "TIME" -> TIME;
			case "SUNSET", "SUNRISE" -> SUN;
			case "REAL_TIME" -> REAL;
			case "BRIGHTNESS" -> LIGHT;
			case "FPS" -> FPS;
			default -> null;
		};
	}
}
