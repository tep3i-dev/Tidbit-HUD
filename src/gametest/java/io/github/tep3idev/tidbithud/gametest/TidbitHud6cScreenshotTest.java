package io.github.tep3idev.tidbithud.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;

/**
 * 段 6c の自動撮影（./gradlew runClientGameTest）。PNG は build/run/clientGameTest/screenshots/ に出る。
 * 6c_1x ホットバーの上（アイテム名・馬・観戦）/ 6c_2x 設定画面のプレビュー。
 */
public class TidbitHud6cScreenshotTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		presetSnapCheck();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("weather clear");
			context.waitTicks(40);
			TidbitHudConfig config = TidbitHudConfig.get();
			config.enabled = true;
			hotbar(context, world, config);
			preview(context, world, config);
		}
		TidbitHudConfig.resetToDefault();
	}

	/** プリセットの大きさがその GUI スケールのくっきりの値に寄り、GUI スケールが変わっても「適用中」のままか（標準出力に「preset snap check ok」）。 */
	private static void presetSnapCheck() {
		TidbitHudConfig config = new TidbitHudConfig();
		HudPreset.SUBTLE.apply(config, 3);
		check(config.parts.get(0).sizePercent == 85, "GUI スケール 3 では 85% のまま: " + config.parts.get(0).sizePercent);
		HudPreset.SUBTLE.apply(config, 4);
		check(config.parts.get(0).sizePercent == 75, "GUI スケール 4 で 75% に寄る: " + config.parts.get(0).sizePercent);
		check(HudPreset.SUBTLE.matches(config), "寄せたあとも適用中");
		config.parts.get(0).sizePercent = 130;
		check(!HudPreset.SUBTLE.matches(config), "大きく変えたら適用中が外れる");
		System.out.println("preset snap check ok");
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static void bottomShot(ClientGameTestContext context, String name) {
		java.nio.file.Path path = context.takeScreenshot(name);
		ShotSupport.crop(path, -1, 700, 900, 380, 2, "_bottom");
	}

	/** ホットバーの上の 1 行（座標 + 時刻）のプリセット。 */
	private static void subtle(TidbitHudConfig config) {
		HudPreset.SUBTLE.apply(config, ShotSupport.GUI_SCALE);
	}

	/** 持ち替えた直後（アイテム名が出ている間）・馬に乗る・観戦。 */
	private static void hotbar(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		subtle(config);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword[custom_name={\"text\":\"テスト用の剣\"}]");
		world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:stick");
		context.waitTicks(60);
		// 持ち替えると、本体のアイテム名が 2 秒ほど出る
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
		context.waitTicks(4);
		bottomShot(context, "6c_10_itemname_survival");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate");
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		context.waitTicks(4);
		bottomShot(context, "6c_11_itemname_armor");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:air");
		world.getServer().runCommand("gamemode creative @a");
		context.waitTicks(60);
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
		context.waitTicks(4);
		bottomShot(context, "6c_12_itemname_creative");
		world.getServer().runCommand("gamemode survival @a");
		context.waitTicks(60);

		// 馬に乗る（体力の行は馬の体力・ジャンプのバー）
		world.getServer().runCommand("execute at @a run summon minecraft:horse ~ ~ ~ {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",count:1}}");
		context.waitTicks(5);
		world.getServer().runCommand("ride @p mount @e[type=minecraft:horse,limit=1]");
		// 「左 Shift で降りる」（アクションバー）が消えるまで待つ
		context.waitTicks(100);
		bottomShot(context, "6c_20_horse_survival");
		world.getServer().runCommand("gamemode creative @a");
		context.waitTicks(20);
		bottomShot(context, "6c_21_horse_creative");
		world.getServer().runCommand("ride @p dismount");
		world.getServer().runCommand("kill @e[type=minecraft:horse]");

		// 観戦（ホットバーなし）
		world.getServer().runCommand("gamemode spectator @a");
		context.waitTicks(40);
		bottomShot(context, "6c_30_spectator");
		world.getServer().runCommand("gamemode survival @a");
		context.waitTicks(10);
	}

	/** 設定画面のプレビュー: 1920x1080 / 854x480（854x480 では GUI スケールは 2 まで）。ワールドの中（実データ）で。 */
	private static void preview(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		HudPreset.DEFAULT.apply(config, ShotSupport.GUI_SCALE);
		world.getServer().runCommand("tp @a 300 -60 300 180 -25");
		context.waitTicks(40);
		ShotSupport.openConfigAtTab(context, 0);
		java.nio.file.Path path = context.takeScreenshot("6c_40_preview_1920");
		ShotSupport.crop(path, 1100, 0, 820, 500, 2, "_zoom");
		context.setScreen(() -> null);

		for (int scale : new int[] {2, 1}) {
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(5);
			int gs = scale;
			context.runOnClient(mc -> {
				mc.options.guiScale().set(gs);
				mc.resizeGui();
			});
			context.waitTicks(5);
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("6c_41_preview_854_gs" + scale);
			context.setScreen(() -> null);
		}
		context.getInput().resizeWindow(1920, 1080);
		context.waitTicks(5);
		ShotSupport.restoreGuiScale(context);
	}
}
