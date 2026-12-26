package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudOverlapTest {
	@Test
	void 効果が無ければ右上はそのまま() {
		assertEquals(0, HudOverlap.topRightStart(false, false));
	}

	@Test
	void 良い効果だけなら1段目の下_悪い効果があれば2段目の下() {
		assertEquals(HudOverlap.EFFECT_ROW_BOTTOM + HudOverlap.GAP, HudOverlap.topRightStart(true, false));
		assertEquals(HudOverlap.EFFECT_HARMFUL_ROW_BOTTOM + HudOverlap.GAP, HudOverlap.topRightStart(false, true));
		assertEquals(HudOverlap.EFFECT_HARMFUL_ROW_BOTTOM + HudOverlap.GAP, HudOverlap.topRightStart(true, true));
	}

	@Test
	void ハートの段数は最大体力と吸収から() {
		assertEquals(1, HudOverlap.heartRows(20, 0));
		assertEquals(2, HudOverlap.heartRows(21, 0));
		assertEquals(2, HudOverlap.heartRows(20, 2));
		assertEquals(3, HudOverlap.heartRows(40, 1));
		assertEquals(1, HudOverlap.heartRows(0, 0));
	}

	@Test
	void ホットバーの上_クリエイティブと観戦はホットバーのすぐ上() {
		assertEquals(360 - 22 - HudOverlap.GAP, HudOverlap.hotbarBottom(360, false, 1, true, true, false));
	}

	@Test
	void ホットバーの上_サバイバルは体力と満腹度の行の少し上() {
		assertEquals(360 - 39 - HudOverlap.GAP, HudOverlap.hotbarBottom(360, true, 1, false, false, false));
	}

	@Test
	void ホットバーの上_防具の段と酸素の泡の段が出ていればその上() {
		int base = HudOverlap.hotbarBottom(360, true, 1, false, false, false);
		int armor = HudOverlap.hotbarBottom(360, true, 1, true, false, false);
		int air = HudOverlap.hotbarBottom(360, true, 1, false, true, false);
		assertEquals(base - 10, armor);
		assertEquals(360 - HudOverlap.AIR_TOP - HudOverlap.GAP, air);
		assertTrue(air < base);
		// 防具と酸素の両方が出ていても、高い方に合わせる（二重には上げない）
		assertEquals(Math.min(armor, air), HudOverlap.hotbarBottom(360, true, 1, true, true, false));
	}

	@Test
	void ホットバーの上_ハートが2段以上なら体力の行が高くなる() {
		int one = HudOverlap.hotbarBottom(360, true, 1, false, false, false);
		int two = HudOverlap.hotbarBottom(360, true, 2, false, false, false);
		int three = HudOverlap.hotbarBottom(360, true, 3, false, false, false);
		assertEquals(10, one - two);
		// 3 段: 段の送りが 9 に詰まり、1 段目から 2 段ぶん（18）上がる
		assertEquals(360 - 39 - 18 - HudOverlap.GAP, three);
	}

	@Test
	void ホットバーの上_アクションバーの文字が出ている間はさらに上() {
		int shown = HudOverlap.hotbarBottom(360, true, 1, false, false, true);
		assertEquals(360 - HudOverlap.ACTION_BAR_TOP - HudOverlap.GAP, shown);
		assertTrue(shown < HudOverlap.hotbarBottom(360, true, 1, false, false, false));
		// クリエイティブでも文字の上に出る
		assertTrue(HudOverlap.hotbarBottom(360, false, 1, false, false, true)
				< HudOverlap.hotbarBottom(360, false, 1, false, false, false));
	}

	@Test
	void ホットバーの上_アイテム名が出ている間はその上_体力の行が無ければ14下がる() {
		int base = HudOverlap.hotbarBottom(360, true, 1, false, false, false);
		int shown = HudOverlap.hotbarBottom(360, true, 1, false, false, false, true, 0);
		assertEquals(360 - HudOverlap.ITEM_NAME_TOP - HudOverlap.GAP, shown);
		assertTrue(shown < base);
		// クリエイティブ・観戦: 体力の行が無いので、アイテム名も 14 下がる（ホットバーのすぐ上よりは上）
		int creative = HudOverlap.hotbarBottom(360, false, 1, false, false, false, true, 0);
		assertEquals(shown + 14, creative);
		assertTrue(creative < HudOverlap.hotbarBottom(360, false, 1, false, false, false));
	}

	@Test
	void ホットバーの上_アイテム名と防具_酸素_アクションバーは高い方に合わせる() {
		// 防具（H-49）はアイテム名（H-61）より下なので、アイテム名に合わせる
		assertEquals(360 - HudOverlap.ITEM_NAME_TOP - HudOverlap.GAP,
				HudOverlap.hotbarBottom(360, true, 1, true, false, false, true, 0));
		assertEquals(360 - HudOverlap.ITEM_NAME_TOP - HudOverlap.GAP,
				HudOverlap.hotbarBottom(360, true, 1, false, true, false, true, 0));
		// ハート 3 段 + 防具はアイテム名より上に出るので、そちらに合わせる
		assertEquals(HudOverlap.hotbarBottom(360, true, 3, true, false, false),
				HudOverlap.hotbarBottom(360, true, 3, true, false, false, true, 0));
		// アクションバーはアイテム名より上
		assertEquals(360 - HudOverlap.ACTION_BAR_TOP - HudOverlap.GAP,
				HudOverlap.hotbarBottom(360, true, 1, false, false, true, true, 0));
	}

	@Test
	void 乗り物のハートの段数() {
		assertEquals(0, HudOverlap.vehicleHeartRows(30, false));
		assertEquals(1, HudOverlap.vehicleHeartRows(20, true));
		assertEquals(2, HudOverlap.vehicleHeartRows(22, true));
		assertEquals(3, HudOverlap.vehicleHeartRows(1000, true));
	}

	@Test
	void ホットバーの上_乗り物の体力が1段なら体力の行と同じ高さ_2段以上なら上げる() {
		int base = HudOverlap.hotbarBottom(360, true, 1, false, false, false);
		assertEquals(base, HudOverlap.hotbarBottom(360, true, 1, false, false, false, false, 1));
		assertEquals(base - 10, HudOverlap.hotbarBottom(360, true, 1, false, false, false, false, 2));
		// クリエイティブでも乗り物の体力は出る
		assertEquals(360 - 39 - HudOverlap.GAP, HudOverlap.hotbarBottom(360, false, 1, false, false, false, false, 1));
		assertEquals(360 - 22 - HudOverlap.GAP, HudOverlap.hotbarBottom(360, false, 1, false, false, false, false, 0));
	}

	@Test
	void ボスのバーが無ければ上中央はそのまま() {
		assertEquals(0, HudOverlap.topCenterStart(0, 360));
	}

	@Test
	void ボスのバーの数に応じて下がる() {
		int one = HudOverlap.topCenterStart(1, 360);
		int two = HudOverlap.topCenterStart(2, 360);
		int three = HudOverlap.topCenterStart(3, 360);
		// 1 本目のバーは y 12〜17。その下
		assertEquals(12 + 5 + HudOverlap.GAP, one);
		assertEquals(HudOverlap.BOSS_BAR_STEP, two - one);
		assertEquals(HudOverlap.BOSS_BAR_STEP, three - two);
	}

	@Test
	void 本体が描かない分は数えない() {
		// 画面の高さ 90（1/3 = 30）では y = 12 の 1 本目と 31 の 2 本目は y < 30 かどうかで 1 本だけ
		assertEquals(HudOverlap.topCenterStart(1, 90), HudOverlap.topCenterStart(10, 90));
		assertTrue(HudOverlap.topCenterStart(10, 360) > HudOverlap.topCenterStart(10, 90));
	}
}
