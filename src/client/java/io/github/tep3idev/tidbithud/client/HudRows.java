package io.github.tep3idev.tidbithud.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.resources.language.I18n;

import io.github.tep3idev.tidbithud.BiomeNameMode;
import io.github.tep3idev.tidbithud.DayTimeMode;
import io.github.tep3idev.tidbithud.FpsMeter;
import io.github.tep3idev.tidbithud.HudMath;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudMath.Heading;
import io.github.tep3idev.tidbithud.HudMath.SunEvent;
import io.github.tep3idev.tidbithud.HudMath.TimeInfo;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.PartKind;

/**
 * パーツが出す情報の行（色つきの文字の並び）。見た目（カード・文字だけ・1 行）によらず同じ内容で、描画側が並べ方を決める。
 * 無効な情報（時間の流れないディメンションの日没 / 夜明け）は行を持たない。
 */
public final class HudRows {
	/** X / Y / Z の文字の色（パーツの axisColor がオンのとき）。 */
	public static final int COLOR_X = 0xFFE57373;
	public static final int COLOR_Y = 0xFF81C784;
	public static final int COLOR_Z = 0xFF64B5F6;
	/** 本文の既定の文字色（設定の text.color の初期値と同じ）。 */
	public static final int COLOR_TEXT = 0xFFE8E8E8;
	/** 補助の文字（軸・換算・日没まで）の色。 */
	public static final int COLOR_DIM = 0xFFA0A8B4;
	/** 「敵が湧く」の札の色。 */
	public static final int COLOR_BADGE = 0xFFFFFFFF;
	public static final int BADGE_BACKGROUND = 0xFFA94442;

	/** 同じ色の文字の 1 かたまり。badge のときは赤い札の上に描く。 */
	public record Segment(String text, int color, boolean badge) {
		public Segment(String text, int color) {
			this(text, color, false);
		}
	}

	/** 1 つの情報。main は本文、sub は小さく補足する行（なければ空）。 */
	public record Row(HudIcon icon, List<Segment> main, List<Segment> sub) {
	}

	private HudRows() {
	}

	/** パーツが出す行（上から）。1 つの情報のパーツは 1 行、グループは items の順、コンパスは無し。 */
	public static List<Row> rowsOf(HudPart part, HudData data, TidbitHudConfig config) {
		List<Row> rows = new ArrayList<>();
		for (PartKind kind : part.infoKinds()) {
			Row row = rowOf(kind, part, data, config);
			if (row != null) {
				rows.add(row);
			}
		}
		return rows;
	}

	/** 1 つの情報の行。part は切り替え（nether・axisColor・notation・biomeName・fpsColor・fpsDecimal・spawnLabel・dayTime）の持ち主。出せない情報（夜明けの無いディメンションの日没など）は null。 */
	public static Row rowOf(PartKind kind, HudPart part, HudData data, TidbitHudConfig config) {
		int valueColor = 0xFF000000 | config.text.color;
		return switch (kind) {
			case COORDS -> coordinates(data, valueColor, part.axisColor(), part.nether());
			case FACING -> facing(data, valueColor, part.notation());
			case BIOME -> biome(data, valueColor, part.biomeName());
			case TIME -> time(data, valueColor, part.dayTime());
			case SUN -> sun(data, valueColor);
			case REAL -> realTime(data, valueColor);
			case LIGHT -> brightness(data, valueColor, part.spawnLabel());
			case FPS -> fps(data, valueColor, part.fpsColor(), part.fpsDecimal());
			// コンパス・グループは行を持たない（描画側が帯・磁針・まとまりとして描く）
			case COMPASS, GROUP -> null;
		};
	}

	/** 座標。axisColor でないときは X / Y / Z の文字も本文の色にする。 */
	private static Row coordinates(HudData d, int valueColor, boolean axisColor, boolean withConverted) {
		List<Segment> main = List.of(
				new Segment("X ", axisColor ? COLOR_X : valueColor), new Segment(d.x() + "  ", valueColor),
				new Segment("Y ", axisColor ? COLOR_Y : valueColor), new Segment(d.y() + "  ", valueColor),
				new Segment("Z ", axisColor ? COLOR_Z : valueColor), new Segment(String.valueOf(d.z()), valueColor));
		List<Segment> sub = List.of();
		if (withConverted) {
			int[] converted = HudMath.convertedXZ(d.dimension(), d.x(), d.z());
			if (converted != null) {
				String key = d.dimension() == HudMath.DimensionKind.OVERWORLD
						? "tidbithud.hud.converted.nether"
						: "tidbithud.hud.converted.overworld";
				sub = List.of(new Segment(I18n.get(key, converted[0], converted[1]), COLOR_DIM));
			}
		}
		return new Row(HudIcon.COORDINATES, main, sub);
	}

	/** 向き。日本語・英語の表記では名前に進む向きの軸を添える。XZ の表記は、名前がそのまま軸なので軸だけ。 */
	private static Row facing(HudData d, int valueColor, CompassNotation notation) {
		Heading heading = HudMath.heading(d.yaw());
		if (notation == CompassNotation.XZ) {
			return new Row(HudIcon.FACING, List.of(new Segment(heading.label(notation), valueColor)), List.of());
		}
		return new Row(HudIcon.FACING, List.of(
				new Segment(heading.label(notation), valueColor),
				new Segment("  " + heading.axis, COLOR_DIM)), List.of());
	}

	/** バイオーム名。翻訳名（ゲームの言語）・英語名・コード名から選ぶ。 */
	private static Row biome(HudData d, int valueColor, BiomeNameMode mode) {
		String name = switch (mode) {
			case JA -> d.biomeName();
			case EN -> BiomeNames.english(d.biomeId());
			case ID -> d.biomeId();
		};
		return new Row(HudIcon.BIOME, List.of(new Segment(name, valueColor)), List.of());
	}

	/** ゲーム内の日数と時刻。片方だけを出すこともできる。 */
	private static Row time(HudData d, int valueColor, DayTimeMode mode) {
		TimeInfo t = HudMath.timeOfDay(d.clockTicks());
		String clock = switch (mode) {
			case BOTH -> I18n.get("tidbithud.hud.time", t.day(), HudMath.formatClock(t.hour(), t.minute()));
			case DAY -> I18n.get("tidbithud.hud.day", t.day());
			case TIME -> HudMath.formatClock(t.hour(), t.minute());
		};
		return new Row(HudIcon.TIME, List.of(new Segment(clock, valueColor)), List.of());
	}

	/** 近い方の日没 / 夜明けまでのゲーム内の時間（h:mm）。時間の流れないディメンションでは出さない。 */
	private static Row sun(HudData d, int valueColor) {
		if (!d.timeFlows()) {
			return null;
		}
		SunEvent next = HudMath.nextSunEvent(d.clockTicks());
		String key = next.sunset() ? "tidbithud.hud.until_sunset" : "tidbithud.hud.until_sunrise";
		HudIcon icon = next.sunset() ? HudIcon.SUNSET : HudIcon.SUNRISE;
		return new Row(icon, List.of(new Segment(I18n.get(key, HudMath.formatDuration(next.ticks())), valueColor)),
				List.of());
	}

	private static Row realTime(HudData d, int valueColor) {
		String clock = HudMath.formatRealClock(d.realMinuteOfDay() / 60, d.realMinuteOfDay() % 60);
		return new Row(HudIcon.REAL_TIME, List.of(new Segment(clock, valueColor)), List.of());
	}

	private static Row brightness(HudData d, int valueColor, boolean spawnLabel) {
		List<Segment> main = new ArrayList<>();
		main.add(new Segment(I18n.get("tidbithud.hud.light", d.blockLight()), valueColor));
		if (spawnLabel && HudMath.canSpawnHostile(d.blockLight())) {
			main.add(new Segment(" ", valueColor));
			main.add(new Segment(I18n.get("tidbithud.hud.spawn"), COLOR_BADGE, true));
		}
		return new Row(HudIcon.BRIGHTNESS, main, List.of());
	}

	/** FPS。fpsColor のとき速さで色分け、そうでなければ文字の色のまま。decimal なら小数点 1 位まで。 */
	private static Row fps(HudData d, int valueColor, boolean colored, boolean decimal) {
		int color = colored ? HudMath.fpsColor(decimal ? FpsMeter.wholeShown(d.fpsPrecise()) : d.fps()) : valueColor;
		String text = decimal
				? I18n.get("tidbithud.hud.fps_decimal", FpsMeter.format(d.fpsPrecise()))
				: I18n.get("tidbithud.hud.fps", d.fps());
		return new Row(HudIcon.FPS, List.of(new Segment(text, color)), List.of());
	}
}
