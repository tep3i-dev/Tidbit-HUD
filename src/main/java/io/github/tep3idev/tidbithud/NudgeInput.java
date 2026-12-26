package io.github.tep3idev.tidbithud;

import java.util.OptionalInt;

/** 微調整の値の直接入力: 打てる文字の判定と、文字列→値の解釈。 */
public final class NudgeInput {
	/** 打てる長さ（-400 が入る）。 */
	public static final int MAX_LENGTH = 4;

	private NudgeInput() {
	}

	/** 値の表示（正の値には + を付ける）。 */
	public static String format(int value) {
		return (value > 0 ? "+" : "") + value;
	}

	/**
	 * 日本語入力の全角の数字と符号を半角に読み替える（ほかの文字はそのまま）。
	 * マイナスのキーはひらがなモードで長音になるので、長音もマイナスとして扱う。
	 */
	public static int toHalfWidth(int codepoint) {
		if (codepoint >= '０' && codepoint <= '９') {
			return codepoint - '０' + '0';
		}
		return switch (codepoint) {
			case '＋' -> '+';
			// 全角ハイフンマイナス・数学のマイナス・長音（全角と半角）
			case 0xFF0D, 0x2212, 0x30FC, 0xFF70 -> '-';
			default -> codepoint;
		};
	}

	/** いまの入力 current の末尾に codepoint を打てるか（数字と、先頭の + / - だけ）。 */
	public static boolean accepts(String current, int codepoint) {
		if (current.length() >= MAX_LENGTH) {
			return false;
		}
		return codepoint >= '0' && codepoint <= '9' || current.isEmpty() && (codepoint == '+' || codepoint == '-');
	}

	/** 入力を値にする（±{@link HudPart#OFFSET_MAX} に丸める）。空や符号だけ・数でないものは空（元の値のまま）。 */
	public static OptionalInt parse(String text) {
		if (text.length() > MAX_LENGTH || !text.matches("[+-]?[0-9]+")) {
			return OptionalInt.empty();
		}
		int value = Integer.parseInt(text);
		return OptionalInt.of(Math.max(-HudPart.OFFSET_MAX, Math.min(HudPart.OFFSET_MAX, value)));
	}
}
