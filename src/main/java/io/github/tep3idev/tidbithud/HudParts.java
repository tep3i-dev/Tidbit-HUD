package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.List;

/** パーツの一覧に対する操作（既定・読み込み後の修正・並べ替え・追加）。Minecraft に依らない純粋な関数。 */
public final class HudParts {
	/** 一覧に持てるパーツの数の上限（壊れた設定を防ぐ）。 */
	public static final int MAX = 64;

	private HudParts() {
	}

	/** 新しい設定の既定（プリセット「初期状態」）。左上に座標（ネザー換算なし、X・Y・Z も文字の色）と日数・時刻を文字だけで。 */
	public static List<HudPart> defaults() {
		List<HudPart> parts = new ArrayList<>();
		parts.add(HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.TEXT, 100).with(HudPart.OPT_NETHER, HudPart.OFF)
				.with(HudPart.OPT_AXIS_COLOR, HudPart.OFF));
		parts.add(HudPart.of(PartKind.TIME, HudAnchor.TOP_LEFT, PartLook.TEXT, 100));
		return parts;
	}

	/**
	 * プリセット「別カード」のパーツ。左上に座標・向き・バイオーム（カード）、右上に日数と時刻・日の出日没（カード）、
	 * コンパスと FPS は用意だけしてオフ。
	 */
	public static List<HudPart> cards() {
		List<HudPart> parts = new ArrayList<>();
		parts.add(HudPart.of(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.CARD, 100));
		parts.add(HudPart.of(PartKind.FACING, HudAnchor.TOP_LEFT, PartLook.CARD, 100));
		parts.add(HudPart.of(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.CARD, 100));
		parts.add(HudPart.of(PartKind.TIME, HudAnchor.TOP_RIGHT, PartLook.CARD, 100));
		parts.add(HudPart.of(PartKind.SUN, HudAnchor.TOP_RIGHT, PartLook.CARD, 100));
		parts.add(HudPart.of(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100).disabled());
		parts.add(HudPart.of(PartKind.FPS, HudAnchor.BOTTOM_RIGHT, PartLook.TEXT, 100).disabled());
		return parts;
	}

	/** 「パーツを追加」で作る新しいパーツ（種類ごとの既定の置き場所・見た目）。 */
	public static HudPart create(PartKind kind) {
		return switch (kind) {
			case COMPASS -> HudPart.of(kind, HudAnchor.TOP, PartLook.CARD, 100);
			case GROUP -> HudPart.of(kind, HudAnchor.TOP_LEFT, PartLook.LINE, 100).withItems(PartKind.COORDS, PartKind.TIME);
			case FPS, REAL -> HudPart.of(kind, HudAnchor.TOP_RIGHT, PartLook.TEXT, 100);
			default -> HudPart.of(kind, HudAnchor.TOP_LEFT, PartLook.CARD, 100);
		};
	}

	/**
	 * 保存された一覧を直す。null は既定、種類が分からないパーツ・null は捨て、各パーツの壊れた値を直す。
	 * 上限（{@link #MAX}）を超えた分は捨てる。返す一覧は新しい ArrayList。
	 */
	public static List<HudPart> normalize(List<HudPart> saved) {
		if (saved == null) {
			return defaults();
		}
		List<HudPart> result = new ArrayList<>();
		for (HudPart part : saved) {
			if (part == null || part.kind == null || result.size() >= MAX) {
				continue;
			}
			part.normalize();
			result.add(part);
		}
		return result;
	}

	/**
	 * schema 5 までの全体の設定「座標の X・Y・Z も文字の色にする」を、パーツごとの設定へ移す。plain が true のときだけ、
	 * 座標を含むすべてのパーツ（オフのパーツ・グループも）の色分けを off にする。false・null（移行済み・新規）は何も入れない。
	 */
	public static void moveAxisColor(Boolean plain, List<HudPart> parts) {
		if (!Boolean.TRUE.equals(plain)) {
			return;
		}
		for (HudPart part : parts) {
			if (part.infoKinds().contains(PartKind.COORDS)) {
				part.options.put(HudPart.OPT_AXIS_COLOR, HudPart.OFF);
			}
		}
	}

	/** index のパーツを 1 つ上（delta = -1）か下（+1）へ動かす。端なら何もせず false。 */
	public static boolean move(List<HudPart> parts, int index, int delta) {
		int to = index + delta;
		if (index < 0 || index >= parts.size() || to < 0 || to >= parts.size()) {
			return false;
		}
		HudPart part = parts.get(index);
		parts.set(index, parts.get(to));
		parts.set(to, part);
		return true;
	}

	/** 一覧の写し（プリセット用。パーツも写す）。 */
	public static List<HudPart> copyOf(List<HudPart> parts) {
		List<HudPart> copy = new ArrayList<>();
		for (HudPart part : parts) {
			copy.add(part.copy());
		}
		return copy;
	}

	/** 表示中（enabled）のパーツだけの写し。プリセットの比較用。 */
	public static List<HudPart> enabledOnly(List<HudPart> parts) {
		List<HudPart> list = new ArrayList<>();
		for (HudPart part : parts) {
			if (part.enabled) {
				list.add(part);
			}
		}
		return list;
	}

	/** 2 つの一覧の、表示中のパーツが（順番も）同じか。 */
	public static boolean sameEnabled(List<HudPart> a, List<HudPart> b) {
		return sameEnabled(a, b, 0);
	}

	/** {@link #sameEnabled(List, List)} の、大きさ（%）が sizeTolerance 以内の違いなら同じとする版。 */
	public static boolean sameEnabled(List<HudPart> a, List<HudPart> b, int sizeTolerance) {
		List<HudPart> x = enabledOnly(a);
		List<HudPart> y = enabledOnly(b);
		if (x.size() != y.size()) {
			return false;
		}
		for (int i = 0; i < x.size(); i++) {
			if (!x.get(i).sameAs(y.get(i), sizeTolerance)) {
				return false;
			}
		}
		return true;
	}
}
