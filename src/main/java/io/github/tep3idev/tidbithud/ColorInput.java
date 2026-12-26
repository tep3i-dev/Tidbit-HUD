package io.github.tep3idev.tidbithud;

import java.util.Locale;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/** 文字の色の 16 進の入力（#RRGGBB）の表示と解釈。 */
public final class ColorInput {
	private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{6})");

	private ColorInput() {
	}

	/** RGB（0xRRGGBB）の表示（大文字）。 */
	public static String format(int rgb) {
		return String.format(Locale.ROOT, "#%06X", LookRanges.rgb(rgb));
	}

	/**
	 * 入力を RGB にする。# はあってもなくてもよく、全角・大文字小文字・前後の空白を受ける。
	 * 6 桁の 16 進でなければ空（元の色のまま）。
	 */
	public static OptionalInt parse(String text) {
		StringBuilder half = new StringBuilder(text.length());
		text.codePoints().forEach(c -> half.appendCodePoint(toHalfWidth(c)));
		var match = HEX.matcher(half.toString().strip());
		return match.matches() ? OptionalInt.of(Integer.parseInt(match.group(1), 16)) : OptionalInt.empty();
	}

	/** 全角の英数字・記号と全角の空白を半角にする。 */
	private static int toHalfWidth(int codepoint) {
		if (codepoint >= '！' && codepoint <= '～') {
			return codepoint - '！' + '!';
		}
		return codepoint == '　' ? ' ' : codepoint;
	}
}
