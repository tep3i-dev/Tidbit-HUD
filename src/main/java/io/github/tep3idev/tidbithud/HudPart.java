package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import io.github.tep3idev.tidbithud.HudMath.CompassNotation;

/**
 * パーツ 1 つぶんの設定（保存の形）。Minecraft に依らない純粋なクラスで、Gson がそのまま読み書きする。
 * 同じ置き場所のパーツは、設定の parts の順に上から積む。
 *
 * <p>保存の形は {@code {kind, enabled, anchor, look, sizePercent, dx, dy, options, items}}。
 * 知らない名前（消えた種類・壊れた値）が入っていても読み込みが落ちないよう、{@link #normalize()} が直す。
 */
public final class HudPart {
	public static final int OFFSET_MAX = 400;

	/** options のキー。値は文字列（無ければ既定）。 */
	public static final String OPT_NETHER = "nether";
	public static final String OPT_NOTATION = "notation";
	public static final String OPT_DESIGN = "design";
	/** 段 6b: バイオーム名（JA / EN / ID）、FPS の色分け（on / off）、明るさの「敵が湧く」（on / off）、日数と時刻（BOTH / DAY / TIME）。 */
	public static final String OPT_BIOME_NAME = "biomeName";
	public static final String OPT_FPS_COLOR = "fpsColor";
	public static final String OPT_SPAWN_LABEL = "spawnLabel";
	public static final String OPT_DAY_TIME = "dayTime";
	/** FPS を小数点 1 位まで出す（on / off。既定 off）。 */
	public static final String OPT_FPS_DECIMAL = "fpsDecimal";
	/** 座標の X・Y・Z の文字を赤・緑・青に色分けする（on / off。既定 on。off なら文字の色のまま）。 */
	public static final String OPT_AXIS_COLOR = "axisColor";
	/** 方位磁針の横に方角の文字を出す（on / off。既定 on）。コンパスのデザインが方位磁針のときだけ効く。 */
	public static final String OPT_HEADING_LABEL = "headingLabel";
	/** 方位磁針の見た目（RING / FLAT / DIAL。既定 RING）。コンパスのデザインが方位磁針のときだけ効く。 */
	public static final String OPT_NEEDLE_STYLE = "needleStyle";
	public static final String ON = "on";
	public static final String OFF = "off";
	/** 知っている options のキー（プリセットの読み込みでは、ほかのキーは捨てる）。キーを足したらここにも足す。 */
	static final Set<String> OPTION_KEYS = Set.of(OPT_NETHER, OPT_NOTATION, OPT_DESIGN, OPT_BIOME_NAME, OPT_FPS_COLOR,
			OPT_SPAWN_LABEL, OPT_DAY_TIME, OPT_FPS_DECIMAL, OPT_AXIS_COLOR, OPT_HEADING_LABEL, OPT_NEEDLE_STYLE);

	/**
	 * 表記を選んでいないパーツが使う表記の供給元。client の初期化で、ゲームの言語に合わせるものに差し替える
	 * （設定ファイルには書かないので、言語を切り替えれば再起動せずに追従する）。
	 */
	public static Supplier<CompassNotation> defaultNotation = () -> CompassNotation.JAPANESE;

	public PartKind kind;
	public boolean enabled = true;
	public HudAnchor anchor = HudAnchor.TOP_LEFT;
	/** カード・文字だけ・1 行（コンパスでは使わない）。 */
	public PartLook look = PartLook.CARD;
	/** 文字の大きさ（%）。画素の倍率に直す仕組みは {@link TextScale}。 */
	public int sizePercent = TextScale.NORMAL_PERCENT;
	/** 置き場所からの微調整（GUI の px。右・下が正）。 */
	public int dx;
	public int dy;
	/**
	 * パーツごとの切り替え（nether: on/off、notation: JAPANESE/ENGLISH/XZ、design: コンパスのデザイン、
	 * needleStyle: 方位磁針の見た目、biomeName: JA/EN/ID、axisColor・fpsColor・fpsDecimal・spawnLabel・headingLabel: on/off、
	 * dayTime: BOTH/DAY/TIME）。グループの中の情報にも効く。
	 */
	public Map<String, String> options = new LinkedHashMap<>();
	/** GROUP だけ: まとめる情報（上から）。ほかの種類では null。 */
	public List<PartKind> items;

	public HudPart() {
	}

	public HudPart(PartKind kind, HudAnchor anchor, PartLook look, int sizePercent) {
		this.kind = kind;
		this.anchor = anchor;
		this.look = look;
		this.sizePercent = sizePercent;
		if (kind == PartKind.GROUP) {
			items = new ArrayList<>();
		}
	}

	/** 置き場所・見た目・大きさを決めたパーツ。 */
	public static HudPart of(PartKind kind, HudAnchor anchor, PartLook look, int sizePercent) {
		return new HudPart(kind, anchor, look, sizePercent);
	}

	/** 値を変えたコピー用の書き方: パーツにオプションを 1 つ足して返す。 */
	public HudPart with(String key, String value) {
		options.put(key, value);
		return this;
	}

	/** グループのまとめる情報を決めて返す。 */
	public HudPart withItems(PartKind... kinds) {
		items = new ArrayList<>(List.of(kinds));
		return this;
	}

	public HudPart disabled() {
		enabled = false;
		return this;
	}

	public HudPart offset(int dx, int dy) {
		this.dx = dx;
		this.dy = dy;
		return this;
	}

	/** このパーツが出す情報（1 つの情報なら自分、グループなら items、コンパスは空）。 */
	public List<PartKind> infoKinds() {
		if (kind == null) {
			return List.of();
		}
		if (kind == PartKind.GROUP) {
			return items == null ? List.of() : items;
		}
		return kind.isInfo() ? List.of(kind) : List.of();
	}

	// ---- オプション ----

	public String option(String key, String fallback) {
		String value = options == null ? null : options.get(key);
		return value == null ? fallback : value;
	}

	/** ネザー換算を出すか（既定は出す）。座標の情報に効く。 */
	public boolean nether() {
		return !OFF.equals(option(OPT_NETHER, ON));
	}

	/** 座標の X・Y・Z の文字を色分けするか（既定は色分け。off なら文字の色のまま）。座標の情報に効く。 */
	public boolean axisColor() {
		return !OFF.equals(option(OPT_AXIS_COLOR, ON));
	}

	/** 方角の表記（向きの行・コンパスの目盛り）。 */
	public CompassNotation notation() {
		return parseNotation(option(OPT_NOTATION, null));
	}

	/** コンパスのデザイン。 */
	public CompassDesign design() {
		return parseDesign(option(OPT_DESIGN, null));
	}

	/** 方位磁針の見た目（既定はリング）。 */
	public NeedleStyle needleStyle() {
		return NeedleStyle.parse(option(OPT_NEEDLE_STYLE, null));
	}

	/** 方位磁針の横に方角の文字を出すか（既定は出す）。 */
	public boolean headingLabel() {
		return !OFF.equals(option(OPT_HEADING_LABEL, ON));
	}

	/** バイオーム名の出し方（既定は翻訳名）。バイオームの情報に効く。 */
	public BiomeNameMode biomeName() {
		return BiomeNameMode.parse(option(OPT_BIOME_NAME, null));
	}

	/** FPS を速さで色分けするか（既定は色分け。off なら文字の色のまま）。 */
	public boolean fpsColor() {
		return !OFF.equals(option(OPT_FPS_COLOR, ON));
	}

	/** FPS を小数点 1 位まで出すか（既定は整数）。 */
	public boolean fpsDecimal() {
		return ON.equals(option(OPT_FPS_DECIMAL, OFF));
	}

	/** 明るさが 0 のときの「敵が湧く」の札を出すか（既定は出す。off なら数値だけ）。 */
	public boolean spawnLabel() {
		return !OFF.equals(option(OPT_SPAWN_LABEL, ON));
	}

	/** 日数と時刻の出し方（既定は両方）。 */
	public DayTimeMode dayTime() {
		return DayTimeMode.parse(option(OPT_DAY_TIME, null));
	}

	/** 表記の名前。無い・知らない名前は、選んでいないのと同じ（{@link #defaultNotation}）。 */
	public static CompassNotation parseNotation(String name) {
		CompassNotation notation = explicitNotation(name);
		return notation != null ? notation : defaultNotation.get();
	}

	/** 表記の名前を読む。無い・知らない名前は null。 */
	static CompassNotation explicitNotation(String name) {
		if (name != null) {
			try {
				return CompassNotation.valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない名前
			}
		}
		return null;
	}

	public static CompassDesign parseDesign(String name) {
		if (name != null) {
			try {
				return CompassDesign.valueOf(name);
			} catch (IllegalArgumentException e) {
				// 知らない名前（廃止した THREE・RING も）はシンプル
			}
		}
		return CompassDesign.BAND;
	}

	// ---- 直す・比べる・写す ----

	/** 壊れた値を直す。種類が分からない（kind が null）パーツは {@link HudParts#normalize} が捨てる。 */
	public void normalize() {
		if (anchor == null) {
			anchor = HudAnchor.TOP_LEFT;
		}
		if (look == null) {
			look = PartLook.CARD;
		}
		sizePercent = TextScale.clampPercent(sizePercent);
		dx = Math.max(-OFFSET_MAX, Math.min(OFFSET_MAX, dx));
		dy = Math.max(-OFFSET_MAX, Math.min(OFFSET_MAX, dy));
		Map<String, String> fixed = new LinkedHashMap<>();
		if (options != null) {
			for (Map.Entry<String, String> entry : options.entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null) {
					fixed.put(entry.getKey(), entry.getValue());
				}
			}
		}
		options = fixed;
		if (kind == PartKind.GROUP) {
			List<PartKind> fixedItems = new ArrayList<>();
			if (items != null) {
				for (PartKind item : items) {
					if (item != null && item.isInfo() && !fixedItems.contains(item)) {
						fixedItems.add(item);
					}
				}
			}
			items = fixedItems;
		} else {
			items = null;
		}
	}

	public HudPart copy() {
		HudPart copy = new HudPart();
		copy.kind = kind;
		copy.enabled = enabled;
		copy.anchor = anchor;
		copy.look = look;
		copy.sizePercent = sizePercent;
		copy.dx = dx;
		copy.dy = dy;
		copy.options = new LinkedHashMap<>(options == null ? Map.of() : options);
		copy.items = items == null ? null : new ArrayList<>(items);
		return copy;
	}

	/** 設定の値が同じか（プリセットの「適用中」の判定用）。オプションは既定の値に直してから比べる。 */
	public boolean sameAs(HudPart other) {
		return sameAs(other, 0);
	}

	/** {@link #sameAs(HudPart)} の、大きさ（%）が sizeTolerance 以内の違いなら同じとする版。 */
	public boolean sameAs(HudPart other, int sizeTolerance) {
		return other != null && kind == other.kind && enabled == other.enabled && anchor == other.anchor
				&& look == other.look && Math.abs(sizePercent - other.sizePercent) <= sizeTolerance && dx == other.dx && dy == other.dy
				&& nether() == other.nether() && axisColor() == other.axisColor() && notation() == other.notation()
				&& design() == other.design() && headingLabel() == other.headingLabel()
				&& needleStyle() == other.needleStyle()
				&& biomeName() == other.biomeName() && fpsColor() == other.fpsColor() && fpsDecimal() == other.fpsDecimal()
				&& spawnLabel() == other.spawnLabel() && dayTime() == other.dayTime()
				&& Objects.equals(items, other.items);
	}
}
