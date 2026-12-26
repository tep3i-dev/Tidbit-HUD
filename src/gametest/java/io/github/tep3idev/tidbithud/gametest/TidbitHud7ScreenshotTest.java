package io.github.tep3idev.tidbithud.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

import io.github.tep3idev.tidbithud.CompassDesign;
import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.NeedleStyle;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.client.HudPreset;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig;
import io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen;

/**
 * 時計の既定・モノクロ・微調整・パーツの選択・FPS の小数・コンパスの自動撮影（./gradlew runClientGameTest）。
 * 7_1x モノクロ / 7_2x 微調整 / 7_3x プレビュー内の選択枠 / 7_4x FPS の小数 / 7_5x コンパス。
 * PNG は build/run/clientGameTest/screenshots/ に出る。
 */
public class TidbitHud7ScreenshotTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ShotSupport.prepare(context);
		TidbitHudConfig.resetToDefault();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("tp @a 300 -60 300 180 -25");
			context.waitTicks(40);
			TidbitHudConfig config = TidbitHudConfig.get();
			config.enabled = true;
			font(context, config);
			axisColor(context, config);
			mono(context, world, config);
			nudge(context, config);
			select(context, config);
			fpsDecimal(context, config);
			compass(context, world, config);
			needleLabel(context, world, config);
			needleStyles(context, world, config);
		}
		TidbitHudConfig.resetToDefault();
	}

	/** フォント k8x12: 日本語の HUD（バイオーム・時刻）と、見た目のタブ（設定画面の文字も変わる）。 */
	private static void font(ClientGameTestContext context, TidbitHudConfig config) {
		config.text.font = TidbitHudConfig.FontChoice.K8X12;
		HudPreset.FIELD.apply(config, ShotSupport.GUI_SCALE);
		// 左上にバイオーム、右上に方角・座標・時刻のカードも重ねる
		config.parts.add(HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.TEXT, 133));
		config.parts.add(HudPart.of(PartKind.GROUP, HudAnchor.TOP_RIGHT, PartLook.CARD, 100)
				.withItems(PartKind.FACING, PartKind.COORDS, PartKind.TIME));
		context.waitTicks(4);
		java.nio.file.Path path = context.takeScreenshot("7_05_font_k8x12");
		ShotSupport.crop(path, 0, 0, 900, 400, 2, "_tl");
		ShotSupport.openConfigAtTab(context, 1);
		context.takeScreenshot("7_06_font_k8x12_look");
		context.setScreen(() -> null);
		config.text.font = TidbitHudConfig.FontChoice.PMPLUS10;
	}

	/** 座標のパーツの「XYZ の色」: 色分け / 文字の色のまま（文字の色は黄）と、その設定の列。 */
	private static void axisColor(ClientGameTestContext context, TidbitHudConfig config) {
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		int color = config.text.color;
		config.text.color = 0xE6C35C;
		HudPart coords = config.parts.stream().filter(p -> p.kind == PartKind.COORDS).findFirst().orElseThrow();
		for (String value : new String[] {HudPart.ON, HudPart.OFF}) {
			coords.options.put(HudPart.OPT_AXIS_COLOR, value);
			context.waitTicks(4);
			java.nio.file.Path path = context.takeScreenshot("7_07_axes_" + (coords.axisColor() ? "color" : "plain"));
			ShotSupport.crop(path, 0, 0, 900, 400, 2, "_tl");
		}
		ShotSupport.setScreenState("selected", coords);
		ShotSupport.openConfigAtTab(context, 0);
		context.takeScreenshot("7_08_coords_config");
		context.setScreen(() -> null);
		ShotSupport.setScreenState("selected", null);
		config.text.color = color;
	}

	private static void mono(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		for (boolean mono : new boolean[] {false, true}) {
			config.text.mono = mono;
			context.waitTicks(4);
			java.nio.file.Path path = context.takeScreenshot("7_10_build_" + (mono ? "mono" : "color"));
			ShotSupport.crop(path, 0, 0, 900, 400, 2, "_tl");
		}
		HudPreset.COMPASS.apply(config, ShotSupport.GUI_SCALE);
		context.waitTicks(4);
		java.nio.file.Path path = context.takeScreenshot("7_11_compass_mono");
		ShotSupport.crop(path, -1, 0, 1920, 250, 1, "_top");
		// 範囲の広がり: 「敵が湧く」のバッジ・アイコン・コンパス（夜に撮る）
		world.getServer().runCommand("time set midnight");
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		config.parts.addAll(HudPreset.COMPASS.parts(config).subList(0, 1));
		config.parts.addAll(HudPreset.STREAM.parts(config).subList(1, 2));
		for (boolean mono : new boolean[] {false, true}) {
			config.text.mono = mono;
			context.waitTicks(6);
			java.nio.file.Path wide = context.takeScreenshot("7_14_wide_" + (mono ? "mono" : "color"));
			ShotSupport.crop(wide, 0, 0, 1920, 300, 1, "_top");
		}
		world.getServer().runCommand("time set day");
		// 設定画面（見た目のタブ。プレビューにも効く）
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		ShotSupport.openConfigAtTab(context, 1);
		context.takeScreenshot("7_12_look_mono");
		context.setScreen(() -> null);
		ShotSupport.openConfigAtTab(context, 0);
		context.takeScreenshot("7_13_parts_mono_preview");
		context.setScreen(() -> null);
		config.text.mono = false;
	}

	/** 微調整の行: プレビューの下（1920、854 の GUI スケール 1・2）と、プレビューの無い幅（640・GUI スケール 2）の編集の列。 */
	private static void nudge(ClientGameTestContext context, TidbitHudConfig config) {
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		config.parts.get(0).dx = 24;
		config.parts.get(0).dy = -126;
		ShotSupport.openConfigAtTab(context, 0);
		java.nio.file.Path path = context.takeScreenshot("7_20_nudge_1920");
		ShotSupport.crop(path, 1300, 480, 600, 180, 2, "_zoom");
		context.setScreen(() -> null);
		for (int[] size : new int[][] {{854, 1}, {854, 2}, {640, 2}}) {
			int windowW = size[0];
			int scale = size[1];
			String name = windowW + "_gs" + scale;
			context.getInput().resizeWindow(windowW, 480);
			context.waitTicks(5);
			int gs = scale;
			context.runOnClient(mc -> {
				mc.options.guiScale().set(gs);
				mc.resizeGui();
			});
			context.waitTicks(5);
			ShotSupport.openConfigAtTab(context, 0);
			if (windowW == 854) {
				// 一覧と編集が縦に積まれる幅（GUI スケール 2）でも、スクロールせずにプレビューの下に見えている
				check(context.computeOnClient(mc -> {
					AbstractWidget w = widgets(mc.gui.screen(), "NudgeValue").get(1);
					return w.getX() > mc.getWindow().getGuiScaledWidth() / 2
							&& w.getY() + w.getHeight() < mc.getWindow().getGuiScaledHeight() - 28;
				}), "微調整がプレビューの下に出る: " + name);
			} else {
				// 編集の列を、微調整が見える位置までスクロールする
				int y = context.computeOnClient(mc -> widgets(mc.gui.screen(), "NudgeValue").get(0).getY());
				ShotSupport.scrollConfigColumn(context, 0, y - 90);
			}
			context.takeScreenshot("7_21_nudge_" + name);
			// 打っている途中の見た目
			click(context, "NudgeValue", null, 0);
			context.getInput().typeChars("-400");
			context.waitTicks(3);
			context.takeScreenshot("7_22_nudge_typing_" + name);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);
			context.setScreen(() -> null);
		}
		compactColumns(context, config);
		context.getInput().resizeWindow(1920, 1080);
		context.waitTicks(5);
		ShotSupport.restoreGuiScale(context);
		nudgeInput(context, config);
	}

	/** やや狭い幅（854x480・GUI スケール 2）: タブを上に移し、一覧と編集を左右に並べる。日本語と英語で撮る。 */
	private static void compactColumns(ClientGameTestContext context, TidbitHudConfig config) {
		config.parts = HudParts.cards();
		// 一覧の要約がいちばん長くなる組み合わせ（置き場所の名前が長い・大きさ 3 桁・微調整あり）を並べる
		config.parts.get(0).anchor = HudAnchor.BOTTOM_RIGHT;
		config.parts.get(0).dx = -4;
		config.parts.get(1).dx = 24;
		config.parts.get(2).anchor = HudAnchor.HOTBAR;
		config.parts.get(2).dy = -4;
		config.parts.get(2).sizePercent = 200;
		ShotSupport.setScreenState("selected", null);
		for (String language : new String[] {"en_us", "ja_jp"}) {
			context.runOnClient(mc -> {
				mc.options.languageCode = language;
				mc.getLanguageManager().setSelected(language);
			});
			context.runOnClient(net.minecraft.client.Minecraft::reloadResourcePacks);
			// 読み直しのロゴが消えるまで待つ
			context.waitTicks(100);
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(5);
			context.runOnClient(mc -> {
				mc.options.guiScale().set(2);
				mc.resizeGui();
			});
			context.waitTicks(5);
			for (int tab = 0; tab < 3; tab++) {
				ShotSupport.openConfigAtTab(context, tab);
				if (tab == 0) {
					check(context.computeOnClient(mc -> {
						AbstractWidget row = widgets(mc.gui.screen(), "PartRow").get(0);
						AbstractWidget cell = widgets(mc.gui.screen(), "GridCell").get(0);
						return row.getX() + row.getWidth() < cell.getX();
					}), "一覧の横に編集が並ぶ: " + language);
				}
				context.takeScreenshot("7_25_compact_" + language + "_tab" + tab);
				context.setScreen(() -> null);
			}
		}
	}

	/** 値の直接入力と「0 に戻す」を、実際のクリックとキー入力で確かめる。 */
	private static void nudgeInput(ClientGameTestContext context, TidbitHudConfig config) {
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		HudPart first = config.parts.get(0);
		HudPart second = config.parts.get(1);
		first.dx = 24;
		first.dy = -126;
		int secondDx = second.dx;
		ShotSupport.setScreenState("selected", null);
		ShotSupport.openConfigAtTab(context, 0);

		// Enter で確定
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("-37");
		context.waitTicks(3);
		check(first.dx == 24, "打っている途中は保存しない");
		java.nio.file.Path typing = context.takeScreenshot("7_23_nudge_typing_1920");
		ShotSupport.crop(typing, 1300, 480, 600, 180, 2, "_zoom");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(first.dx == -37, "Enter で dx が変わる: " + first.dx);

		// Esc は取り消すだけ
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("5");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(first.dx == -37, "Esc で変わらない: " + first.dx);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof TidbitHudConfigScreen), "Esc で画面は閉じない");

		// 入力中に ＋
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("+101");
		context.waitTicks(3);
		click(context, "Choice", "\uFF0B", 0);
		check(first.dx == 103, "入力中の＋は入力値 +2: " + first.dx);

		// 範囲外は丸める・符号だけは元のまま
		click(context, "NudgeValue", null, 1);
		context.getInput().typeChars("-999");
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(3);
		check(first.dy == -HudPart.OFFSET_MAX, "Tab で確定して丸める: " + first.dy);
		click(context, "NudgeValue", null, 1);
		context.getInput().typeChars("+");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(first.dy == -HudPart.OFFSET_MAX, "符号だけは元のまま: " + first.dy);

		// 全角の数字と符号（日本語入力がひらがなモードのとき）は半角に読み替える
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("ー２４");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(first.dx == -24, "全角の入力で dx が変わる: " + first.dx);

		// 0 に戻す（入力中に押す）
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("8");
		context.waitTicks(3);
		click(context, "Choice", "0 に戻す", 0);
		check(first.dx == 0 && first.dy == 0, "0 に戻すで両方 0: " + first.dx + ", " + first.dy);
		context.takeScreenshot("7_24_nudge_reset_1920");

		// 入力中に別のパーツの行を押しても、元のパーツに書かれる
		click(context, "NudgeValue", null, 0);
		context.getInput().typeChars("12");
		context.waitTicks(3);
		click(context, "PartRow", null, 1);
		check(first.dx == 12, "元のパーツに書かれる: " + first.dx);
		check(second.dx == secondDx, "別のパーツは変わらない: " + second.dx);
		context.setScreen(() -> null);
		ShotSupport.setScreenState("selected", null);
	}

	/** FPS の小数: HUD（左が整数、右が小数）と、編集の列の切り替え。 */
	private static void fpsDecimal(ClientGameTestContext context, TidbitHudConfig config) {
		HudPart whole = HudPart.of(PartKind.FPS, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		HudPart decimal = HudPart.of(PartKind.FPS, HudAnchor.TOP, PartLook.CARD, 100)
				.with(HudPart.OPT_FPS_DECIMAL, HudPart.ON);
		config.parts = new ArrayList<>(List.of(whole, decimal));
		// 計測の値が出るまで（約 1 秒）待つ
		context.waitTicks(60);
		java.nio.file.Path path = context.takeScreenshot("7_40_fps_decimal");
		ShotSupport.crop(path, 0, 0, 1920, 120, 1, "_top");
		ShotSupport.setScreenState("selected", decimal);
		ShotSupport.openConfigAtTab(context, 0);
		context.takeScreenshot("7_41_fps_decimal_config");
		context.setScreen(() -> null);
		ShotSupport.setScreenState("selected", null);
	}

	/** 形を作り直したデザイン（シンプル以外）。 */
	private static final List<CompassDesign> REDESIGNED = List.of(CompassDesign.TICKS, CompassDesign.LINE,
			CompassDesign.NEEDLE);

	/**
	 * コンパス: 4 デザイン x 向き（30 度・0 度）、ほかの向き、英語と XZ の表記、ほかのフォント、縁取りとモノクロ、明るい空、
	 * GUI スケール 2、設定画面の 4 択（日英）。撮影は上の中央を切り出した _top。
	 */
	private static void compass(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		// 地面を背にして（下向き）、GUI スケール 3
		for (int bearing : new int[] {30, 0}) {
			face(context, world, bearing, 45);
			for (CompassDesign design : CompassDesign.values()) {
				compassShot(context, config, design, CompassNotation.JAPANESE, "7_50_" + design.id() + "_" + bearing);
			}
		}
		for (int bearing : new int[] {45, 137, 247}) {
			face(context, world, bearing, 45);
			for (CompassDesign design : CompassDesign.values()) {
				compassShot(context, config, design, CompassNotation.JAPANESE, "7_51_" + design.id() + "_" + bearing);
			}
		}
		face(context, world, 30, 45);
		for (CompassNotation notation : new CompassNotation[] {CompassNotation.ENGLISH, CompassNotation.XZ}) {
			for (CompassDesign design : REDESIGNED) {
				compassShot(context, config, design, notation,
						"7_52_" + design.id() + "_" + notation.name().toLowerCase(Locale.ROOT));
			}
		}
		for (TidbitHudConfig.FontChoice font : new TidbitHudConfig.FontChoice[] {TidbitHudConfig.FontChoice.K8X12,
				TidbitHudConfig.FontChoice.MINECRAFT}) {
			config.text.font = font;
			for (CompassDesign design : REDESIGNED) {
				compassShot(context, config, design, CompassNotation.JAPANESE,
						"7_53_" + design.id() + "_" + font.name().toLowerCase(Locale.ROOT));
			}
		}
		config.text.font = TidbitHudConfig.FontChoice.PMPLUS10;
		// 縁取りの設定（太い・影・なし）とモノクロ
		for (TidbitHudConfig.EdgeStyle edge : new TidbitHudConfig.EdgeStyle[] {TidbitHudConfig.EdgeStyle.THICK,
				TidbitHudConfig.EdgeStyle.SHADOW, TidbitHudConfig.EdgeStyle.NONE}) {
			config.text.edge = edge;
			for (CompassDesign design : REDESIGNED) {
				compassShot(context, config, design, CompassNotation.JAPANESE,
						"7_57_" + design.id() + "_" + edge.name().toLowerCase(Locale.ROOT));
			}
		}
		config.text.edge = TidbitHudConfig.EdgeStyle.THIN;
		config.text.mono = true;
		for (CompassDesign design : REDESIGNED) {
			compassShot(context, config, design, CompassNotation.JAPANESE, "7_57_" + design.id() + "_mono");
		}
		config.text.mono = false;
		face(context, world, 30, -45);
		for (CompassDesign design : CompassDesign.values()) {
			compassShot(context, config, design, CompassNotation.JAPANESE, "7_54_" + design.id() + "_sky");
		}
		context.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		context.waitTicks(5);
		face(context, world, 30, 45);
		for (CompassDesign design : CompassDesign.values()) {
			compassShot(context, config, design, CompassNotation.JAPANESE, "7_55_" + design.id() + "_gs2");
		}
		ShotSupport.restoreGuiScale(context);

		// プレビューに目盛りを出して、設定画面を日英で撮る: コンパス（4 択）・座標（XYZ の色）・全体の見た目
		config.parts = new ArrayList<>(List.of(HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100)
				.with(HudPart.OPT_DESIGN, CompassDesign.TICKS.name()),
				HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.CARD, 100)));
		for (String language : new String[] {"en_us", "ja_jp"}) {
			context.runOnClient(mc -> {
				mc.options.languageCode = language;
				mc.getLanguageManager().setSelected(language);
				mc.reloadResourcePacks();
			});
			// 読み直しのロゴが消えるまで待つ
			context.waitTicks(100);
			ShotSupport.setScreenState("selected", config.parts.get(0));
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("7_56_compass_config_" + language);
			context.setScreen(() -> null);
			ShotSupport.setScreenState("selected", config.parts.get(1));
			ShotSupport.openConfigAtTab(context, 0);
			context.takeScreenshot("7_58_coords_config_" + language);
			context.setScreen(() -> null);
			ShotSupport.openConfigAtTab(context, 1);
			context.takeScreenshot("7_59_look_" + language);
			context.setScreen(() -> null);
			ShotSupport.setScreenState("selected", null);
		}
	}

	/** 方位磁針のパーツを 1 つ。 */
	private static HudPart needlePart(HudAnchor anchor) {
		return HudPart.of(PartKind.COMPASS, anchor, PartLook.CARD, 100)
				.with(HudPart.OPT_DESIGN, CompassDesign.NEEDLE.name());
	}

	/** 方位磁針の方角の文字: なし（左・中央・右の置き場所）と、設定画面の「なし」を押す操作（日英）。 */
	private static void needleLabel(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		face(context, world, 30, 45);
		config.parts = new ArrayList<>();
		for (HudAnchor anchor : List.of(HudAnchor.TOP_LEFT, HudAnchor.TOP, HudAnchor.TOP_RIGHT)) {
			config.parts.add(needlePart(anchor).with(HudPart.OPT_HEADING_LABEL, HudPart.OFF));
		}
		context.waitTicks(3);
		java.nio.file.Path path = context.takeScreenshot("7_60_needle_nolabel");
		ShotSupport.crop(path, 0, 0, 1920, 110, 1, "_top");

		HudPart part = needlePart(HudAnchor.TOP);
		for (String language : new String[] {"en_us", "ja_jp"}) {
			context.runOnClient(mc -> {
				mc.options.languageCode = language;
				mc.getLanguageManager().setSelected(language);
				mc.reloadResourcePacks();
			});
			context.waitTicks(100);
			config.parts = new ArrayList<>(List.of(part));
			part.options.put(HudPart.OPT_HEADING_LABEL, HudPart.ON);
			part.options.put(HudPart.OPT_DESIGN, CompassDesign.NEEDLE.name());
			ShotSupport.setScreenState("selected", part);
			ShotSupport.openConfigAtTab(context, 0);
			ShotSupport.scrollConfigColumn(context, 1, 10000);
			context.takeScreenshot("7_61_needle_config_" + language);
			String off = language.equals("ja_jp") ? "なし" : "Off";
			click(context, "Choice", off, 0);
			check(!part.headingLabel(), "「なし」で方角の文字が消える");
			context.takeScreenshot("7_62_needle_config_off_" + language);
			click(context, "Choice", language.equals("ja_jp") ? "英語" : "English", 0);
			check(part.headingLabel() && part.notation() == CompassNotation.ENGLISH, "表記を選ぶと文字が出る");
			// デザインを切り替えると、方位磁針だけの項目が消える
			click(context, "Choice", language.equals("ja_jp") ? "目盛り" : "Ticks", 0);
			check(part.design() == CompassDesign.TICKS, "デザインが目盛りになる");
			check(context.computeOnClient(mc -> widgets(mc.gui.screen(), "Choice", off).isEmpty()),
					"方位磁針でなければ「なし」は出ない");
			ShotSupport.scrollConfigColumn(context, 1, 10000);
			context.takeScreenshot("7_63_ticks_config_" + language);
			context.setScreen(() -> null);
			ShotSupport.setScreenState("selected", null);
			part.options.put(HudPart.OPT_NOTATION, CompassNotation.JAPANESE.name());
		}
	}

	/**
	 * 方位磁針の見た目 3 種: 向き 0・30・137・247 度（GUI スケール 3・2）、明るい空、モノクロ、縁取りの種類、
	 * 方角なしの左・中央・右の置き場所、大きさの違うパーツを同時に、設定画面の 3 択（日英）と押す操作。
	 */
	private static void needleStyles(ClientGameTestContext context, TestSingleplayerContext world, TidbitHudConfig config) {
		for (int scale : new int[] {3, 2}) {
			context.runOnClient(mc -> {
				mc.options.guiScale().set(scale);
				mc.resizeGui();
			});
			context.waitTicks(5);
			for (int bearing : new int[] {0, 30, 137, 247}) {
				face(context, world, bearing, 45);
				for (NeedleStyle style : NeedleStyle.values()) {
					needleShot(context, config, style, "7_70_" + style.id() + "_" + bearing + "_gs" + scale);
				}
			}
			face(context, world, 30, -45);
			for (NeedleStyle style : NeedleStyle.values()) {
				needleShot(context, config, style, "7_71_" + style.id() + "_sky_gs" + scale);
			}
			face(context, world, 30, 45);
			config.text.mono = true;
			for (NeedleStyle style : NeedleStyle.values()) {
				needleShot(context, config, style, "7_72_" + style.id() + "_mono_gs" + scale);
			}
			config.text.mono = false;
		}
		ShotSupport.restoreGuiScale(context);
		// 暗い所（夜の地面）
		world.getServer().runCommand("time set midnight");
		face(context, world, 30, 45);
		for (NeedleStyle style : NeedleStyle.values()) {
			needleShot(context, config, style, "7_78_" + style.id() + "_night");
		}
		world.getServer().runCommand("time set day");
		face(context, world, 137, 45);
		for (TidbitHudConfig.EdgeStyle edge : new TidbitHudConfig.EdgeStyle[] {TidbitHudConfig.EdgeStyle.THICK,
				TidbitHudConfig.EdgeStyle.SHADOW, TidbitHudConfig.EdgeStyle.NONE}) {
			config.text.edge = edge;
			for (NeedleStyle style : NeedleStyle.values()) {
				needleShot(context, config, style, "7_73_" + style.id() + "_" + edge.name().toLowerCase(Locale.ROOT));
			}
		}
		config.text.edge = TidbitHudConfig.EdgeStyle.THIN;

		// 方角なし: 見た目ごとに左・中央・右の置き場所。あわせて、大きさの違うパーツが同時に出る
		face(context, world, 30, 45);
		for (NeedleStyle style : NeedleStyle.values()) {
			config.parts = new ArrayList<>();
			for (HudAnchor anchor : List.of(HudAnchor.TOP_LEFT, HudAnchor.TOP, HudAnchor.TOP_RIGHT)) {
				config.parts.add(needlePart(anchor).with(HudPart.OPT_NEEDLE_STYLE, style.name())
						.with(HudPart.OPT_HEADING_LABEL, HudPart.OFF));
			}
			context.waitTicks(3);
			java.nio.file.Path path = context.takeScreenshot("7_74_" + style.id() + "_nolabel");
			ShotSupport.crop(path, 0, 0, 1920, 120, 1, "_top");
		}
		config.parts = new ArrayList<>();
		for (NeedleStyle style : NeedleStyle.values()) {
			HudPart big = needlePart(HudAnchor.TOP).with(HudPart.OPT_NEEDLE_STYLE, style.name());
			big.sizePercent = 200;
			config.parts.add(big);
			config.parts.add(needlePart(HudAnchor.TOP_LEFT).with(HudPart.OPT_NEEDLE_STYLE, style.name()));
		}
		context.waitTicks(3);
		ShotSupport.crop(context.takeScreenshot("7_75_needle_sizes"), 0, 0, 1280, 640, 1, "_top");

		HudPart part = needlePart(HudAnchor.TOP);
		for (String language : new String[] {"en_us", "ja_jp"}) {
			context.runOnClient(mc -> {
				mc.options.languageCode = language;
				mc.getLanguageManager().setSelected(language);
				mc.reloadResourcePacks();
			});
			context.waitTicks(100);
			config.parts = new ArrayList<>(List.of(part));
			part.options.put(HudPart.OPT_NEEDLE_STYLE, NeedleStyle.RING.name());
			ShotSupport.setScreenState("selected", part);
			ShotSupport.openConfigAtTab(context, 0);
			ShotSupport.scrollConfigColumn(context, 1, 10000);
			String[] labels = language.equals("ja_jp") ? new String[] {"フラット", "文字盤"} : new String[] {"Flat", "Dial"};
			for (int i = 0; i < labels.length; i++) {
				click(context, "Choice", labels[i], 0);
				check(part.needleStyle() == NeedleStyle.values()[i + 1], "見た目が切り替わる: " + labels[i]);
				context.takeScreenshot("7_76_needle_style_" + NeedleStyle.values()[i + 1].id() + "_" + language);
			}
			// デザインを方位磁針に戻すと、見た目の項目も戻る（スクロールの位置は保つ）
			click(context, "Choice", language.equals("ja_jp") ? "ライン" : "Line", 0);
			check(context.computeOnClient(mc -> widgets(mc.gui.screen(), "Choice", labels[0]).isEmpty()),
					"方位磁針でなければ見た目の項目は出ない");
			click(context, "Choice", language.equals("ja_jp") ? "方位磁針" : "Needle", 0);
			check(context.computeOnClient(mc -> widgets(mc.gui.screen(), "Choice", labels[0]).size() == 1),
					"方位磁針なら見た目の項目が出る");
			context.takeScreenshot("7_77_needle_style_back_" + language);
			context.setScreen(() -> null);
			ShotSupport.setScreenState("selected", null);
		}
	}

	private static void needleShot(ClientGameTestContext context, TidbitHudConfig config, NeedleStyle style, String name) {
		config.parts = new ArrayList<>(List.of(needlePart(HudAnchor.TOP).with(HudPart.OPT_NEEDLE_STYLE, style.name())));
		context.waitTicks(3);
		java.nio.file.Path path = context.takeScreenshot(name);
		ShotSupport.crop(path, -1, 0, 320, 120, 1, "_top");
	}

	/** 北を 0 度とする方位 bearing を向く（pitch は下が正）。 */
	private static void face(ClientGameTestContext context, TestSingleplayerContext world, int bearing, int pitch) {
		world.getServer().runCommand("tp @a 300 -60 300 " + (bearing - 180) + " " + pitch);
		context.waitTicks(10);
	}

	private static void compassShot(ClientGameTestContext context, TidbitHudConfig config, CompassDesign design,
			CompassNotation notation, String name) {
		config.parts = new ArrayList<>(List.of(HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100)
				.with(HudPart.OPT_DESIGN, design.name()).with(HudPart.OPT_NOTATION, notation.name())));
		context.waitTicks(3);
		java.nio.file.Path path = context.takeScreenshot(name);
		ShotSupport.crop(path, -1, 0, 640, 260, 1, "_top");
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	/** 画面の部品のうち、クラス名が type（文字 text を指定すればそれも一致）のものを、置いた順に返す。 */
	private static List<AbstractWidget> widgets(Screen screen, String type, String text) {
		return screen.children().stream().filter(c -> c.getClass().getSimpleName().equals(type))
				.map(AbstractWidget.class::cast)
				.filter(w -> text == null || w.getMessage().getString().equals(text)).toList();
	}

	private static List<AbstractWidget> widgets(Screen screen, String type) {
		return widgets(screen, type, null);
	}

	/** index 番目の部品の中央を、実際のマウス操作で押す。 */
	private static void click(ClientGameTestContext context, String type, String text, int index) {
		double[] at = context.computeOnClient(mc -> {
			AbstractWidget w = widgets(mc.gui.screen(), type, text).get(index);
			com.mojang.blaze3d.platform.Window window = mc.getWindow();
			// 一覧の行は左右にスイッチと ▲▼ があるので、中央なら行そのもの
			return new double[] {(w.getX() + w.getWidth() / 2.0) * window.getScreenWidth() / window.getGuiScaledWidth(),
					(w.getY() + w.getHeight() / 2.0) * window.getScreenHeight() / window.getGuiScaledHeight()};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	/** プレビューの中の選択枠: 座標（左上のカード）・向き・明るさ（上）・何も選ばない。 */
	private static void select(ClientGameTestContext context, TidbitHudConfig config) {
		HudPreset.BUILD.apply(config, ShotSupport.GUI_SCALE);
		for (int i = 0; i < config.parts.size(); i++) {
			ShotSupport.setScreenState("selected", config.parts.get(i));
			ShotSupport.openConfigAtTab(context, 0);
			java.nio.file.Path path = context.takeScreenshot("7_30_select_" + i);
			ShotSupport.crop(path, 1300, 100, 600, 380, 2, "_preview");
			context.setScreen(() -> null);
		}
		// 選択を外した状態（行をもう一度押したときと同じ）
		try {
			java.lang.reflect.Field none = io.github.tep3idev.tidbithud.client.TidbitHudConfigScreen.class
					.getDeclaredField("NONE_SELECTED");
			none.setAccessible(true);
			ShotSupport.setScreenState("selected", none.get(null));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		ShotSupport.openConfigAtTab(context, 0);
		java.nio.file.Path path = context.takeScreenshot("7_31_select_none");
		ShotSupport.crop(path, 1300, 100, 600, 380, 2, "_preview");
		context.setScreen(() -> null);
		ShotSupport.setScreenState("selected", null);
	}
}
