package io.github.tep3idev.tidbithud;

/**
 * 本体の HUD（ポーション効果のアイコン・ボスのバー）と重ならないよう、MOD の HUD をどれだけ下げるかの計算。
 * 値は GUI の座標（文字の大きさの倍率とは無関係）。Minecraft に依らない純粋な関数。
 */
public final class HudOverlap {
	/** 効果のアイコン（24 px）の 1 段目の下端（上端 1 px + 24 px）。 */
	public static final int EFFECT_ROW_BOTTOM = 25;
	/** 悪い効果は 26 px 下の 2 段目に出る。 */
	public static final int EFFECT_HARMFUL_ROW_BOTTOM = 51;
	/** ボスのバー 1 本ぶんの高さ（名前の行 + バー）。1 本目のバーの上端は 12 px。 */
	public static final int BOSS_BAR_STEP = 19;
	public static final int BOSS_BAR_FIRST_TOP = 12;
	/** 本体のものとの間にあけるすき間。 */
	public static final int GAP = 2;
	/** ホットバーの高さ（画面の下端から上端まで）。 */
	public static final int HOTBAR_HEIGHT = 22;
	/** 体力・満腹度の行の上端（画面の下端から）。経験値のバーはその下、ホットバーの上にある。 */
	public static final int STATUS_TOP = 39;
	/** 体力などの 1 段の高さ（ハート 9 + すき間 1）。 */
	public static final int STATUS_ROW = 10;
	/** 酸素の泡の行の上端（画面の下端から。満腹度の行のすぐ上で、防具の段と同じ高さ。実機の画面で確かめた）。 */
	public static final int AIR_TOP = 49;
	/** アクションバーの文字（ホットバーの上に一時的に出る本体の表示）の上端（画面の下端から）。 */
	public static final int ACTION_BAR_TOP = 72;
	/**
	 * 持ち替えたときに出る本体のアイテム名の上端（画面の下端から。文字の上端 59 + 背景の余白 2。
	 * 体力の行が無い（クリエイティブ・観戦）ときは 14 下がるので 47）。
	 */
	public static final int ITEM_NAME_TOP = 61;
	/** 体力の行が無いときのアイテム名は、体力の行があるときより下がる量。 */
	public static final int ITEM_NAME_NO_STATUS_DROP = 14;
	/** 乗り物（馬など）の体力のハートの 1 段の高さ。1 段目の上端は体力の行と同じ（画面の下端から 39）。 */
	public static final int VEHICLE_ROW = 10;

	private HudOverlap() {
	}

	/**
	 * 右上に置くものの上端の最小値（効果のアイコンの下から始める）。効果が無ければ 0。
	 * 良い効果は 1 段目、悪い効果は 2 段目に出る（悪い効果だけのときも 2 段目の位置）。
	 */
	public static int topRightStart(boolean anyBeneficial, boolean anyHarmful) {
		if (anyHarmful) {
			return EFFECT_HARMFUL_ROW_BOTTOM + GAP;
		}
		if (anyBeneficial) {
			return EFFECT_ROW_BOTTOM + GAP;
		}
		return 0;
	}

	/** 体力のハートの段数（最大体力 + 吸収。1 段 = 20 = ハート 10 個）。 */
	public static int heartRows(float maxHealth, float absorption) {
		return Math.max(1, (int) Math.ceil((maxHealth + absorption) / 2f / 10f));
	}

	/** 乗り物の体力のハートの段数（ハート 1 個 = 体力 2。最大 30 個、1 段 10 個。0 = 乗り物の体力を出さない）。 */
	public static int vehicleHeartRows(float vehicleMaxHealth, boolean showsHealth) {
		if (!showsHealth) {
			return 0;
		}
		int hearts = Math.min((int) ((vehicleMaxHealth + 0.5f) / 2), 30);
		return (int) Math.ceil(hearts / 10.0);
	}

	/**
	 * 「ホットバーの上」に置くものの下端の y（GUI の座標）。体力・満腹度の行（サバイバル・アドベンチャー）の少し上、
	 * 防具の段・酸素の泡の段が出ているときはその上、アクションバーの文字・アイテム名が出ている間はさらにその上。
	 * 体力の行が無い（クリエイティブ・観戦）ときはホットバーのすぐ上。
	 * 乗り物の体力（馬など）は右側に体力の行と同じ高さから積まれ、段が増えればその上まで避ける。
	 *
	 * @param statusRows 体力のハートの段数（{@link #heartRows}。体力の行が無いときは使わない）
	 * @param itemName 持ち替えたときのアイテム名が出ている間か
	 * @param vehicleRows 乗り物の体力のハートの段数（{@link #vehicleHeartRows}。乗っていなければ 0）
	 */
	public static int hotbarBottom(int guiHeight, boolean hasStatusBars, int statusRows, boolean armor, boolean air,
			boolean actionBar, boolean itemName, int vehicleRows) {
		int top = guiHeight - HOTBAR_HEIGHT;
		if (hasStatusBars) {
			// ハートが 2 段より多いと、段の送りが詰まる（本体と同じ計算）
			int rowStep = Math.max(STATUS_ROW - (statusRows - 2), 3);
			top = guiHeight - STATUS_TOP - (Math.max(1, statusRows) - 1) * rowStep;
			if (armor) {
				top -= STATUS_ROW;
			}
			if (air) {
				// 乗り物の体力が 2 段以上なら、泡の行もその分上がる
				top = Math.min(top, guiHeight - AIR_TOP - Math.max(0, vehicleRows - 1) * VEHICLE_ROW);
			}
		}
		if (vehicleRows > 0) {
			// 乗り物の体力は、クリエイティブでも出る
			top = Math.min(top, guiHeight - STATUS_TOP - (vehicleRows - 1) * VEHICLE_ROW);
		}
		if (itemName) {
			top = Math.min(top, guiHeight - ITEM_NAME_TOP + (hasStatusBars ? 0 : ITEM_NAME_NO_STATUS_DROP));
		}
		if (actionBar) {
			top = Math.min(top, guiHeight - ACTION_BAR_TOP);
		}
		return top - GAP;
	}

	/** {@link #hotbarBottom(int, boolean, int, boolean, boolean, boolean, boolean, int)} の、アイテム名・乗り物なし版。 */
	public static int hotbarBottom(int guiHeight, boolean hasStatusBars, int statusRows, boolean armor, boolean air,
			boolean actionBar) {
		return hotbarBottom(guiHeight, hasStatusBars, statusRows, armor, air, actionBar, false, 0);
	}

	/**
	 * 上中央に置くものの上端の最小値（ボスのバーの下から始める）。バーが無ければ 0。
	 * 本体は、バーの位置が画面の高さの 1/3 以上になったらそれ以降を描かない。
	 */
	public static int topCenterStart(int bossBars, int guiHeight) {
		int shown = 0;
		int y = BOSS_BAR_FIRST_TOP;
		for (int i = 0; i < bossBars; i++) {
			if (y >= guiHeight / 3) {
				break;
			}
			shown++;
			y += BOSS_BAR_STEP;
		}
		if (shown == 0) {
			return 0;
		}
		// 最後のバーの下端（上端 + バーの高さ 5）の少し下
		return BOSS_BAR_FIRST_TOP + BOSS_BAR_STEP * (shown - 1) + 5 + GAP;
	}
}
