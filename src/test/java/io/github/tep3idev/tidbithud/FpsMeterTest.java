package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.api.Test;

class FpsMeterTest {
	private static final long SECOND = 1_000_000_000L;

	/** start から step ナノ秒おきに count 回フレームを足し、最後の時刻を返す。 */
	private static long frames(FpsMeter meter, long start, long step, int count) {
		long now = start;
		for (int i = 0; i < count; i++) {
			now += step;
			meter.frame(now);
		}
		return now;
	}

	@Test
	void 一秒たつまでは値が無い() {
		FpsMeter meter = new FpsMeter();
		assertEquals(120, meter.fps(120));
		meter.frame(5 * SECOND);
		frames(meter, 5 * SECOND, SECOND / 100, 99);
		assertEquals(120, meter.fps(120));
	}

	@Test
	void 約一秒ごとにフレーム数を経過時間で割る() {
		FpsMeter meter = new FpsMeter();
		meter.frame(0);
		long now = frames(meter, 0, SECOND / 100, 100);
		assertEquals(100, meter.fps(0), 1e-6);
		// 次の 1 秒は半分の速さ。区切りが来るまでは前の値
		now = frames(meter, now, SECOND / 50, 49);
		assertEquals(100, meter.fps(0), 1e-6);
		frames(meter, now, SECOND / 50, 1);
		assertEquals(50, meter.fps(0), 1e-6);
	}

	@Test
	void 区切りが一秒を超えたら実際の経過時間で割る() {
		FpsMeter meter = new FpsMeter();
		meter.frame(0);
		frames(meter, 0, 300_000_000L, 4);
		// 4 フレーム / 1.2 秒
		assertEquals(4 / 1.2, meter.fps(0), 1e-6);
	}

	@Test
	void 二秒以上あいたら数え直す() {
		FpsMeter meter = new FpsMeter();
		meter.frame(0);
		long now = frames(meter, 0, SECOND / 100, 150);
		assertEquals(100, meter.fps(0), 1e-6);
		now += 2 * SECOND;
		meter.frame(now);
		assertEquals(60, meter.fps(60));
		frames(meter, now, SECOND / 20, 20);
		assertEquals(20, meter.fps(60), 1e-6);
	}

	@Test
	void 小数点一位まで言語によらず点で出す() {
		Locale before = Locale.getDefault();
		try {
			Locale.setDefault(Locale.GERMANY);
			assertEquals("59.9", FpsMeter.format(59.94));
			assertEquals("144.0", FpsMeter.format(144));
		} finally {
			Locale.setDefault(before);
		}
	}

	@Test
	void 色分けは画面に出る値の整数部分() {
		assertEquals(59, FpsMeter.wholeShown(59.94));
		assertEquals(60, FpsMeter.wholeShown(59.96));
		assertEquals(29, FpsMeter.wholeShown(29.9));
	}
}
