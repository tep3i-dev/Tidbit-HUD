package io.github.tep3idev.tidbithud.gametest;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import io.github.tep3idev.tidbithud.BiomeNameMode;
import io.github.tep3idev.tidbithud.DayTimeMode;
import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudMath;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.TextScale;
import io.github.tep3idev.tidbithud.client.HudData;
import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.HudRows;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig.EdgeStyle;

/**
 * 段 6b の自動撮影と検査（./gradlew runClientGameTest）。PNG は build/run/clientGameTest/screenshots/ に出る。
 * 6b_2x ホットバーの上 / 6b_3x 情報ごとの切り替え / 6b_4x 縁取り / 6b_5x 大きさ。
 */
public class TidbitHud6bScreenshotTest implements FabricClientGameTest {
	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static TidbitHudConfig load(String json) {
		TidbitHudConfig config = new Gson().fromJson(json, TidbitHudConfig.class);
		config.validatePostLoad();
		return config;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		edgeAndSizeCheck();
		// 行の組み立てはクライアントのスレッドで（言語・リソースを読むため）
		context.runOnClient(mc -> switchCheck());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("weather clear");
			context.waitTicks(40);
			TidbitHudConfig config = TidbitHudConfig.get();
			config.enabled = true;
			hotbar(context, world, config);
			// 酸素の撮影で掘った穴から出て、空と地面が見える場所へ
			world.getServer().runCommand("tp @a 300 -60 300 180 -25");
			context.waitTicks(80);
			switches(context, config);
			edges(context, config);
			sizes(context, config);
		}
		TidbitHudConfig.resetToDefault();
	}

	/** 縁取りの読み替え（段 6a までの shadow）と大きさの計算の検査。 */
	private static void edgeAndSizeCheck() {
		TidbitHudConfig on = load("{\"schema\": 4, \"text\": {\"color\": 15264488, \"shadow\": true, \"font\": \"PMPLUS10\"}}");
		check(on.text.edge == EdgeStyle.THIN && on.text.shadow == null, "段 6a の shadow = true が細い縁にならない");
		TidbitHudConfig off = load("{\"schema\": 4, \"text\": {\"shadow\": false}}");
		check(off.text.edge == EdgeStyle.NONE, "段 6a の shadow = false がなしにならない");
		TidbitHudConfig fresh = load("{\"schema\": 5, \"text\": {\"edge\": \"THICK\"}}");
		check(fresh.text.edge == EdgeStyle.THICK, "太い縁が読み込めない");
		TidbitHudConfig broken = load("{\"schema\": 5, \"text\": {\"edge\": \"GLOW\"}}");
		check(broken.text.edge == EdgeStyle.THIN, "知らない縁取りが細い縁にならない");
		check(new TidbitHudConfig().text.edge == EdgeStyle.THIN, "既定が細い縁ではない");
		check(on.schema == TidbitHudConfig.SCHEMA && TidbitHudConfig.SCHEMA == 6, "schema が 6 ではない");
		// 大きさ: GUI スケール 3 で 100% / 200% / 67% はくっきり、85% は小数の倍率
		check(TextScale.isCrisp(100, 3) && TextScale.isCrisp(67, 3) && !TextScale.isCrisp(85, 3), "くっきりの判定");
		System.out.println("edge and size check ok");
	}

	/** 情報ごとの切り替えが行の中身に効いているかの検査（見本の値: 平原・1 日目 7:00・明るさ 0・144 FPS）。 */
	private static void switchCheck() {
		TidbitHudConfig config = new TidbitHudConfig();
		HudData data = HudData.sample();
		HudPart biome = HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		check(text(HudRows.rowOf(PartKind.BIOME, biome, data, config)).equals("平原"), "バイオーム名（日本語）");
		biome.with(HudPart.OPT_BIOME_NAME, "EN");
		check(text(HudRows.rowOf(PartKind.BIOME, biome, data, config)).equals("Plains"), "バイオーム名（英語）: " + text(HudRows.rowOf(PartKind.BIOME, biome, data, config)));
		biome.with(HudPart.OPT_BIOME_NAME, "ID");
		check(text(HudRows.rowOf(PartKind.BIOME, biome, data, config)).equals("minecraft:plains"), "バイオーム名（コード名）");

		HudPart fps = HudPart.of(PartKind.FPS, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		int valueColor = 0xFF000000 | config.text.color;
		check(HudRows.rowOf(PartKind.FPS, fps, data, config).main().get(0).color() == HudMath.fpsColor(data.fps()), "FPS の色分け");
		fps.with(HudPart.OPT_FPS_COLOR, HudPart.OFF);
		check(HudRows.rowOf(PartKind.FPS, fps, data, config).main().get(0).color() == valueColor, "FPS の色なし");

		HudPart light = HudPart.of(PartKind.LIGHT, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		check(HudRows.rowOf(PartKind.LIGHT, light, data, config).main().stream().anyMatch(s -> s.badge()), "敵が湧く表示（既定は出す）");
		light.with(HudPart.OPT_SPAWN_LABEL, HudPart.OFF);
		check(HudRows.rowOf(PartKind.LIGHT, light, data, config).main().stream().noneMatch(s -> s.badge()), "敵が湧く表示（なし）");

		HudPart time = HudPart.of(PartKind.TIME, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		String both = text(HudRows.rowOf(PartKind.TIME, time, data, config));
		time.with(HudPart.OPT_DAY_TIME, "DAY");
		String day = text(HudRows.rowOf(PartKind.TIME, time, data, config));
		time.with(HudPart.OPT_DAY_TIME, "TIME");
		String clock = text(HudRows.rowOf(PartKind.TIME, time, data, config));
		check(both.contains(day) && both.contains(clock) && !day.equals(both) && !clock.equals(both) && day.contains("1"), "日数と時刻: " + both + " / " + day + " / " + clock);

		// グループの中でも効く
		HudPart group = HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.LINE, 100).withItems(PartKind.BIOME, PartKind.TIME)
				.with(HudPart.OPT_BIOME_NAME, "ID").with(HudPart.OPT_DAY_TIME, "TIME");
		var rows = HudRows.rowsOf(group, data, config);
		check(rows.size() == 2 && text(rows.get(0)).equals("minecraft:plains") && text(rows.get(1)).equals(clock), "グループの中の切り替え");
		System.out.println("switch check ok");
	}

	private static String text(HudRows.Row row) {
		StringBuilder out = new StringBuilder();
		for (HudRows.Segment segment : row.main()) {
			out.append(segment.text());
		}
		return out.toString();
	}

	private static void setParts(TidbitHudConfig config, HudPart... parts) {
		config.parts = new ArrayList<>(List.of(parts));
	}

	/** ホットバーの上: 通常 / 防具あり / アクションバー / 酸素 / クリエイティブ。 */
	private static void hotbar(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		HudPreset.SUBTLE.apply(config, ShotSupport.GUI_SCALE);
		config.parts.add(HudPart.of(PartKind.BIOME, HudAnchor.BOTTOM, PartLook.TEXT, 100));
		world.getServer().runCommand("gamemode survival @a");
		context.waitTicks(10);
		bottomShot(context, "6b_20_hotbar_normal");

		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate");
		context.waitTicks(10);
		bottomShot(context, "6b_21_hotbar_armor");

		world.getServer().runCommand("title @a actionbar {\"text\":\"ベッドで寝られません\"}");
		context.waitTicks(6);
		bottomShot(context, "6b_22_hotbar_actionbar");
		world.getServer().runCommand("title @a clear");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:air");
		context.waitTicks(80);

		world.getServer().runCommand("execute at @a run fill ~-3 ~-1 ~-3 ~3 ~4 ~3 minecraft:water");
		context.waitTicks(50);
		bottomShot(context, "6b_23_hotbar_air");
		world.getServer().runCommand("execute at @a run fill ~-3 ~-1 ~-3 ~3 ~4 ~3 minecraft:air");
		world.getServer().runCommand("gamemode creative @a");
		context.waitTicks(40);
		bottomShot(context, "6b_24_hotbar_creative");
		world.getServer().runCommand("gamemode survival @a");
		context.waitTicks(10);
	}

	/** 撮って、画面の下の部分（ホットバー周り）を 2 倍に拡大した画像も作る。 */
	private static void bottomShot(ClientGameTestContext context, String name) {
		java.nio.file.Path path = context.takeScreenshot(name);
		ShotSupport.crop(path, -1, 700, 900, 380, 2, "_bottom");
	}

	/** 情報ごとの切り替え: バイオーム名 3 通り・日数と時刻 3 通り / FPS の色・湧き表示 / 設定画面。 */
	private static void switches(ClientGameTestContext context, TidbitHudConfig config) {
		setParts(config,
				HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100).with(HudPart.OPT_BIOME_NAME, BiomeNameMode.JA.name()),
				HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100).with(HudPart.OPT_BIOME_NAME, BiomeNameMode.EN.name()),
				HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100).with(HudPart.OPT_BIOME_NAME, BiomeNameMode.ID.name()),
				HudPart.of(PartKind.TIME, HudAnchor.LEFT, PartLook.CARD, 100).with(HudPart.OPT_DAY_TIME, DayTimeMode.BOTH.name()),
				HudPart.of(PartKind.TIME, HudAnchor.LEFT, PartLook.CARD, 100).with(HudPart.OPT_DAY_TIME, DayTimeMode.DAY.name()),
				HudPart.of(PartKind.TIME, HudAnchor.LEFT, PartLook.CARD, 100).with(HudPart.OPT_DAY_TIME, DayTimeMode.TIME.name()));
		context.waitTicks(6);
		topShot(context, "6b_30_biome_and_daytime");

		setParts(config,
				HudPart.of(PartKind.FPS, HudAnchor.TOP_LEFT, PartLook.CARD, 100),
				HudPart.of(PartKind.FPS, HudAnchor.TOP_LEFT, PartLook.CARD, 100).with(HudPart.OPT_FPS_COLOR, HudPart.OFF),
				HudPart.of(PartKind.LIGHT, HudAnchor.LEFT, PartLook.CARD, 100),
				HudPart.of(PartKind.LIGHT, HudAnchor.LEFT, PartLook.CARD, 100).with(HudPart.OPT_SPAWN_LABEL, HudPart.OFF));
		context.waitTicks(6);
		topShot(context, "6b_31_fps_and_light");

		// グループの中でも効く（1 行）
		setParts(config, HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.LINE, 100)
				.withItems(PartKind.BIOME, PartKind.TIME, PartKind.LIGHT, PartKind.FPS)
				.with(HudPart.OPT_BIOME_NAME, BiomeNameMode.EN.name()).with(HudPart.OPT_DAY_TIME, DayTimeMode.DAY.name())
				.with(HudPart.OPT_SPAWN_LABEL, HudPart.OFF).with(HudPart.OPT_FPS_COLOR, HudPart.OFF));
		context.waitTicks(6);
		topShot(context, "6b_32_group_switches");

		// 設定画面: すべての切り替えが出るグループを選んだところ
		HudPart group = config.parts.get(0);
		group.items = new ArrayList<>(List.of(PartKind.COORDS, PartKind.BIOME, PartKind.TIME, PartKind.LIGHT, PartKind.FPS));
		ShotSupport.setScreenState("selected", group);
		ShotSupport.setScreenState("addOpen", false);
		ShotSupport.openConfigAtTab(context, 0);
		ShotSupport.scrollConfigColumn(context, 1, 100000);
		context.takeScreenshot("6b_33_part_options");
		context.setScreen(() -> null);
		ShotSupport.setScreenState("selected", null);
	}

	/**
	 * 撮って、画面の左上（700 x 500）と左の中ほど（700 x 320）を 2 倍に拡大した画像も作る。
	 * 右上は、本体の通知（レシピなど）が重なることがあるので使わない。
	 */
	private static java.nio.file.Path topShot(ClientGameTestContext context, String name) {
		java.nio.file.Path path = context.takeScreenshot(name);
		ShotSupport.crop(path, 0, 0, 700, 500, 2, "_tl");
		ShotSupport.crop(path, 0, 380, 700, 320, 2, "_l");
		return path;
	}

	/** 縁取り 4 種（細い縁・太い縁・影・なし）。文字だけ（明るい空の上）とカードで同じ内容を撮る。 */
	private static void edges(ClientGameTestContext context, TidbitHudConfig config) {
		for (EdgeStyle edge : EdgeStyle.values()) {
			config.text.edge = edge;
			setParts(config,
					HudPart.of(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.TEXT, 100).withItems(PartKind.COORDS, PartKind.FACING,
							PartKind.BIOME, PartKind.TIME),
					HudPart.of(PartKind.GROUP, HudAnchor.LEFT, PartLook.CARD, 100).withItems(PartKind.COORDS,
							PartKind.TIME));
			context.waitTicks(6);
			topShot(context, "6b_4" + edge.ordinal() + "_edge_" + edge.name().toLowerCase());
		}
		config.text.edge = EdgeStyle.THIN;
		ShotSupport.openConfigAtTab(context, 1);
		context.takeScreenshot("6b_44_look_tab");
		context.setScreen(() -> null);
	}

	/** 大きさ: くっきりの値（67 / 100 / 200%）と中間の値（85 / 115 / 150%）を並べる。設定画面のスライダー。 */
	private static void sizes(ClientGameTestContext context, TidbitHudConfig config) {
		config.text.edge = EdgeStyle.THIN;
		int[] percents = {67, 85, 100, 115, 150, 200};
		List<HudPart> parts = new ArrayList<>();
		for (int p : percents) {
			parts.add(HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.TEXT, p));
		}
		for (int p : percents) {
			parts.add(HudPart.of(PartKind.TIME, HudAnchor.RIGHT, PartLook.CARD, p));
		}
		config.parts = parts;
		context.waitTicks(6);
		java.nio.file.Path sizesShot = topShot(context, "6b_50_sizes");
		// 右の中ほどのカード（大きさ違いの 6 枚）
		ShotSupport.crop(sizesShot, 1220, 270, 700, 540, 2, "_r");

		// スライダー: くっきり（100%）と少しにじむ（85%）
		for (int p : new int[] {100, 85}) {
			HudPart part = HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.TEXT, p);
			setParts(config, part);
			ShotSupport.setScreenState("selected", part);
			ShotSupport.openConfigAtTab(context, 0);
			ShotSupport.scrollConfigColumn(context, 1, 100000);
			context.takeScreenshot("6b_5" + (p == 100 ? 1 : 2) + "_slider_" + p);
			context.setScreen(() -> null);
		}
		ShotSupport.setScreenState("selected", null);
	}
}
