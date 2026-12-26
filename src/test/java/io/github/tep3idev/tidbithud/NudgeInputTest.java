package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

class NudgeInputTest {
	@Test
	void parsesSignedAndOddValues() {
		assertEquals(OptionalInt.of(24), NudgeInput.parse("+24"));
		assertEquals(OptionalInt.of(24), NudgeInput.parse("24"));
		assertEquals(OptionalInt.of(-7), NudgeInput.parse("-7"));
		assertEquals(OptionalInt.of(0), NudgeInput.parse("-0"));
	}

	@Test
	void emptyOrSignOnlyKeepsTheOldValue() {
		assertEquals(OptionalInt.empty(), NudgeInput.parse(""));
		assertEquals(OptionalInt.empty(), NudgeInput.parse("+"));
		assertEquals(OptionalInt.empty(), NudgeInput.parse("-"));
		assertEquals(OptionalInt.empty(), NudgeInput.parse("1-"));
	}

	@Test
	void clampsOutOfRange() {
		assertEquals(OptionalInt.of(HudPart.OFFSET_MAX), NudgeInput.parse("9999"));
		assertEquals(OptionalInt.of(-HudPart.OFFSET_MAX), NudgeInput.parse("-999"));
		assertEquals(OptionalInt.of(400), NudgeInput.parse("+400"));
	}

	@Test
	void acceptsOnlyDigitsAndLeadingSign() {
		assertTrue(NudgeInput.accepts("", '-'));
		assertTrue(NudgeInput.accepts("", '+'));
		assertTrue(NudgeInput.accepts("-40", '0'));
		assertFalse(NudgeInput.accepts("1", '-'));
		assertFalse(NudgeInput.accepts("", 'a'));
		assertFalse(NudgeInput.accepts("", '.'));
		assertFalse(NudgeInput.accepts("-400", '1'));
	}

	@Test
	void readsFullWidthAsHalfWidth() {
		assertEquals('0', NudgeInput.toHalfWidth('０'));
		assertEquals('9', NudgeInput.toHalfWidth('９'));
		assertEquals('+', NudgeInput.toHalfWidth('＋'));
		for (int minus : new int[] { 0xFF0D, 0x2212, 0x30FC, 0xFF70 }) {
			assertEquals('-', NudgeInput.toHalfWidth(minus));
		}
		// 半角はそのまま。ほかの全角は読み替えず、打てないまま
		assertEquals('5', NudgeInput.toHalfWidth('5'));
		assertEquals('-', NudgeInput.toHalfWidth('-'));
		assertFalse(NudgeInput.accepts("", NudgeInput.toHalfWidth('あ')));
		assertFalse(NudgeInput.accepts("", NudgeInput.toHalfWidth('．')));
		assertFalse(NudgeInput.accepts("1", NudgeInput.toHalfWidth('ー')));
	}

	@Test
	void formatsWithPlus() {
		assertEquals("+2", NudgeInput.format(2));
		assertEquals("0", NudgeInput.format(0));
		assertEquals("-2", NudgeInput.format(-2));
	}
}
