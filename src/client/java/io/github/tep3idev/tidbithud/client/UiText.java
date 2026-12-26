package io.github.tep3idev.tidbithud.client;

import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * 設定画面の文字。GUI スケールが 2 以上のときは、HUD の標準の大きさより一回り小さく（フォントの 1 ドット = 画面の
 * (GUI スケール - 1) 画素。GUI スケール 3 なら 2 画素 = 2/3 倍）描く。ドットは整数画素のままなのでにじまない。
 * 幅・行の送り・折り返しは、小さくしたあとの大きさ（GUI 座標）で数える。
 */
final class UiText {
	private UiText() {
	}

	/** フォントの 1 ドットが画面の何画素か。 */
	static int dots() {
		int g = HudRenderer.guiScale();
		return g >= 2 ? g - 1 : 1;
	}

	/** GUI 座標に掛ける倍率（dots / GUI スケール）。 */
	static float factor() {
		return dots() / (float) HudRenderer.guiScale();
	}

	/** 行の送り（GUI の px）。小さくした行の高さに 1 px の余白を足す。 */
	static int lineHeight() {
		return (int) Math.ceil(HudText.choice().lineHeight * factor()) + 1;
	}

	/** 文字のインクの高さ（GUI の px。標準のフォントは 7 ほど）。 */
	static int inkHeight() {
		return Math.round((HudText.choice().lineHeight - 1) * factor());
	}

	/** 高さ h の枠の中でインクを縦中央に置くときの、描く y（枠の上端からの距離）。 */
	static int centerTop(int h) {
		return (h - inkHeight()) / 2;
	}

	static int width(Font font, Component text) {
		return (int) Math.ceil(HudText.width(font, HudText.choice(), text) * factor());
	}

	/** 幅 maxWidth（GUI の px）に収まらない文字は、末尾を「…」にして切る。 */
	static Component ellipsize(Font font, String text, int maxWidth) {
		Component full = Component.literal(text);
		if (width(font, full) <= maxWidth) {
			return full;
		}
		int end = text.length();
		while (end > 0) {
			end = text.offsetByCodePoints(end, -1);
			Component cut = Component.literal(text.substring(0, end) + "\u2026");
			if (width(font, cut) <= maxWidth) {
				return cut;
			}
		}
		return Component.literal("\u2026");
	}

	/** (x, y) を行の上端として描く。 */
	static void draw(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color, boolean shadow) {
		float f = factor();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(f, f);
		HudText.draw(g, font, HudText.choice(), text, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	/** 幅 maxWidth（GUI の px）で折り返す。 */
	static List<FormattedCharSequence> wrap(Font font, Component text, int maxWidth) {
		return HudText.wrap(font, HudText.choice(), text, (int) (maxWidth / factor()));
	}

	/** 折り返した行を上から描く。 */
	static void drawLines(GuiGraphicsExtractor g, Font font, List<FormattedCharSequence> lines, int x, int y, int color) {
		float f = factor();
		int lineY = y;
		for (FormattedCharSequence line : lines) {
			g.pose().pushMatrix();
			g.pose().translate(x, lineY);
			g.pose().scale(f, f);
			g.text(font, line, 0, HudText.choice().topOffset, color, false);
			g.pose().popMatrix();
			lineY += lineHeight();
		}
	}
}
