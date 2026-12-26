package io.github.tep3idev.tidbithud.client;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudPart;

public class TidbitHudClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// 表記を選んでいないパーツは、ゲームの言語に合わせる（初期化の時点では言語の管理がまだ無いので、使うときに読む）
		Minecraft minecraft = Minecraft.getInstance();
		HudPart.defaultNotation = () -> {
			var languages = minecraft.getLanguageManager();
			return CompassNotation.forLanguage(languages == null ? null : languages.getSelected());
		};
		TidbitHudConfig.register();
		HudRenderer.register();
		TidbitHudKeys.register();
	}
}
