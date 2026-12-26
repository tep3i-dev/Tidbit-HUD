package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;

class TextWrapTest {
	private static final String Z = "\u200b";

	/** 1 文字 = 幅 1 として折る。 */
	private static List<String> wrap(String text, int max) {
		return TextWrap.wrap(text, String::length, max);
	}

	@Test
	void 空白で折る() {
		assertEquals(List.of("aaa bbb", "ccc"), wrap("aaa bbb ccc", 7));
		assertEquals(List.of("aaa", "bbb", "ccc"), wrap("aaa bbb ccc", 5));
	}

	@Test
	void 収まるなら折らない() {
		assertEquals(List.of("aaa bbb ccc"), wrap("aaa bbb ccc", 11));
		assertEquals(List.of(""), wrap("", 5));
	}

	@Test
	void ゼロ幅空白の位置で折り_結果には残らない() {
		List<String> lines = wrap("いまいる" + Z + "場所。" + Z + "ネザーでは" + Z + "位置も", 8);
		assertEquals(List.of("いまいる場所。", "ネザーでは位置も"), lines);
		for (String line : lines) {
			assertFalse(line.contains(Z));
		}
		// 区切りの外では折らない（"ネザーでは" の途中では切れない）
		assertEquals(List.of("いまいる", "場所。", "ネザーでは", "位置も"), wrap("いまいる" + Z + "場所。" + Z + "ネザーでは" + Z + "位置も", 5));
	}

	@Test
	void 区切りの無い語は長くても語の途中では折らず_行を超える語だけ文字で折る() {
		assertEquals(List.of("abcdefgh", "ijk"), wrap("abcdefgh ijk", 8));
		assertEquals(List.of("abcd", "efgh", "ijk"), wrap("abcdefghijk", 4));
		// 文字で折ったあとの端数に、次の語がつながる
		assertEquals(List.of("abcdef", "g hi"), wrap("abcdefg hi", 6));
	}

	@Test
	void 区切りが無い日本語は文字で折るが_禁則を守る() {
		// 「。」は行頭に来ない
		assertEquals(List.of("あい", "う。え"), wrap("あいう。え", 3));
		// 「（」は行末に来ない
		assertEquals(List.of("あい", "（うえ"), wrap("あい（うえ", 3));
	}

	@Test
	void 連続する空白は1つにまとめ_行頭の空白は落とす() {
		assertEquals(List.of("aa", "bb"), wrap("aa   bb", 3));
		assertEquals(List.of("aa bb"), wrap("aa   bb", 5));
	}

	@Test
	void 改行は段落の区切り() {
		assertEquals(List.of("aa", "bb cc", ""), wrap("aa\nbb cc\n", 5));
	}

	@Test
	void stripは幅ゼロの空白だけを取り除く() {
		assertEquals("ab c", TextWrap.strip("a" + Z + "b" + Z + " c"));
		assertEquals("abc", TextWrap.strip("abc"));
	}
}
