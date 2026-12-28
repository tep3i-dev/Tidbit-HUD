package io.github.tep3idev.tidbithud.client;

import java.util.List;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import io.github.tep3idev.tidbithud.ColorInput;
import io.github.tep3idev.tidbithud.HsvColor;
import io.github.tep3idev.tidbithud.NudgeInput;
import io.github.tep3idev.tidbithud.PresetNames;

/**
 * 設定画面で使う部品。バニラの AbstractButton / AbstractSliderButton を土台にして、
 * フォーカス（Tab）・クリック・矢印キーなどはバニラの動きのまま、見た目だけ描き直している。
 */
final class ConfigWidgets {
	/** 部品の高さ（タブ・選択ボタン・色見本・スライダー・スイッチ・下のボタンで共通）。 */
	static final int HEIGHT = 16;
	/** 部品どうしのすき間。余白はすべて 4 の倍数。 */
	static final int GAP = 4;

	static final int TEXT = 0xFFE8E8E8;
	static final int MUTED = 0xFFA0A8B4;
	static final int ACCENT = 0xFF64B5F6;
	/** スライダーのつまみ（文字の後ろに描くので、白い文字が読める中くらいの青）。 */
	static final int KNOB = 0xFF3F78A8;
	static final int KNOB_LIT = 0xFF5B93C4;
	static final int ON = 0xFF4E9F6A;
	static final int WARN = 0xFFE89B5A;
	/** 重なっているキーの表示（縁と文字）。 */
	static final int ERROR = 0xFFFF6B6B;
	static final int BG = 0xFF1E222B;
	static final int BG_HOVER = 0xFF2B313D;
	static final int BG_SELECTED = 0xFF21405F;
	static final int BORDER = 0xFF3A3F4A;
	static final int DISABLED = 0xFF5C616B;
	/** 消す操作の確かめのボタンの塗り（HUD の「敵が湧く」の札と同じ赤）・ホバー中の塗り・縁。 */
	static final int DANGER = HudRows.BADGE_BACKGROUND;
	static final int DANGER_HOVER = 0xFFBF524F;
	static final int DANGER_BORDER = 0xFFE88A86;
	/** 選ばれていない部品の文字色。 */
	static final int TEXT_IDLE = 0xFFC4CAD2;

	private ConfigWidgets() {
	}

	/**
	 * 幅 maxW の枠に文字を描く（top は文字の上端の y）。広すぎるときは縮めず、枠で切る
	 * （ドットを小数倍にすると欠けるため）。
	 */
	static void label(GuiGraphicsExtractor g, Font font, Component text, int x, int top, int maxW, int color,
			boolean center) {
		label(g, font, text, x, top, maxW, color, center, false);
	}

	/** shadow = true のとき、文字に影をつける（つまみなど、明るい部品の上に重なる文字用）。 */
	static void label(GuiGraphicsExtractor g, Font font, Component text, int x, int top, int maxW, int color,
			boolean center, boolean shadow) {
		int w = UiText.width(font, text);
		int left = center && w < maxW ? x + (maxW - w) / 2 : x;
		if (w > maxW) {
			g.enableScissor(x, top - 1, x + maxW, top + UiText.lineHeight() + 1);
			UiText.draw(g, font, text, left, top, color, shadow);
			g.disableScissor();
		} else {
			UiText.draw(g, font, text, left, top, color, shadow);
		}
	}

	/** 押すと action を実行するボタンの土台。 */
	abstract static class Base extends AbstractButton {
		private final Runnable action;

		Base(int width, int height, Component message, Runnable action) {
			super(0, 0, width, height, message);
			this.action = action;
		}

		@Override
		public void onPress(InputWithModifiers input) {
			action.run();
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}

		protected Font font() {
			return Minecraft.getInstance().font;
		}

		/** 背景と縁。ホバー・キーボードのフォーカスのときは縁を明るくする。 */
		protected void frame(GuiGraphicsExtractor g, int background, int border) {
			g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), background);
			g.outline(getX(), getY(), getWidth(), getHeight(), isActive() && isHighlighted() ? TEXT : border);
		}
	}

	/** オン/オフのスイッチ。 */
	static final class Switch extends Base {
		static final int WIDTH = 28;
		static final int HEIGHT = ConfigWidgets.HEIGHT;
		private final BooleanSupplier state;

		Switch(Component label, BooleanSupplier state, Runnable toggle) {
			super(WIDTH, HEIGHT, label, toggle);
			this.state = state;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean on = state.getAsBoolean();
			int x = getX();
			int y = getY();
			int track = on ? (active ? ON : 0xFF2A5A3C) : (active ? 0xFF3A404C : 0xFF2A2E36);
			frame(g, track, BORDER);
			int knob = getHeight() - 6;
			int kx = on ? x + getWidth() - 3 - knob : x + 3;
			g.fill(kx, y + 3, kx + knob, y + 3 + knob, active ? TEXT : 0xFF9AA0AA);
		}
	}

	/** 並び順の ▲ / ▼ の小さなボタン。端（これ以上動かせない）では押せず、暗く描く。 */
	static final class Arrow extends Base {
		static final int WIDTH = 16;
		static final int HEIGHT = 12;
		private final boolean up;

		Arrow(boolean up, Component label, Runnable action) {
			super(WIDTH, HEIGHT, label, action);
			this.up = up;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean lit = isActive();
			frame(g, !lit ? 0xFF181B21 : (isHighlighted() ? BG_HOVER : BG), !lit ? 0xFF2A2E36 : BORDER);
			int color = lit ? TEXT : DISABLED;
			// 幅 7・高さ 4 の三角を中央に（1・3・5・7 画素の 4 行）
			int cx = getX() + getWidth() / 2;
			int top = getY() + (getHeight() - 4) / 2;
			for (int row = 0; row < 4; row++) {
				int half = up ? row : 3 - row;
				g.fill(cx - half, top + row, cx + half + 1, top + row + 1, color);
			}
		}
	}

	/** 選択肢の 1 つ（スタイル・文字の大きさ）。選ばれているものは強調する。 */
	static final class Choice extends Base {
		private final BooleanSupplier selected;
		/** 押せないときに薄く描くか。 */
		private boolean dimWhenInactive;
		/** もう一度押すと実行する状態（縁の色で知らせる）。 */
		private boolean warn;
		/** 消す操作の確かめ（全体を赤く塗る）。 */
		private boolean danger;

		Choice(int width, int height, Component label, BooleanSupplier selected, Runnable action) {
			super(width, height, label, action);
			this.selected = selected;
		}

		Choice dimWhenInactive() {
			dimWhenInactive = true;
			return this;
		}

		void warn(boolean warn) {
			this.warn = warn;
			this.danger = false;
		}

		void danger() {
			this.danger = true;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			boolean dim = dimWhenInactive && !isActive();
			if (dim) {
				frame(g, 0xFF181B21, 0xFF2A2E36);
			} else if (danger) {
				frame(g, isHighlighted() ? DANGER_HOVER : DANGER, DANGER_BORDER);
				g.outline(getX(), getY(), getWidth(), getHeight(), DANGER_BORDER);
			} else if (warn) {
				frame(g, isHighlighted() ? BG_HOVER : BG, WARN);
				// frame は、ホバー中の縁を白にするので描き直す
				g.outline(getX(), getY(), getWidth(), getHeight(), WARN);
			} else {
				frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			}
			Font font = font();
			label(g, font, getMessage(), getX() + 4, getY() + UiText.centerTop(getHeight()), getWidth() - 8,
					dim ? DISABLED : danger ? HudRows.COLOR_BADGE : sel ? TEXT : TEXT_IDLE, true);
		}
	}

	/**
	 * キー割り当てのボタン。押すと入力待ちになる（割り当ては画面側）。ほかの操作と重なっているときは赤くする。
	 * 読み上げの名前（message）には操作の名前も入れ、ボタンに描くのはキーの名前だけ。
	 */
	static final class KeyButton extends Base {
		private final Component keyName;
		private final Component prompt;
		private final BooleanSupplier listening;
		private final boolean conflict;

		KeyButton(int width, Component narration, Component keyName, Component prompt, boolean conflict,
				BooleanSupplier listening, Runnable action) {
			super(width, ConfigWidgets.HEIGHT, narration, action);
			this.keyName = keyName;
			this.prompt = prompt;
			this.conflict = conflict;
			this.listening = listening;
		}

		/** 入力待ちの間は、キーを画面に渡してもらう（ゲームの共通のキーに先に取られないように）。 */
		@Override
		public boolean capturesInput() {
			return listening.getAsBoolean();
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean waiting = listening.getAsBoolean();
			frame(g, waiting ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), waiting ? ACCENT : BORDER);
			if (conflict && !waiting) {
				// frame は、ホバー中の縁を白にするので描き直す
				g.outline(getX(), getY(), getWidth(), getHeight(), ERROR);
			}
			label(g, font(), waiting ? prompt : keyName, getX() + 4, getY() + UiText.centerTop(getHeight()),
					getWidth() - 8, waiting ? TEXT : conflict ? ERROR : TEXT_IDLE, true);
		}
	}

	/**
	 * 微調整の値。押す（フォーカスが来る）とその場で打てる欄になる。Enter・フォーカスを失うと確定、Esc（画面側で {@link #cancel}）で取り消し。
	 * 打っている途中の値は設定に書かない。幅は内容の文字幅に合わせる（呼び出し側が {@link #fit} で更新する）。
	 */
	static final class NudgeValue extends AbstractWidget {
		/** 文字の左右の余白。 */
		static final int PAD = 2;
		/** 空や 1 桁でも押せる最低幅。 */
		private static final int MIN_WIDTH = 12;

		private final String axis;
		private final IntSupplier value;
		private final IntConsumer commit;
		/** 打っている途中の文字（入力中でなければ null）。 */
		private String buffer;
		/** 全体が選ばれている（次に打つと置き換わる）。 */
		private boolean allSelected;

		NudgeValue(String axis, IntSupplier value, IntConsumer commit) {
			super(0, 0, MIN_WIDTH, ConfigWidgets.HEIGHT, Component.empty());
			this.axis = axis;
			this.value = value;
			this.commit = commit;
			fit(Minecraft.getInstance().font);
		}

		static int widthFor(Font font, String text) {
			return Math.max(MIN_WIDTH, UiText.width(font, Component.literal(text)) + PAD * 2);
		}

		private String text() {
			return buffer != null ? buffer : NudgeInput.format(value.getAsInt());
		}

		/** 幅と読み上げの名前を、いまの内容に合わせる。 */
		void fit(Font font) {
			setWidth(widthFor(font, text()));
			setMessage(Component.translatable("tidbithud.config.edit.nudge.value", axis, text()));
		}

		boolean isEditing() {
			return buffer != null;
		}

		private void begin() {
			if (buffer == null) {
				buffer = NudgeInput.format(value.getAsInt());
				allSelected = true;
				fit(Minecraft.getInstance().font);
			}
		}

		private void finish() {
			if (buffer == null) {
				return;
			}
			OptionalInt typed = NudgeInput.parse(buffer);
			buffer = null;
			if (typed.isPresent() && typed.getAsInt() != value.getAsInt()) {
				commit.accept(typed.getAsInt());
			}
			fit(Minecraft.getInstance().font);
		}

		void cancel() {
			buffer = null;
			fit(Minecraft.getInstance().font);
		}

		@Override
		public void setFocused(boolean focused) {
			super.setFocused(focused);
			// 文字の入力は、欄にフォーカスがある間だけ受け取る
			Minecraft.getInstance().onTextInputFocusChange(this, focused);
			if (focused) {
				begin();
			} else {
				finish();
			}
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			begin();
		}

		@Override
		public boolean charTyped(CharacterEvent event) {
			String base = buffer == null || allSelected ? "" : buffer;
			int typed = NudgeInput.toHalfWidth(event.codepoint());
			if (NudgeInput.accepts(base, typed)) {
				buffer = base + Character.toString(typed);
				allSelected = false;
				fit(Minecraft.getInstance().font);
			}
			return true;
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (buffer == null) {
				if (event.isConfirmation()) {
					begin();
					return true;
				}
				return false;
			}
			if (event.isConfirmation()) {
				finish();
				return true;
			}
			if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
				if (allSelected) {
					buffer = "";
				} else if (event.key() == InputConstants.KEY_BACKSPACE && !buffer.isEmpty()) {
					buffer = buffer.substring(0, buffer.length() - 1);
				}
				allSelected = false;
				fit(Minecraft.getInstance().font);
				return true;
			}
			// カーソルは末尾だけ。左右の矢印でフォーカスが移らないように受け取る
			if (event.isLeft() || event.isRight()) {
				allSelected = false;
				return true;
			}
			return false;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
			Font font = Minecraft.getInstance().font;
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();
			Component text = Component.literal(text());
			int textW = UiText.width(font, text);
			int textX = x + (w - textW) / 2;
			int textY = y + UiText.centerTop(h);
			if (isEditing()) {
				g.fill(x, y, x + w, y + h, BG);
				g.outline(x, y, w, h, ACCENT);
				if (allSelected) {
					g.fill(textX, textY - 1, textX + textW, textY + UiText.inkHeight() + 1, BG_SELECTED);
				} else if (Util.getMillis() / 500 % 2 == 0) {
					g.fill(textX + textW, textY - 1, textX + textW + 1, textY + UiText.inkHeight() + 1, TEXT);
				}
			} else {
				g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, isHovered() ? ACCENT : isFocused() ? TEXT : DISABLED);
			}
			int color = !isEditing() && value.getAsInt() == 0 ? MUTED : TEXT;
			UiText.draw(g, font, text, textX, textY, color, false);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, getMessage());
		}
	}

	/**
	 * プリセットの名前の欄（バニラの EditBox。日本語入力の変換中の文字も出る）。ふだんは隠れていて、{@link #begin} で出す。
	 * Enter（画面側でフォーカスを外す）・フォーカスを失うと確定、Esc（画面側で {@link #finish}(false)）で取り消し。
	 * 色の欄（{@link HexBox}）は、これを出したままにして使う。
	 */
	static class NameBox extends EditBox {
		private final Consumer<String> commit;
		private final Runnable closed;
		private String initial;
		private boolean editing;
		/** 日本語入力の変換中か。 */
		private boolean composing;

		NameBox(Font font, int width, int height, Component narration, Consumer<String> commit, Runnable closed) {
			super(font, width, height, narration);
			this.commit = commit;
			this.closed = closed;
			this.visible = false;
			setMaxLength(PresetNames.MAX);
		}

		/** 欄を出して、全体を選んだ状態にする（フォーカスは画面側で移す）。 */
		void begin(String name) {
			visible = true;
			editing = true;
			setValue(name);
			initial = getValue();
			moveCursorToEnd(false);
			setHighlightPos(0);
		}

		/** 欄を閉じる。keep なら、変えた名前を確定する。 */
		void finish(boolean keep) {
			if (!editing) {
				return;
			}
			editing = false;
			composing = false;
			visible = false;
			if (keep && !getValue().equals(initial)) {
				commit.accept(getValue());
			}
			closed.run();
		}

		boolean isEditing() {
			return editing;
		}

		boolean isComposing() {
			return composing;
		}

		@Override
		public void setFocused(boolean focused) {
			super.setFocused(focused);
			if (!focused) {
				finish(true);
			}
		}

		@Override
		public boolean preeditUpdated(PreeditEvent event) {
			composing = event != null;
			return super.preeditUpdated(event);
		}
	}

	/**
	 * 文字の色の「#RRGGBB」の欄。いつも出ていて、フォーカスが来ると全体を選んで打てるようになる。
	 * 確定と取り消しは名前の欄と同じ。6 桁の 16 進でなければ、元の色の表示に戻る。
	 */
	static final class HexBox extends NameBox {
		/** 貼り付けた長い文字が 6 桁に切られて通らないように、長めに受ける。 */
		private static final int MAX = 32;
		private final IntSupplier color;

		HexBox(Font font, int width, int height, Component narration, IntSupplier color, IntConsumer commit) {
			super(font, width, height, narration, text -> ColorInput.parse(text).ifPresent(commit), () -> {
			});
			this.color = color;
			this.visible = true;
			setMaxLength(MAX);
			sync();
		}

		/** 打っていないときは、表示をいまの色に合わせる。 */
		void sync() {
			if (!isEditing()) {
				String text = ColorInput.format(color.getAsInt());
				if (!text.equals(getValue())) {
					setValue(text);
				}
			}
		}

		@Override
		void finish(boolean keep) {
			super.finish(keep);
			visible = true;
			sync();
			// 出したままの欄なので、選んだ範囲の色が残らないようにする
			moveCursorToEnd(false);
		}

		@Override
		public void setFocused(boolean focused) {
			if (focused && !isEditing()) {
				begin(ColorInput.format(color.getAsInt()));
			}
			super.setFocused(focused);
		}
	}

	/**
	 * パーツの一覧の 1 行（名前と、置き場所・見た目・大きさの要約）。左にスイッチ、右に ▲▼ を置くので、その幅だけ文字をあける。
	 * オフのパーツは名前を暗くする（選ぶことはできる）。
	 */
	static final class PartRow extends Base {
		private final Supplier<Component> name;
		private final Supplier<Component> summary;
		private final Supplier<Component> shortSummary;
		private final BooleanSupplier selected;
		private final BooleanSupplier shown;
		private final int leftInset;
		private final int rightInset;

		/** shortSummary は、summary が行の幅に入らないときに出す短い要約。 */
		PartRow(int width, int height, Component label, Supplier<Component> name, Supplier<Component> summary,
				Supplier<Component> shortSummary, int leftInset, int rightInset, BooleanSupplier selected,
				BooleanSupplier shown, Runnable action) {
			super(width, height, label, action);
			this.name = name;
			this.summary = summary;
			this.shortSummary = shortSummary;
			this.selected = selected;
			this.shown = shown;
			this.leftInset = leftInset;
			this.rightInset = rightInset;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			Font font = font();
			int lh = UiText.lineHeight();
			int top = getY() + (getHeight() - lh * 2) / 2;
			int x = getX() + leftInset;
			int maxW = getWidth() - leftInset - rightInset;
			boolean on = shown.getAsBoolean();
			label(g, font, name.get(), x, top, maxW, !on ? DISABLED : sel ? TEXT : TEXT_IDLE, false);
			label(g, font, summaryFor(maxW), x, top + lh, maxW, sel ? ACCENT : MUTED, false);
		}

		/** 幅 maxW（GUI の px）の行に出す要約。 */
		private Component summaryFor(int maxW) {
			Component full = summary.get();
			return UiText.width(font(), full) <= maxW ? full : shortSummary.get();
		}
	}

	/** タブ。縦に並べるときは左寄せ、横に並べるときは中央に文字を置く。 */
	static final class TabButton extends Base {
		private final BooleanSupplier selected;
		private final boolean centered;

		TabButton(int width, int height, Component label, boolean centered, BooleanSupplier selected,
				Runnable action) {
			super(width, height, label, action);
			this.selected = selected;
			this.centered = centered;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			Font font = font();
			int pad = centered ? 4 : 6;
			label(g, font, getMessage(), getX() + pad, getY() + UiText.centerTop(getHeight()), getWidth() - pad - 4,
					sel ? TEXT : TEXT_IDLE, centered);
		}
	}

	/** 位置の 3x3 のマスの 1 つ。center のときは照準と重なる印を出し、押せない。 */
	static final class GridCell extends Base {
		private final BooleanSupplier selected;
		private final boolean center;

		GridCell(int width, int height, Component label, boolean center, BooleanSupplier selected,
				Runnable action) {
			super(width, height, label, action);
			this.selected = selected;
			this.center = center;
			this.active = !center;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();
			Font font = font();
			if (center) {
				// 押せない見た目: 斜線のかわりに暗い地と照準の十字
				g.fill(x, y, x + w, y + h, 0xFF15181E);
				g.outline(x, y, w, h, 0xFF2A2E36);
				int cx = x + w / 2;
				int cy = y + h / 2;
				g.fill(cx - 3, cy, cx + 4, cy + 1, DISABLED);
				g.fill(cx, cy - 3, cx + 1, cy + 4, DISABLED);
				return;
			}
			boolean sel = selected.getAsBoolean();
			int bg = !active ? 0xFF181B21 : sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG);
			g.fill(x, y, x + w, y + h, bg);
			g.outline(x, y, w, h, sel ? ACCENT : (isActive() && isHighlighted() ? TEXT : BORDER));
			int color = !active ? DISABLED : sel ? TEXT : TEXT_IDLE;
			label(g, font, getMessage(), x + 2, y + UiText.centerTop(h), w - 4, color, true);
		}
	}

	/** 文字の色の見本。 */
	static final class Swatch extends Base {
		private final int rgb;
		private final BooleanSupplier selected;

		Swatch(int width, Component name, int rgb, BooleanSupplier selected, Runnable action) {
			super(width, ConfigWidgets.HEIGHT, name, action);
			this.rgb = rgb;
			this.selected = selected;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			g.fill(getX() + 3, getY() + 3, getX() + getWidth() - 3, getY() + getHeight() - 3, 0xFF000000 | rgb);
		}
	}

	/** 「カスタム」の色の見本。6 色と見分けられるように、色合いを順に並べて塗る。 */
	static final class CustomSwatch extends Base {
		private final BooleanSupplier selected;

		CustomSwatch(int width, Component name, BooleanSupplier selected, Runnable action) {
			super(width, ConfigWidgets.HEIGHT, name, action);
			this.selected = selected;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			int w = getWidth() - 6;
			for (int i = 0; i < w; i++) {
				int rgb = new HsvColor(360.0 * i / w, 0.6, 0.95).rgb();
				g.fill(getX() + 3 + i, getY() + 3, getX() + 4 + i, getY() + getHeight() - 3, 0xFF000000 | rgb);
			}
		}
	}

	/** プリセット。題名と説明（1 行）を並べた大きめのボタン。 */
	static final class Card extends Base {
		private final Component badge;
		private final List<FormattedCharSequence> description;
		private final BooleanSupplier selected;

		Card(int width, int height, Component title, Component badge, List<FormattedCharSequence> description,
				BooleanSupplier selected, Runnable action) {
			super(width, height, title, action);
			this.badge = badge;
			this.description = description;
			this.selected = selected;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			boolean sel = selected.getAsBoolean();
			frame(g, sel ? BG_SELECTED : (isHighlighted() ? BG_HOVER : BG), sel ? ACCENT : BORDER);
			Font font = font();
			int x = getX() + 6;
			int y = getY() + 5;
			UiText.draw(g, font, getMessage(), x, y, TEXT, false);
			if (sel) {
				int bw = UiText.width(font, badge);
				UiText.draw(g, font, badge, getX() + getWidth() - 6 - bw, y, ACCENT, false);
			}
			UiText.drawLines(g, font, description, x, y + UiText.lineHeight() + 1, MUTED);
		}
	}

	/** スライダーの横の一言（「くっきり」など）。 */
	record Note(Component text, int color) {
	}

	/** スライダーの帯（つまみが動く部分）の高さ。 */
	static final int SLIDER_TRACK = 8;

	/** スライダーの全体の高さ: 上に名前の行、下に帯（つまみは名前の行に重ならない）。 */
	static int sliderHeight() {
		return UiText.lineHeight() + 1 + SLIDER_TRACK;
	}

	/**
	 * 整数のスライダー。動かすとすぐ設定へ反映し、離したとき（キーボードでは 1 段ごと）に保存する。
	 * 上の行に名前（「大きさ: 100%」など。右端に一言 note）、下に帯。つまみは帯の中だけで動くので文字に重ならない。
	 * 帯の目盛り（tick）に印をつけられる。
	 */
	static final class IntSlider extends AbstractSliderButton {
		private static final int KNOB_W = 4;
		private final String messageKey;
		private final int min;
		private final int max;
		private final IntConsumer setter;
		private final Runnable save;
		/** スライダーの値を、メッセージに入れる数に直す（% で出すときなど）。 */
		private final IntUnaryOperator display;
		/** 帯に印をつける値（無ければ印なし）。 */
		private IntPredicate tick;
		/** 値に応じた一言（無ければ出さない）。 */
		private IntFunction<Note> note;

		IntSlider(int width, String messageKey, int min, int max, int initial, IntConsumer setter, Runnable save) {
			this(width, messageKey, min, max, initial, v -> v, setter, save);
		}

		IntSlider(int width, String messageKey, int min, int max, int initial, IntUnaryOperator display,
				IntConsumer setter, Runnable save) {
			super(0, 0, width, sliderHeight(), Component.empty(), (initial - min) / (double) (max - min));
			this.display = display;
			this.messageKey = messageKey;
			this.min = min;
			this.max = max;
			this.setter = setter;
			this.save = save;
			updateMessage();
		}

		/** 帯に印をつける値と、値に応じた一言を決める（どちらも null なら無し）。 */
		IntSlider marks(IntPredicate tick, IntFunction<Note> note) {
			this.tick = tick;
			this.note = note;
			return this;
		}

		private int intValue() {
			return min + (int) Math.round(value * (max - min));
		}

		/** 値がほかで変わったとき、つまみを合わせる（setter は呼ばない）。 */
		void show(int v) {
			if (v != intValue()) {
				value = (v - min) / (double) (max - min);
				updateMessage();
			}
		}

		@Override
		protected void updateMessage() {
			if (messageKey != null) {
				setMessage(HudText.style(HudText.choice(), Component.translatable(messageKey, display.applyAsInt(intValue()))));
			}
		}

		@Override
		protected void applyValue() {
			setter.accept(intValue());
		}

		private int knobX(int x, int w, double v) {
			return x + 1 + (int) Math.round(v * (w - 2 - KNOB_W));
		}

		/** 平らな見た目（ほかの部品と同じ枠）。つまみまでを濃い地で塗り、つまみは細い棒。 */
		@Override
		public void extractWidgetRenderState(GuiGraphicsExtractor g) {
			Font font = Minecraft.getInstance().font;
			int x = getX();
			int y = getY();
			int w = getWidth();
			boolean lit = isActive() && isHighlighted();
			// 上の行: 名前と一言
			label(g, font, getMessage(), x, y, w, TEXT, false);
			if (note != null) {
				Note n = note.apply(intValue());
				if (n != null) {
					int nw = UiText.width(font, n.text());
					label(g, font, n.text(), x + w - nw, y, nw, n.color(), false);
				}
			}
			// 下の帯
			int ty = y + UiText.lineHeight() + 1;
			int th = SLIDER_TRACK;
			g.fill(x, ty, x + w, ty + th, BG);
			int knobX = knobX(x, w, value);
			g.fill(x + 1, ty + 1, knobX, ty + th - 1, BG_SELECTED);
			if (tick != null) {
				for (int v = min; v <= max; v++) {
					if (tick.test(v)) {
						int tx = knobX(x, w, (v - min) / (double) (max - min)) + KNOB_W / 2;
						g.fill(tx, ty + 1, tx + 1, ty + th - 1, ACCENT);
					}
				}
			}
			g.fill(knobX, ty + 1, knobX + KNOB_W, ty + th - 1, lit ? KNOB_LIT : KNOB);
			g.outline(x, ty, w, th, lit ? TEXT : BORDER);
		}

		@Override
		public void onRelease(MouseButtonEvent event) {
			super.onRelease(event);
			save.run();
		}

		/** バニラは 1 回の矢印キーが 1px ぶんの動きで整数に合わないので、1 段ずつ動かす。 */
		@Override
		public boolean keyPressed(KeyEvent event) {
			if (canChangeValue && (event.isLeft() || event.isRight())) {
				int next = Math.max(min, Math.min(max, intValue() + (event.isLeft() ? -1 : 1)));
				value = (next - min) / (double) (max - min);
				updateMessage();
				applyValue();
				save.run();
				return true;
			}
			return super.keyPressed(event);
		}
	}
}
