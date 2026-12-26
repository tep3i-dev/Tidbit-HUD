package io.github.tep3idev.tidbithud.gametest;

import java.lang.reflect.Field;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/** 撮影の共通部品（日本語・1920x1080・GUI スケール 3 にする、設定画面を開く、など）。 */
final class ShotSupport {
	static final int GUI_SCALE = 3;

	private ShotSupport() {
	}

	/** 日本語にしてリソースを読み直し、1920x1080・GUI スケール 3 にする。 */
	static void prepare(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(GUI_SCALE);
			mc.options.languageCode = "ja_jp";
			mc.getLanguageManager().setSelected("ja_jp");
		});
		context.runOnClient(Minecraft::reloadResourcePacks);
		context.waitTicks(40);
		context.getInput().resizeWindow(1920, 1080);
		context.waitTicks(5);
		restoreGuiScale(context);
	}

	/** 言語を切り替えて、読み直しのロゴが消えるまで待つ。 */
	static void language(ClientGameTestContext context, String language) {
		context.runOnClient(mc -> {
			mc.options.languageCode = language;
			mc.getLanguageManager().setSelected(language);
			mc.reloadResourcePacks();
		});
		context.waitTicks(100);
	}

	/** ウィンドウの大きさを変えたあとは、ハーネスが GUI スケールを 2 に戻すので、3 にして反映する。 */
	static void restoreGuiScale(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(GUI_SCALE);
			mc.resizeGui();
		});
		context.waitTicks(5);
	}

	/**
	 * 撮った画像の上の部分（中央 800 x 300）を 2 倍に拡大して、名前に _top をつけた画像にする（コンパスを細かく見るため）。
	 */
	static void cropTop(ClientGameTestContext context, java.nio.file.Path shot) {
		crop(shot, -1, 0, 800, 300, 2, "_top");
	}

	/**
	 * 撮った画像の一部（左上が (x, y)、幅 w・高さ h）を scale 倍に拡大して、名前に suffix をつけた画像にする。
	 * x が負のときは左右の中央に置く。
	 */
	static void crop(java.nio.file.Path shot, int x, int y, int w, int h, int scale, String suffix) {
		try {
			java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(shot.toFile());
			int left = x < 0 ? (image.getWidth() - w) / 2 : x;
			java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(w * scale, h * scale,
					java.awt.image.BufferedImage.TYPE_INT_RGB);
			for (int yy = 0; yy < h * scale; yy++) {
				for (int xx = 0; xx < w * scale; xx++) {
					out.setRGB(xx, yy, image.getRGB(left + xx / scale, y + yy / scale));
				}
			}
			String name = shot.getFileName().toString().replaceAll("\\.png$", "") + suffix + ".png";
			javax.imageio.ImageIO.write(out, "png", shot.resolveSibling(name).toFile());
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
	}

	/** 開いている設定画面の中央の列を、上から pixels の位置までスクロールする（private の scrollTo を反射で呼ぶ）。 */
	static void scrollConfig(ClientGameTestContext context, int pixels) {
		context.runOnClient(mc -> {
			try {
				Object screen = mc.gui.screen();
				java.lang.reflect.Method method = screen.getClass().getDeclaredMethod("scrollTo", int.class);
				method.setAccessible(true);
				method.invoke(screen, pixels);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.waitTicks(3);
	}

	/** 開いている設定画面の指定の列（0 = 左 / 一覧、1 = 右 / 編集）を、上から pixels の位置までスクロールする。 */
	static void scrollConfigColumn(ClientGameTestContext context, int column, int pixels) {
		context.runOnClient(mc -> {
			try {
				Object screen = mc.gui.screen();
				java.lang.reflect.Method method = screen.getClass().getDeclaredMethod("scrollColumn", int.class, int.class);
				method.setAccessible(true);
				method.invoke(screen, column, pixels);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.waitTicks(3);
	}

	/**
	 * 設定画面を、指定したタブで開き直す。タブのボタンのマウス操作は gametest からは効かなかったので、
	 * 「最後に見ていたタブ」（lastTab）を反射で書き換えてから開く（本体のコードは触らない）。
	 */
	static void openConfigAtTab(ClientGameTestContext context, int index) {
		try {
			Field field = TidbitHudConfigScreen.class.getDeclaredField("lastTab");
			field.setAccessible(true);
			Object[] tabs = field.getType().getEnumConstants();
			field.set(null, tabs[index]);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		context.setScreen(() -> new TidbitHudConfigScreen(null));
		context.waitForScreen(TidbitHudConfigScreen.class);
		context.waitTicks(5);
	}

	/** 設定画面の static な状態（選んでいるパーツ・追加の一覧を開いているか）を反射で書き換える（開く前に呼ぶ）。 */
	static void setScreenState(String field, Object value) {
		try {
			Field f = TidbitHudConfigScreen.class.getDeclaredField(field);
			f.setAccessible(true);
			f.set(null, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
