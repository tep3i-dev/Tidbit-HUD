package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MonochromeTest {
	@Test
	void 白と黒と灰色は変わらない() {
		assertEquals(0xFFFFFFFF, Monochrome.gray(0xFFFFFFFF));
		assertEquals(0xFF000000, Monochrome.gray(0xFF000000));
		assertEquals(0xFF808080, Monochrome.gray(0xFF808080));
	}

	@Test
	void 色は輝度の灰色になる() {
		// 赤 255 → 0.299 * 255 = 76.2 → 76 (0x4C)、緑 → 149.7 → 150 (0x96)、青 → 29.07 → 29 (0x1D)
		assertEquals(0xFF4C4C4C, Monochrome.gray(0xFFFF0000));
		assertEquals(0xFF969696, Monochrome.gray(0xFF00FF00));
		assertEquals(0xFF1D1D1D, Monochrome.gray(0xFF0000FF));
	}

	@Test
	void アルファは保つ() {
		assertEquals(0x804C4C4C, Monochrome.gray(0x80FF0000));
		assertEquals(0x00969696, Monochrome.gray(0x0000FF00));
	}

	@Test
	void 二度かけても同じ() {
		int once = Monochrome.gray(0xFFE6C35C);
		assertEquals(once, Monochrome.gray(once));
	}

	@Test
	void オフのときは変えない() {
		assertEquals(0xFFE57373, Monochrome.apply(false, 0xFFE57373));
		assertEquals(Monochrome.gray(0xFFE57373), Monochrome.apply(true, 0xFFE57373));
	}
}
