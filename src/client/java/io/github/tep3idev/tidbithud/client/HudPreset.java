package io.github.tep3idev.tidbithud.client;

import java.util.ArrayList;
import java.util.List;

import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.SlowLifeClock;
import io.github.tep3idev.tidbithud.TextScale;

/**
 * 設定画面の「プリセット」。押すと、パーツの一覧がそのプリセットの組み合わせに丸ごと置き換わる
 * （そのあとパーツのタブで自由に直せる。直すと「適用中」は外れる）。文字だけ・1 行に敷く板はオフにする
 * （プリセットの「文字だけ」が板つきにならないように）。文字の色・フォント・板の濃さ・端からの距離は変えない。
 * 「適用中」は、表示中のパーツの組み合わせ（順番も）と、文字だけ・1 行の板の有無が同じかどうかで判定する。
 */
public enum HudPreset {
	/** 初期状態: 新しい設定の既定と同じ組み合わせ（{@link HudParts#defaults()}）。左上に座標と時刻を文字だけで。 */
	DEFAULT("default"),
	/** 別カード: パーツごとのカード（{@link HudParts#cards()}。オフで用意してあるパーツも含む）。 */
	CARDS("cards"),
	/** ホットバー: ホットバーの上に座標と時刻を 1 行で（体力・満腹度の行の少し上）。 */
	SUBTLE("subtle"),
	/** フィールド探索: 情報は右下のカードに寄せる。 */
	FIELD("field"),
	/** 時計: 左上に時刻を大きく（リアルかゲーム内かは {@link TidbitHudConfig#slowLifeClock}）。 */
	SLOW_LIFE("slowlife"),
	/** コンパス: 向きは画面上の帯、数字は左上に少しだけ。 */
	COMPASS("compass"),
	/** 湧きつぶし・明るさ確認: 方角は XZ 表記、明るさは上。 */
	BUILD("build"),
	/** ヘッダー: 場所と時刻を 1 行で、FPS とリアル時刻は右上に小さく。 */
	STREAM("stream");

	/** lang のキーに使う名前（tidbithud.config.preset.<id>）。 */
	public final String id;

	HudPreset(String id) {
		this.id = id;
	}

	private static HudPart part(PartKind kind, HudAnchor anchor, PartLook look, int size) {
		return HudPart.of(kind, anchor, look, size);
	}

	/** このプリセットのパーツ（新しく作る。時計だけ、設定の「大きく出す時刻」で形が変わる）。 */
	public List<HudPart> parts(TidbitHudConfig config) {
		List<HudPart> parts = new ArrayList<>();
		switch (this) {
			case DEFAULT -> parts.addAll(HudParts.defaults());
			case CARDS -> parts.addAll(HudParts.cards());
			case SUBTLE -> parts.add(part(PartKind.GROUP, HudAnchor.HOTBAR, PartLook.LINE, 85)
					.withItems(PartKind.COORDS, PartKind.TIME));
			case FIELD -> parts.add(part(PartKind.GROUP, HudAnchor.BOTTOM_RIGHT, PartLook.CARD, 100)
					.withItems(PartKind.TIME, PartKind.SUN, PartKind.FACING, PartKind.COORDS, PartKind.BIOME));
			case SLOW_LIFE -> parts.addAll(SlowLifeClock.orDefault(config.slowLifeClock).parts());
			case COMPASS -> {
				parts.add(part(PartKind.COMPASS, HudAnchor.TOP, PartLook.CARD, 100));
				parts.add(part(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.TEXT, 100));
				parts.add(part(PartKind.BIOME, HudAnchor.TOP_LEFT, PartLook.TEXT, 100));
			}
			case BUILD -> {
				parts.add(part(PartKind.COORDS, HudAnchor.TOP_LEFT, PartLook.CARD, 100));
				parts.add(part(PartKind.FACING, HudAnchor.TOP_LEFT, PartLook.CARD, 100).with(HudPart.OPT_NOTATION,
						CompassNotation.XZ.name()));
				parts.add(part(PartKind.LIGHT, HudAnchor.TOP, PartLook.CARD, 100));
			}
			case STREAM -> {
				parts.add(part(PartKind.GROUP, HudAnchor.TOP_LEFT, PartLook.LINE, 85).withItems(PartKind.COORDS,
						PartKind.BIOME, PartKind.TIME));
				parts.add(part(PartKind.FPS, HudAnchor.TOP_RIGHT, PartLook.TEXT, 67));
				parts.add(part(PartKind.REAL, HudAnchor.TOP_RIGHT, PartLook.TEXT, 67));
			}
		}
		for (HudPart part : parts) {
			part.normalize();
		}
		return parts;
	}

	/**
	 * パーツの一覧をこのプリセットに置き換え、文字だけ・1 行の板をオフにする。大きさは、いまの GUI スケールで「少しにじむ」値（85% など）なら、
	 * 近い（{@link TextScale#SNAP_MAX_SHIFT} % 以内の）くっきりの値に寄せる。
	 */
	public void apply(TidbitHudConfig config) {
		apply(config, HudRenderer.guiScale());
	}

	/** {@link #apply(TidbitHudConfig)} の、GUI スケールを渡す版。 */
	public void apply(TidbitHudConfig config, int guiScale) {
		List<HudPart> parts = parts(config);
		for (HudPart part : parts) {
			part.sizePercent = TextScale.snapToCrisp(part.sizePercent, guiScale, TextScale.SNAP_MAX_SHIFT);
		}
		config.parts = parts;
		config.background.enabled = false;
	}

	/** いまの設定がこのプリセットと同じか（表示中のパーツの組み合わせ・順番・見た目・大きさ・置き場所・切り替え）。 */
	public boolean matches(TidbitHudConfig config) {
		List<HudPart> parts = parts(config);
		if (config.background.enabled && HudParts.enabledOnly(parts).stream().anyMatch(part -> part.look != PartLook.CARD)) {
			// 文字だけ・1 行に板が敷いてあると、プリセットの見た目と違う（カードだけのプリセットには効かない）
			return false;
		}
		// 大きさは、適用したときの GUI スケールで寄せた分（apply）の違いを許す
		return HudParts.sameEnabled(config.parts, parts, TextScale.SNAP_MAX_SHIFT);
	}
}
