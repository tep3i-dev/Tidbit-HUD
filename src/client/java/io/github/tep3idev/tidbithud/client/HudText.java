package io.github.tep3idev.tidbithud.client;

import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import io.github.tep3idev.tidbithud.Monochrome;
import io.github.tep3idev.tidbithud.TextWrap;
import io.github.tep3idev.tidbithud.TidbitHud;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig.FontChoice;

/**
 * このmod が描く文字はすべてここを通す。選んだフォント（設定の text.font）を Component の Style に付け、
 * そのフォントのぶんだけ y を下げて描く（PixelMplus 10 は漢字が y より 2 px 上に出るため）。
 * 英数字は、どのフォントでも Minecraft 標準のドット文字（font/*.json の先頭で標準を参照している）。
 */
final class HudText {
	private HudText() {
	}

	/** いま設定で選んでいるフォント。 */
	static FontChoice choice() {
		return TidbitHudConfig.get().text.font;
	}

	/** 行の送り（インクの高さ + 1）。標準は 9、PixelMplus 10 は 11。 */
	static int lineHeight(FontChoice choice) {
		return choice.lineHeight;
	}

	/** 高さ h の枠の中でインクを縦中央に置くときの、描く y（枠の上端からの距離）。 */
	static int centerTop(FontChoice choice, int h) {
		return (h - (choice.lineHeight - 1)) / 2;
	}

	/** フォントを付ける。U+200B（折り返し用の幅ゼロの空白。字形が無く豆腐になる）はここで取り除く。 */
	static Component style(FontChoice choice, Component text) {
		if (text.getString().indexOf(TextWrap.ZWSP) >= 0) {
			text = Component.literal(TextWrap.strip(text.getString())).withStyle(text.getStyle());
		}
		if (choice.fontName == null) {
			return text;
		}
		Identifier id = TidbitHud.id(choice.fontName);
		return text.copy().withStyle(s -> s.withFont(new FontDescription.Resource(id)));
	}

	static Component literal(FontChoice choice, String text) {
		return style(choice, Component.literal(TextWrap.strip(text)));
	}

	static int width(Font font, FontChoice choice, Component text) {
		return font.width(style(choice, text));
	}

	static int width(Font font, FontChoice choice, String text) {
		return font.width(literal(choice, text));
	}

	/**
	 * 文字の縁取り・影。THIN = 画面の 1 px の少し透けた黒の縁（文字の大きさによらず細い）、THICK = フォントの 1 ドットぶんの
	 * 黒い縁（大きさに比例して太い。段 6a までの縁取り）、SHADOW = 右下の影、NONE = なし。
	 */
	enum Shade {
		NONE, SHADOW, THIN, THICK
	}

	/** 細い縁の黒の濃さ（0〜255。文字の色の透明度に掛ける）。 */
	private static final int THIN_EDGE_ALPHA = 0x99;
	/** 太い縁の黒の濃さ。 */
	private static final int THICK_EDGE_ALPHA = 0xC0;

	/** 設定の縁取り・影から、使うものを決める（板の上でも文字だけでも同じ）。 */
	static Shade shade(TidbitHudConfig config) {
		return switch (config.text.edge == null ? TidbitHudConfig.EdgeStyle.THIN : config.text.edge) {
			case THIN -> Shade.THIN;
			case THICK -> Shade.THICK;
			case SHADOW -> Shade.SHADOW;
			case NONE -> Shade.NONE;
		};
	}

	/** HUD の文字の色。設定がモノクロなら輝度の灰色にする（アルファは保つ）。設定画面の文字（Component 版）は通さない。 */
	static int hudColor(int color) {
		return Monochrome.apply(TidbitHudConfig.get().text.mono, color);
	}

	/** (x, y) を行の上端として描く。 */
	static void draw(GuiGraphicsExtractor g, Font font, FontChoice choice, Component text, int x, int y, int color,
			boolean shadow) {
		g.text(font, style(choice, text), x, y + choice.topOffset, color, shadow);
	}

	static void draw(GuiGraphicsExtractor g, Font font, FontChoice choice, String text, int x, int y, int color,
			boolean shadow) {
		g.text(font, literal(choice, text), x, y + choice.topOffset, hudColor(color), shadow);
	}

	static void draw(GuiGraphicsExtractor g, Font font, FontChoice choice, String text, int x, int y, int color,
			Shade shade) {
		color = hudColor(color);
		if (shade == Shade.THIN || shade == Shade.THICK) {
			drawEdged(g, font, literal(choice, text), x, y + choice.topOffset, color, shade == Shade.THIN);
			return;
		}
		draw(g, font, choice, text, x, y, color, shade == Shade.SHADOW);
	}

	/**
	 * 文字の色の透明度に合わせて、黒い縁をつけて描く。上下左右・斜めの 8 方向にずらした黒を先に描く。
	 * 太い縁のずらしは描く座標の 1（フォントの 1 ドット）、細い縁は画面の 1 画素（いまの倍率で割った値）。
	 */
	private static void drawEdged(GuiGraphicsExtractor g, Font font, Component styled, int x, int y, int color,
			boolean thin) {
		int alpha = color >>> 24;
		if (alpha == 0) {
			alpha = 255;
		}
		int edge = (alpha * (thin ? THIN_EDGE_ALPHA : THICK_EDGE_ALPHA) / 255) << 24;
		// 1 画素 = 描く座標の 1 / (GUI スケール × いまの倍率)
		float step = thin ? 1f / (HudRenderer.guiScale() * Math.max(0.01f, g.pose().m00())) : 1f;
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (dx == 0 && dy == 0) {
					continue;
				}
				g.pose().pushMatrix();
				g.pose().translate(dx * step, dy * step);
				g.text(font, styled, x, y, edge, false);
				g.pose().popMatrix();
			}
		}
		g.text(font, styled, x, y, color, false);
	}

	/**
	 * 幅 maxWidth で折り返す。折るのは空白と U+200B（訳文の文節の切れ目）の位置だけで、
	 * 1 語が行より長いときだけ文字で折る（そのときの禁則は {@link TextWrap}）。
	 */
	static List<FormattedCharSequence> wrap(Font font, FontChoice choice, Component text, int maxWidth) {
		List<FormattedCharSequence> lines = new java.util.ArrayList<>();
		for (String line : TextWrap.wrap(text.getString(), s -> width(font, choice, s), maxWidth)) {
			lines.add(literal(choice, line).getVisualOrderText());
		}
		return lines;
	}

	/** 折り返した行を、行の送りどおりに上から描く。 */
	static void drawLines(GuiGraphicsExtractor g, Font font, FontChoice choice, List<FormattedCharSequence> lines,
			int x, int y, int color, boolean shadow) {
		for (FormattedCharSequence line : lines) {
			g.text(font, line, x, y + choice.topOffset, color, shadow);
			y += choice.lineHeight;
		}
	}
}
