package io.github.tep3idev.tidbithud.gametest;

import java.util.List;

import com.google.gson.Gson;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import io.github.tep3idev.tidbithud.DayTimeMode;
import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.SlowLifeClock;
import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/** 段 6a の自動撮影と検査（./gradlew runClientGameTest）。PNG は build/run/clientGameTest/screenshots/ に出る。 */
public class TidbitHudPartsScreenshotTest implements FabricClientGameTest {
	/** 段 5 の「分割」の設定ファイル（部位ごとの置き場所・見た目・大きさ、項目ごとの大きさ付き）。 */
	private static final String OLD_SPLIT = """
			{
			  "schema": 3,
			  "enabled": true,
			  "style": "SPLIT",
			  "lines": {"coordinates": true, "facing": true, "compass": true, "biome": true, "time": true,
			            "sunset": true, "sunrise": false, "realTime": true, "brightness": false, "fps": true,
			            "converted": false, "notation": "ENGLISH", "compassDesign": "TICKS"},
			  "split": {
			    "places": {"COORDINATES": "BOTTOM_LEFT", "FACING": "BOTTOM_LEFT", "COMPASS": "TOP", "BIOME": "TOP_LEFT",
			               "TIME": "TOP_RIGHT", "SUNSET": "TOP_RIGHT", "REAL_TIME": "RIGHT", "FPS": "BOTTOM_RIGHT"},
			    "spots": {"BOTTOM_LEFT": {"style": "CARD", "sizePercent": 100},
			              "TOP_LEFT": {"style": "TEXT", "sizePercent": 133},
			              "TOP_RIGHT": {"style": "LINE", "sizePercent": 85},
			              "RIGHT": {"style": "TEXT", "sizePercent": 100},
			              "BOTTOM_RIGHT": {"style": "TEXT", "sizePercent": 100}},
			    "itemSizes": {"FPS": 67}
			  },
			  "position": {"anchor": "TOP_LEFT", "margin": 4},
			  "text": {"color": 15264488, "shadow": true, "sizePercent": 100, "font": "PMPLUS10"},
			  "background": {"enabled": true, "opacity": 40}
			}
			""";

	/** 段 4 の設定（schema 0: 大きさは small / normal / large、時刻の行が日没まで・夜明けまでも出す）。 */
	private static final String OLD_CARD = """
			{
			  "schema": 0,
			  "enabled": true,
			  "style": "CARD",
			  "lines": {"coordinates": true, "facing": true, "biome": true, "time": true, "fps": false},
			  "position": {"corner": "BOTTOM_RIGHT", "offsetX": 6, "offsetY": 6},
			  "text": {"color": 15264488, "shadow": true, "size": "LARGE"},
			  "background": {"enabled": true, "opacity": 40}
			}
			""";

	private static TidbitHudConfig load(String json) {
		TidbitHudConfig config = new Gson().fromJson(json, TidbitHudConfig.class);
		config.validatePostLoad();
		return config;
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static HudPart first(List<HudPart> parts, PartKind kind) {
		for (HudPart part : parts) {
			if (part.kind == kind) {
				return part;
			}
		}
		throw new AssertionError("パーツが無い: " + kind);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();

		oldConfigCheck();
		presetCheck();

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("weather clear");
			context.waitTicks(40);
			TidbitHudConfig config = TidbitHudConfig.get();
			config.enabled = true;

			// ---- 設定画面の 3 タブ ----
			config.parts = HudParts.cards();
			config.parts.get(6).enabled = true;
			ShotSupport.setScreenState("selected", config.parts.get(0));
			ShotSupport.setScreenState("addOpen", false);
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("6a_10_tab_parts");
			context.setScreen(() -> null);

			// 選んだパーツ（グループ。まとめる情報の切り替えがある）+ 追加の一覧を開いた状態
			config.parts.add(HudPart.of(PartKind.GROUP, HudAnchor.HOTBAR, PartLook.LINE, 85)
					.withItems(PartKind.COORDS, PartKind.TIME));
			ShotSupport.setScreenState("selected", config.parts.get(config.parts.size() - 1));
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("6a_11_part_selected");
			context.setScreen(() -> null);
			ShotSupport.setScreenState("addOpen", true);
			ShotSupport.openConfigAtTab(context, 0);
			ShotSupport.scrollConfig(context, 100000);
			context.takeScreenshot("6a_12_add_palette");
			context.setScreen(() -> null);
			ShotSupport.setScreenState("addOpen", false);
			config.parts = HudParts.cards();
			ShotSupport.openConfigAtTab(context, 1);
			context.takeScreenshot("6a_13_tab_look");
			context.setScreen(() -> null);
			// プリセットのタブは、入れた直後の状態（「初期状態」が適用中）で撮る
			config.parts = HudParts.defaults();
			ShotSupport.openConfigAtTab(context, 2);
			context.takeScreenshot("6a_14_tab_preset");
			ShotSupport.scrollConfig(context, 100000);
			context.takeScreenshot("6a_15_tab_preset_bottom");
			context.setScreen(() -> null);
			// 英語のプリセットのタブ（名前と説明が収まるか）
			ShotSupport.language(context, "en_us");
			ShotSupport.openConfigAtTab(context, 2);
			context.takeScreenshot("6a_16_tab_preset_en");
			context.setScreen(() -> null);
			// 英語の画面では、表記を選んでいないパーツは英語になり、「初期状態」は適用中のまま
			check(HudPreset.DEFAULT.matches(config), "英語で「初期状態」が適用中にならない");
			config.parts = HudParts.cards();
			HudPart facing = first(config.parts, PartKind.FACING);
			check(facing.notation() == CompassNotation.ENGLISH, "英語の画面の既定の表記が ENGLISH ではない");
			ShotSupport.setScreenState("selected", facing);
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("6a_17_notation_en");
			context.setScreen(() -> null);
			ShotSupport.language(context, "ja_jp");
			check(facing.notation() == CompassNotation.JAPANESE, "日本語に戻しても表記が追従しない");
			ShotSupport.setScreenState("selected", null);

			// ---- 8 つのプリセットの HUD ----
			for (HudPreset preset : HudPreset.values()) {
				preset.apply(config, ShotSupport.GUI_SCALE);
				context.waitTicks(4);
				context.takeScreenshot("6a_2" + preset.ordinal() + "_preset_" + preset.id);
			}
			// 時計（リアル時刻を大きく。ループのは既定のゲーム内）
			config.slowLifeClock = SlowLifeClock.REAL;
			HudPreset.SLOW_LIFE.apply(config, ShotSupport.GUI_SCALE);
			context.waitTicks(4);
			context.takeScreenshot("6a_29_preset_slowlife_real");
			config.slowLifeClock = SlowLifeClock.GAME;

			// ---- 古い設定から変換した HUD ----
			TidbitHudConfig old = load(OLD_SPLIT);
			config.parts = old.parts;
			config.text.color = old.text.color;
			context.waitTicks(4);
			context.takeScreenshot("6a_30_converted_split");
			TidbitHudConfig card = load(OLD_CARD);
			config.parts = card.parts;
			context.waitTicks(4);
			context.takeScreenshot("6a_31_converted_card");
		}
		TidbitHudConfig.resetToDefault();
	}

	private static void oldConfigCheck() {
		TidbitHudConfig split = load(OLD_SPLIT);
		check(split.parts != null && !split.parts.isEmpty(), "分割の設定が変換されていない");
		HudPart coords = first(split.parts, PartKind.COORDS);
		check(coords.anchor == HudAnchor.BOTTOM_LEFT && coords.look == PartLook.CARD, "座標の置き場所・見た目");
		check(!coords.nether(), "換算座標の切り替えが引き継がれていない");
		HudPart biome = first(split.parts, PartKind.BIOME);
		check(biome.anchor == HudAnchor.TOP_LEFT && biome.look == PartLook.TEXT && biome.sizePercent == 133,
				"バイオームの置き場所・見た目・大きさ");
		HudPart fps = first(split.parts, PartKind.FPS);
		check(fps.sizePercent == 67 && fps.anchor == HudAnchor.BOTTOM_RIGHT, "FPS の項目ごとの大きさ");
		HudPart compass = first(split.parts, PartKind.COMPASS);
		check(compass.anchor == HudAnchor.TOP && compass.enabled, "コンパス帯");
		check(split.schema == TidbitHudConfig.SCHEMA, "schema が上がっていない");

		TidbitHudConfig card = load(OLD_CARD);
		check(card.parts.stream().anyMatch(p -> p.kind == PartKind.GROUP && p.look == PartLook.CARD
				&& p.anchor == HudAnchor.BOTTOM_RIGHT && p.sizePercent == 133), "段 4 のカードが 1 つのグループに変換されていない");
		// schema 5 までの「座標の X・Y・Z も文字の色にする」は、座標を含むパーツへ移る（段 5 以前からの変換と一緒でも）
		check(split.parts.stream().allMatch(HudPart::axisColor), "plainAxes が無ければ色分けのまま");
		TidbitHudConfig plainSplit = load(OLD_SPLIT.replace("\"font\": \"PMPLUS10\"}", "\"font\": \"PMPLUS10\", \"plainAxes\": true}"));
		check(plainSplit.text.plainAxes == null, "plainAxes が残っている");
		check(!first(plainSplit.parts, PartKind.COORDS).axisColor(), "分割の設定の plainAxes が座標に移っていない");
		TidbitHudConfig plain = load("""
				{"schema": 5, "text": {"plainAxes": true}, "parts": [
				  {"kind": "COORDS", "enabled": false, "options": {"nether": "off"}},
				  {"kind": "GROUP", "items": ["TIME", "COORDS"]},
				  {"kind": "FPS"}]}
				""");
		check(plain.schema == TidbitHudConfig.SCHEMA && plain.text.plainAxes == null, "schema 5 の plainAxes が移行済みにならない");
		check(!plain.parts.get(0).axisColor() && !plain.parts.get(0).nether() && !plain.parts.get(1).axisColor()
				&& plain.parts.get(2).options.isEmpty(), "オフの座標・グループの座標に移っていない");
		check(!new Gson().toJson(plain).contains("plainAxes"), "plainAxes が保存される");
		TidbitHudConfig colored = load("{\"schema\": 5, \"text\": {\"plainAxes\": false}, \"parts\": [{\"kind\": \"COORDS\"}]}");
		check(colored.text.plainAxes == null && colored.parts.get(0).options.isEmpty(), "false は何も入れない");
		// 段 2 の設定（真っ白の文字・板つき）を引き継いでも、文字は今の白、プリセットは板なしになる
		TidbitHudConfig first = load("""
				{"enabled": true, "lines": {"coordinates": true, "facing": true, "biome": true, "time": true, "fps": true},
				  "position": {"corner": "TOP_LEFT", "offsetX": 2, "offsetY": 2},
				  "text": {"color": 16777215, "shadow": true}, "background": {"enabled": true, "opacity": 40}}
				""");
		check(first.text.color == new TidbitHudConfig().text.color, "段 2 の白が今の白にならない");
		check(first.background.enabled, "段 2 の板の設定は引き継ぐ");
		HudPreset.DEFAULT.apply(first, ShotSupport.GUI_SCALE);
		check(!first.background.enabled && HudPreset.DEFAULT.matches(first), "プリセットで板がオフにならない");
		System.out.println("old config check ok");
	}

	private static void presetCheck() {
		TidbitHudConfig config = new TidbitHudConfig();
		// 新しい設定は「初期状態」だけが適用中
		for (HudPreset preset : HudPreset.values()) {
			check(preset.matches(config) == (preset == HudPreset.DEFAULT), "新しい設定の適用中の判定: " + preset);
		}
		HudPart field = first(HudPreset.FIELD.parts(config), PartKind.GROUP);
		check(field.items.contains(PartKind.BIOME), "フィールド探索にバイオームが無い");
		for (HudPreset preset : HudPreset.values()) {
			preset.apply(config, ShotSupport.GUI_SCALE);
			for (HudPreset other : HudPreset.values()) {
				check(other.matches(config) == (other == preset), "適用中の判定: " + preset + " / " + other);
			}
		}
		// 文字だけ・1 行の板: プリセットを押すとオフになり、オンにすると適用中が外れる（カードだけのプリセットは外れない）
		for (HudPreset preset : HudPreset.values()) {
			config.background.enabled = true;
			preset.apply(config, ShotSupport.GUI_SCALE);
			check(!config.background.enabled, "板がオフにならない: " + preset);
			config.background.enabled = true;
			boolean cardsOnly = preset == HudPreset.CARDS || preset == HudPreset.FIELD || preset == HudPreset.BUILD;
			check(preset.matches(config) == cardsOnly, "板をオンにしたときの適用中の判定: " + preset);
			config.background.enabled = false;
		}
		// 時計: リアル / ゲーム内（既定はゲーム内）
		config.slowLifeClock = SlowLifeClock.REAL;
		HudPreset.SLOW_LIFE.apply(config, ShotSupport.GUI_SCALE);
		check(HudPreset.SLOW_LIFE.matches(config), "時計（リアル）が適用中にならない");
		config.slowLifeClock = SlowLifeClock.GAME;
		check(!HudPreset.SLOW_LIFE.matches(config), "時計の切り替えで判定が変わらない");
		config.slowLifeClock = SlowLifeClock.REAL;
		HudPreset.SLOW_LIFE.apply(config, ShotSupport.GUI_SCALE);
		// GUI スケール 3 では 150 と 50 はくっきりの値から遠いので、そのまま残る
		check(first(config.parts, PartKind.REAL).sizePercent == 150, "リアル時刻が大きくない");
		check(first(config.parts, PartKind.SUN).sizePercent == 50, "日の出・日没が小さくない");
		HudPart time = first(config.parts, PartKind.TIME);
		check(time.sizePercent == 50 && time.dayTime() == DayTimeMode.TIME, "ゲーム内時刻が小さい時刻だけではない");
		config.slowLifeClock = SlowLifeClock.GAME;
		HudPreset.SLOW_LIFE.apply(config, ShotSupport.GUI_SCALE);
		time = first(config.parts, PartKind.TIME);
		check(time.sizePercent == 150 && time.dayTime() == DayTimeMode.TIME, "ゲーム内時刻が大きい時刻だけではない");
		check(first(config.parts, PartKind.REAL).sizePercent == 50, "リアル時刻が小さくない");
		System.out.println("presets check ok");
	}
}
