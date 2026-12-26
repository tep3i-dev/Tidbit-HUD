package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.Gson;

import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.LegacyConfig.Input;
import io.github.tep3idev.tidbithud.LegacyConfig.Lines;
import io.github.tep3idev.tidbithud.LegacyConfig.Spot;
import io.github.tep3idev.tidbithud.LegacyConfig.Split;

/** 段 5 までの設定（schema ≤ 3）をパーツに変換するテスト。 */
class LegacyConfigTest {
	private static final Gson GSON = new Gson();

	private static Lines linesOf(String... on) {
		Lines lines = new Lines();
		lines.coordinates = false;
		lines.facing = false;
		lines.compass = false;
		lines.biome = false;
		lines.time = false;
		lines.sunset = false;
		lines.sunrise = false;
		lines.realTime = false;
		lines.brightness = false;
		lines.fps = false;
		for (String item : on) {
			switch (item) {
				case "COORDINATES" -> lines.coordinates = true;
				case "FACING" -> lines.facing = true;
				case "COMPASS" -> lines.compass = true;
				case "BIOME" -> lines.biome = true;
				case "TIME" -> lines.time = true;
				case "SUNSET" -> lines.sunset = true;
				case "SUNRISE" -> lines.sunrise = true;
				case "REAL_TIME" -> lines.realTime = true;
				case "BRIGHTNESS" -> lines.brightness = true;
				case "FPS" -> lines.fps = true;
				default -> throw new IllegalArgumentException(item);
			}
		}
		return lines;
	}

	private static List<HudPart> convert(String style, Lines lines, List<String> order, Split split, String anchor, int size) {
		return LegacyConfig.toParts(new Input(3, style, lines, order, split, anchor, size));
	}

	private static List<HudPart> enabled(List<HudPart> parts) {
		return HudParts.enabledOnly(parts);
	}

	// ---- カード・文字だけ・1 行 ----

	@Test
	void カードは表示中の項目を1つのグループにする() {
		List<HudPart> parts = convert("CARD", linesOf("COORDINATES", "FACING", "BIOME", "TIME", "SUNSET", "FPS"), null, null,
				"TOP_RIGHT", 133);
		assertEquals(1, parts.size());
		HudPart group = parts.get(0);
		assertEquals(PartKind.GROUP, group.kind);
		assertEquals(PartLook.CARD, group.look);
		assertEquals(HudAnchor.TOP_RIGHT, group.anchor);
		assertEquals(133, group.sizePercent);
		assertEquals(List.of(PartKind.COORDS, PartKind.FACING, PartKind.BIOME, PartKind.TIME, PartKind.SUN, PartKind.FPS),
				group.items);
		assertTrue(group.enabled);
	}

	@Test
	void 文字だけと1行はそれぞれの見た目のグループ() {
		Lines lines = linesOf("COORDINATES", "TIME");
		assertEquals(PartLook.TEXT, convert("TEXT", lines, null, null, "TOP_LEFT", 100).get(0).look);
		HudPart oneLine = convert("ONE_LINE", lines, null, null, "BOTTOM_LEFT", 67).get(0);
		assertEquals(PartLook.LINE, oneLine.look);
		assertEquals(HudAnchor.BOTTOM_LEFT, oneLine.anchor);
		assertEquals(67, oneLine.sizePercent);
	}

	@Test
	void 並び順はグループの中身の順になる() {
		List<String> order = List.of("FPS", "TIME", "COORDINATES");
		List<HudPart> parts = convert("CARD", linesOf("COORDINATES", "TIME", "FPS"), order, null, "TOP_LEFT", 100);
		// 並びに無い項目（抜け）は既定の順で直前の項目の後ろへ入る。表示中の 3 つは並びのとおり
		assertEquals(List.of(PartKind.FPS, PartKind.TIME, PartKind.COORDS), parts.get(0).items);
	}

	@Test
	void 日没まで_夜明けまではどちらがオンでも1つのSUNになる() {
		assertEquals(List.of(PartKind.SUN), convert("CARD", linesOf("SUNSET", "SUNRISE"), null, null, null, 100).get(0).items);
		assertEquals(List.of(PartKind.SUN), convert("CARD", linesOf("SUNRISE"), null, null, null, 100).get(0).items);
		assertEquals(List.of(PartKind.SUN), convert("CARD", linesOf("SUNSET"), null, null, null, 100).get(0).items);
	}

	@Test
	void 換算座標と方角の表記は切り替えに移る() {
		Lines lines = linesOf("COORDINATES", "FACING");
		lines.converted = false;
		lines.notation = "XZ";
		HudPart group = convert("CARD", lines, null, null, null, 100).get(0);
		assertFalse(group.nether());
		assertEquals(CompassNotation.XZ, group.notation());
		// 既定のままなら切り替えは書かない
		HudPart plain = convert("CARD", linesOf("COORDINATES", "FACING"), null, null, null, 100).get(0);
		assertTrue(plain.options.isEmpty());
	}

	@Test
	void 古い設定に書いてある日本語の表記は切り替えに書く() {
		Lines lines = linesOf("FACING");
		lines.notation = "JAPANESE";
		assertEquals("JAPANESE",
				convert("CARD", lines, null, null, null, 100).get(0).options.get(HudPart.OPT_NOTATION));
		// 壊れた値は書かない
		lines.notation = "KLINGON";
		assertTrue(convert("CARD", lines, null, null, null, 100).get(0).options.isEmpty());
	}

	@Test
	void 何も出していなかったときはオフのグループが残る() {
		HudPart group = convert("CARD", linesOf(), null, null, null, 100).get(0);
		assertFalse(group.enabled);
		assertEquals(List.of(PartKind.COORDS, PartKind.TIME), group.items);
	}

	@Test
	void 位置が不明なら左上_スタイルが不明ならカード() {
		HudPart group = convert("HOLOGRAM", linesOf("COORDINATES"), null, null, "NOWHERE", 100).get(0);
		assertEquals(HudAnchor.TOP_LEFT, group.anchor);
		assertEquals(PartLook.CARD, group.look);
		assertEquals(PartKind.GROUP, convert(null, linesOf("COORDINATES"), null, null, null, 100).get(0).kind);
	}

	@Test
	void コンパス項目と明るさ以外の段4までの設定_lines_が無くても変換できる() {
		List<HudPart> parts = convert("CARD", null, null, null, null, 100);
		// 段 5 までの既定: 座標・向き・バイオーム・時刻・日没まで・FPS
		assertEquals(List.of(PartKind.COORDS, PartKind.FACING, PartKind.BIOME, PartKind.TIME, PartKind.SUN, PartKind.FPS),
				parts.get(0).items);
	}

	@Test
	void schema0では時刻がオンなら日没までも出す() {
		Lines lines = linesOf("TIME");
		lines.sunset = false;
		List<HudPart> old = LegacyConfig.toParts(new Input(0, "CARD", lines, null, null, null, 100));
		assertEquals(List.of(PartKind.TIME, PartKind.SUN), old.get(0).items);
		List<HudPart> current = LegacyConfig.toParts(new Input(1, "CARD", lines, null, null, null, 100));
		assertEquals(List.of(PartKind.TIME), current.get(0).items);
	}

	// ---- コンパス帯 ----

	@Test
	void コンパス帯はコンパスと帯の下と右上の3つになる() {
		Lines lines = linesOf("COORDINATES", "FACING", "BIOME", "TIME", "SUNSET", "FPS", "BRIGHTNESS");
		lines.compassDesign = "TICKS";
		lines.notation = "ENGLISH";
		List<HudPart> parts = convert("COMPASS", lines, null, null, "BOTTOM", 150);
		assertEquals(3, parts.size());
		HudPart compass = parts.get(0);
		assertEquals(PartKind.COMPASS, compass.kind);
		assertEquals(HudAnchor.TOP, compass.anchor);
		assertTrue(compass.enabled);
		assertEquals(150, compass.sizePercent);
		assertEquals(CompassDesign.TICKS, compass.design());
		assertEquals(CompassNotation.ENGLISH, compass.notation());
		HudPart below = parts.get(1);
		assertEquals(HudAnchor.TOP, below.anchor);
		assertEquals(PartLook.TEXT, below.look);
		assertEquals(List.of(PartKind.COORDS, PartKind.BIOME, PartKind.LIGHT), below.items);
		HudPart right = parts.get(2);
		assertEquals(HudAnchor.TOP_RIGHT, right.anchor);
		assertEquals(List.of(PartKind.TIME, PartKind.SUN, PartKind.FPS), right.items);
	}

	@Test
	void コンパス帯で向きがオフならコンパスはオフ() {
		List<HudPart> parts = convert("COMPASS", linesOf("COORDINATES"), null, null, null, 100);
		assertFalse(parts.get(0).enabled);
		assertEquals(2, parts.size());
	}

	// ---- 分割 ----

	private static Split mixedSplit() {
		Map<String, String> places = new LinkedHashMap<>();
		places.put("COORDINATES", "BOTTOM_RIGHT");
		places.put("FACING", "BOTTOM_RIGHT");
		places.put("BIOME", "TOP_LEFT");
		places.put("TIME", "TOP");
		places.put("SUNSET", "TOP");
		places.put("FPS", "RIGHT");
		Map<String, Spot> spots = new LinkedHashMap<>();
		spots.put("BOTTOM_RIGHT", new Spot("TEXT", 133));
		spots.put("TOP_LEFT", new Spot("CARD", 100));
		spots.put("TOP", new Spot("LINE", 85));
		Map<String, Integer> itemSizes = new LinkedHashMap<>();
		itemSizes.put("FACING", 200);
		itemSizes.put("FPS", 0);
		return LegacyConfig.splitOf(places, spots, itemSizes);
	}

	@Test
	void 分割は項目ごとに1パーツで置き場所と場所の描き方_項目ごとの大きさを移す() {
		Lines lines = linesOf("COORDINATES", "FACING", "BIOME", "TIME", "SUNSET", "FPS");
		List<HudPart> parts = convert("SPLIT", lines, null, mixedSplit(), "TOP_LEFT", 100);
		HudPart coords = find(parts, PartKind.COORDS);
		assertEquals(HudAnchor.BOTTOM_RIGHT, coords.anchor);
		assertEquals(PartLook.TEXT, coords.look);
		assertEquals(133, coords.sizePercent);
		// 項目ごとの大きさは場所の大きさより優先
		HudPart facing = find(parts, PartKind.FACING);
		assertEquals(HudAnchor.BOTTOM_RIGHT, facing.anchor);
		assertEquals(200, facing.sizePercent);
		HudPart biome = find(parts, PartKind.BIOME);
		assertEquals(PartLook.CARD, biome.look);
		assertEquals(HudAnchor.TOP_LEFT, biome.anchor);
		// 0 は「場所に合わせる」。場所の指定が無い場所は カード・100%
		HudPart fps = find(parts, PartKind.FPS);
		assertEquals(HudAnchor.RIGHT, fps.anchor);
		assertEquals(PartLook.CARD, fps.look);
		assertEquals(100, fps.sizePercent);
		// 並び順（既定）は 座標 → 向き → … の順のまま
		assertEquals(PartKind.COORDS, parts.get(0).kind);
		assertEquals(HudAnchor.BOTTOM_RIGHT, parts.get(1).anchor);
	}

	@Test
	void 分割の1行の場所はまとめて1つのグループにする() {
		Lines lines = linesOf("COORDINATES", "FACING", "BIOME", "TIME", "SUNSET", "FPS");
		List<HudPart> parts = convert("SPLIT", lines, null, mixedSplit(), "TOP_LEFT", 100);
		HudPart line = null;
		for (HudPart part : parts) {
			if (part.kind == PartKind.GROUP) {
				assertTrue(line == null, "1 行のグループは 1 つだけ");
				line = part;
			}
		}
		assertEquals(HudAnchor.TOP, line.anchor);
		assertEquals(PartLook.LINE, line.look);
		assertEquals(85, line.sizePercent);
		assertEquals(List.of(PartKind.TIME, PartKind.SUN), line.items);
		// 1 行にまとめた項目は単独のパーツとしては残らない
		assertEquals(0, parts.stream().filter(p -> p.kind == PartKind.TIME || p.kind == PartKind.SUN).count());
	}

	@Test
	void 分割でオフの項目はオフのパーツとして残る() {
		List<HudPart> parts = convert("SPLIT", linesOf("COORDINATES"), null, mixedSplit(), "TOP_LEFT", 100);
		assertEquals(1, enabled(parts).size());
		HudPart off = find(parts, PartKind.BIOME);
		assertFalse(off.enabled);
		assertEquals(HudAnchor.TOP_LEFT, off.anchor);
		// 日没まで・夜明けまでは SUN 1 つ
		assertEquals(1, parts.stream().filter(p -> p.kind == PartKind.SUN).count());
		// コンパスもオフのパーツで残る（既定の置き場所は上）
		HudPart compass = find(parts, PartKind.COMPASS);
		assertFalse(compass.enabled);
		assertEquals(HudAnchor.TOP, compass.anchor);
	}

	@Test
	void 分割でコンパスがオンなら表示でデザインと表記が移る() {
		Lines lines = linesOf("COMPASS");
		lines.compassDesign = "NEEDLE";
		lines.notation = "XZ";
		HudPart compass = find(convert("SPLIT", lines, null, null, null, 100), PartKind.COMPASS);
		assertTrue(compass.enabled);
		assertEquals(CompassDesign.NEEDLE, compass.design());
		assertEquals(CompassNotation.XZ, compass.notation());
	}

	@Test
	void 分割で日没まで_夜明けまでの置き場所は表示中の方を使う() {
		Map<String, String> places = new LinkedHashMap<>();
		places.put("SUNSET", "TOP_LEFT");
		places.put("SUNRISE", "BOTTOM");
		Split split = LegacyConfig.splitOf(places, null, null);
		assertEquals(HudAnchor.BOTTOM, find(convert("SPLIT", linesOf("SUNRISE"), null, split, null, 100), PartKind.SUN).anchor);
		HudPart both = find(convert("SPLIT", linesOf("SUNSET", "SUNRISE"), null, split, null, 100), PartKind.SUN);
		assertEquals(HudAnchor.TOP_LEFT, both.anchor);
		assertTrue(both.enabled);
	}

	@Test
	void 分割の並び順は同じ場所の積む順としてそのまま残る() {
		List<String> order = List.of("TIME", "COORDINATES", "FPS", "BIOME", "FACING");
		Map<String, String> places = new LinkedHashMap<>();
		for (String item : LegacyConfig.ITEMS) {
			places.put(item, "TOP_LEFT");
		}
		Split split = LegacyConfig.splitOf(places, null, null);
		List<HudPart> parts = convert("SPLIT", linesOf("TIME", "COORDINATES", "FPS", "BIOME", "FACING"), order, split, null, 100);
		assertEquals(List.of(PartKind.TIME, PartKind.COORDS, PartKind.FPS, PartKind.BIOME, PartKind.FACING),
				enabled(parts).stream().map(p -> p.kind).toList());
	}

	// ---- スローライフ ----

	@Test
	void スローライフの形_リアル時刻200パーセントの下にゲーム内時刻と日没まで() {
		Map<String, String> places = new LinkedHashMap<>();
		for (String item : LegacyConfig.ITEMS) {
			places.put(item, "TOP_LEFT");
		}
		Map<String, Spot> spots = new LinkedHashMap<>();
		spots.put("TOP_LEFT", new Spot("TEXT", 100));
		Map<String, Integer> sizes = new LinkedHashMap<>();
		sizes.put("REAL_TIME", 200);
		Split split = LegacyConfig.splitOf(places, spots, sizes);
		List<String> order = List.of("REAL_TIME", "TIME", "SUNSET", "COORDINATES", "FACING", "COMPASS", "BIOME", "SUNRISE",
				"BRIGHTNESS", "FPS");
		List<HudPart> parts = convert("SPLIT", linesOf("REAL_TIME", "TIME", "SUNSET"), order, split, "TOP_LEFT", 100);
		List<HudPart> shown = enabled(parts);
		assertEquals(3, shown.size());
		assertEquals(List.of(PartKind.REAL, PartKind.TIME, PartKind.SUN), shown.stream().map(p -> p.kind).toList());
		assertEquals(List.of(200, 100, 100), shown.stream().map(p -> p.sizePercent).toList());
		for (HudPart part : shown) {
			assertEquals(HudAnchor.TOP_LEFT, part.anchor);
			assertEquals(PartLook.TEXT, part.look);
		}
	}

	@Test
	void ゲーム内時刻を大きく出す形も同じように変換できる() {
		Map<String, String> places = new LinkedHashMap<>();
		for (String item : LegacyConfig.ITEMS) {
			places.put(item, "TOP_LEFT");
		}
		Map<String, Spot> spots = new LinkedHashMap<>();
		spots.put("TOP_LEFT", new Spot("TEXT", 100));
		Map<String, Integer> sizes = new LinkedHashMap<>();
		sizes.put("TIME", 200);
		Split split = LegacyConfig.splitOf(places, spots, sizes);
		List<String> order = List.of("TIME", "SUNSET", "REAL_TIME");
		List<HudPart> parts = convert("SPLIT", linesOf("REAL_TIME", "TIME", "SUNSET"), order, split, "TOP_LEFT", 100);
		List<HudPart> shown = enabled(parts);
		assertEquals(List.of(PartKind.TIME, PartKind.SUN, PartKind.REAL), shown.stream().map(p -> p.kind).toList());
		assertEquals(List.of(200, 100, 100), shown.stream().map(p -> p.sizePercent).toList());
		for (HudPart part : shown) {
			assertEquals(HudAnchor.TOP_LEFT, part.anchor);
			assertEquals(PartLook.TEXT, part.look);
		}
	}

	// ---- 実際のファイルの形（Gson）----

	/** 設定ファイルのうち、変換に使う部分だけの入れ物（TidbitHudConfig の古い項目と同じ名前・形）。 */
	static class OldFile {
		String style;
		Lines lines;
		List<String> order;
		Split split;
	}

	@Test
	void 段5cの保存ファイルを読んで変換できる() {
		String json = "{\"style\":\"SPLIT\",\"lines\":{\"coordinates\":true,\"facing\":false,\"compass\":false,\"biome\":false,"
				+ "\"time\":true,\"sunset\":true,\"sunrise\":false,\"realTime\":true,\"brightness\":false,\"fps\":false,"
				+ "\"converted\":false,\"notation\":\"ENGLISH\",\"compassDesign\":\"LINE\"},"
				+ "\"order\":[\"REAL_TIME\",\"COORDINATES\",\"FACING\",\"TIME\"],"
				+ "\"split\":{\"places\":{\"REAL_TIME\":\"TOP_LEFT\",\"COORDINATES\":\"BOTTOM\",\"TIME\":\"TOP_LEFT\"},"
				+ "\"spots\":{\"TOP_LEFT\":{\"style\":\"TEXT\",\"sizePercent\":120},\"BOTTOM\":{\"style\":\"CARD\",\"sizePercent\":67}},"
				+ "\"itemSizes\":{\"REAL_TIME\":200}}}";
		OldFile file = GSON.fromJson(json, OldFile.class);
		List<HudPart> parts = LegacyConfig.toParts(new Input(3, file.style, file.lines, file.order, file.split, "TOP_LEFT", 100));
		List<HudPart> shown = enabled(parts);
		assertEquals(List.of(PartKind.REAL, PartKind.COORDS, PartKind.TIME, PartKind.SUN),
				shown.stream().map(p -> p.kind).toList());
		assertEquals(200, shown.get(0).sizePercent);
		assertEquals(PartLook.TEXT, shown.get(0).look);
		assertEquals(HudAnchor.BOTTOM, shown.get(1).anchor);
		assertEquals(67, shown.get(1).sizePercent);
		assertFalse(shown.get(1).nether());
		assertEquals(120, shown.get(2).sizePercent);
	}

	@Test
	void 段4までの既定の白だけを今の白に読み替える() {
		assertEquals(0xE8E8E8, LegacyConfig.textColor(0, 0xFFFFFF));
		assertEquals(0xE6C35C, LegacyConfig.textColor(0, 0xE6C35C));
		// 今の版で選んだ真っ白はカスタムの色なので残す
		assertEquals(0xFFFFFF, LegacyConfig.textColor(6, 0xFFFFFF));
	}

	@Test
	void 壊れた入力でも落ちない() {
		Split broken = LegacyConfig.splitOf(Map.of("COORDINATES", "NOWHERE"), Map.of("TOP_LEFT", new Spot(null, -5)),
				Map.of("FOO", 10));
		List<HudPart> parts = convert("SPLIT", linesOf("COORDINATES"), java.util.Arrays.asList("FOO", null, "TIME", "TIME"),
				broken, null, 100);
		HudPart coords = find(parts, PartKind.COORDS);
		assertEquals(HudAnchor.TOP_LEFT, coords.anchor);
		assertEquals(PartLook.CARD, coords.look);
		assertEquals(TextScale.MIN_PERCENT, coords.sizePercent);
		// 並びに無い項目は既定の順で入る（座標は先頭）。重複した時刻は 1 つ
		assertEquals(PartKind.COORDS, parts.get(0).kind);
		assertEquals(1, parts.stream().filter(p -> p.kind == PartKind.TIME).count());
		for (HudPart part : parts) {
			assertTrue(part.sizePercent >= TextScale.MIN_PERCENT && part.sizePercent <= TextScale.MAX_PERCENT);
		}
	}

	private static HudPart find(List<HudPart> parts, PartKind kind) {
		return parts.stream().filter(p -> p.kind == kind).findFirst().orElseThrow();
	}
}
