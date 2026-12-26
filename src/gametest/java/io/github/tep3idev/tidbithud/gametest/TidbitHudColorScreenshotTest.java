package io.github.tep3idev.tidbithud.gametest;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InputType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/**
 * 文字の色のカスタム（見本・3 本のスライダー・#RRGGBB の欄・6 色との行き来）の確認と撮影（9_xx）。
 * クリップボードは使わない（貼り付けは欄の insertText を直接呼ぶ）。
 */
public class TidbitHudColorScreenshotTest implements FabricClientGameTest {
	private static final int WHITE = 0xE8E8E8;
	private static final int YELLOW = 0xE6C35C;

	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		try {
			operations(context);
			for (String language : new String[] {"ja_jp", "en_us"}) {
				ShotSupport.language(context, language);
				layouts(context, language.substring(0, 2));
			}
			ShotSupport.language(context, "ja_jp");
		} finally {
			context.setScreen(() -> null);
			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(5);
			ShotSupport.restoreGuiScale(context);
			TidbitHudConfig.resetToDefault();
		}
	}

	/** 実際のクリック・ドラッグ・キー入力で確かめる（日本語・1920x1080）。 */
	private static void operations(ClientGameTestContext context) {
		TidbitHudConfig config = TidbitHudConfig.get();
		open(context);
		check(count(context, "IntSlider") == 2 && count(context, "HexBox") == 0, "6 色のときは調節を出さない");
		shot(context, "9_00_palette");

		// 初めて押したときは今の色から始める
		click(context, "Swatch", "黄");
		click(context, "CustomSwatch", "カスタム");
		check(config.text.color == YELLOW, "今の色から始める: " + hex(config.text.color));
		check(count(context, "IntSlider") == 5 && hexText(context).equals("#E6C35C"), "調節が開く: " + hexText(context));
		check(config.text.customColor == null, "触る前は覚えない");
		shot(context, "9_01_custom_start");

		sliders(context, config);
		roundTrip(context, config);
		hexInput(context, config);
		reopen(context, config);
	}

	/** ドラッグ中もプレビューに反映し、保存は離したとき。灰色・黒にしてもほかのつまみは動かない。 */
	private static void sliders(ClientGameTestContext context, TidbitHudConfig config) {
		String before = saved();
		context.getInput().setCursorPos(0, 0);
		double[] from = onSlider(context, "色合い", 0.3);
		context.getInput().setCursorPos(from[0], from[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		int pressed = config.text.color;
		double[] to = onSlider(context, "色合い", 0.6);
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(3);
		int dragged = config.text.color;
		check(pressed != YELLOW && dragged != pressed, "ドラッグで色が変わる: " + hex(pressed) + " → " + hex(dragged));
		check(saved().equals(before), "離すまで保存しない");
		check(previewPixels(context, context.takeScreenshot("9_02_dragging"), dragged) > 20,
				"ドラッグ中もプレビューに反映: " + hex(dragged));
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		check(saved().contains("\"color\": " + dragged) && saved().contains("\"customColor\": " + dragged),
				"離したら保存する");
		check(hexText(context).equals(String.format("#%06X", dragged)), "欄の表示も変わる: " + hexText(context));

		String hue = message(context, "色合い");
		pressSlider(context, "鮮やかさ", 0.5);
		String saturation = message(context, "鮮やかさ");
		// 黒にする
		pressSlider(context, "明るさ", 0);
		check(config.text.color == 0, "黒: " + hex(config.text.color));
		check(message(context, "色合い").equals(hue) && message(context, "鮮やかさ").equals(saturation),
				"黒でもつまみは動かない: " + message(context, "色合い") + " / " + message(context, "鮮やかさ"));
		// 灰色にする
		pressSlider(context, "明るさ", 0.5);
		pressSlider(context, "鮮やかさ", 0);
		int gray = config.text.color;
		check((gray >> 16) == (gray & 0xFF) && ((gray >> 8) & 0xFF) == (gray & 0xFF), "灰色: " + hex(gray));
		check(message(context, "色合い").equals(hue), "灰色でも色合いは動かない: " + message(context, "色合い"));
		// 白にしてから戻すと、同じ色合いになる
		pressSlider(context, "明るさ", 1);
		check(config.text.color == 0xFFFFFF, "白: " + hex(config.text.color));
		check(message(context, "色合い").equals(hue), "白でも色合いは動かない");
		pressSlider(context, "鮮やかさ", 0.6);
		check(config.text.color != 0xFFFFFF && message(context, "色合い").equals(hue), "色合いを保って戻る");
		shot(context, "9_03_custom_adjusted");
	}

	/** 6 色に切り替えて戻しても、作った色は消えない。 */
	private static void roundTrip(ClientGameTestContext context, TidbitHudConfig config) {
		int custom = config.text.color;
		click(context, "Swatch", "白");
		check(config.text.color == WHITE && count(context, "IntSlider") == 2 && count(context, "HexBox") == 0,
				"6 色にすると調節を閉じる");
		check(config.text.customColor != null && config.text.customColor == custom, "作った色を覚える");
		click(context, "CustomSwatch", "カスタム");
		check(config.text.color == custom, "覚えた色に戻る: " + hex(config.text.color));
		// もう一度押しても変わらない
		click(context, "CustomSwatch", "カスタム");
		check(config.text.color == custom && count(context, "IntSlider") == 5, "開いたまま");
	}

	/** 欄: Enter・フォーカスを失うと確定、Esc は取り消しだけ、全角・貼り付け、不正は元のまま。 */
	private static void hexInput(ClientGameTestContext context, TidbitHudConfig config) {
		int before = config.text.color;
		click(context, "HexBox", "カラーコード");
		check(editing(context), "欄にフォーカスがある");
		context.getInput().typeChars("#3366cc");
		context.waitTicks(3);
		check(config.text.color == before, "打っている途中は変えない");
		shot(context, "9_04_hex_typing");
		key(context, InputConstants.KEY_RETURN);
		check(config.text.color == 0x3366CC && hexText(context).equals("#3366CC"), "Enter で確定: " + hexText(context));
		check(!editing(context), "確定するとフォーカスを外す");
		check(saved().contains("\"color\": " + 0x3366CC), "確定したら保存する");

		// 全角と、フォーカスを失ったときの確定
		click(context, "HexBox", "カラーコード");
		context.getInput().typeChars("ＦＦ８８００");
		context.waitTicks(3);
		clickTitle(context);
		check(config.text.color == 0xFF8800, "全角を受けて、外を押すと確定: " + hex(config.text.color));

		// 貼り付け（実物のクリップボードは使わず、欄に直接入れる）
		click(context, "HexBox", "カラーコード");
		paste(context, "  #00aa55 ");
		key(context, InputConstants.KEY_RETURN);
		check(config.text.color == 0x00AA55, "貼り付け: " + hex(config.text.color));

		// 途中・不正・長すぎる文字は元の値に戻す
		for (String bad : new String[] {"12", "#GGGGGG", "#FF0000FF"}) {
			click(context, "HexBox", "カラーコード");
			paste(context, bad);
			key(context, InputConstants.KEY_RETURN);
			check(config.text.color == 0x00AA55 && hexText(context).equals("#00AA55"), "不正は戻す: " + bad);
		}

		click(context, "HexBox", "カラーコード");
		context.getInput().typeChars("000000");
		key(context, InputConstants.KEY_ESCAPE);
		check(config.text.color == 0x00AA55 && hexText(context).equals("#00AA55"), "Esc は取り消すだけ");
		check(!editing(context), "Esc で欄を抜ける");
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof TidbitHudConfigScreen), "Esc で画面は閉じない");

		// 6 色と同じ値を打っても「カスタム」のまま
		click(context, "HexBox", "カラーコード");
		context.getInput().typeChars("e8e8e8");
		key(context, InputConstants.KEY_RETURN);
		check(config.text.color == WHITE && count(context, "IntSlider") == 5, "カスタムのまま");

		// 打っている途中で画面を閉じても確定する
		click(context, "HexBox", "カラーコード");
		context.getInput().typeChars("7040c0");
		context.setScreen(() -> null);
		context.waitTicks(3);
		check(config.text.color == 0x7040C0, "閉じたら確定: " + hex(config.text.color));
	}

	/** 開き直し: 6 色以外なら「カスタム」が開いている。6 色なら閉じていて、押すと覚えた色に戻る。 */
	private static void reopen(ClientGameTestContext context, TidbitHudConfig config) {
		open(context);
		check(count(context, "IntSlider") == 5 && hexText(context).equals("#7040C0"), "開いている: " + hexText(context));
		click(context, "Swatch", "黄");
		context.setScreen(() -> null);
		open(context);
		check(count(context, "IntSlider") == 2, "6 色なら閉じている");
		click(context, "CustomSwatch", "カスタム");
		check(config.text.color == 0x7040C0, "覚えた色: " + hex(config.text.color));
		context.setScreen(() -> null);
	}

	/** 日英・広い窓と狭い窓で撮る。6 色から「カスタム」を押すと、欄まで見えるように送られる。 */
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

			TidbitHudConfig.resetToDefault();
			TidbitHudConfig.get().text.color = YELLOW;
			ShotSupport.openConfigAtTab(context, 1);
			// 見本の行が列の下端に来るところから押す（下の端の余白は 36）
			ShotSupport.scrollConfig(context, 0);
			int toBottom = context.computeOnClient(mc -> {
				AbstractWidget swatch = widgets(mc.gui.screen(), "CustomSwatch").get(0);
				return Math.max(0, swatch.getY() + swatch.getHeight() - (mc.gui.screen().height - 36));
			});
			ShotSupport.scrollConfig(context, toBottom);
			click(context, "CustomSwatch", ja ? "カスタム" : "Custom");
			// 見えていて押せることを確かめる（押して、そのまま取り消す）
			click(context, "HexBox", ja ? "カラーコード" : "Color code");
			key(context, InputConstants.KEY_ESCAPE);
			shot(context, "9_10_" + name + "_opened");

			scrollToColor(context);
			shot(context, "9_11_" + name + "_custom");
			click(context, "HexBox", ja ? "カラーコード" : "Color code");
			shot(context, "9_12_" + name + "_hex");
			context.setScreen(() -> null);
		}
	}

	private static void open(ClientGameTestContext context) {
		ShotSupport.openConfigAtTab(context, 1);
		scrollToColor(context);
	}

	/** 文字の色の見出しが列の上の方に来る位置まで送る。 */
	private static void scrollToColor(ClientGameTestContext context) {
		ShotSupport.scrollConfig(context, 0);
		int offset = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			// 列のいちばん上の部品（フォントの 1 つ目）から見本の行までの距離より、見出しの分だけ少なく送る
			return widgets(screen, "CustomSwatch").get(0).getY() - widgets(screen, "Choice").stream()
					.filter(w -> w.getMessage().getString().startsWith("PixelMplus")).findFirst().orElseThrow().getY()
					- 16;
		});
		ShotSupport.scrollConfig(context, offset);
	}

	private static void shot(ClientGameTestContext context, String name) {
		// マウスの下の部品が強調されて写らないように、左上の隅へ寄せる
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(3);
		context.takeScreenshot(name);
	}

	private static String hex(int rgb) {
		return String.format("#%06X", rgb);
	}

	private static String saved() {
		try {
			return Files.readString(FabricLoader.getInstance().getConfigDir().resolve("tidbithud.json"));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static boolean editing(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof EditBox);
	}

	private static String hexText(ClientGameTestContext context) {
		return context.computeOnClient(mc -> ((EditBox) widgets(mc.gui.screen(), "HexBox").get(0)).getValue());
	}

	/** 欄に貼り付けるのと同じ入れ方（選んでいる全体が置き換わる）。 */
	private static void paste(ClientGameTestContext context, String text) {
		context.runOnClient(mc -> ((EditBox) mc.gui.screen().getFocused()).insertText(text));
		context.waitTicks(3);
	}

	private static void key(ClientGameTestContext context, int key) {
		context.getInput().pressKey(key);
		context.waitTicks(3);
	}

	private static List<AbstractWidget> widgets(Screen screen, String type) {
		return screen.children().stream().filter(c -> c.getClass().getSimpleName().equals(type))
				.map(AbstractWidget.class::cast).toList();
	}

	private static int count(ClientGameTestContext context, String type) {
		return context.computeOnClient(mc -> widgets(mc.gui.screen(), type).size());
	}

	private static AbstractWidget slider(Screen screen, String label) {
		return widgets(screen, "IntSlider").stream().filter(w -> w.getMessage().getString().startsWith(label + ":"))
				.findFirst().orElseThrow();
	}

	private static String message(ClientGameTestContext context, String label) {
		return context.computeOnClient(mc -> slider(mc.gui.screen(), label).getMessage().getString());
	}

	/** スライダーの帯の、左から fraction の位置（ウィンドウの座標）。 */
	private static double[] onSlider(ClientGameTestContext context, String label, double fraction) {
		return context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			AbstractWidget w = slider(screen, label);
			double x = w.getX() + 1 + fraction * (w.getWidth() - 2);
			double y = w.getY() + w.getHeight() - 4;
			mc.setLastInputType(InputType.MOUSE);
			check(screen.getChildAt(x, y).orElse(null) == w, "画面に見えていて押せる: " + label);
			return toWindow(mc.getWindow(), x, y);
		});
	}

	private static void pressSlider(ClientGameTestContext context, String label, double fraction) {
		press(context, onSlider(context, label, fraction));
	}

	/** 文字が text の部品の中央を、実際のマウス操作で押す。見えていなければ失敗にする。 */
	private static void click(ClientGameTestContext context, String type, String text) {
		double[] at = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			AbstractWidget w = widgets(screen, type).stream().filter(c -> c.getMessage().getString().equals(text))
					.findFirst().orElseThrow();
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

	/** 撮影のプレビューの枠の中で、rgb ちょうどの画素の数。 */
	private static int previewPixels(ClientGameTestContext context, Path shot, int rgb) {
		int[] frame = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			double scale = mc.getWindow().getGuiScale();
			return new int[] {(int) (field(screen, "frameX") * scale), (int) (field(screen, "frameY") * scale),
					(int) (field(screen, "frameW") * scale), (int) (field(screen, "frameH") * scale)};
		});
		try {
			var image = ImageIO.read(shot.toFile());
			int found = 0;
			for (int y = frame[1]; y < frame[1] + frame[3]; y++) {
				for (int x = frame[0]; x < frame[0] + frame[2]; x++) {
					if ((image.getRGB(x, y) & 0xFFFFFF) == rgb) {
						found++;
					}
				}
			}
			return found;
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static int field(Screen screen, String name) {
		try {
			Field f = TidbitHudConfigScreen.class.getDeclaredField(name);
			f.setAccessible(true);
			return f.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
