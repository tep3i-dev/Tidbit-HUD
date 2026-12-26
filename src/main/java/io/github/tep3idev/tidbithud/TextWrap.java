package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 文章の折り返し（Minecraft に依らない純粋な関数。幅は呼び出し側が測る）。
 * 折ってよいのは空白と U+200B（幅ゼロの空白。訳文の文節の切れ目に入れる）の位置だけ。
 * 1 語が行の幅より長いときだけ文字で折り、そのときは句読点・閉じ括弧を行頭に、開き括弧を行末に置かない。
 * U+200B は結果から取り除く（フォントに字形が無く、描くと豆腐になるため）。
 */
public final class TextWrap {
	/** 幅ゼロの空白。区切ってよい位置に入れる。 */
	public static final char ZWSP = '\u200b';

	/** これの前では折り返さない文字（句読点・閉じ括弧など）。 */
	private static final String NO_BREAK_BEFORE = "、。，．,.!?！？）」』】〕〉》ー・:;)";
	/** これの後ろでは折り返さない文字（開き括弧）。 */
	private static final String NO_BREAK_AFTER = "（「『【〔〈《(";

	private TextWrap() {
	}

	/** U+200B を取り除く。描く前・幅を測る前に通す。 */
	public static String strip(String text) {
		return text.indexOf(ZWSP) < 0 ? text : text.replace(String.valueOf(ZWSP), "");
	}

	/** 語（折る位置で区切った 1 かたまり）と、その後ろの区切り（空白 1 つか、なし）。 */
	private record Word(String text, boolean spaceAfter) {
	}

	/** width は文字列の表示幅。結果の各行に U+200B は含まれない。\n は段落の区切り。 */
	public static List<String> wrap(String text, ToIntFunction<String> width, int maxWidth) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\n", -1)) {
			wrapParagraph(paragraph, width, maxWidth, lines);
		}
		return lines;
	}

	private static List<Word> words(String paragraph) {
		List<Word> words = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		for (int i = 0; i < paragraph.length(); i++) {
			char c = paragraph.charAt(i);
			if (c == ' ') {
				if (!current.isEmpty()) {
					words.add(new Word(current.toString(), true));
					current.setLength(0);
				} else if (!words.isEmpty()) {
					// 空白が続いたときは 1 つにまとめる
					Word last = words.remove(words.size() - 1);
					words.add(new Word(last.text(), true));
				}
			} else if (c == ZWSP) {
				if (!current.isEmpty()) {
					words.add(new Word(current.toString(), false));
					current.setLength(0);
				}
			} else {
				current.append(c);
			}
		}
		if (!current.isEmpty()) {
			words.add(new Word(current.toString(), false));
		}
		return words;
	}

	private static void wrapParagraph(String paragraph, ToIntFunction<String> width, int maxWidth, List<String> out) {
		StringBuilder line = new StringBuilder();
		boolean pendingSpace = false;
		for (Word word : words(paragraph)) {
			String candidate = line + (pendingSpace ? " " : "") + word.text();
			if (line.isEmpty() || width.applyAsInt(candidate) <= maxWidth) {
				line.setLength(0);
				line.append(candidate);
			} else {
				out.add(line.toString());
				line.setLength(0);
				line.append(word.text());
			}
			// 行に入りきらない 1 語は、文字で折る（最後の端数が次の語のための行になる）
			while (width.applyAsInt(line.toString()) > maxWidth && line.length() > 1) {
				int cut = cutIndex(line.toString(), width, maxWidth);
				out.add(line.substring(0, cut));
				line.delete(0, cut);
			}
			pendingSpace = word.spaceAfter();
		}
		out.add(line.toString());
	}

	/** s の先頭から、幅 maxWidth に収まる最大の長さ（禁則を避けて手前へ戻す。最低 1 文字）。 */
	private static int cutIndex(String s, ToIntFunction<String> width, int maxWidth) {
		int cut = 1;
		while (cut < s.length() && width.applyAsInt(s.substring(0, cut + 1)) <= maxWidth) {
			cut++;
		}
		// 句読点・閉じ括弧が行頭に、開き括弧が行末に来るなら 1 文字ずつ戻す
		while (cut > 1 && cut < s.length()
				&& (NO_BREAK_BEFORE.indexOf(s.charAt(cut)) >= 0 || NO_BREAK_AFTER.indexOf(s.charAt(cut - 1)) >= 0)) {
			cut--;
		}
		return cut;
	}
}
