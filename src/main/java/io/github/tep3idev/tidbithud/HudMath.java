package io.github.tep3idev.tidbithud;

import java.util.Locale;

/**
 * HUD の情報の計算。Minecraft のクラスに依らない純粋な関数だけを置く（テストしやすいように）。
 */
public final class HudMath {
	private HudMath() {
	}

	// ---- 向き ----

	/** 方角の表記（設定。選んでいないときはゲームの言語に合わせる）。 */
	public enum CompassNotation {
		/** 北・北東・東… */
		JAPANESE,
		/** N・NE・E…（向きの行では North・Northeast…）。 */
		ENGLISH,
		/** 北 = -Z、東 = +X、南 = +Z、西 = -X。斜めは -Z+X のように Z・X の順。 */
		XZ;

		/** ゲームの言語のコード（ja_jp など）に合わせた既定の表記。日本語と、分からないとき（null）は JAPANESE、ほかは ENGLISH。 */
		public static CompassNotation forLanguage(String code) {
			return code == null || code.startsWith("ja") ? JAPANESE : ENGLISH;
		}
	}

	/** 8 方位。bearing は北を 0 度として時計回り。 */
	public enum Heading {
		N(0, "北", "N", "North", "-Z"),
		NE(45, "北東", "NE", "Northeast", "-Z+X"),
		E(90, "東", "E", "East", "+X"),
		SE(135, "南東", "SE", "Southeast", "+Z+X"),
		S(180, "南", "S", "South", "+Z"),
		SW(225, "南西", "SW", "Southwest", "+Z-X"),
		W(270, "西", "W", "West", "-X"),
		NW(315, "北西", "NW", "Northwest", "-Z-X");

		public final int bearing;
		private final String japanese;
		private final String englishShort;
		private final String englishLong;
		/** その方向へ進むときに増減する座標軸（北 = -Z、東 = +X、南 = +Z、西 = -X。斜めは Z・X の順）。 */
		public final String axis;

		Heading(int bearing, String japanese, String englishShort, String englishLong, String axis) {
			this.bearing = bearing;
			this.japanese = japanese;
			this.englishShort = englishShort;
			this.englishLong = englishLong;
			this.axis = axis;
		}

		/** 向きの行に出す名前。 */
		public String label(CompassNotation notation) {
			return switch (notation) {
				case JAPANESE -> japanese;
				case ENGLISH -> englishLong;
				case XZ -> axis;
			};
		}

		/** コンパス帯の目盛りに出す名前（英語は短く）。 */
		public String shortLabel(CompassNotation notation) {
			return notation == CompassNotation.ENGLISH ? englishShort : label(notation);
		}
	}

	/** Minecraft の yaw（0 = 南、90 = 西、180 = 北、270 = 東）から、北を 0 度とする時計回りの角度（0 以上 360 未満）にする。 */
	public static float bearing(float yaw) {
		float b = (yaw + 180f) % 360f;
		return b < 0 ? b + 360f : b;
	}

	public static Heading heading(float yaw) {
		int index = (int) Math.floor((bearing(yaw) + 22.5f) / 45f) % 8;
		return Heading.values()[index];
	}

	/** 目標の角度（bearing）が、いま向いている角度からどれだけ右（正）か左（負）か。-180 以上 180 未満。 */
	public static float relativeBearing(float target, float player) {
		float d = (target - player) % 360f;
		if (d >= 180f) {
			d -= 360f;
		} else if (d < -180f) {
			d += 360f;
		}
		return d;
	}

	// ---- 時刻 ----

	/** 日数（1 始まり）と時刻。 */
	public record TimeInfo(long day, int hour, int minute) {
	}

	/** 1 日の長さ（tick）。1000 tick = 1 時間。 */
	public static final long DAY_TICKS = 24000L;
	/** 日没（18:00）の tick。 */
	public static final long SUNSET_TICK = 12000L;
	/** 夜明け（6:00）の tick。1 日の 0 tick と同じ。 */
	public static final long SUNRISE_TICK = DAY_TICKS;

	/** 0 tick = 6:00。1 日 = 24000 tick（1000 tick = 1 時間）。 */
	public static TimeInfo timeOfDay(long ticks) {
		long day = Math.floorDiv(ticks, DAY_TICKS) + 1;
		long inDay = Math.floorMod(ticks, DAY_TICKS);
		int hour = (int) ((inDay / 1000 + 6) % 24);
		int minute = (int) ((inDay % 1000) * 60 / 1000);
		return new TimeInfo(day, hour, minute);
	}

	/** 次の日没（12000 tick）までの tick。日没の瞬間と、夜（12000 以降）は、次の日の日没までを数える。 */
	public static long untilSunset(long ticks) {
		long inDay = Math.floorMod(ticks, DAY_TICKS);
		return inDay < SUNSET_TICK ? SUNSET_TICK - inDay : DAY_TICKS + SUNSET_TICK - inDay;
	}

	/** 次の夜明け（24000 tick = 次の日の 0 tick）までの tick。夜明けの瞬間は 1 日ぶん（24:00）。 */
	public static long untilSunrise(long ticks) {
		return SUNRISE_TICK - Math.floorMod(ticks, DAY_TICKS);
	}

	/** 次に来る日没 / 夜明け（近い方）。sunset が true なら日没、false なら夜明け。ticks はそこまでの tick。 */
	public record SunEvent(boolean sunset, long ticks) {
	}

	/**
	 * 日没（12000 tick）と夜明け（24000 tick）のうち、近い方までの時間。昼（0〜12000 未満）は日没、
	 * 日没の瞬間と夜（12000 以降）は夜明け。
	 */
	public static SunEvent nextSunEvent(long ticks) {
		long inDay = Math.floorMod(ticks, DAY_TICKS);
		return inDay < SUNSET_TICK ? new SunEvent(true, SUNSET_TICK - inDay) : new SunEvent(false, SUNRISE_TICK - inDay);
	}

	/** 時刻を「h:mm」にする（分は必ず 2 桁。7 時 0 分は「7:00」）。 */
	public static String formatClock(int hour, int minute) {
		return String.format(Locale.ROOT, "%d:%02d", hour, minute);
	}

	/** PC の時計の時刻を「HH:MM」にする（時も 2 桁）。 */
	public static String formatRealClock(int hour, int minute) {
		return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
	}

	/** tick を「h:mm」にする（1000 tick = 1 時間）。 */
	public static String formatDuration(long ticks) {
		long t = Math.max(0, ticks);
		return String.format(Locale.ROOT, "%d:%02d", t / 1000, (t % 1000) * 60 / 1000);
	}

	// ---- 換算座標 ----

	public enum DimensionKind {
		OVERWORLD,
		NETHER,
		OTHER
	}

	/**
	 * 換算座標 {x, z}。オーバーワールドではネザーの位置（÷8）、ネザーではオーバーワールドの位置（×8）。
	 * エンドなどその他では null（出さない）。
	 */
	public static int[] convertedXZ(DimensionKind dimension, int blockX, int blockZ) {
		return switch (dimension) {
			case OVERWORLD -> new int[] {Math.floorDiv(blockX, 8), Math.floorDiv(blockZ, 8)};
			case NETHER -> new int[] {blockX * 8, blockZ * 8};
			case OTHER -> null;
		};
	}

	// ---- FPS ----

	public static final int FPS_GOOD = 0xFF8BD17C;
	public static final int FPS_OK = 0xFFE6C35C;
	public static final int FPS_BAD = 0xFFE57373;

	/** 60 以上は緑、30〜59 は黄、30 未満は赤（ARGB）。 */
	public static int fpsColor(int fps) {
		if (fps >= 60) {
			return FPS_GOOD;
		}
		if (fps >= 30) {
			return FPS_OK;
		}
		return FPS_BAD;
	}

	// ---- 明るさ ----

	/** 足もとのブロック光が 0 のとき、敵が湧く。 */
	public static boolean canSpawnHostile(int blockLight) {
		return blockLight <= 0;
	}
}
