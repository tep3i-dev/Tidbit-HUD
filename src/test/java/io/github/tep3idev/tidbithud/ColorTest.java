package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

class ColorTest {
	@Test
	void rgbRoundTripsThroughHsv() {
		// 0 と 255 の端を含めて、17 刻みの全部の組み合わせと、半端な値
		for (int r = 0; r <= 255; r += 17) {
			for (int g = 0; g <= 255; g += 17) {
				for (int b = 0; b <= 255; b += 17) {
					int rgb = r << 16 | g << 8 | b;
					assertEquals(rgb, HsvColor.of(rgb, null).rgb(), ColorInput.format(rgb));
				}
			}
		}
		for (int rgb : new int[] {0x000001, 0x010000, 0xFFFFFE, 0x7F8081, 0xE8E8E8, 0xE6C35C, 0x123456}) {
			assertEquals(rgb, HsvColor.of(rgb, null).rgb(), ColorInput.format(rgb));
		}
	}

	@Test
	void primaryColors() {
		assertEquals(new HsvColor(0, 1, 1), HsvColor.of(0xFF0000, null));
		assertEquals(new HsvColor(120, 1, 1), HsvColor.of(0x00FF00, null));
		assertEquals(new HsvColor(240, 1, 1), HsvColor.of(0x0000FF, null));
		assertEquals(0xFF0000, new HsvColor(360, 1, 1).rgb());
		assertEquals(0xFFFFFF, new HsvColor(123, 0, 1).rgb());
		assertEquals(0x000000, new HsvColor(123, 1, 0).rgb());
	}

	@Test
	void sliderValuesStayInRange() {
		HsvColor almostRed = HsvColor.of(0xFF0001, null);
		assertEquals(HsvColor.HUE_MAX, almostRed.hueDegrees());
		assertEquals(100, almostRed.saturationPercent());
		assertEquals(100, almostRed.valuePercent());
	}

	@Test
	void grayAndBlackKeepPreviousKnobs() {
		HsvColor blue = new HsvColor(210, 0.5, 0.8);
		HsvColor gray = HsvColor.of(0x808080, blue);
		assertEquals(210, gray.hueDegrees());
		assertEquals(0, gray.saturationPercent());
		HsvColor black = HsvColor.of(0x000000, blue);
		assertEquals(210, black.hueDegrees());
		assertEquals(50, black.saturationPercent());
		assertEquals(0, black.valuePercent());
		assertEquals(new HsvColor(0, 0, 0), HsvColor.of(0x000000, null));
	}

	@Test
	void changingOneKnobKeepsTheOthers() {
		HsvColor color = HsvColor.of(0xE6C35C, null);
		HsvColor dark = color.withValue(0);
		assertEquals(0x000000, dark.rgb());
		assertEquals(color.hue(), dark.hue());
		assertEquals(color.saturation(), dark.saturation());
		HsvColor gray = color.withSaturation(0);
		assertEquals(color.hueDegrees(), gray.hueDegrees());
		assertEquals(0xE6E6E6, gray.rgb());
	}

	@Test
	void parsesHex() {
		assertEquals(OptionalInt.of(0x1A2B3C), ColorInput.parse("#1A2B3C"));
		assertEquals(OptionalInt.of(0x1A2B3C), ColorInput.parse("1a2b3c"));
		assertEquals(OptionalInt.of(0xABCDEF), ColorInput.parse("  #aBcDeF  "));
		assertEquals(OptionalInt.of(0x000000), ColorInput.parse("#000000"));
		assertEquals(OptionalInt.of(0xFFFFFF), ColorInput.parse("ffffff"));
		assertEquals(OptionalInt.of(0xFF8800), ColorInput.parse("＃ＦＦ８８００"));
		assertEquals(OptionalInt.of(0xAABBCC), ColorInput.parse("　ａａｂｂｃｃ　"));
	}

	@Test
	void rejectsIncompleteOrInvalidHex() {
		for (String text : new String[] {"", "#", "#FFF", "12345", "1234567", "#FF0000FF", "##123456", "12 456",
				"GGGGGG", "0x123456", "-12345", "#１２３４５"}) {
			assertEquals(OptionalInt.empty(), ColorInput.parse(text), text);
		}
	}

	@Test
	void formatsWithSixDigits() {
		assertEquals("#000000", ColorInput.format(0));
		assertEquals("#00000A", ColorInput.format(10));
		assertEquals("#FFFFFF", ColorInput.format(0xFFFFFF));
		assertEquals("#E8E8E8", ColorInput.format(0xFFE8E8E8));
	}
}
