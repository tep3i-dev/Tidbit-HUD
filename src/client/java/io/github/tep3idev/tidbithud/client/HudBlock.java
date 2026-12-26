package io.github.tep3idev.tidbithud.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import io.github.tep3idev.tidbithud.client.HudRows.Row;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig.FontChoice;
import io.github.tep3idev.tidbithud.client.HudRows.Segment;

/**
 * 複数行のまとまり（カード・文字だけ・コンパスの下の行で共通）。
 * 座標はすべて「設計上の px」で、文字の大きさの倍率はこの外側（pose）で掛ける。
 */
final class HudBlock {
	/** アイコンの欄の幅（アイコン 7 + すき間 4）。 */
	static final int ICON_COLUMN = HudIcon.SIZE + 4;
	/** 板の色（#101418）。濃さは背景の濃さの設定。 */
	static final int PLATE_RGB = 0x101418;
	/** 板の縁（白 10% 程度）。 */
	static final int PLATE_BORDER = 0x1AFFFFFF;
	/** 札（敵が湧く）の左右の余白。 */
	private static final int BADGE_PAD = 2;

	static final int LEFT = -1;
	static final int CENTER = 0;
	static final int RIGHT = 1;

	/** sub は補足行（標準の大きさで薄い色。直前の行に寄せて置く）。 */
	record Line(HudIcon icon, List<Segment> segments, boolean sub) {
	}

	private final List<Line> lines;
	private final boolean icons;
	/** 通常の行どうしのすき間。 */
	private final int gap;
	private final FontChoice choice;

	HudBlock(List<Line> lines, boolean icons, int gap, FontChoice choice) {
		this.lines = lines;
		this.icons = icons;
		this.gap = gap;
		this.choice = choice;
	}

	/** 項目の行（本文 + 補足）を並べる。 */
	static HudBlock ofRows(List<Row> rows, boolean icons, int gap, FontChoice choice) {
		List<Line> lines = new ArrayList<>();
		for (Row row : rows) {
			lines.add(new Line(row.icon(), row.main(), false));
			if (!row.sub().isEmpty()) {
				lines.add(new Line(null, row.sub(), true));
			}
		}
		return new HudBlock(lines, icons, gap, choice);
	}

	boolean isEmpty() {
		return lines.isEmpty();
	}

	// ---- 大きさ ----

	static int segmentsWidth(Font font, FontChoice choice, List<Segment> segments) {
		int width = 0;
		for (Segment segment : segments) {
			width += HudText.width(font, choice, segment.text()) + (segment.badge() ? BADGE_PAD * 2 : 0);
		}
		return width;
	}

	private int lineWidth(Font font, Line line) {
		return (icons ? ICON_COLUMN : 0) + segmentsWidth(font, choice, line.segments());
	}

	/** 次の行との間。補足行は直前の行に詰める（行の送りに余白が入っているので 0）。 */
	private int gapBefore(Line next) {
		return next.sub() ? 0 : gap;
	}

	int width(Font font) {
		int width = 0;
		for (Line line : lines) {
			width = Math.max(width, lineWidth(font, line));
		}
		return width;
	}

	int height(Font font) {
		int height = 0;
		for (int i = 0; i < lines.size(); i++) {
			height += choice.lineHeight;
			if (i > 0) {
				height += gapBefore(lines.get(i));
			}
		}
		return height;
	}

	// ---- 描画 ----

	/** (x, y) を左上に描く。align は各行の寄せ方（LEFT / CENTER / RIGHT）。 */
	void draw(GuiGraphicsExtractor g, Font font, int x, int y, int align, HudText.Shade shade) {
		int width = width(font);
		int lineY = y;
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			if (i > 0) {
				lineY += gapBefore(line);
			}
			int lineW = lineWidth(font, line);
			int lineX = switch (align) {
				case CENTER -> x + (width - lineW) / 2;
				case RIGHT -> x + width - lineW;
				default -> x;
			};
			if (icons) {
				if (line.icon() != null) {
					drawIcon(g, line.icon(), lineX, lineY + choice.topOffset - 1);
				}
				lineX += ICON_COLUMN;
			}
			drawSegments(g, font, choice, lineX, lineY, line.segments(), shade);
			lineY += choice.lineHeight;
		}
	}

	static void drawSegments(GuiGraphicsExtractor g, Font font, FontChoice choice, int x, int y,
			List<Segment> segments, HudText.Shade shade) {
		int cursor = x;
		for (Segment segment : segments) {
			int width = HudText.width(font, choice, segment.text());
			if (segment.badge()) {
				// 赤い札。角を 1px 落として丸みをつける
				int left = cursor;
				int right = cursor + width + BADGE_PAD * 2;
				int top = y - 1;
				int bottom = y + choice.lineHeight;
				g.fill(left + 1, top, right - 1, bottom, HudText.hudColor(HudRows.BADGE_BACKGROUND));
				g.fill(left, top + 1, right, bottom - 1, HudText.hudColor(HudRows.BADGE_BACKGROUND));
				HudText.draw(g, font, choice, segment.text(), cursor + BADGE_PAD, y, segment.color(), false);
				cursor = right;
			} else {
				HudText.draw(g, font, choice, segment.text(), cursor, y, segment.color(), shade);
				cursor += width;
			}
		}
	}

	/** アイコンを fill で描く。横に続く # を 1 本の長方形にまとめる。 */
	static void drawIcon(GuiGraphicsExtractor g, HudIcon icon, int x, int y) {
		for (int row = 0; row < icon.pattern.length; row++) {
			String pattern = icon.pattern[row];
			int col = 0;
			while (col < pattern.length()) {
				if (pattern.charAt(col) != '#') {
					col++;
					continue;
				}
				int start = col;
				while (col < pattern.length() && pattern.charAt(col) == '#') {
					col++;
				}
				g.fill(x + start, y + row, x + col, y + row + 1, HudText.hudColor(HudIcon.COLOR));
			}
		}
	}

	/** 半透明の板（#101418）と 1px の薄い縁。四隅を 1px 落として丸みをつける。alpha は 0〜255。 */
	static void drawPlate(GuiGraphicsExtractor g, int x, int y, int w, int h, int alpha) {
		if (alpha <= 0) {
			return;
		}
		int color = (alpha << 24) | PLATE_RGB;
		g.fill(x + 1, y, x + w - 1, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
		// 縁は板より薄くならないよう、板が薄いときはそれに合わせて弱める
		int border = Math.min(PLATE_BORDER >>> 24, alpha) << 24 | (PLATE_BORDER & 0xFFFFFF);
		g.fill(x + 1, y, x + w - 1, y + 1, border);
		g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
		g.fill(x, y + 1, x + 1, y + h - 1, border);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
	}
}
