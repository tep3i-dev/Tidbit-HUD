package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudMath.DimensionKind;
import io.github.tep3idev.tidbithud.HudMath.Heading;
import io.github.tep3idev.tidbithud.HudMath.TimeInfo;

class HudMathTest {
	@Test
	void yawから8方位を出す() {
		// Minecraft の yaw: 0 = 南、90 = 西、180 = 北、-90（270）= 東
		assertEquals(Heading.S, HudMath.heading(0f));
		assertEquals(Heading.W, HudMath.heading(90f));
		assertEquals(Heading.N, HudMath.heading(180f));
		assertEquals(Heading.N, HudMath.heading(-180f));
		assertEquals(Heading.E, HudMath.heading(-90f));
		assertEquals(Heading.E, HudMath.heading(270f));
		assertEquals(Heading.SW, HudMath.heading(45f));
		assertEquals(Heading.NW, HudMath.heading(135f));
		assertEquals(Heading.NE, HudMath.heading(-135f));
		assertEquals(Heading.SE, HudMath.heading(-45f));
	}

	@Test
	void 方位の境目は次の方位に入る() {
		assertEquals(Heading.S, HudMath.heading(22.4f));
		assertEquals(Heading.SW, HudMath.heading(22.5f));
		assertEquals(Heading.S, HudMath.heading(-22.4f));
		assertEquals(Heading.S, HudMath.heading(360f));
		assertEquals(Heading.S, HudMath.heading(720f));
	}

	@Test
	void XZ表記は北が負のZ_東が正のX() {
		String[] expected = {"-Z", "-Z+X", "+X", "+Z+X", "+Z", "+Z-X", "-X", "-Z-X"};
		for (Heading h : Heading.values()) {
			assertEquals(expected[h.ordinal()], h.label(CompassNotation.XZ));
			assertEquals(expected[h.ordinal()], h.shortLabel(CompassNotation.XZ));
			assertEquals(expected[h.ordinal()], h.axis);
		}
	}

	@Test
	void 日本語表記() {
		String[] expected = {"北", "北東", "東", "南東", "南", "南西", "西", "北西"};
		for (Heading h : Heading.values()) {
			assertEquals(expected[h.ordinal()], h.label(CompassNotation.JAPANESE));
			assertEquals(expected[h.ordinal()], h.shortLabel(CompassNotation.JAPANESE));
		}
	}

	@Test
	void 英語表記は行では長く_帯では短い() {
		String[] longNames = {"North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest"};
		String[] shortNames = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
		for (Heading h : Heading.values()) {
			assertEquals(longNames[h.ordinal()], h.label(CompassNotation.ENGLISH));
			assertEquals(shortNames[h.ordinal()], h.shortLabel(CompassNotation.ENGLISH));
		}
	}

	@Test
	void 表記は向きの判定とは独立() {
		// yaw 180 = 北、-90 = 東（Minecraft の向き）
		assertEquals("-Z", HudMath.heading(180f).label(CompassNotation.XZ));
		assertEquals("+X", HudMath.heading(-90f).label(CompassNotation.XZ));
		assertEquals("+Z-X", HudMath.heading(45f).label(CompassNotation.XZ));
	}

	@Test
	void yawを北0度の時計回りにする() {
		assertEquals(180f, HudMath.bearing(0f), 1e-4f);
		assertEquals(270f, HudMath.bearing(90f), 1e-4f);
		assertEquals(0f, HudMath.bearing(180f), 1e-4f);
		assertEquals(90f, HudMath.bearing(-90f), 1e-4f);
		assertEquals(180f, HudMath.bearing(-360f), 1e-4f);
		assertTrue(HudMath.bearing(-0.001f) >= 0f && HudMath.bearing(-0.001f) < 360f);
	}

	@Test
	void 方角の相対角度は左右180度に収まる() {
		assertEquals(0f, HudMath.relativeBearing(90f, 90f), 1e-4f);
		assertEquals(45f, HudMath.relativeBearing(90f, 45f), 1e-4f);
		assertEquals(-45f, HudMath.relativeBearing(45f, 90f), 1e-4f);
		// 北（0）を向く人から見た 350 度は左 10 度
		assertEquals(-10f, HudMath.relativeBearing(350f, 0f), 1e-4f);
		assertEquals(10f, HudMath.relativeBearing(10f, 360f), 1e-4f);
		assertEquals(-180f, HudMath.relativeBearing(180f, 0f), 1e-4f);
	}

	@Test
	void 時刻は0tickが6時() {
		TimeInfo t = HudMath.timeOfDay(0);
		assertEquals(1, t.day());
		assertEquals(6, t.hour());
		assertEquals(0, t.minute());
	}

	@Test
	void 時刻と日数() {
		// 8000 tick = 14:00、2 日目の 6:25 = 24000 + 417
		TimeInfo noon = HudMath.timeOfDay(6000);
		assertEquals(12, noon.hour());
		assertEquals(0, noon.minute());
		TimeInfo t = HudMath.timeOfDay(8000 + 24000 * 2 + 417);
		assertEquals(3, t.day());
		assertEquals(14, t.hour());
		assertEquals(25, t.minute());
		assertEquals(3, HudMath.timeOfDay(48000).day());
		assertEquals(1, HudMath.timeOfDay(23999).day());
		assertEquals(5, HudMath.timeOfDay(23999).hour());
		assertEquals(59, HudMath.timeOfDay(23999).minute());
		// 24 時を超えたら 0 時台
		assertEquals(0, HudMath.timeOfDay(18000).hour());
	}

	@Test
	void 時刻はh_mmで分は2桁に埋める() {
		assertEquals("7:00", HudMath.formatClock(7, 0));
		assertEquals("7:05", HudMath.formatClock(7, 5));
		assertEquals("14:25", HudMath.formatClock(14, 25));
		assertEquals("0:59", HudMath.formatClock(0, 59));
		TimeInfo morning = HudMath.timeOfDay(1000);
		assertEquals("7:00", HudMath.formatClock(morning.hour(), morning.minute()));
	}

	@Test
	void 負の時刻でも日数は壊れない() {
		TimeInfo t = HudMath.timeOfDay(-1);
		assertEquals(0, t.day());
		assertEquals(5, t.hour());
	}

	@Test
	void 日没までは次の12000tick() {
		assertEquals(12000, HudMath.untilSunset(0));
		assertEquals(9500, HudMath.untilSunset(2500));
		assertEquals(1, HudMath.untilSunset(11999));
		// 日没の瞬間と夜は、次の日の日没まで
		assertEquals(24000, HudMath.untilSunset(12000));
		assertEquals(18000, HudMath.untilSunset(18000));
		assertEquals(12001, HudMath.untilSunset(23999));
		// 日数が進んでも同じ
		assertEquals(9500, HudMath.untilSunset(24000 * 5 + 2500));
		assertEquals(9500, HudMath.untilSunset(-24000 + 2500));
	}

	@Test
	void 夜明けまでは次の24000tick() {
		assertEquals(24000, HudMath.untilSunrise(0));
		assertEquals(21500, HudMath.untilSunrise(2500));
		assertEquals(12000, HudMath.untilSunrise(12000));
		assertEquals(6000, HudMath.untilSunrise(18000));
		assertEquals(1, HudMath.untilSunrise(23999));
		assertEquals(24000, HudMath.untilSunrise(24000));
		assertEquals(21500, HudMath.untilSunrise(24000 * 3 + 2500));
	}

	@Test
	void 日没と夜明けまでの表示() {
		// 7:00 の朝: 日没まで 11:00、夜明けまで 23:00
		assertEquals("11:00", HudMath.formatDuration(HudMath.untilSunset(1000)));
		assertEquals("23:00", HudMath.formatDuration(HudMath.untilSunrise(1000)));
	}

	@Test
	void リアルの時刻はHH_MM() {
		assertEquals("07:05", HudMath.formatRealClock(7, 5));
		assertEquals("00:00", HudMath.formatRealClock(0, 0));
		assertEquals("23:59", HudMath.formatRealClock(23, 59));
	}

	@Test
	void 残り時間はh_mm() {
		assertEquals("0:00", HudMath.formatDuration(0));
		assertEquals("5:30", HudMath.formatDuration(5500));
		assertEquals("12:00", HudMath.formatDuration(12000));
		assertEquals("0:01", HudMath.formatDuration(17));
		assertEquals("0:00", HudMath.formatDuration(-5));
	}

	@Test
	void オーバーワールドからネザーへは8分の1() {
		assertArrayEquals(new int[] {12, -30}, HudMath.convertedXZ(DimensionKind.OVERWORLD, 100, -240));
		// 負の方向は切り下げ（ブロックの境目がずれない）
		assertArrayEquals(new int[] {-1, 0}, HudMath.convertedXZ(DimensionKind.OVERWORLD, -1, 7));
		assertArrayEquals(new int[] {0, -1}, HudMath.convertedXZ(DimensionKind.OVERWORLD, 7, -8));
	}

	@Test
	void ネザーからオーバーワールドへは8倍() {
		assertArrayEquals(new int[] {80, -240}, HudMath.convertedXZ(DimensionKind.NETHER, 10, -30));
	}

	@Test
	void エンドなどでは換算しない() {
		assertNull(HudMath.convertedXZ(DimensionKind.OTHER, 10, 10));
	}

	@Test
	void FPSの色は緑_黄_赤() {
		assertEquals(HudMath.FPS_GOOD, HudMath.fpsColor(144));
		assertEquals(HudMath.FPS_GOOD, HudMath.fpsColor(60));
		assertEquals(HudMath.FPS_OK, HudMath.fpsColor(59));
		assertEquals(HudMath.FPS_OK, HudMath.fpsColor(30));
		assertEquals(HudMath.FPS_BAD, HudMath.fpsColor(29));
		assertEquals(HudMath.FPS_BAD, HudMath.fpsColor(0));
	}

	@Test
	void ブロック光0で敵が湧く() {
		assertTrue(HudMath.canSpawnHostile(0));
		assertFalse(HudMath.canSpawnHostile(1));
		assertFalse(HudMath.canSpawnHostile(15));
	}

	@Test
	void 日没と夜明けは近い方を出す() {
		// 昼は日没まで
		assertEquals(new HudMath.SunEvent(true, 12000), HudMath.nextSunEvent(0));
		assertEquals(new HudMath.SunEvent(true, 3500), HudMath.nextSunEvent(8500));
		assertEquals(new HudMath.SunEvent(true, 1), HudMath.nextSunEvent(11999));
		// 日没の瞬間と夜は夜明けまで
		assertEquals(new HudMath.SunEvent(false, 12000), HudMath.nextSunEvent(12000));
		assertEquals(new HudMath.SunEvent(false, 6000), HudMath.nextSunEvent(18000));
		assertEquals(new HudMath.SunEvent(false, 1), HudMath.nextSunEvent(23999));
		// 2 日目以降・負の tick でも 1 日の中で数える
		assertEquals(new HudMath.SunEvent(true, 3500), HudMath.nextSunEvent(24000 * 3 + 8500));
		assertEquals(new HudMath.SunEvent(false, 1), HudMath.nextSunEvent(-1));
	}
}
