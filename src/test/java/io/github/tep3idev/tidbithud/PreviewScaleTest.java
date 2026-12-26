package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class PreviewScaleTest {
	@Test
	void _1920x1080のGUIスケール3_枠192なら2画素にして大きく描く() {
		// 画面 640 x 360（GUI 座標）、枠 192 x 108
		assertEquals(2, PreviewScale.dots(192, 3, 640));
	}

	@Test
	void 小さい画面_854x480のGUIスケール2_仮の画面が狭くなりすぎるので1画素のまま() {
		assertEquals(1, PreviewScale.dots(128, 2, 427));
		assertEquals(1, PreviewScale.dots(96, 2, 427));
	}

	@Test
	void 実際の割合がもともと2画素以上ならそのまま() {
		assertEquals(3, PreviewScale.dots(450, 2, 300));
		assertEquals(1, PreviewScale.dots(96, 1, 427));
	}

	@Test
	void 大きくすると重なるなら割合どおりの画素数に戻す() {
		assertEquals(1, PreviewScale.dots(192, 3, 640, d -> d == 2, false));
	}

	@Test
	void 大きくしても重ならなければ大きいまま() {
		assertEquals(2, PreviewScale.dots(192, 3, 640, d -> false, false));
	}

	@Test
	void 本物の画面でも重なる配置は大きいまま() {
		assertEquals(2, PreviewScale.dots(192, 3, 640, d -> true, true));
	}

	@Test
	void 外枠の重なり判定_接するだけは重ならない() {
		// {x, y, 幅, 高さ}: 左上のカードと上中央のカード
		assertTrue(PreviewScale.anyOverlap(List.of(new int[] {2, 2, 100, 40}, new int[] {70, 2, 100, 40})));
		assertFalse(PreviewScale.anyOverlap(List.of(new int[] {2, 2, 100, 40}, new int[] {102, 2, 100, 40})));
		assertFalse(PreviewScale.anyOverlap(List.of(new int[] {2, 2, 100, 40}, new int[] {70, 42, 100, 40})));
		assertFalse(PreviewScale.anyOverlap(List.of()));
	}
}
