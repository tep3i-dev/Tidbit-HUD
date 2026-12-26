package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class SlowLifeClockTest {
	@Test
	void realIsBigRealTimeThenGameTimeAndSun() {
		assertEquals(List.of(PartKind.REAL, PartKind.TIME, PartKind.SUN), SlowLifeClock.REAL.kinds());
		assertEquals(PartKind.REAL, SlowLifeClock.REAL.bigKind());
	}

	@Test
	void gameIsBigGameTimeThenSunAndRealTime() {
		assertEquals(List.of(PartKind.TIME, PartKind.SUN, PartKind.REAL), SlowLifeClock.GAME.kinds());
		assertEquals(PartKind.TIME, SlowLifeClock.GAME.bigKind());
	}

	@Test
	void bothShapesHaveTheSameKindsButDifferentOrder() {
		assertEquals(SlowLifeClock.REAL.kinds().stream().sorted().toList(),
				SlowLifeClock.GAME.kinds().stream().sorted().toList());
		assertNotEquals(SlowLifeClock.REAL.kinds(), SlowLifeClock.GAME.kinds());
	}

	@Test
	void otherAndDefault() {
		assertEquals(SlowLifeClock.GAME, SlowLifeClock.REAL.other());
		assertEquals(SlowLifeClock.REAL, SlowLifeClock.GAME.other());
		assertEquals(SlowLifeClock.GAME, SlowLifeClock.orDefault(null));
		assertEquals(SlowLifeClock.REAL, SlowLifeClock.orDefault(SlowLifeClock.REAL));
		assertEquals(SlowLifeClock.GAME, SlowLifeClock.orDefault(SlowLifeClock.GAME));
	}
}
