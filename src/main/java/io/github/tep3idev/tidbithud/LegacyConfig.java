package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 段 5 までの設定（schema 0〜3）の読み込み用の形と、パーツ（schema 4）への変換。
 * 古い設定ファイルを Gson で読むための入れ物（Lines・Split・Spot）と、変換の純粋な関数だけを置く。
 * Minecraft に依らないので JUnit で試せる。変換した後は、設定画面もファイルも新しい形だけを使う。
 */
public final class LegacyConfig {
	private LegacyConfig() {
	}

	/** 段 5 までの項目名（宣言の順 = 既定の並び順）。 */
	public static final List<String> ITEMS = List.of("COORDINATES", "FACING", "COMPASS", "BIOME", "TIME", "SUNSET",
			"SUNRISE", "REAL_TIME", "BRIGHTNESS", "FPS");

	/** 設定の lines（項目ごとの表示と、方角の表記・コンパスのデザイン）。既定は段 5 までの既定。 */
	public static final class Lines {
		public boolean coordinates = true;
		public boolean facing = true;
		public boolean compass = false;
		public boolean biome = true;
		public boolean time = true;
		public boolean sunset = true;
		public boolean sunrise = false;
		public boolean realTime = false;
		public boolean brightness = false;
		public boolean fps = true;
		/** 換算座標（ネザー ⇔ オーバーワールド）。 */
		public boolean converted = true;
		/** JAPANESE / ENGLISH / XZ（古い設定に無ければ null）。 */
		public String notation;
		/** BAND / TICKS / LINE / NEEDLE（廃止した値は BAND に読み替える）。 */
		public String compassDesign = "BAND";

		boolean get(String item) {
			return switch (item) {
				case "COORDINATES" -> coordinates;
				case "FACING" -> facing;
				case "COMPASS" -> compass;
				case "BIOME" -> biome;
				case "TIME" -> time;
				case "SUNSET" -> sunset;
				case "SUNRISE" -> sunrise;
				case "REAL_TIME" -> realTime;
				case "BRIGHTNESS" -> brightness;
				case "FPS" -> fps;
				default -> false;
			};
		}
	}

	/** 分割スタイルの 1 か所の描き方と大きさ。 */
	public static final class Spot {
		/** CARD / TEXT / LINE。 */
		public String style;
		public int sizePercent = TextScale.NORMAL_PERCENT;

		public Spot() {
		}

		public Spot(String style, int sizePercent) {
			this.style = style;
			this.sizePercent = sizePercent;
		}
	}

	/** 分割スタイルの設定。項目名 → 置き場所（HudAnchor の名前）、場所名 → 描き方と大きさ、項目名 → 項目ごとの大きさ（%）。 */
	public static final class Split {
		public Map<String, String> places;
		public Map<String, Spot> spots;
		public Map<String, Integer> itemSizes;
	}

	/** 段 4 の途中までの文字の色の既定（白）。 */
	static final int OLD_WHITE = 0xFFFFFF;
	/** 今の文字の色の既定（設定画面の「白」）。 */
	static final int WHITE = 0xE8E8E8;

	/** 文字の色。段 4 まで（schema 0）の既定の白は、今の「白」に読み替える（そのままだとカスタムの色として扱われる）。 */
	public static int textColor(int schema, int rgb) {
		return schema < 1 && rgb == OLD_WHITE ? WHITE : rgb;
	}

	/** 変換の入力。 */
	public record Input(
			/** 設定の形の版（0 = 段 4 まで。段 4 までは時刻の行が日没まで・夜明けまでも出していた）。 */
			int schema,
			/** CARD / TEXT / ONE_LINE / COMPASS / SPLIT。null・不明はカード。 */
			String style,
			Lines lines,
			/** 項目の並び順（上から）。null・抜け・重複・知らない名前は直す。 */
			List<String> order,
			Split split,
			/** カード・文字だけ・1 行のスタイルの位置（HudAnchor の名前）。null・不明は左上。 */
			String anchor,
			/** 全体の文字の大きさ（%）。 */
			int sizePercent) {
	}

	/** 旧設定の項目の、分割スタイルでの既定の置き場所。 */
	static HudAnchor defaultPlace(String item) {
		return switch (item) {
			case "COMPASS" -> HudAnchor.TOP;
			case "TIME", "SUNSET", "SUNRISE", "REAL_TIME", "FPS" -> HudAnchor.TOP_RIGHT;
			default -> HudAnchor.TOP_LEFT;
		};
	}

	/** 項目の並びを、全項目が 1 回ずつ入る形に直す（抜けは、既定の順で直前にある項目の後ろへ足す）。 */
	static List<String> fullOrder(List<String> saved) {
		List<String> result = new ArrayList<>();
		if (saved != null) {
			for (String item : saved) {
				if (item != null && ITEMS.contains(item) && !result.contains(item)) {
					result.add(item);
				}
			}
		}
		for (int i = 0; i < ITEMS.size(); i++) {
			String item = ITEMS.get(i);
			if (result.contains(item)) {
				continue;
			}
			int at = 0;
			for (int j = i - 1; j >= 0; j--) {
				int index = result.indexOf(ITEMS.get(j));
				if (index >= 0) {
					at = index + 1;
					break;
				}
			}
			result.add(at, item);
		}
		return result;
	}

	/** 旧設定をパーツの一覧にする。 */
	public static List<HudPart> toParts(Input in) {
		Lines lines = in.lines != null ? in.lines : new Lines();
		boolean sunset = lines.sunset;
		boolean sunrise = lines.sunrise;
		if (in.schema < 1) {
			// 段 4 までは「時刻」の行に日没・夜明けまでの補足行がついていたので、時刻が有効なら日没まで も出す
			sunset = lines.time;
			sunrise = false;
		}
		Set<String> shown = shownItems(lines, sunset, sunrise);
		List<String> order = fullOrder(in.order);
		String style = in.style == null ? "CARD" : in.style;
		List<HudPart> parts = switch (style) {
			case "SPLIT" -> splitParts(in, lines, order, shown);
			case "COMPASS" -> compassBandParts(in, lines, order, shown);
			default -> plainParts(in, lines, order, shown, style);
		};
		for (HudPart part : parts) {
			part.normalize();
		}
		return parts;
	}

	private static Set<String> shownItems(Lines lines, boolean sunset, boolean sunrise) {
		Set<String> shown = new java.util.HashSet<>();
		for (String item : ITEMS) {
			boolean on = switch (item) {
				case "SUNSET" -> sunset;
				case "SUNRISE" -> sunrise;
				default -> lines.get(item);
			};
			if (on) {
				shown.add(item);
			}
		}
		return shown;
	}

	private static HudAnchor anchorOf(String name, HudAnchor fallback) {
		HudAnchor anchor = HudAnchor.fromName(name);
		return anchor != null && anchor != HudAnchor.HOTBAR ? anchor : fallback;
	}

	private static PartLook lookOf(String name) {
		if (name != null) {
			try {
				return PartLook.valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない描き方はカード
			}
		}
		return PartLook.CARD;
	}

	/**
	 * パーツの切り替えに旧設定の「換算座標」「方角の表記」「コンパスのデザイン」を移す（既定と違うものだけ書く）。
	 * 方角の表記の既定はゲームの言語で変わるので、旧設定に書いてあれば日本語でも書く。
	 */
	private static HudPart applyOptions(HudPart part, Lines lines) {
		PartKind kind = part.kind;
		boolean hasCoords = kind == PartKind.COORDS || (kind == PartKind.GROUP && part.items.contains(PartKind.COORDS));
		boolean hasNotation = kind == PartKind.FACING || kind == PartKind.COMPASS
				|| (kind == PartKind.GROUP && part.items.contains(PartKind.FACING));
		if (hasCoords && !lines.converted) {
			part.with(HudPart.OPT_NETHER, HudPart.OFF);
		}
		if (hasNotation && HudPart.explicitNotation(lines.notation) != null) {
			part.with(HudPart.OPT_NOTATION, lines.notation);
		}
		if (kind == PartKind.COMPASS && HudPart.parseDesign(lines.compassDesign) != CompassDesign.BAND) {
			part.with(HudPart.OPT_DESIGN, HudPart.parseDesign(lines.compassDesign).name());
		}
		return part;
	}

	/** 並び順どおりの、表示中の情報の種類（日没まで・夜明けまでは SUN 1 つ）。keep に含まれるものだけ。 */
	private static List<PartKind> shownKinds(List<String> order, Set<String> shown, Set<PartKind> keep) {
		List<PartKind> kinds = new ArrayList<>();
		for (String item : order) {
			PartKind kind = PartKind.fromLegacyItem(item);
			if (kind != null && shown.contains(item) && keep.contains(kind) && !kinds.contains(kind)) {
				kinds.add(kind);
			}
		}
		return kinds;
	}

	private static HudPart groupOf(List<PartKind> kinds, HudAnchor anchor, PartLook look, int size, Lines lines) {
		HudPart group = HudPart.of(PartKind.GROUP, anchor, look, size);
		group.items = new ArrayList<>(kinds);
		if (kinds.isEmpty()) {
			// 何も出していなかったときは、あとで出せるよう既定の 2 つを入れてオフにしておく
			group.items = new ArrayList<>(List.of(PartKind.COORDS, PartKind.TIME));
			group.enabled = false;
		}
		return applyOptions(group, lines);
	}

	/** カード・文字だけ・1 行のスタイル: 表示中の情報を 1 つのグループにする。 */
	private static List<HudPart> plainParts(Input in, Lines lines, List<String> order, Set<String> shown, String style) {
		PartLook look = switch (style) {
			case "TEXT" -> PartLook.TEXT;
			case "ONE_LINE" -> PartLook.LINE;
			default -> PartLook.CARD;
		};
		List<PartKind> kinds = shownKinds(order, shown, Set.copyOf(PartKind.INFO));
		List<HudPart> parts = new ArrayList<>();
		parts.add(groupOf(kinds, anchorOf(in.anchor, HudAnchor.TOP_LEFT), look, in.sizePercent, lines));
		return parts;
	}

	/**
	 * コンパス帯のスタイル: 上のコンパス（向きがオフならオフのパーツ）、帯の下の座標・バイオーム・明るさ（上・文字だけ）、
	 * 右上の時刻・日没 / 夜明け・リアル時刻・FPS（文字だけ）。
	 */
	private static List<HudPart> compassBandParts(Input in, Lines lines, List<String> order, Set<String> shown) {
		List<HudPart> parts = new ArrayList<>();
		HudPart compass = HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, in.sizePercent);
		compass.enabled = lines.facing;
		parts.add(applyOptions(compass, lines));
		List<PartKind> below = shownKinds(order, shown, Set.of(PartKind.COORDS, PartKind.BIOME, PartKind.LIGHT));
		if (!below.isEmpty()) {
			parts.add(groupOf(below, HudAnchor.TOP, PartLook.TEXT, in.sizePercent, lines));
		}
		List<PartKind> right = shownKinds(order, shown,
				Set.of(PartKind.TIME, PartKind.SUN, PartKind.REAL, PartKind.FPS));
		if (!right.isEmpty()) {
			parts.add(groupOf(right, HudAnchor.TOP_RIGHT, PartLook.TEXT, in.sizePercent, lines));
		}
		return parts;
	}

	/**
	 * 分割スタイル: 項目ごとに 1 パーツ（並び順のまま。オフの項目もオフのパーツとして残す）。置き場所・場所の描き方と大きさ・
	 * 項目ごとの大きさを移す。「1 行」の場所の表示中の項目は、1 行につなぐために 1 つのグループにまとめる。
	 * 日没まで・夜明けまでは 1 つの SUN（どちらかが表示中ならオンで、置き場所・大きさは表示中の方）。
	 */
	private static List<HudPart> splitParts(Input in, Lines lines, List<String> order, Set<String> shown) {
		Split split = in.split != null ? in.split : new Split();
		Map<String, String> places = split.places != null ? split.places : Map.of();
		Map<String, Spot> spots = split.spots != null ? split.spots : Map.of();
		Map<String, Integer> itemSizes = split.itemSizes != null ? split.itemSizes : Map.of();
		List<HudPart> parts = new ArrayList<>();
		Map<String, HudPart> lineGroups = new HashMap<>();
		boolean sunDone = false;
		for (String item : order) {
			PartKind kind = PartKind.fromLegacyItem(item);
			if (kind == null) {
				continue;
			}
			boolean enabled = shown.contains(item);
			if (kind == PartKind.SUN) {
				if (sunDone) {
					continue;
				}
				sunDone = true;
				// 表示中の方（両方なら日没まで）を代表にする
				String other = item.equals("SUNSET") ? "SUNRISE" : "SUNSET";
				if (!shown.contains(item) && shown.contains(other)) {
					item = other;
				}
				enabled = shown.contains("SUNSET") || shown.contains("SUNRISE");
			}
			HudAnchor anchor = anchorOf(places.get(item), defaultPlace(item));
			Spot spot = spots.get(anchor.name());
			PartLook look = spot == null ? PartLook.CARD : lookOf(spot.style);
			int spotSize = spot == null ? TextScale.NORMAL_PERCENT : spot.sizePercent;
			Integer own = itemSizes.get(item);
			int size = own != null && own > 0 ? own : spotSize;
			if (kind == PartKind.COMPASS) {
				HudPart compass = HudPart.of(kind, anchor, PartLook.CARD, size);
				compass.enabled = enabled;
				parts.add(applyOptions(compass, lines));
			} else if (look == PartLook.LINE && enabled) {
				HudPart group = lineGroups.get(anchor.name());
				if (group == null) {
					group = HudPart.of(PartKind.GROUP, anchor, PartLook.LINE, spotSize);
					lineGroups.put(anchor.name(), group);
					parts.add(group);
				}
				group.items.add(kind);
			} else {
				HudPart single = HudPart.of(kind, anchor, look, size);
				single.enabled = enabled;
				parts.add(applyOptions(single, lines));
			}
		}
		for (HudPart group : lineGroups.values()) {
			applyOptions(group, lines);
		}
		return parts;
	}

	/** 旧設定の split.places などを null 安全に作る（テスト・読み込みの補助）。 */
	public static Split splitOf(Map<String, String> places, Map<String, Spot> spots, Map<String, Integer> itemSizes) {
		Split split = new Split();
		split.places = places == null ? null : new LinkedHashMap<>(places);
		split.spots = spots == null ? null : new LinkedHashMap<>(spots);
		split.itemSizes = itemSizes == null ? null : new LinkedHashMap<>(itemSizes);
		return split;
	}
}
