package io.github.tep3idev.tidbithud;

/**
 * HUD を置く位置。画面を 3x3 に分けたうち、照準と重なる中央を除く 8 か所と、ホットバーの上。
 * 計算（配置・旧設定からの移行）は Minecraft の描画に依らない純粋な関数にしてある。
 */
public enum HudAnchor {
	TOP_LEFT(0, 0),
	TOP(1, 0),
	TOP_RIGHT(2, 0),
	LEFT(0, 1),
	RIGHT(2, 1),
	BOTTOM_LEFT(0, 2),
	BOTTOM(1, 2),
	BOTTOM_RIGHT(2, 2),
	/** ホットバーの上（下の真ん中。体力・満腹度の行の少し上。本体の表示に合わせて動く。{@link HudOverlap#hotbarBottom}）。 */
	HOTBAR(1, 2);

	/** 0 = 左、1 = 中央、2 = 右。 */
	private final int column;
	/** 0 = 上、1 = 中央、2 = 下。 */
	private final int row;

	HudAnchor(int column, int row) {
		this.column = column;
		this.row = row;
	}

	/** 画面の 8 か所（ホットバーの上を除く）。 */
	public static final java.util.List<HudAnchor> SCREEN_SPOTS = java.util.List.of(TOP_LEFT, TOP, TOP_RIGHT, LEFT, RIGHT,
			BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT);

	/** パーツを積む場所すべて（画面の 8 か所 + ホットバーの上）。ホットバーの上は下とは別に積む。 */
	public static final java.util.List<HudAnchor> PLACES = java.util.List.of(TOP_LEFT, TOP, TOP_RIGHT, LEFT, RIGHT,
			BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT, HOTBAR);

	/** 保存された名前から位置を求める。知らない名前・null は null。 */
	public static HudAnchor fromName(String name) {
		if (name == null) {
			return null;
		}
		try {
			return valueOf(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public boolean isLeft() {
		return column == 0;
	}

	public boolean isRight() {
		return column == 2;
	}

	public boolean isTop() {
		return row == 0;
	}

	public boolean isBottom() {
		return row == 2;
	}

	/**
	 * 箱（幅 boxWidth・高さ boxHeight）の左上の座標を返す。margin は画面の端からの距離。
	 * 中央の列・行では、その方向の margin は使わず画面の中央に置く。ホットバーの上は、横は中央・縦は
	 * ホットバーのすぐ上（本体の表示に合わせて動かすときは {@link #placeAbove}）。
	 */
	public int[] place(int boxWidth, int boxHeight, int margin, int screenWidth, int screenHeight) {
		if (this == HOTBAR) {
			return placeAbove(boxWidth, boxHeight, screenHeight - HudOverlap.HOTBAR_HEIGHT - HudOverlap.GAP, screenWidth);
		}
		int x = switch (column) {
			case 0 -> margin;
			case 1 -> (screenWidth - boxWidth) / 2;
			default -> screenWidth - margin - boxWidth;
		};
		int y = switch (row) {
			case 0 -> margin;
			case 1 -> (screenHeight - boxHeight) / 2;
			default -> screenHeight - margin - boxHeight;
		};
		return new int[] {x, y};
	}

	/** 下端が bottom（GUI の y）になるよう、横は中央に置く箱の左上の座標（ホットバーの上用）。 */
	public static int[] placeAbove(int boxWidth, int boxHeight, int bottom, int screenWidth) {
		return new int[] {(screenWidth - boxWidth) / 2, bottom - boxHeight};
	}

	/** 旧設定の corner（TOP_LEFT / TOP_RIGHT / BOTTOM_LEFT / BOTTOM_RIGHT）を新しい位置に移す。不明なら左上。 */
	public static HudAnchor fromLegacyCorner(String corner) {
		if (corner != null) {
			switch (corner) {
				case "TOP_RIGHT":
					return TOP_RIGHT;
				case "BOTTOM_LEFT":
					return BOTTOM_LEFT;
				case "BOTTOM_RIGHT":
					return BOTTOM_RIGHT;
				default:
					break;
			}
		}
		return TOP_LEFT;
	}

	public static final int MARGIN_MAX = 64;
	public static final int MARGIN_DEFAULT = 4;

	/** 旧設定のずらし X / Y（null は無し）から、端からの距離（0〜64）を決める。大きい方を使う。 */
	public static int fromLegacyOffsets(Integer offsetX, Integer offsetY) {
		int x = offsetX == null ? 0 : offsetX;
		int y = offsetY == null ? 0 : offsetY;
		return clampMargin(Math.max(x, y));
	}

	public static int clampMargin(int margin) {
		return Math.max(0, Math.min(margin, MARGIN_MAX));
	}
}
