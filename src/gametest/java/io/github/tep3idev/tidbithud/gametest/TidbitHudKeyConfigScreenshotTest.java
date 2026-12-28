package io.github.tep3idev.tidbithud.gametest;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/**
 * 「全体の見た目」の「キー操作」（割り当て・Esc で解除・初期値に戻す・重なりの表示）の確認と撮影（10_xx）。
 * 変えたキーは最後に元へ戻す。
 */
public class TidbitHudKeyConfigScreenshotTest implements FabricClientGameTest {
	private static final String TOGGLE = "key.tidbithud.toggle_hud";
	private static final String OPEN = "key.tidbithud.open_config";

	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		String toggleBefore = bound(context, TOGGLE);
		String openBefore = bound(context, OPEN);
		try {
			bind(context, TOGGLE, "key.keyboard.h");
			bind(context, OPEN, "key.keyboard.j");
			operations(context);
			for (String language : new String[] {"ja_jp", "en_us"}) {
				ShotSupport.language(context, language);
				layouts(context, language.substring(0, 2));
			}
			ShotSupport.language(context, "ja_jp");
		} finally {
			context.setScreen(() -> null);
			bind(context, TOGGLE, toggleBefore);
			bind(context, OPEN, openBefore);
			context.runOnClient(mc -> mc.options.save());
			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(5);
			ShotSupport.restoreGuiScale(context);
			TidbitHudConfig.resetToDefault();
		}
	}

	/** 実際のクリックとキー入力で確かめる（日本語・1920x1080）。 */
	private static void operations(ClientGameTestContext context) {
		boolean hud = TidbitHudConfig.get().enabled;
		open(context);
		// H は F3 + H（デバッグ）と同じだが、初期値どうしは重なりにしない
		check(!conflict(context, 0) && !conflict(context, 1), "初期状態で重なりを出さない");
		check(!resetActive(context, 0) && !resetActive(context, 1), "初期値のときは戻せない");
		shot(context, "10_00_default");

		// 押したクリック自体は割り当てない
		clickKey(context, 0);
		check(bound(context, TOGGLE).equals("key.keyboard.h") && listening(context), "入力待ちになる");
		shot(context, "10_01_listening");
		key(context, InputConstants.KEY_G);
		check(bound(context, TOGGLE).equals("key.keyboard.g") && !listening(context), "G を割り当てる");
		check(savedOptions().contains("key_" + TOGGLE + ":key.keyboard.g"), "options.txt に保存する");
		check(resetActive(context, 0), "初期値と違えば戻せる");

		// 重なっても割り当てる。両方の行に出る
		clickKey(context, 0);
		key(context, InputConstants.KEY_J);
		check(bound(context, TOGGLE).equals("key.keyboard.j"), "重なっても割り当てる");
		check(conflict(context, 0) && conflict(context, 1), "重なりを出す");
		check(TidbitHudConfig.get().enabled == hud && onConfigScreen(context), "割り当てた入力で動かない");
		shot(context, "10_02_conflict");

		// Enter で始める。始めた Enter の押しっぱなしは拾わない（フォーカスは割り当てたボタンに残る）
		key(context, InputConstants.KEY_RETURN);
		check(listening(context) && bound(context, TOGGLE).equals("key.keyboard.j"), "Enter で入力待ち");
		repeat(context, InputConstants.KEY_RETURN);
		check(listening(context) && bound(context, TOGGLE).equals("key.keyboard.j"), "押しっぱなしは拾わない");

		// Esc は割り当てなし。画面は閉じない
		key(context, InputConstants.KEY_ESCAPE);
		check(bound(context, TOGGLE).equals("key.keyboard.unknown") && onConfigScreen(context), "Esc で割り当てなし");
		repeat(context, InputConstants.KEY_ESCAPE);
		check(onConfigScreen(context), "Esc の押しっぱなしで閉じない");
		clickKey(context, 1);
		key(context, InputConstants.KEY_ESCAPE);
		check(bound(context, OPEN).equals("key.keyboard.unknown"), "設定を開くも割り当てなしにできる");
		check(!conflict(context, 0) && !conflict(context, 1), "割り当てなし同士は重なりにしない");
		shot(context, "10_03_unbound");

		// マウスボタン（中・左）
		clickKey(context, 0);
		mouse(context, InputConstants.MOUSE_BUTTON_MIDDLE);
		check(bound(context, TOGGLE).equals("key.mouse.middle") && conflict(context, 0), "中ボタンとブロック選択の重なり");
		clickKey(context, 0);
		mouse(context, InputConstants.MOUSE_BUTTON_LEFT);
		check(bound(context, TOGGLE).equals("key.mouse.left"), "左ボタンも割り当てられる");

		// 初期値に戻す
		clickReset(context, 0);
		clickReset(context, 1);
		check(bound(context, TOGGLE).equals("key.keyboard.h") && bound(context, OPEN).equals("key.keyboard.j"),
				"初期値に戻る");
		check(!resetActive(context, 0) && !resetActive(context, 1), "戻したら押せない");

		// 入力待ちのまま閉じたら、何も割り当てずに解く
		clickKey(context, 0);
		context.setScreen(() -> null);
		open(context);
		check(!listening(context) && bound(context, TOGGLE).equals("key.keyboard.h"), "閉じたら入力待ちを解く");
		key(context, InputConstants.KEY_ESCAPE);
		check(!onConfigScreen(context), "入力待ちでない Esc は閉じる");
		check(TidbitHudConfig.get().enabled == hud, "HUD の表示は変わらない");
	}

	/** 日英で、広い窓と狭い窓を撮る。長いキー名・重なり・割り当てなしを出した状態。 */
	private static void layouts(ClientGameTestContext context, String language) {
		for (int[] size : new int[][] {{1920, 1080, 3}, {854, 480, 2}, {640, 480, 2}}) {
			String name = language + "_" + size[0] + "_gs" + size[2];
			context.getInput().resizeWindow(size[0], size[1]);
			context.waitTicks(5);
			int scale = size[2];
			context.runOnClient(mc -> {
				mc.options.guiScale().set(scale);
				mc.resizeGui();
			});
			context.waitTicks(5);

			bind(context, TOGGLE, "key.keyboard.left.shift");
			bind(context, OPEN, "key.keyboard.unknown");
			open(context);
			shot(context, "10_10_" + name + "_conflict_unbound");
			clickKey(context, 0);
			shot(context, "10_11_" + name + "_listening");
			context.setScreen(() -> null);
			bind(context, TOGGLE, "key.keyboard.h");
			bind(context, OPEN, "key.keyboard.j");
		}
	}

	/** 「全体の見た目」のタブを開いて、一番下の「キー操作」まで送る。 */
	private static void open(ClientGameTestContext context) {
		ShotSupport.openConfigAtTab(context, 1);
		ShotSupport.scrollConfig(context, 100000);
	}

	private static KeyMapping mapping(Minecraft mc, String name) {
		return Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals(name)).findFirst().orElseThrow();
	}

	private static String bound(ClientGameTestContext context, String name) {
		return context.computeOnClient(mc -> mapping(mc, name).saveString());
	}

	private static void bind(ClientGameTestContext context, String name, String key) {
		context.runOnClient(mc -> {
			mapping(mc, name).setKey(InputConstants.getKey(key));
			KeyMapping.resetMapping();
		});
	}

	private static List<AbstractWidget> widgets(Screen screen, String type) {
		return screen.children().stream().filter(c -> c.getClass().getSimpleName().equals(type))
				.map(AbstractWidget.class::cast).toList();
	}

	/** row 番目（0 = 表示切り替え、1 = 設定を開く）の「初期値に戻す」。下のボタンと区別するため、キーのボタンと同じ高さのもの。 */
	private static AbstractWidget reset(Screen screen, int row) {
		AbstractWidget key = widgets(screen, "KeyButton").get(row);
		return widgets(screen, "Choice").stream().filter(w -> w.getY() == key.getY() && w.getX() > key.getX())
				.findFirst().orElseThrow();
	}

	private static boolean resetActive(ClientGameTestContext context, int row) {
		return context.computeOnClient(mc -> reset(mc.gui.screen(), row).active);
	}

	private static boolean conflict(ClientGameTestContext context, int row) {
		return context.computeOnClient(mc -> {
			try {
				AbstractWidget button = widgets(mc.gui.screen(), "KeyButton").get(row);
				Field field = button.getClass().getDeclaredField("conflict");
				field.setAccessible(true);
				return field.getBoolean(button);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static boolean listening(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.gui.screen().isInputCaptured());
	}

	private static boolean onConfigScreen(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.gui.screen() instanceof TidbitHudConfigScreen);
	}

	private static void clickKey(ClientGameTestContext context, int row) {
		click(context, row, false);
	}

	private static void clickReset(ClientGameTestContext context, int row) {
		click(context, row, true);
	}

	/** 行のボタンが見える位置まで送って、実際のマウス操作で押す。 */
	private static void click(ClientGameTestContext context, int row, boolean reset) {
		ShotSupport.scrollConfig(context, 100000);
		double[] at = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			AbstractWidget w = reset ? reset(screen, row) : widgets(screen, "KeyButton").get(row);
			double x = w.getX() + w.getWidth() / 2.0;
			double y = w.getY() + w.getHeight() / 2.0;
			// キー入力のあとは、当たり判定がマウスを使っていない扱いになっている（実際のクリックでは先に切り替わる）
			mc.setLastInputType(InputType.MOUSE);
			check(screen.getChildAt(x, y).orElse(null) == w, "画面に見えていて押せる: " + row);
			var window = mc.getWindow();
			return new double[] {x * window.getScreenWidth() / window.getGuiScaledWidth(),
					y * window.getScreenHeight() / window.getGuiScaledHeight()};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		mouse(context, InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void mouse(ClientGameTestContext context, int button) {
		context.getInput().pressMouse(button);
		context.waitTicks(3);
	}

	private static void key(ClientGameTestContext context, int key) {
		context.getInput().pressKey(key);
		context.waitTicks(3);
	}

	/** 押しっぱなしの繰り返し（ハーネスでは起こせないので、画面に直接渡す）。 */
	private static void repeat(ClientGameTestContext context, int key) {
		context.runOnClient(mc -> mc.gui.screen().keyPressed(new KeyEvent(key, key, 0, true)));
		context.waitTicks(3);
	}

	private static String savedOptions() {
		try {
			return Files.readString(FabricLoader.getInstance().getGameDir().resolve("options.txt"));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void shot(ClientGameTestContext context, String name) {
		// マウスの下の部品が強調されて写らないように、左上の隅へ寄せる
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(3);
		context.takeScreenshot(name);
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
