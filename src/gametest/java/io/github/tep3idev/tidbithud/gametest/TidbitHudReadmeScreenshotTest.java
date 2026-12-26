package io.github.tep3idev.tidbithud.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import io.github.tep3idev.tidbithud.CompassDesign;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;

/**
 * README に使う画像の撮影（日英、1920x1080・GUI スケール 3）。撮影名は readme_ja_* / readme_en_*。
 * 切り抜きと縮小は tools/readme/make_images.py。
 */
public class TidbitHudReadmeScreenshotTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		// 右下の「ワールドを保存中」が写り込まないようにする
		boolean autosaveIndicator = context.computeOnClient(mc -> {
			boolean before = mc.options.showAutosaveIndicator().get();
			mc.options.showAutosaveIndicator().set(false);
			return before;
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("weather clear");
			// 北を 0 度として 30 度（北東）を向く
			world.getServer().runCommand("tp @a 0 -60 0 -150 0");
			context.waitTicks(40);
			shoot(context, "ja");
			ShotSupport.language(context, "en_us");
			shoot(context, "en");
			ShotSupport.language(context, "ja_jp");
		}
		context.runOnClient(mc -> mc.options.showAutosaveIndicator().set(autosaveIndicator));
		ShotSupport.setScreenState("selected", null);
		TidbitHudConfig.resetToDefault();
	}

	private static void shoot(ClientGameTestContext context, String language) {
		String prefix = "readme_" + language + "_";
		TidbitHudConfig config = TidbitHudConfig.get();
		config.enabled = true;

		// hero: 別カードにコンパス（目盛り）を足す。FPS はオフのまま
		config.parts = HudParts.cards();
		for (HudPart part : config.parts) {
			if (part.kind == PartKind.COMPASS) {
				part.enabled = true;
				part.with(HudPart.OPT_DESIGN, CompassDesign.TICKS.name());
			}
		}
		context.waitTicks(5);
		context.takeScreenshot(prefix + "hero");

		// 設定画面の 3 タブ
		config.parts = HudParts.cards();
		config.parts.get(6).enabled = true;
		ShotSupport.setScreenState("selected", config.parts.get(0));
		ShotSupport.setScreenState("addOpen", false);
		configShot(context, 0, prefix + "config_parts");
		config.parts = HudParts.cards();
		configShot(context, 1, prefix + "config_look");
		config.parts = HudParts.defaults();
		configShot(context, 2, prefix + "config_presets");

		// 8 つのプリセットの HUD
		for (HudPreset preset : HudPreset.values()) {
			preset.apply(config, ShotSupport.GUI_SCALE);
			context.waitTicks(4);
			context.takeScreenshot(prefix + "preset_" + preset.id);
		}
	}

	private static void configShot(ClientGameTestContext context, int tab, String name) {
		ShotSupport.openConfigAtTab(context, tab);
		// マウスの下の部品が強調されて写らないように、部品の無い左上の隅へ寄せる
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(3);
		context.takeScreenshot(name);
		context.setScreen(() -> null);
		context.waitTicks(3);
	}
}
