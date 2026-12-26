package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.Gson;

import io.github.tep3idev.tidbithud.HudMath.CompassNotation;

class HudPartsTest {
	/** 設定の入れ物のかわり（Gson はローカルクラスを読めない）。 */
	static class Holder {
		List<HudPart> parts = HudParts.defaults();
	}

	private static final Gson GSON = new Gson();

	@Test
	void 初期状態の座標だけは文字の色のまま_ほかは色分け() {
		assertFalse(HudParts.defaults().get(0).axisColor());
		assertTrue(HudParts.cards().get(0).axisColor());
		assertTrue(HudParts.create(PartKind.COORDS).axisColor());
	}

	@Test
	void 既定は座標と時刻を左上に文字だけ() {
		List<HudPart> parts = HudParts.defaults();
		assertEquals(List.of(PartKind.COORDS, PartKind.TIME), parts.stream().map(p -> p.kind).toList());
		assertFalse(parts.get(0).nether());
		for (HudPart part : parts) {
			assertTrue(part.enabled);
			assertEquals(HudAnchor.TOP_LEFT, part.anchor);
			assertEquals(PartLook.TEXT, part.look);
			assertEquals(100, part.sizePercent);
			assertEquals(0, part.dx);
		}
	}

	@Test
	void 別カードは7つ() {
		List<HudPart> parts = HudParts.cards();
		assertEquals(7, parts.size());
		assertEquals(PartKind.COORDS, parts.get(0).kind);
		assertEquals(HudAnchor.TOP_LEFT, parts.get(0).anchor);
		assertEquals(PartKind.TIME, parts.get(3).kind);
		assertEquals(HudAnchor.TOP_RIGHT, parts.get(3).anchor);
		// コンパス帯と FPS は用意だけしてオフ
		assertEquals(PartKind.COMPASS, parts.get(5).kind);
		assertFalse(parts.get(5).enabled);
		assertEquals(PartKind.FPS, parts.get(6).kind);
		assertFalse(parts.get(6).enabled);
		for (HudPart part : parts) {
			assertEquals(100, part.sizePercent);
			assertEquals(0, part.dx);
		}
	}

	@Test
	void 保存して読み直しても同じ() {
		Holder holder = new Holder();
		holder.parts = new ArrayList<>();
		holder.parts.add(HudPart.of(PartKind.COORDS, HudAnchor.BOTTOM_RIGHT, PartLook.TEXT, 133)
				.with(HudPart.OPT_NETHER, HudPart.OFF).offset(-6, 10));
		holder.parts.add(HudPart.of(PartKind.GROUP, HudAnchor.HOTBAR, PartLook.LINE, 85)
				.withItems(PartKind.COORDS, PartKind.TIME).with(HudPart.OPT_NOTATION, "XZ"));
		holder.parts.add(HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100)
				.with(HudPart.OPT_DESIGN, "NEEDLE").disabled());
		Holder loaded = GSON.fromJson(GSON.toJson(holder), Holder.class);
		loaded.parts = HudParts.normalize(loaded.parts);
		assertEquals(3, loaded.parts.size());
		assertTrue(holder.parts.get(0).sameAs(loaded.parts.get(0)));
		assertTrue(holder.parts.get(1).sameAs(loaded.parts.get(1)));
		assertTrue(holder.parts.get(2).sameAs(loaded.parts.get(2)));
		assertEquals(HudAnchor.HOTBAR, loaded.parts.get(1).anchor);
		assertEquals(List.of(PartKind.COORDS, PartKind.TIME), loaded.parts.get(1).items);
		assertEquals(CompassNotation.XZ, loaded.parts.get(1).notation());
		assertFalse(loaded.parts.get(0).nether());
		assertEquals(CompassDesign.NEEDLE, loaded.parts.get(2).design());
		assertEquals(-6, loaded.parts.get(0).dx);
		assertEquals(10, loaded.parts.get(0).dy);
	}

	@Test
	void 保存の形のキーは種類_有効_置き場所_見た目_大きさ_ずらし_オプション() {
		String json = GSON.toJson(HudPart.of(PartKind.FACING, HudAnchor.TOP, PartLook.TEXT, 150).with("notation", "ENGLISH"));
		assertTrue(json.contains("\"kind\":\"FACING\""), json);
		assertTrue(json.contains("\"enabled\":true"), json);
		assertTrue(json.contains("\"anchor\":\"TOP\""), json);
		assertTrue(json.contains("\"look\":\"TEXT\""), json);
		assertTrue(json.contains("\"sizePercent\":150"), json);
		assertTrue(json.contains("\"dx\":0") && json.contains("\"dy\":0"), json);
		assertTrue(json.contains("\"options\":{\"notation\":\"ENGLISH\"}"), json);
		// グループ以外は items を書かない
		assertFalse(json.contains("items"), json);
	}

	@Test
	void partsが無い設定は既定のまま() {
		Holder holder = GSON.fromJson("{}", Holder.class);
		holder.parts = HudParts.normalize(holder.parts);
		assertEquals(2, holder.parts.size());
		assertEquals(2, HudParts.normalize(null).size());
	}

	@Test
	void 壊れた保存は落ちずに直る() {
		Holder holder = GSON.fromJson("{\"parts\":[null,"
				+ "{\"kind\":\"HOLOGRAM\",\"enabled\":true},"
				+ "{\"kind\":\"COORDS\",\"anchor\":\"NOWHERE\",\"look\":\"GLOW\",\"sizePercent\":-5,\"dx\":99999,\"dy\":-99999,"
				+ "\"options\":{\"nether\":null,\"k\":\"v\"},\"items\":[\"TIME\"]},"
				+ "{\"kind\":\"GROUP\",\"items\":[\"TIME\",\"TIME\",\"COMPASS\",\"GROUP\",\"NOPE\",null,\"FPS\"]},"
				+ "{\"kind\":\"FPS\",\"sizePercent\":99999}]}", Holder.class);
		List<HudPart> parts = HudParts.normalize(holder.parts);
		assertEquals(3, parts.size());
		HudPart coords = parts.get(0);
		assertEquals(PartKind.COORDS, coords.kind);
		assertEquals(HudAnchor.TOP_LEFT, coords.anchor);
		assertEquals(PartLook.CARD, coords.look);
		assertEquals(TextScale.MIN_PERCENT, coords.sizePercent);
		assertEquals(HudPart.OFFSET_MAX, coords.dx);
		assertEquals(-HudPart.OFFSET_MAX, coords.dy);
		assertEquals(java.util.Map.of("k", "v"), coords.options);
		assertNull(coords.items);
		// グループの中身は、重複・コンパス・グループ・知らない名前・null を除く
		assertEquals(List.of(PartKind.TIME, PartKind.FPS), parts.get(1).items);
		assertEquals(TextScale.MAX_PERCENT, parts.get(2).sizePercent);
	}

	@Test
	void 廃止したコンパスのデザインはシンプルになる() {
		for (String removed : new String[] {"THREE", "RING"}) {
			HudPart saved = GSON.fromJson("{\"kind\":\"COMPASS\",\"anchor\":\"TOP\",\"look\":\"CARD\",\"sizePercent\":100,"
					+ "\"options\":{\"design\":\"" + removed + "\"}}", HudPart.class);
			assertEquals(CompassDesign.BAND, saved.design(), removed);
			assertEquals(CompassDesign.BAND, HudPart.parseDesign(removed), removed);
		}
	}

	@Test
	void 知らないオプションの値は既定に読み替える() {
		HudPart part = HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100)
				.with(HudPart.OPT_DESIGN, "HOLO").with(HudPart.OPT_NOTATION, "KLINGON").with(HudPart.OPT_NETHER, "maybe");
		assertEquals(CompassDesign.BAND, part.design());
		assertEquals(CompassNotation.JAPANESE, part.notation());
		assertTrue(part.nether());
		assertTrue(HudPart.of(PartKind.COORDS, HudAnchor.TOP, PartLook.CARD, 100).nether());
	}

	@Test
	void 表記の既定はゲームの言語に合わせる() {
		assertEquals(CompassNotation.JAPANESE, CompassNotation.forLanguage("ja_jp"));
		assertEquals(CompassNotation.ENGLISH, CompassNotation.forLanguage("en_us"));
		assertEquals(CompassNotation.ENGLISH, CompassNotation.forLanguage("fr_fr"));
		assertEquals(CompassNotation.JAPANESE, CompassNotation.forLanguage(null));
	}

	@Test
	void 表記を選んでいないパーツだけが既定の切り替えに追従する() {
		HudPart unset = HudPart.of(PartKind.FACING, HudAnchor.TOP, PartLook.CARD, 100);
		HudPart broken = HudPart.of(PartKind.FACING, HudAnchor.TOP, PartLook.CARD, 100).with(HudPart.OPT_NOTATION, "KLINGON");
		HudPart chosen = HudPart.of(PartKind.FACING, HudAnchor.TOP, PartLook.CARD, 100).with(HudPart.OPT_NOTATION,
				"JAPANESE");
		var before = HudPart.defaultNotation;
		try {
			HudPart.defaultNotation = () -> CompassNotation.ENGLISH;
			assertEquals(CompassNotation.ENGLISH, unset.notation());
			assertEquals(CompassNotation.ENGLISH, broken.notation());
			assertEquals(CompassNotation.JAPANESE, chosen.notation());
			// 既定は書き込まない。英語の画面では、日本語を選んだパーツと選んでいないパーツは違う
			assertTrue(unset.options.isEmpty());
			assertFalse(unset.sameAs(chosen));
		} finally {
			HudPart.defaultNotation = before;
		}
		assertEquals(CompassNotation.JAPANESE, unset.notation());
		assertTrue(unset.sameAs(chosen));
	}

	@Test
	void 順番を入れ替える() {
		List<HudPart> parts = HudParts.cards();
		HudPart first = parts.get(0);
		HudPart second = parts.get(1);
		assertTrue(HudParts.move(parts, 0, 1));
		assertSame(second, parts.get(0));
		assertSame(first, parts.get(1));
		assertTrue(HudParts.move(parts, 1, -1));
		assertSame(first, parts.get(0));
		// 端は動かない
		assertFalse(HudParts.move(parts, 0, -1));
		assertFalse(HudParts.move(parts, parts.size() - 1, 1));
		assertFalse(HudParts.move(parts, 99, -1));
	}

	@Test
	void 追加するパーツの既定の置き場所() {
		assertEquals(HudAnchor.TOP, HudParts.create(PartKind.COMPASS).anchor);
		HudPart group = HudParts.create(PartKind.GROUP);
		assertEquals(PartLook.LINE, group.look);
		assertEquals(List.of(PartKind.COORDS, PartKind.TIME), group.items);
		assertEquals(HudAnchor.TOP_LEFT, HudParts.create(PartKind.BIOME).anchor);
		for (PartKind kind : PartKind.values()) {
			HudPart part = HudParts.create(kind);
			assertEquals(kind, part.kind);
			assertTrue(part.enabled);
			assertNotNull(part.options);
		}
	}

	@Test
	void 数の上限を超えた分は捨てる() {
		List<HudPart> many = new ArrayList<>();
		for (int i = 0; i < HudParts.MAX + 10; i++) {
			many.add(HudParts.create(PartKind.FPS));
		}
		assertEquals(HudParts.MAX, HudParts.normalize(many).size());
	}

	@Test
	void 表示中のパーツだけで比べる() {
		List<HudPart> a = HudParts.cards();
		List<HudPart> b = HudParts.copyOf(a);
		assertTrue(HudParts.sameEnabled(a, b));
		// オフのパーツの違いは無視する
		b.get(5).anchor = HudAnchor.BOTTOM;
		assertTrue(HudParts.sameEnabled(a, b));
		// 表示中のものを変えると違う
		b.get(0).sizePercent = 133;
		assertFalse(HudParts.sameEnabled(a, b));
		b.get(0).sizePercent = 100;
		assertTrue(HudParts.sameEnabled(a, b));
		b.get(0).enabled = false;
		assertFalse(HudParts.sameEnabled(a, b));
		// 順番が違っても違う
		b = HudParts.copyOf(a);
		HudParts.move(b, 0, 1);
		assertFalse(HudParts.sameEnabled(a, b));
	}

	@Test
	void 写しは元と別物() {
		HudPart original = HudParts.create(PartKind.GROUP);
		HudPart copy = original.copy();
		copy.items.add(PartKind.FPS);
		copy.options.put("x", "y");
		assertEquals(2, original.items.size());
		assertTrue(original.options.isEmpty());
	}

	@Test
	void 時計のパーツは大きく出す時刻が150パーセントでほかは50パーセント() {
		List<HudPart> real = SlowLifeClock.REAL.parts();
		assertEquals(List.of(PartKind.REAL, PartKind.TIME, PartKind.SUN), real.stream().map(p -> p.kind).toList());
		assertEquals(List.of(150, 50, 50), real.stream().map(p -> p.sizePercent).toList());
		List<HudPart> game = SlowLifeClock.GAME.parts();
		assertEquals(List.of(PartKind.TIME, PartKind.SUN, PartKind.REAL), game.stream().map(p -> p.kind).toList());
		assertEquals(List.of(150, 50, 50), game.stream().map(p -> p.sizePercent).toList());
		// ゲーム内の時刻は、どちらの形でも時刻だけ
		assertEquals(DayTimeMode.TIME, real.get(1).dayTime());
		assertEquals(DayTimeMode.TIME, game.get(0).dayTime());
		for (List<HudPart> parts : List.of(real, game)) {
			for (HudPart part : parts) {
				assertEquals(HudAnchor.TOP_LEFT, part.anchor);
				assertEquals(PartLook.TEXT, part.look);
			}
		}
	}

	@Test
	void 情報ごとの切り替えの既定() {
		HudPart part = HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.CARD, 100)
				.withItems(PartKind.BIOME, PartKind.FPS, PartKind.LIGHT, PartKind.TIME);
		assertEquals(BiomeNameMode.JA, part.biomeName());
		assertTrue(part.fpsColor());
		assertFalse(part.fpsDecimal());
		assertTrue(part.spawnLabel());
		assertEquals(DayTimeMode.BOTH, part.dayTime());
		// 小数の切り替えが違えば、同じ設定とはみなさない
		HudPart decimal = part.copy().with(HudPart.OPT_FPS_DECIMAL, HudPart.ON);
		assertTrue(decimal.fpsDecimal());
		assertFalse(decimal.sameAs(part));
	}

	@Test
	void 情報ごとの切り替えは保存して読み直せる() {
		Holder holder = new Holder();
		holder.parts = new ArrayList<>();
		holder.parts.add(HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.TEXT, 100)
				.withItems(PartKind.BIOME, PartKind.FPS, PartKind.LIGHT, PartKind.TIME)
				.with(HudPart.OPT_BIOME_NAME, "ID").with(HudPart.OPT_FPS_COLOR, HudPart.OFF)
				.with(HudPart.OPT_SPAWN_LABEL, HudPart.OFF).with(HudPart.OPT_DAY_TIME, "DAY"));
		String json = GSON.toJson(holder);
		assertTrue(json.contains("\"biomeName\":\"ID\"") && json.contains("\"fpsColor\":\"off\"")
				&& json.contains("\"spawnLabel\":\"off\"") && json.contains("\"dayTime\":\"DAY\""), json);
		Holder loaded = GSON.fromJson(json, Holder.class);
		loaded.parts = HudParts.normalize(loaded.parts);
		HudPart part = loaded.parts.get(0);
		assertEquals(BiomeNameMode.ID, part.biomeName());
		assertFalse(part.fpsColor());
		assertFalse(part.spawnLabel());
		assertEquals(DayTimeMode.DAY, part.dayTime());
		assertTrue(holder.parts.get(0).sameAs(part));
	}

	@Test
	void 情報ごとの切り替えの知らない値は既定に読み替える() {
		HudPart part = HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.CARD, 100)
				.withItems(PartKind.BIOME).with(HudPart.OPT_BIOME_NAME, "KLINGON").with(HudPart.OPT_FPS_COLOR, "maybe")
				.with(HudPart.OPT_SPAWN_LABEL, "").with(HudPart.OPT_DAY_TIME, "WEEK");
		assertEquals(BiomeNameMode.JA, part.biomeName());
		assertTrue(part.fpsColor());
		assertTrue(part.spawnLabel());
		assertEquals(DayTimeMode.BOTH, part.dayTime());
		assertEquals(BiomeNameMode.JA, BiomeNameMode.parse(null));
		assertEquals(DayTimeMode.BOTH, DayTimeMode.parse(null));
	}

	@Test
	void 情報ごとの切り替えが違えば同じパーツとは見なさない() {
		HudPart a = HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		for (HudPart b : List.of(a.copy().with(HudPart.OPT_BIOME_NAME, "EN"), a.copy().with(HudPart.OPT_FPS_COLOR, HudPart.OFF),
				a.copy().with(HudPart.OPT_SPAWN_LABEL, HudPart.OFF), a.copy().with(HudPart.OPT_DAY_TIME, "TIME"))) {
			assertFalse(a.sameAs(b));
		}
		// 既定の値を明示しても同じ
		assertTrue(a.sameAs(a.copy().with(HudPart.OPT_BIOME_NAME, "JA").with(HudPart.OPT_DAY_TIME, "BOTH")));
	}

	@Test
	void 方角の文字は既定が出すで_違えば同じパーツとは見なさない() {
		HudPart part = HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100);
		assertTrue(part.headingLabel());
		HudPart off = part.copy().with(HudPart.OPT_HEADING_LABEL, HudPart.OFF);
		assertFalse(off.headingLabel());
		assertFalse(off.sameAs(part));
		assertTrue(part.sameAs(part.copy().with(HudPart.OPT_HEADING_LABEL, HudPart.ON)));
	}

	@Test
	void 方位磁針の見た目は既定がリングで_知らない値もリングに読み替える() {
		HudPart part = HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100);
		assertEquals(NeedleStyle.RING, part.needleStyle());
		assertEquals(NeedleStyle.RING, part.copy().with(HudPart.OPT_NEEDLE_STYLE, "HOLO").needleStyle());
		for (NeedleStyle style : List.of(NeedleStyle.FLAT, NeedleStyle.DIAL)) {
			HudPart changed = part.copy().with(HudPart.OPT_NEEDLE_STYLE, style.name());
			assertEquals(style, changed.needleStyle());
			assertFalse(changed.sameAs(part));
		}
		assertTrue(part.sameAs(part.copy().with(HudPart.OPT_NEEDLE_STYLE, "RING")));
	}

	@Test
	void XYZの色は既定が色分けで_違えば同じパーツとは見なさない() {
		HudPart part = HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		assertTrue(part.axisColor());
		HudPart plain = part.copy().with(HudPart.OPT_AXIS_COLOR, HudPart.OFF);
		assertFalse(plain.axisColor());
		assertFalse(plain.sameAs(part));
		assertTrue(part.sameAs(part.copy().with(HudPart.OPT_AXIS_COLOR, HudPart.ON)));
	}

	@Test
	void 全体の文字の色の設定がオンなら_座標を含むパーツの色分けをすべてオフにする() {
		List<HudPart> parts = new ArrayList<>(HudParts.cards());
		parts.add(HudPart.of(PartKind.COORDS, HudAnchor.LEFT, PartLook.TEXT, 100).disabled());
		parts.add(HudPart.of(PartKind.GROUP, HudAnchor.HOTBAR, PartLook.LINE, 100)
				.withItems(PartKind.TIME, PartKind.COORDS));
		parts.add(HudPart.of(PartKind.GROUP, HudAnchor.RIGHT, PartLook.LINE, 100).withItems(PartKind.TIME));
		HudParts.moveAxisColor(true, parts);
		for (HudPart part : parts) {
			assertEquals(!part.infoKinds().contains(PartKind.COORDS), part.axisColor(), part.kind.name());
		}
		assertEquals(3, parts.stream().filter(p -> !p.axisColor()).count());
		assertTrue(parts.stream().filter(p -> p.axisColor()).allMatch(p -> p.options.isEmpty()));
	}

	@Test
	void 全体の文字の色の設定がオフか移行済みなら何も入れない() {
		for (Boolean plain : new Boolean[] {false, null}) {
			List<HudPart> parts = HudParts.cards();
			HudParts.moveAxisColor(plain, parts);
			assertTrue(parts.stream().allMatch(p -> p.options.isEmpty()), String.valueOf(plain));
		}
	}
}
