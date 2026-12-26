package io.github.tep3idev.tidbithud.gametest;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InputType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.PreeditEvent;

import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.PresetCodec;
import io.github.tep3idev.tidbithud.PresetException;
import io.github.tep3idev.tidbithud.PresetSettings;
import io.github.tep3idev.tidbithud.PresetStore;
import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/**
 * 自分のプリセット（保存・適用・書き出し・読み込み・上書き・削除・名前の入力）の確認と撮影（8_xx）。
 * クリップボードは、この PC の実物を使わない（画像などが消えないように、画面の読み書き先を差し替える）。作ったプリセットのファイルは消す。
 */
public class TidbitHudPresetScreenshotTest implements FabricClientGameTest {
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("tidbithud-presets");
	private static final PresetStore STORE = new PresetStore(DIR, new PresetCodec(TidbitHudConfig.SCHEMA, s -> {
	}));

	/** クリップボードの代わり。 */
	private static volatile String clipboard = "";

	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		deleteAll();
		var reader = TidbitHudConfigScreen.clipboardReader;
		var writer = TidbitHudConfigScreen.clipboardWriter;
		TidbitHudConfigScreen.clipboardReader = () -> clipboard;
		TidbitHudConfigScreen.clipboardWriter = text -> clipboard = text;
		try {
			operations(context);
			for (String language : new String[] {"ja_jp", "en_us"}) {
				ShotSupport.language(context, language);
				layouts(context, language.substring(0, 2));
			}
			ShotSupport.language(context, "ja_jp");
		} finally {
			TidbitHudConfigScreen.clipboardReader = reader;
			TidbitHudConfigScreen.clipboardWriter = writer;
			context.setScreen(() -> null);
			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(5);
			ShotSupport.restoreGuiScale(context);
			deleteAll();
			TidbitHudConfig.resetToDefault();
		}
	}

	/** 実際のクリックとキー入力で、操作を順に確かめる（日本語・1920x1080）。 */
	private static void operations(ClientGameTestContext context) {
		TidbitHudConfig config = TidbitHudConfig.get();
		open(context);
		shot(context, "8_00_empty");

		// 保存（HUD の表示/非表示は持たない）
		HudPreset.FIELD.apply(config, ShotSupport.GUI_SCALE);
		config.position.margin = 12;
		config.text.color = 0xE6C35C;
		config.enabled = false;
		PresetSettings saved = new PresetSettings();
		saved.parts = HudParts.copyOf(config.parts);
		click(context, "Choice", "今の設定を保存", 0);
		check(names().equals(List.of("マイプリセット 1")), "保存した: " + names());
		shot(context, "8_01_saved");

		// 変えてから適用すると戻る。enabled は変わらない
		HudPreset.CARDS.apply(config, ShotSupport.GUI_SCALE);
		config.position.margin = 4;
		config.text.color = 0xE8E8E8;
		scrollBottom(context);
		click(context, "Card", "マイプリセット 1", 0);
		check(config.position.margin == 12 && config.text.color == 0xE6C35C, "適用で戻る: " + config.position.margin);
		check(config.parts.size() == 1 && config.parts.get(0).sameAs(saved.parts.get(0)), "パーツが戻る");
		check(!config.enabled, "HUD の表示/非表示は変えない");
		config.enabled = true;

		// 書き出し → 読み込み（適用はしない）
		click(context, "Choice", "書き出し", 0);
		String text = clipboard;
		check(text.contains("\"tidbithud-preset\"") && text.contains("マイプリセット 1"), "書き出した文字: " + text);
		config.position.margin = 20;
		click(context, "Choice", "コピーした文字から読み込む", 0);
		check(names().equals(List.of("マイプリセット 1", "マイプリセット 1 (2)")), "読み込んだ: " + names());
		check(config.position.margin == 20, "読み込みでは適用しない");

		// 壊れた文字は足さずに理由を出す
		clipboard = "{こわれた";
		click(context, "Choice", "コピーした文字から読み込む", 0);
		check(names().size() == 2, "壊れた文字は足さない: " + names());
		shot(context, "8_02_import_failed");

		// 削除は 2 回押し。ほかを押すと戻る
		scrollBottom(context);
		click(context, "Choice", "削除", 1);
		check(names().size() == 2, "1 回目では消さない");
		check(count(context, "もう一度押すと削除") == 1, "確かめの文字になる");
		shot(context, "8_03_delete_confirm");
		clickTitle(context);
		check(count(context, "もう一度押すと削除") == 0, "ほかを押すと戻る");
		click(context, "Choice", "削除", 1);
		click(context, "Choice", "もう一度押すと削除", 0);
		check(names().equals(List.of("マイプリセット 1")), "2 回目で消す: " + names());

		// 上書きも 2 回押し
		config.position.margin = 30;
		scrollBottom(context);
		click(context, "Choice", "上書き", 0);
		check(entries().get(0).preset().settings().margin == 12, "1 回目では上書きしない");
		shot(context, "8_07_overwrite_confirm");
		click(context, "Choice", "もう一度押すと上書き", 0);
		check(entries().get(0).preset().settings().margin == 30, "2 回目で上書きする");

		rename(context);
	}

	/** 名前の入力: 打つ・変換中の表示・Enter・Esc・フォーカスを失う。 */
	private static void rename(ClientGameTestContext context) {
		scrollBottom(context);
		click(context, "Choice", "名前を変える", 0);
		check(editing(context), "名前の欄にフォーカスがある");
		context.getInput().typeChars("建築用");
		context.waitTicks(3);
		check(names().equals(List.of("マイプリセット 1")), "打っている途中は変えない: " + names());
		shot(context, "8_04_rename_typing");

		// 変換中の文字の表示。変換中の Enter・Esc は確定にも取り消しにもしない
		context.runOnClient(mc -> mc.gui.screen()
				.preeditUpdated(new PreeditEvent("きょてん", 4, List.of("きょてん"), 0)));
		context.waitTicks(3);
		context.takeScreenshot("8_05_rename_composing");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(editing(context), "変換中は欄を閉じない");
		context.runOnClient(mc -> mc.gui.screen().preeditUpdated(null));

		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(names().equals(List.of("建築用")), "Enter で確定: " + names());
		check(!editing(context), "確定すると欄を閉じる");
		shot(context, "8_06_renamed");

		click(context, "Choice", "名前を変える", 0);
		context.getInput().typeChars("取り消す名前");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(names().equals(List.of("建築用")), "Esc は取り消すだけ: " + names());
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof TidbitHudConfigScreen), "Esc で画面は閉じない");

		click(context, "Choice", "名前を変える", 0);
		context.getInput().typeChars("拠点");
		clickTitle(context);
		check(names().equals(List.of("拠点")), "フォーカスが外れたら確定: " + names());

		// 欄の端（札の余白だった所）を押しても、下の札は押されない
		TidbitHudConfig config = TidbitHudConfig.get();
		config.position.margin = 40;
		scrollBottom(context);
		click(context, "Choice", "名前を変える", 0);
		press(context, context.computeOnClient(mc -> {
			AbstractWidget box = (AbstractWidget) mc.gui.screen().getFocused();
			return toWindow(mc.getWindow(), box.getX() + 2, box.getY() + 2);
		}));
		check(editing(context) && config.position.margin == 40, "欄の中では適用しない: " + config.position.margin);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);

		// 空の名前にはしない
		click(context, "Choice", "名前を変える", 0);
		context.getInput().typeChars(" ");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(names().equals(List.of("拠点")), "空の名前にしない: " + names());

		// 画面を閉じても確定する
		scrollBottom(context);
		click(context, "Choice", "名前を変える", 0);
		context.getInput().typeChars("とても長い名前の建築と湧きつぶし用プリセットその一二三四五六七八九十");
		context.setScreen(() -> null);
		context.waitTicks(3);
		check(names().get(0).length() == 32, "閉じたら確定し、32 文字で切る: " + names());
	}

	/** 一覧が 0 件と 3 件・確かめ・名前の入力中を、広い窓と狭い窓で撮る。 */
	private static void layouts(ClientGameTestContext context, String language) {
		boolean ja = language.equals("ja");
		for (int[] size : new int[][] {{1920, 1080, 3}, {854, 480, 1}, {854, 480, 2}}) {
			String name = language + "_" + size[0] + "_gs" + size[2];
			context.getInput().resizeWindow(size[0], size[1]);
			context.waitTicks(5);
			int scale = size[2];
			context.runOnClient(mc -> {
				mc.options.guiScale().set(scale);
				mc.resizeGui();
			});
			context.waitTicks(5);

			deleteAll();
			TidbitHudConfig.resetToDefault();
			open(context);
			shot(context, "8_10_" + name + "_empty");

			// 3 件。2 件目は長い名前で、いまの設定と同じ（適用中の印と見出し）。
			// どの組み込みとも違う形にして、見出しに自分のプリセットの名前が出るようにする
			TidbitHudConfig config = TidbitHudConfig.get();
			config.parts.get(0).dx = 4;
			add(ja ? "建築用" : "Building", config);
			config.position.margin = 16;
			add(ja ? "とても長い名前の建築と湧きつぶし用プリセットその一二三四五六七" : "A very long preset name for building WWW", config);
			config.position.margin = 8;
			add(ja ? "マイプリセット 1" : "My preset 1", config);
			config.position.margin = 16;
			context.setScreen(() -> null);
			open(context);
			scrollToSection(context);
			shot(context, "8_11_" + name + "_three");
			scrollBottom(context);
			click(context, "Choice", ja ? "削除" : "Delete", 2);
			shot(context, "8_12_" + name + "_confirm");
			click(context, "Choice", ja ? "名前を変える" : "Rename", 2);
			shot(context, "8_13_" + name + "_rename");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			clipboard = "{broken";
			scrollToSection(context);
			click(context, "Choice", ja ? "コピーした文字から読み込む" : "Import from clipboard", 0);
			shot(context, "8_14_" + name + "_status");
			context.setScreen(() -> null);
		}
	}

	private static void add(String name, TidbitHudConfig config) {
		PresetSettings settings = new PresetSettings();
		settings.parts = HudParts.copyOf(config.parts);
		settings.margin = config.position.margin;
		settings.color = config.text.color;
		settings.edge = config.text.edge.name();
		settings.font = config.text.font.name();
		settings.mono = config.text.mono;
		settings.background = config.background.enabled;
		settings.opacity = config.background.opacity;
		settings.slowLifeClock = config.slowLifeClock;
		try {
			STORE.add(name, settings, n -> "preset " + n);
		} catch (PresetException e) {
			throw new AssertionError(e);
		}
	}

	private static void open(ClientGameTestContext context) {
		ShotSupport.openConfigAtTab(context, 2);
		scrollBottom(context);
	}

	private static void scrollBottom(ClientGameTestContext context) {
		ShotSupport.scrollConfig(context, 100000);
	}

	/** 見出し「自分のプリセット」が列の上の方に来る位置まで送る。 */
	private static void scrollToSection(ClientGameTestContext context) {
		ShotSupport.scrollConfig(context, 0);
		int offset = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			// 1 つ目の札（組み込みの先頭）と、保存のボタン（選択肢のあと 1 つ目の操作）の間の距離
			AbstractWidget first = widgets(screen, "Card").get(0);
			AbstractWidget save = widgets(screen, "Choice").stream()
					.filter(w -> w.getMessage().getString().equals("今の設定を保存")
							|| w.getMessage().getString().equals("Save current"))
					.findFirst().orElseThrow();
			return save.getY() - first.getY();
		});
		ShotSupport.scrollConfig(context, offset);
	}

	private static void shot(ClientGameTestContext context, String name) {
		// マウスの下の部品が強調されて写らないように、左上の隅へ寄せる
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(3);
		context.takeScreenshot(name);
	}

	private static boolean editing(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof EditBox box && box.isVisible());
	}

	private static int count(ClientGameTestContext context, String text) {
		return context.computeOnClient(mc -> (int) widgets(mc.gui.screen(), "Choice").stream()
				.filter(w -> w.getMessage().getString().equals(text)).count());
	}

	private static List<AbstractWidget> widgets(Screen screen, String type) {
		return screen.children().stream().filter(c -> c.getClass().getSimpleName().equals(type))
				.map(AbstractWidget.class::cast).toList();
	}

	/** 文字が text の index 番目の部品の中央を、実際のマウス操作で押す。見えていなければ失敗にする。 */
	private static void click(ClientGameTestContext context, String type, String text, int index) {
		double[] at = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			AbstractWidget w = widgets(screen, type).stream().filter(c -> c.getMessage().getString().equals(text))
					.toList().get(index);
			double x = w.getX() + w.getWidth() / 2.0;
			double y = w.getY() + w.getHeight() / 2.0;
			// キー入力のあとは、当たり判定がマウスを使っていない扱いになっている（実際のクリックでは先に切り替わる）
			mc.setLastInputType(InputType.MOUSE);
			check(screen.getChildAt(x, y).orElse(null) == w, "画面に見えていて押せる: " + text);
			return toWindow(mc.getWindow(), x, y);
		});
		press(context, at);
	}

	/** 左上のタイトル（部品の無い所）を押す。 */
	private static void clickTitle(ClientGameTestContext context) {
		press(context, context.computeOnClient(mc -> toWindow(mc.getWindow(), 20, 6)));
	}

	private static double[] toWindow(com.mojang.blaze3d.platform.Window window, double x, double y) {
		return new double[] {x * window.getScreenWidth() / window.getGuiScaledWidth(),
				y * window.getScreenHeight() / window.getGuiScaledHeight()};
	}

	private static void press(ClientGameTestContext context, double[] at) {
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	private static List<PresetStore.Entry> entries() {
		return STORE.load(n -> "preset " + n).entries();
	}

	private static List<String> names() {
		return entries().stream().map(PresetStore.Entry::name).toList();
	}

	private static void deleteAll() {
		if (!Files.isDirectory(DIR)) {
			return;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(DIR)) {
			for (Path file : files) {
				Files.delete(file);
			}
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
