package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class TextScaleTest {
	@Test
	void kを百分率にする() {
		// GUI スケール 3: 33%・67%・100%・133%・167%・200%
		int[] expected = {33, 67, 100, 133, 167, 200};
		for (int k = 1; k <= 6; k++) {
			assertEquals(expected[k - 1], TextScale.percentOf(k, 3));
		}
		assertEquals(50, TextScale.percentOf(1, 2));
		assertEquals(25, TextScale.percentOf(1, 4));
	}

	@Test
	void 標準はGUIスケールがいくつでも等倍でくっきり() {
		for (int gs = 1; gs <= 8; gs++) {
			assertEquals((float) gs, TextScale.dots(TextScale.NORMAL_PERCENT, gs));
			assertTrue(TextScale.isCrisp(TextScale.NORMAL_PERCENT, gs));
		}
	}

	@Test
	void 画面に出した百分率からは元のkに戻る() {
		for (int gs = 1; gs <= 8; gs++) {
			for (int k = 1; k <= 3 * gs; k++) {
				assertEquals((float) k, TextScale.dots(TextScale.percentOf(k, gs), gs), "gs=" + gs + " k=" + k);
				assertTrue(TextScale.isCrisp(TextScale.percentOf(k, gs), gs), "gs=" + gs + " k=" + k);
			}
		}
	}

	@Test
	void 中間の値はkが整数にならず_ドットが不揃いになる() {
		// GUI スケール 2: 85% → k = 1.7
		assertEquals(1.7f, TextScale.dots(85, 2), 1e-5f);
		assertFalse(TextScale.isCrisp(85, 2));
		// GUI スケール 3: 85% → 2.55
		assertEquals(2.55f, TextScale.dots(85, 3), 1e-5f);
		assertFalse(TextScale.isCrisp(85, 3));
		// GUI スケール 2 の 50% 刻み以外はくっきりではない
		assertTrue(TextScale.isCrisp(150, 2));
		assertFalse(TextScale.isCrisp(145, 2));
	}

	@Test
	void 整数に近い値は整数に合わせる() {
		// GUI スケール 3 の 33%・67% は k = 1・2（0.99・2.01 ではなくぴったり）
		assertEquals(1f, TextScale.dots(33, 3));
		assertEquals(2f, TextScale.dots(67, 3));
		assertEquals(4f, TextScale.dots(133, 3));
		// 保存した 2 % ずれた値は合わせない
		assertFalse(TextScale.isCrisp(135, 3));
	}

	@Test
	void kは下限より小さくならない() {
		assertEquals(0.25f, TextScale.dots(1, 1));
		assertEquals(0.25f, TextScale.dots(-50, 3));
		assertEquals(0.25f, TextScale.dots(0, 3));
	}

	@Test
	void スライダーの値は5パーセント刻みにくっきりの値を足したもの() {
		List<Integer> steps = TextScale.sliderSteps(2, 100);
		assertEquals(25, steps.get(0));
		assertEquals(300, steps.get(steps.size() - 1));
		assertEquals(56, steps.size());
		for (int p = 25; p <= 300; p += 5) {
			assertTrue(steps.contains(p), "p=" + p);
		}
		// GUI スケール 3 では、33%・67%・133% なども選べる（くっきり）
		List<Integer> three = TextScale.sliderSteps(3, 100);
		for (int p : new int[] {33, 67, 133, 167, 233, 267}) {
			assertTrue(three.contains(p), "p=" + p);
			assertTrue(TextScale.isCrisp(p, 3), "p=" + p);
		}
		assertEquals(56 + 6, three.size());
		// 昇順で重複なし
		for (int i = 1; i < three.size(); i++) {
			assertTrue(three.get(i - 1) < three.get(i));
		}
	}

	@Test
	void いまの値が5パーセント刻みでなくても選べる形で残る() {
		List<Integer> steps = TextScale.sliderSteps(2, 87);
		assertTrue(steps.contains(87));
		assertEquals(steps.indexOf(87), TextScale.nearestIndex(steps, 87));
		assertEquals(steps.indexOf(90), TextScale.nearestIndex(steps, 89));
		assertEquals(0, TextScale.nearestIndex(steps, 1));
		assertEquals(steps.size() - 1, TextScale.nearestIndex(steps, 9999));
		// 範囲外の値も、保存してよい範囲に収めて足す
		assertTrue(TextScale.sliderSteps(2, 9999).contains(TextScale.MAX_PERCENT));
	}

	@Test
	void くっきりの印は5パーセント刻みの中ではGUIスケールの割合だけ() {
		// GUI スケール 2: 50% の倍数、スケール 4: 25% の倍数、スケール 3: 100% の倍数
		int crisp2 = 0;
		int crisp3 = 0;
		for (int p = 25; p <= 300; p += 5) {
			crisp2 += TextScale.isCrisp(p, 2) ? 1 : 0;
			crisp3 += TextScale.isCrisp(p, 3) ? 1 : 0;
		}
		assertEquals(6, crisp2);
		assertEquals(3, crisp3);
	}

	@Test
	void 古い設定の小_標準_大を換算する() {
		assertEquals(67, TextScale.legacyPercent("SMALL"));
		assertEquals(100, TextScale.legacyPercent("NORMAL"));
		assertEquals(133, TextScale.legacyPercent("LARGE"));
		assertEquals(100, TextScale.legacyPercent(null));
		assertEquals(100, TextScale.legacyPercent("HUGE"));
		// GUI スケール 3 では、換算した % が当時と同じ k になる（小 = 2、標準 = 3、大 = 4）
		assertEquals(2f, TextScale.dots(TextScale.legacyPercent("SMALL"), 3));
		assertEquals(3f, TextScale.dots(TextScale.legacyPercent("NORMAL"), 3));
		assertEquals(4f, TextScale.dots(TextScale.legacyPercent("LARGE"), 3));
	}

	@Test
	void 保存する百分率は範囲に収める() {
		assertEquals(1, TextScale.clampPercent(-5));
		assertEquals(100, TextScale.clampPercent(100));
		assertEquals(400, TextScale.clampPercent(9999));
	}

	@Test
	void プリセットの大きさをくっきりの値に寄せる() {
		// すでにくっきりならそのまま
		assertEquals(100, TextScale.snapToCrisp(100, 3, TextScale.SNAP_MAX_SHIFT));
		assertEquals(67, TextScale.snapToCrisp(67, 3, TextScale.SNAP_MAX_SHIFT));
		// GUI スケール 3 の 85% は近く（10% 以内）にくっきりの値が無いのでそのまま
		assertEquals(85, TextScale.snapToCrisp(85, 3, TextScale.SNAP_MAX_SHIFT));
		// GUI スケール 4 の 85% は 75%（k = 3）に、GUI スケール 6 は 83%（k = 5）に、GUI スケール 5 は 80% に
		assertEquals(75, TextScale.snapToCrisp(85, 4, TextScale.SNAP_MAX_SHIFT));
		assertEquals(83, TextScale.snapToCrisp(85, 6, TextScale.SNAP_MAX_SHIFT));
		assertEquals(80, TextScale.snapToCrisp(85, 5, TextScale.SNAP_MAX_SHIFT));
		// 寄せた先がくっきり
		assertTrue(TextScale.isCrisp(TextScale.snapToCrisp(85, 4, TextScale.SNAP_MAX_SHIFT), 4));
		// GUI スケール 2: 75% は 50% と 100% のどちらも遠い（10% 以内に無い）のでそのまま
		assertEquals(75, TextScale.snapToCrisp(75, 2, TextScale.SNAP_MAX_SHIFT));
		assertEquals(50, TextScale.snapToCrisp(55, 2, TextScale.SNAP_MAX_SHIFT));
		// 同じ近さなら小さい方（GUI スケール 2 で 75% は、幅 25 なら 50% と 100% が同じ近さ）
		assertEquals(50, TextScale.snapToCrisp(75, 2, 25));
	}
}
