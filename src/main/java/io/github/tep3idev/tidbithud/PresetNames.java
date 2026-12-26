package io.github.tep3idev.tidbithud;

import java.util.Collection;
import java.util.function.IntFunction;

/** プリセットの表示名（1〜{@link #MAX} 文字、制御文字と § は除く）。 */
public final class PresetNames {
	/** 名前の長さの上限（コードポイント）。 */
	public static final int MAX = 32;

	private PresetNames() {
	}

	/** 使えない文字を除いて長さを切る。何も残らなければ空文字。 */
	public static String clean(String raw) {
		if (raw == null) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		raw.codePoints().filter(PresetNames::allowed).forEach(out::appendCodePoint);
		return cut(out.toString().strip(), MAX);
	}

	private static boolean allowed(int c) {
		if (c == '§' || Character.isISOControl(c)) {
			return false;
		}
		int type = Character.getType(c);
		return type != Character.FORMAT && type != Character.SURROGATE && type != Character.LINE_SEPARATOR
				&& type != Character.PARAGRAPH_SEPARATOR;
	}

	/** 先頭から max 文字（コードポイント）。末尾の空白は除く。 */
	private static String cut(String text, int max) {
		if (text.codePointCount(0, text.length()) <= max) {
			return text;
		}
		return text.substring(0, text.offsetByCodePoints(0, max)).strip();
	}

	/** taken に無い名前にする。同じ名前があれば「名前 (2)」のように番号を付ける。 */
	public static String unique(String name, Collection<String> taken) {
		if (!taken.contains(name)) {
			return name;
		}
		for (int n = 2;; n++) {
			String suffix = " (" + n + ")";
			String candidate = cut(name, MAX - suffix.length()) + suffix;
			if (!taken.contains(candidate)) {
				return candidate;
			}
		}
	}

	/** 既定の名前（「マイプリセット 1」など）の、空いているいちばん小さい番号のもの。 */
	public static String numbered(IntFunction<String> template, Collection<String> taken) {
		for (int n = 1;; n++) {
			String candidate = template.apply(n);
			if (!taken.contains(candidate)) {
				return candidate;
			}
		}
	}
}
