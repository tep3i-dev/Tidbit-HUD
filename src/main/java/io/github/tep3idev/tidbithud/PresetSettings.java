package io.github.tep3idev.tidbithud;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 自分のプリセットに保存する中身: パーツの一覧（オフのパーツも）・全体の見た目・時計の時刻。
 * HUD 全体の表示/非表示は持たない。Gson がそのまま読み書きする（読んだあとは {@link #normalize()} を通す）。
 */
public final class PresetSettings {
	/** パーツのオプションの値の長さの上限（知っている値はどれもこれより短い）。 */
	static final int OPTION_VALUE_MAX = 32;

	public List<HudPart> parts;
	/** 画面の端からの距離。 */
	public int margin = HudAnchor.MARGIN_DEFAULT;
	/** 文字の色（RGB）。 */
	public int color = 0xE8E8E8;
	/** 縁取り・影とフォントの名前（client の列挙の名前。知らない名前は client 側で既定にする）。 */
	public String edge;
	public boolean mono;
	public String font;
	public boolean background;
	public int opacity = 40;
	public SlowLifeClock slowLifeClock = SlowLifeClock.GAME;

	public PresetSettings() {
	}

	/** 値を範囲に収め、パーツの知らないオプションと長すぎる値を捨てる。 */
	public void normalize() {
		parts = HudParts.normalize(parts);
		for (HudPart part : parts) {
			part.options.entrySet().removeIf(e -> !HudPart.OPTION_KEYS.contains(e.getKey())
					|| e.getValue().length() > OPTION_VALUE_MAX);
		}
		margin = HudAnchor.clampMargin(margin);
		color = LookRanges.rgb(color);
		opacity = LookRanges.opacity(opacity);
		slowLifeClock = SlowLifeClock.orDefault(slowLifeClock);
	}

	/** パーツまで写した複製。 */
	public PresetSettings copy() {
		PresetSettings copy = new PresetSettings();
		copy.parts = parts == null ? null : HudParts.copyOf(parts);
		copy.margin = margin;
		copy.color = color;
		copy.edge = edge;
		copy.mono = mono;
		copy.font = font;
		copy.background = background;
		copy.opacity = opacity;
		copy.slowLifeClock = slowLifeClock;
		return copy;
	}

	/** 保存する中身がすべて同じか（パーツはオフのものも順番どおりに比べる）。 */
	public boolean sameAs(PresetSettings other) {
		if (other == null || margin != other.margin || color != other.color || mono != other.mono
				|| background != other.background || opacity != other.opacity || slowLifeClock != other.slowLifeClock
				|| !Objects.equals(edge, other.edge) || !Objects.equals(font, other.font)) {
			return false;
		}
		List<HudPart> a = parts == null ? new ArrayList<>() : parts;
		List<HudPart> b = other.parts == null ? new ArrayList<>() : other.parts;
		if (a.size() != b.size()) {
			return false;
		}
		for (int i = 0; i < a.size(); i++) {
			if (!a.get(i).sameAs(b.get(i))) {
				return false;
			}
		}
		return true;
	}
}
