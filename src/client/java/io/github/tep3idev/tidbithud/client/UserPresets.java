package io.github.tep3idev.tidbithud.client;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.blaze3d.Blaze3D;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.OldConfigCarryOver;
import io.github.tep3idev.tidbithud.PresetCodec;
import io.github.tep3idev.tidbithud.PresetException;
import io.github.tep3idev.tidbithud.PresetNames;
import io.github.tep3idev.tidbithud.PresetSettings;
import io.github.tep3idev.tidbithud.PresetStore;
import io.github.tep3idev.tidbithud.SlowLifeClock;
import io.github.tep3idev.tidbithud.TidbitHud;

/**
 * 設定画面の「自分のプリセット」: 一覧と操作、直前の操作の結果。設定との写しもここで行う（HUD 全体の表示/非表示は含めない）。
 * ファイルを読むのは {@link #reload} と各操作のときだけで、描画では読み直さない。
 */
final class UserPresets {
	static final String DIR_NAME = OldConfigCarryOver.NEW_PRESET_DIR;
	private static final String KEY = "tidbithud.config.preset.user.";
	/** 読めなかったファイルをログに出すのは、1 回の起動で 1 度ずつ。 */
	private static final Set<String> LOGGED = new HashSet<>();

	private final PresetStore store = new PresetStore(FabricLoader.getInstance().getConfigDir().resolve(DIR_NAME),
			new PresetCodec(TidbitHudConfig.SCHEMA, UserPresets::fixNames));
	private List<PresetStore.Entry> entries = List.of();
	/** 直前の操作の結果（無ければ null）。 */
	private Component status;
	private boolean failed;

	// ---- 設定との写し ----

	/** いまの設定を、保存する中身の形で見る（パーツは写さないので、比べるときだけに使う）。 */
	private static PresetSettings view(TidbitHudConfig config) {
		PresetSettings settings = new PresetSettings();
		settings.parts = config.parts;
		settings.margin = config.position.margin;
		settings.color = config.text.color;
		settings.edge = config.text.edge.name();
		settings.mono = config.text.mono;
		settings.font = config.text.font.name();
		settings.background = config.background.enabled;
		settings.opacity = config.background.opacity;
		settings.slowLifeClock = SlowLifeClock.orDefault(config.slowLifeClock);
		return settings;
	}

	/** いまの設定の写し。 */
	static PresetSettings capture(TidbitHudConfig config) {
		PresetSettings settings = view(config).copy();
		settings.normalize();
		return settings;
	}

	/** 中身を設定へ写す。大きさは保存した値のまま（GUI スケールには寄せない）。enabled は変えない。 */
	static void apply(PresetSettings settings, TidbitHudConfig config) {
		config.parts = HudParts.copyOf(settings.parts);
		config.position.margin = settings.margin;
		config.text.color = settings.color;
		config.text.edge = TidbitHudConfig.EdgeStyle.parse(settings.edge);
		config.text.mono = settings.mono;
		config.text.font = TidbitHudConfig.FontChoice.parse(settings.font);
		config.background.enabled = settings.background;
		config.background.opacity = settings.opacity;
		config.slowLifeClock = settings.slowLifeClock;
	}

	/** 保存した中身がすべて、いまの設定と同じか。 */
	static boolean matches(PresetSettings settings, TidbitHudConfig config) {
		return settings.sameAs(view(config));
	}

	/** 知らない縁取り・フォントの名前は、設定の読み込みと同じく既定にする。 */
	private static void fixNames(PresetSettings settings) {
		settings.edge = TidbitHudConfig.EdgeStyle.parse(settings.edge).name();
		settings.font = TidbitHudConfig.FontChoice.parse(settings.font).name();
	}

	// ---- 一覧 ----

	List<PresetStore.Entry> entries() {
		return entries;
	}

	/** 一覧にあるファイルのもの（無ければ null）。 */
	PresetStore.Entry find(Path file) {
		for (PresetStore.Entry entry : entries) {
			if (entry.file().equals(file)) {
				return entry;
			}
		}
		return null;
	}

	private static String defaultName(int n) {
		return I18n.get(KEY + "default_name", n);
	}

	void reload() {
		PresetStore.Listing listing = store.load(UserPresets::defaultName);
		entries = listing.entries();
		for (PresetStore.Skipped skipped : listing.skipped()) {
			if (LOGGED.add(skipped.file() + ":" + skipped.reason())) {
				TidbitHud.LOGGER.warn("プリセットを読み込まなかった: {}（{}）", skipped.file().getFileName(), skipped.reason());
			}
		}
	}

	// ---- 操作 ----

	Component status() {
		return status;
	}

	boolean failed() {
		return failed;
	}

	void clearStatus() {
		status = null;
	}

	private interface Operation {
		/** 結果の文を返す。 */
		Component run() throws PresetException;
	}

	/** 操作して一覧を読み直し、結果（失敗なら理由）を残す。 */
	private void operate(String failureKey, Operation operation) {
		try {
			status = operation.run();
			failed = false;
		} catch (PresetException e) {
			if (e.reason() == PresetException.Reason.IO) {
				TidbitHud.LOGGER.warn("プリセットのファイルを扱えなかった", e);
			}
			status = Component.translatable(KEY + failureKey,
					Component.translatable(KEY + "error." + e.reason().name().toLowerCase(java.util.Locale.ROOT)));
			failed = true;
		}
		reload();
	}

	private static Component done(String key, String name) {
		return Component.translatable(KEY + key, name);
	}

	/** 一覧のファイルに対する操作。外から消されていたら、そう知らせる。 */
	private PresetStore.Entry require(Path file) throws PresetException {
		PresetStore.Entry entry = find(file);
		if (entry == null) {
			throw new PresetException(PresetException.Reason.GONE);
		}
		return entry;
	}

	void saveNew(TidbitHudConfig config) {
		operate("failed", () -> done("saved", store.add("", capture(config), UserPresets::defaultName).name()));
	}

	/** クリップボードの文字から 1 つ足す（適用はしない）。 */
	void importText(String text) {
		operate("failed.import", () -> done("imported", store.addText(text, UserPresets::defaultName).name()));
	}

	void overwrite(Path file, TidbitHudConfig config) {
		operate("failed", () -> done("overwritten", store.overwrite(require(file), capture(config)).name()));
	}

	void rename(Path file, String name) {
		// 空の名前にはしない（元の名前のまま）
		if (PresetNames.clean(name).isEmpty()) {
			return;
		}
		operate("failed", () -> done("renamed",
				store.rename(require(file), name, UserPresets::defaultName).name()));
	}

	void delete(Path file) {
		operate("failed", () -> {
			PresetStore.Entry entry = require(file);
			store.delete(entry);
			return done("deleted", entry.name());
		});
	}

	/** 書き出す文字（失敗なら空）。 */
	Optional<String> export(Path file) {
		String[] text = new String[1];
		operate("failed", () -> {
			PresetStore.Entry entry = require(file);
			text[0] = store.export(entry);
			return done("exported", entry.name());
		});
		return Optional.ofNullable(text[0]);
	}

	void openFolder() {
		operate("failed", () -> {
			store.createDir();
			Blaze3D.openPath(store.dir());
			return null;
		});
	}
}
