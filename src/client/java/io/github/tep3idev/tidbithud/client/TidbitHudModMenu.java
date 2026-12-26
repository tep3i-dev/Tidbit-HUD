package io.github.tep3idev.tidbithud.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu の設定ボタンの入口。fabric.mod.json の modmenu エントリポイントから、
 * Mod Menu が入っているときだけ読み込まれる（入っていなくてもクラッシュしない）。
 */
public class TidbitHudModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return TidbitHudConfigScreen::new;
	}
}
