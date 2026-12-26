package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HudAnchorTest {
	@Test
	void 旧設定の隅は同じ向きの位置に移る() {
		assertEquals(HudAnchor.TOP_LEFT, HudAnchor.fromLegacyCorner("TOP_LEFT"));
		assertEquals(HudAnchor.TOP_RIGHT, HudAnchor.fromLegacyCorner("TOP_RIGHT"));
		assertEquals(HudAnchor.BOTTOM_LEFT, HudAnchor.fromLegacyCorner("BOTTOM_LEFT"));
		assertEquals(HudAnchor.BOTTOM_RIGHT, HudAnchor.fromLegacyCorner("BOTTOM_RIGHT"));
	}

	@Test
	void 旧設定の隅が不明なら左上() {
		assertEquals(HudAnchor.TOP_LEFT, HudAnchor.fromLegacyCorner(null));
		assertEquals(HudAnchor.TOP_LEFT, HudAnchor.fromLegacyCorner("CENTER"));
	}

	@Test
	void 旧設定のずらしは大きい方を端からの距離にする() {
		assertEquals(10, HudAnchor.fromLegacyOffsets(10, 2));
		assertEquals(30, HudAnchor.fromLegacyOffsets(5, 30));
		assertEquals(2, HudAnchor.fromLegacyOffsets(2, 2));
	}

	@Test
	void 旧設定のずらしは0から64に収める() {
		assertEquals(64, HudAnchor.fromLegacyOffsets(400, 0));
		assertEquals(0, HudAnchor.fromLegacyOffsets(-5, null));
		assertEquals(0, HudAnchor.fromLegacyOffsets(null, null));
	}

	@Test
	void 隅と辺と左右の中央に置く() {
		// 画面 400x200、箱 100x40、端から 4
		assertArrayEquals(new int[] {4, 4}, HudAnchor.TOP_LEFT.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {296, 4}, HudAnchor.TOP_RIGHT.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {4, 156}, HudAnchor.BOTTOM_LEFT.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {296, 156}, HudAnchor.BOTTOM_RIGHT.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {150, 4}, HudAnchor.TOP.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {150, 156}, HudAnchor.BOTTOM.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {4, 80}, HudAnchor.LEFT.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {296, 80}, HudAnchor.RIGHT.place(100, 40, 4, 400, 200));
	}

	@Test
	void 位置は8か所とホットバーの上で中央は無い() {
		assertEquals(8, HudAnchor.SCREEN_SPOTS.size());
		assertEquals(9, HudAnchor.values().length);
		assertEquals(9, HudAnchor.PLACES.size());
		assertEquals(HudAnchor.HOTBAR, HudAnchor.PLACES.get(8));
	}

	@Test
	void ホットバーの上は下の真ん中でホットバーのすぐ上_下とは別の場所() {
		// 画面 200 の高さ: ホットバーの上端 178 のすぐ上（すき間 2）に箱の下端
		assertArrayEquals(new int[] {150, 176 - 40}, HudAnchor.HOTBAR.place(100, 40, 4, 400, 200));
		assertArrayEquals(new int[] {150, 100 - 40}, HudAnchor.placeAbove(100, 40, 100, 400));
		// 端からの距離は使わない
		assertArrayEquals(HudAnchor.HOTBAR.place(100, 40, 0, 400, 200), HudAnchor.HOTBAR.place(100, 40, 64, 400, 200));
	}

	@Test
	void 名前から位置を求める() {
		assertEquals(HudAnchor.HOTBAR, HudAnchor.fromName("HOTBAR"));
		assertEquals(HudAnchor.TOP_RIGHT, HudAnchor.fromName("TOP_RIGHT"));
		assertEquals(null, HudAnchor.fromName("NOWHERE"));
		assertEquals(null, HudAnchor.fromName(null));
	}
}
