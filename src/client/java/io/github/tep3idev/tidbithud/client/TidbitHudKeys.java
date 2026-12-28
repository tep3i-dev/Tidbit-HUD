package io.github.tep3idev.tidbithud.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import io.github.tep3idev.tidbithud.TidbitHud;

/** H = HUD の表示/非表示、J = 設定画面。コントロール設定で変えられる。 */
public final class TidbitHudKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(TidbitHud.id("main"));

	private static KeyMapping toggleHud;
	private static KeyMapping openConfig;

	private TidbitHudKeys() {
	}

	public static void register() {
		toggleHud = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tidbithud.toggle_hud", InputConstants.KEY_H, CATEGORY));
		openConfig = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tidbithud.open_config", InputConstants.KEY_J, CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(TidbitHudKeys::onTick);
	}

	static KeyMapping toggleHudKey() {
		return toggleHud;
	}

	static KeyMapping openConfigKey() {
		return openConfig;
	}

	private static void onTick(Minecraft mc) {
		while (toggleHud.consumeClick()) {
			TidbitHudConfig.toggleEnabled();
		}
		while (openConfig.consumeClick()) {
			// 設定画面が開いている間に呼ばれることはない（画面中はキーが届かない）
			mc.gui.setScreen(new TidbitHudConfigScreen(mc.gui.screen()));
		}
	}
}
