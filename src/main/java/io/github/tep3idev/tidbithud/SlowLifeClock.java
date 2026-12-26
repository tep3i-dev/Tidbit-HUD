package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.List;

/**
 * 時計のプリセットで、左上に大きく（150%）出す時刻。リアル（PC の時計）かゲーム内か。
 * 大きい時刻の下に、残りの時刻・日没までを小さく（50%）積む。ゲーム内の時刻は時刻だけ（日数は出さない）。
 */
public enum SlowLifeClock {
	// 宣言の順が設定画面のボタンの並び（左がゲーム内、右がリアル）
	GAME("game"),
	REAL("real");

	/** 大きく出すパーツの大きさ（%）。 */
	public static final int BIG_PERCENT = 150;

	/** 大きく出さないパーツの大きさ（%）。 */
	public static final int SMALL_PERCENT = 50;

	/** lang のキーに使う名前。 */
	public final String id;

	SlowLifeClock(String id) {
		this.id = id;
	}

	/** 左上に積むパーツの種類（上から）。 */
	public List<PartKind> kinds() {
		return this == REAL ? List.of(PartKind.REAL, PartKind.TIME, PartKind.SUN)
				: List.of(PartKind.TIME, PartKind.SUN, PartKind.REAL);
	}

	/** 大きく出すパーツの種類。 */
	public PartKind bigKind() {
		return this == REAL ? PartKind.REAL : PartKind.TIME;
	}

	/** プリセット用のパーツ: 左上に文字だけで積み、大きく出す 1 つだけ 150%、ほかは 50%。ゲーム内の時刻は時刻だけ。 */
	public List<HudPart> parts() {
		List<HudPart> parts = new ArrayList<>();
		for (PartKind kind : kinds()) {
			HudPart part = HudPart.of(kind, HudAnchor.TOP_LEFT, PartLook.TEXT,
					kind == bigKind() ? BIG_PERCENT : SMALL_PERCENT);
			if (kind == PartKind.TIME) {
				part.with(HudPart.OPT_DAY_TIME, DayTimeMode.TIME.name());
			}
			parts.add(part);
		}
		return parts;
	}

	/** もう一方（切り替え用）。 */
	public SlowLifeClock other() {
		return this == REAL ? GAME : REAL;
	}

	/** 設定に無い（null）ときはゲーム内。 */
	public static SlowLifeClock orDefault(SlowLifeClock value) {
		return value == null ? GAME : value;
	}
}
