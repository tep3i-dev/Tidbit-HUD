package io.github.tep3idev.tidbithud.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import io.github.tep3idev.tidbithud.BiomeNameMode;
import io.github.tep3idev.tidbithud.CompassDesign;
import io.github.tep3idev.tidbithud.DayTimeMode;
import io.github.tep3idev.tidbithud.HsvColor;
import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudMath.CompassNotation;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.NeedleStyle;
import io.github.tep3idev.tidbithud.NudgeInput;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.PresetStore;
import io.github.tep3idev.tidbithud.PreviewScale;
import io.github.tep3idev.tidbithud.SlowLifeClock;
import io.github.tep3idev.tidbithud.TextScale;
import io.github.tep3idev.tidbithud.client.ConfigWidgets.Switch;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig.EdgeStyle;
import io.github.tep3idev.tidbithud.client.TidbitHudConfig.FontChoice;

/**
 * Tidbit HUD の設定画面（自前の Screen。保存は AutoConfig の ConfigHolder のまま）。
 * 上にタイトルと状態の要約、左にタブ（パーツ / 全体の見た目 / プリセット）、中央に選んだタブの中身（縦にスクロールできる）、
 * 右にプレビュー、下に「初期値に戻す」と「完了」。「パーツ」のタブは、左に一覧（オンオフ・▲▼・追加）、右に選んだパーツの編集
 * （置き場所・微調整・見た目・大きさ・そのパーツの切り替え）。やや狭い画面ではタブを上に移して一覧と編集を並べ、
 * もっと狭い画面ではプレビューも出さず、一覧と編集を縦に並べる。
 * 文字は HUD より一回り小さく描く（{@link UiText}）。
 */
public final class TidbitHudConfigScreen extends Screen {
	private static final int PAD = 8;
	private static final int HEADER_HEIGHT = 28;
	private static final int FOOTER_HEIGHT = 28;
	/** タブを縦に並べるときの幅。 */
	private static final int TABS_WIDTH = 72;
	/** 板と中身の間の余白。 */
	private static final int PANEL_PAD = 4;
	private static final int H = ConfigWidgets.HEIGHT;
	private static final int GAP = ConfigWidgets.GAP;
	/** これ以上の幅なら、プレビューを右に置く。タブは左（{@link #tabsLeft}）。 */
	private static final int WIDE_WIDTH = 380;
	/** 板の幅がこれ以上なら、「パーツ」のタブで一覧と編集を左右に並べる。 */
	private static final int TWO_COLUMN_WIDTH = 330;
	/** タブを上に移して板を広げたとき、一覧と編集を左右に並べられる最低の幅。 */
	private static final int COMPACT_TWO_COLUMN_WIDTH = 270;
	/** 列の右端にスクロールバーを置くための余白。 */
	private static final int SCROLLBAR_ROOM = 6;
	/** パーツの一覧の 1 行の高さ。 */
	private static final int ROW_H = 28;
	/** 微調整の 1 回の量（GUI の px）。 */
	private static final int NUDGE_STEP = 2;
	/** 微調整の行の「X」「Y」の欄の幅。 */
	private static final int NUDGE_LABEL_W = 10;
	/** 微調整の行の部品どうしの間隔。 */
	private static final int NUDGE_GAP = 4;
	/** 値の欄と −/＋ の間隔（欄の余白と合わせて、文字からは NUDGE_GAP になる）。 */
	private static final int NUDGE_VALUE_GAP = NUDGE_GAP - ConfigWidgets.NudgeValue.PAD;

	private enum Tab {
		PARTS("parts"),
		LOOK("look"),
		PRESET("preset");

		final String id;

		Tab(String id) {
			this.id = id;
		}

		Component label() {
			return Component.translatable("tidbithud.config.tab." + id);
		}
	}

	/** 画面を開き直しても、最後に見ていたタブから始める。 */
	private static Tab lastTab = Tab.PARTS;
	/** 「パーツ」のタブで選んでいるパーツ（設定の一覧の中のもの。無ければ先頭）。 */
	private static HudPart selected;
	/** 「選んでいない」ことを表す印（もう一度押して外したとき。無ければ先頭を自動で選ぶ）。 */
	private static final HudPart NONE_SELECTED = new HudPart();
	/** 「＋ パーツを追加」の種類の一覧を開いているか。 */
	private static boolean addOpen;

	private final Screen parent;
	private Tab tab = lastTab;
	/** 列ごとのスクロール位置（部品を組み立て直しても保つ）。 */
	private final int[] scrollValues = new int[3];

	// ---- 配置（init で決める）----
	private boolean wide;
	/** タブを左に縦に並べるか（false なら、板の上に横に並べる）。 */
	private boolean tabsLeft;
	/** タブを上に横に並べるときの、並び全体の幅。 */
	private int tabsRowWidth;
	private boolean showPreview;
	private int frameX;
	private int frameY;
	private int frameW;
	private int frameH;

	/** 列の中に置く部品。relY は列の中身の上端からの位置。active は enabled が決める。 */
	private record Placed(AbstractWidget widget, int relX, int relY, BooleanSupplier enabled) {
	}

	private interface Painter {
		void paint(GuiGraphicsExtractor g, int x, int y);
	}

	private record Painted(int relY, Painter painter) {
	}

	private final List<Column> columns = new ArrayList<>();
	/** 微調整をプレビューの下に出すときの板（出さないときは null = 編集の列に出す）。 */
	private Column nudgeColumn;
	private AbstractWidget currentTabButton;
	private boolean focusTabAfterBuild;

	/** プリセットの書き出し・読み込みに使うクリップボード（自動テストが、実物を使わないように差し替える）。 */
	public static Supplier<String> clipboardReader = () -> Minecraft.getInstance().keyboardHandler.getClipboard();
	public static Consumer<String> clipboardWriter = text -> Minecraft.getInstance().keyboardHandler.setClipboard(text);

	/** 自分のプリセットの一覧と操作。 */
	private final UserPresets userPresets = new UserPresets();
	/** もう一度押すと実行する状態のボタン（無ければ null）と、元の文字。 */
	private ConfigWidgets.Choice armed;
	private Component armedLabel;
	/** クリックやキーの処理が終わったあとにフォーカスを移す先（処理の中で移すと、押したボタンに戻されるため）。 */
	private GuiEventListener focusAfterInput;
	/** 下の左右のボタンの幅（操作の結果は、その間に出す）。 */
	private int footerButtonW;
	/** 文字の色で「カスタム」を選んでいるか（6 色以外の色が入っていれば、押さなくても選んだ状態になる）。 */
	private boolean customOpen;
	/** カスタムの色合いなど。灰色や黒にしてもつまみが動かないように、画面の中で持つ（{@link #hsv} で読む）。 */
	private HsvColor hsvColor;
	/** 「全体の見た目」の列の中の、文字の色の見出しの上端と、カスタムの調節の下端。 */
	private int colorTop;
	private int colorBottom;
	/** キーの入力待ちの操作（無ければ null）。 */
	private KeyMapping capturing;
	/** 「キー操作」の欄の、操作ごとのキーのボタン（割り当てたあとにフォーカスを戻す先）。 */
	private final Map<KeyMapping, ConfigWidgets.KeyButton> keyButtons = new HashMap<>();

	public TidbitHudConfigScreen(Screen parent) {
		super(Component.translatable("tidbithud.config.title"));
		this.parent = parent;
		userPresets.reload();
	}

	private static TidbitHudConfig config() {
		return TidbitHudConfig.get();
	}

	private static void save() {
		TidbitHudConfig.save();
	}

	private static int lh() {
		return UiText.lineHeight();
	}

	// ---- スクロールする列 ----

	/** 板（外枠）と、その中の縦にスクロールする中身。 */
	private final class Column {
		final int index;
		/** 板の矩形。 */
		final int panelX;
		final int panelY;
		final int panelW;
		final int panelH;
		/** 中身の矩形（板の内側）。 */
		final int x;
		final int y;
		final int w;
		final int h;
		/** 部品を置ける幅（スクロールバーの分を除く）。 */
		final int innerW;
		int scroll;
		int contentHeight;
		/** 中身を組み立てるときの縦の位置。 */
		int cursor;
		final List<Placed> placed = new ArrayList<>();
		final List<Painted> painted = new ArrayList<>();

		Column(int index, int panelX, int panelY, int panelW, int panelH) {
			this.index = index;
			this.panelX = panelX;
			this.panelY = panelY;
			this.panelW = panelW;
			this.panelH = panelH;
			this.x = panelX + PANEL_PAD;
			this.y = panelY + PANEL_PAD;
			this.w = Math.max(40, panelW - PANEL_PAD * 2);
			this.h = Math.max(24, panelH - PANEL_PAD * 2);
			this.innerW = w - SCROLLBAR_ROOM;
			this.scroll = scrollValues[index];
		}

		int maxScroll() {
			return Math.max(0, contentHeight - h);
		}

		void scrollTo(int value) {
			scroll = Math.max(0, Math.min(value, maxScroll()));
			scrollValues[index] = scroll;
			position();
		}

		/** 部品の位置を、いまのスクロールに合わせる。 */
		void position() {
			for (Placed p : placed) {
				p.widget.setX(x + p.relX);
				p.widget.setY(y - scroll + p.relY);
			}
			refreshActive();
		}

		void refreshActive() {
			for (Placed p : placed) {
				if (p.enabled != null) {
					p.widget.active = p.enabled.getAsBoolean();
				}
			}
		}

		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}

		<T extends AbstractWidget> T place(T widget, int relX, int relY, BooleanSupplier enabled) {
			addWidget(widget);
			placed.add(new Placed(widget, relX, relY, enabled));
			return widget;
		}

		void paintAt(int relY, Painter painter) {
			painted.add(new Painted(relY, painter));
		}

		/** 小見出し（先頭以外は上を少しあける）。 */
		void heading(Component text) {
			int top = cursor + (cursor == 0 ? 0 : GAP);
			paintAt(top, (g, px, py) -> UiText.draw(g, font, text, px, py, ConfigWidgets.ACCENT, false));
			cursor = top + lh() + 2;
		}

		void heading(String key) {
			heading(Component.translatable(key));
		}

		/** 灰色の説明文（段落）。 */
		void hint(Component text) {
			hint(text, ConfigWidgets.MUTED);
		}

		void hint(Component text, int color) {
			List<FormattedCharSequence> lines = UiText.wrap(font, text, innerW);
			int top = cursor;
			paintAt(top, (g, px, py) -> UiText.drawLines(g, font, lines, px, py, color));
			cursor = top + lines.size() * lh() + 2;
		}

		/** 左に名前、右端にスイッチの 1 行。 */
		void toggleLine(Component label, BooleanSupplier state, Runnable toggle) {
			int top = cursor;
			paintAt(top, (g, px, py) -> UiText.draw(g, font, label, px, py + UiText.centerTop(H), ConfigWidgets.TEXT,
					false));
			place(new Switch(label, state, () -> {
				toggle.run();
				save();
			}), innerW - Switch.WIDTH, top, null);
			cursor = top + H + 2;
		}

		/** count 個の部品を横に並べるときの、labels のどれもが収まる最大の列数。 */
		int columnsFor(List<Component> labels, int count, boolean even) {
			int widest = 0;
			for (Component label : labels) {
				widest = Math.max(widest, UiText.width(font, label));
			}
			int columnsCount = count;
			while (columnsCount > 1 && ((even && count % columnsCount != 0)
					|| (innerW - GAP * (columnsCount - 1)) / columnsCount < widest + 12)) {
				columnsCount--;
			}
			return columnsCount;
		}

		/** 選択肢を、名前が収まる最大の列数で並べる（収まらなければ縦に）。 */
		void choiceRow(List<Component> labels, IntPredicate isSelected, IntConsumer pick) {
			choiceRow(labels, isSelected, pick, false);
		}

		/** even なら、段ごとの数がそろう列の数だけにする（4 択は 1 行か 2 x 2。3 + 1 にしない）。 */
		void choiceRow(List<Component> labels, IntPredicate isSelected, IntConsumer pick, boolean even) {
			int n = labels.size();
			int columnsCount = columnsFor(labels, n, even);
			for (int i = 0; i < n; i++) {
				final int choice = i;
				int column = i % columnsCount;
				place(new ConfigWidgets.Choice(rowWidth(innerW, columnsCount, column), H, labels.get(i),
						() -> isSelected.test(choice), () -> pick.accept(choice)), rowX(innerW, columnsCount, column),
						cursor + (i / columnsCount) * (H + GAP), null);
			}
			cursor += ((n + columnsCount - 1) / columnsCount) * (H + GAP);
		}
	}

	// ---- 組み立て ----

	@Override
	protected void init() {
		columns.clear();
		nudgeColumn = null;
		armed = null;
		focusAfterInput = null;
		capturing = null;
		keyButtons.clear();
		layout();
		addHeader();
		addTabs();
		buildContent();
		addFooter();
		for (Column c : columns) {
			c.contentHeight = c.cursor + 4;
			c.scrollTo(c.scroll);
		}
		if (focusTabAfterBuild && currentTabButton != null) {
			focusTabAfterBuild = false;
			setFocused(currentTabButton);
		}
	}

	private void layout() {
		wide = width >= WIDE_WIDTH;
		int bodyTop = HEADER_HEIGHT;
		int bodyBottom = height - FOOTER_HEIGHT;
		showPreview = false;
		int panelX;
		int panelY;
		int panelRight;
		if (wide) {
			frameW = Math.max(96, Math.min(192, width * 30 / 100));
			frameX = width - PAD - frameW;
			frameY = bodyTop + GAP + lh() + 2;
			frameH = Math.min(Math.round(frameW * (float) height / width), bodyBottom - 24 - frameY);
			showPreview = frameH >= 40;
			panelRight = showPreview ? frameX - GAP : width - PAD;
			// 左にタブを置くと一覧と編集を並べられず、上に移せば並べられる幅なら、タブを上に移す（どのタブでも同じ配置にする）
			tabsLeft = panelRight - (PAD + TABS_WIDTH + GAP) >= TWO_COLUMN_WIDTH
					|| panelRight - PAD < COMPACT_TWO_COLUMN_WIDTH;
			panelX = tabsLeft ? PAD + TABS_WIDTH + GAP : PAD;
			panelY = tabsLeft ? bodyTop + GAP : bodyTop + GAP + H + GAP;
		} else {
			tabsLeft = false;
			panelX = PAD;
			panelY = bodyTop + GAP + H + GAP;
			panelRight = width - PAD;
		}
		int panelBottom = bodyBottom - GAP;
		int panelW = panelRight - panelX;
		tabsRowWidth = panelW;
		int panelH = Math.max(40, panelBottom - panelY);
		boolean compact = wide && !tabsLeft;
		if (tab == Tab.PARTS && (panelW >= TWO_COLUMN_WIDTH || compact)) {
			// 狭いときは、一覧の要約（置き場所 · 見た目 · 大きさ）が切れにくいよう、一覧を少し広くする
			int listW = (panelW - GAP) * (compact ? 52 : 48) / 100;
			columns.add(new Column(0, panelX, panelY, listW, panelH));
			columns.add(new Column(1, panelX + listW + GAP, panelY, panelW - GAP - listW, panelH));
		} else {
			columns.add(new Column(0, panelX, panelY, panelW, panelH));
		}
		addNudgeColumn(bodyBottom);
	}

	/**
	 * プレビューが出ているときは、微調整をその下の小さな板に出す（一覧と編集が縦に積まれる幅でも同じ）。
	 * 動かした結果をプレビューで見ながら押せるようにするため。入りきらなければ編集の列に残す。
	 */
	private void addNudgeColumn(int bodyBottom) {
		if (tab != Tab.PARTS || !showPreview || resolveSelected() == null) {
			return;
		}
		int captionLines = Math.max(
				UiText.wrap(font, Component.translatable("tidbithud.config.preview.live"), frameW).size(),
				UiText.wrap(font, Component.translatable("tidbithud.config.preview.sample"), frameW).size());
		int top = frameY + frameH + 4 + captionLines * lh() + GAP;
		int innerW = Math.max(40, frameW - PANEL_PAD * 2) - SCROLLBAR_ROOM;
		int rows = nudgeSideBySide(innerW) ? 1 : 2;
		// 中身の高さ（buildNudge の cursor ＋ init の余白 4）がちょうど収まる高さ。足りないとスクロールバーが出る
		int height = PANEL_PAD * 2 + nudgeHeadingHeight() + 2 + rows * (H + GAP) + 4;
		if (top + height <= bodyBottom - GAP) {
			nudgeColumn = new Column(2, frameX, top, frameW, height);
			columns.add(nudgeColumn);
		}
	}

	private void addHeader() {
		Switch hud = new Switch(Component.translatable("tidbithud.config.hud_switch"), () -> config().enabled, () -> {
			config().enabled = !config().enabled;
			save();
		});
		hud.setX(width - PAD - Switch.WIDTH);
		hud.setY((HEADER_HEIGHT - Switch.HEIGHT) / 2);
		addRenderableWidget(hud);
	}

	private void addTabs() {
		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			Tab t = tabs[i];
			ConfigWidgets.TabButton button = new ConfigWidgets.TabButton(
					tabsLeft ? TABS_WIDTH : rowWidth(tabsRowWidth, tabs.length, i), H, t.label(), !tabsLeft, () -> tab == t,
					() -> selectTab(t));
			if (tabsLeft) {
				button.setX(PAD);
				button.setY(HEADER_HEIGHT + GAP + i * (H + GAP));
			} else {
				button.setX(PAD + rowX(tabsRowWidth, tabs.length, i));
				button.setY(HEADER_HEIGHT + GAP);
			}
			addRenderableWidget(button);
			if (t == tab) {
				currentTabButton = button;
			}
		}
	}

	private void selectTab(Tab next) {
		if (next == tab) {
			return;
		}
		capturing = null;
		tab = next;
		lastTab = next;
		scrollValues[0] = 0;
		scrollValues[1] = 0;
		customOpen = false;
		focusTabAfterBuild = true;
		// フォルダに置かれたファイルは、タブを開き直しても出る
		userPresets.clearStatus();
		if (next == Tab.PRESET) {
			userPresets.reload();
		}
		rebuildWidgets();
	}

	private void addFooter() {
		int by = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - H) / 2;
		Component reset = Component.translatable("tidbithud.config.reset");
		Component done = Component.translatable("tidbithud.config.done");
		// 2 つのボタンは同じ幅にする
		int buttonW = Math.max(64, Math.max(UiText.width(font, reset), UiText.width(font, done)) + 20);
		footerButtonW = buttonW;
		ConfigWidgets.Choice resetButton = new ConfigWidgets.Choice(buttonW, H, reset, () -> false, () -> {
			TidbitHudConfig.resetToDefault();
			selected = null;
			customOpen = false;
			scrollValues[0] = 0;
			scrollValues[1] = 0;
			rebuildWidgets();
		});
		resetButton.setX(PAD);
		resetButton.setY(by);
		addRenderableWidget(resetButton);
		ConfigWidgets.Choice doneButton = new ConfigWidgets.Choice(buttonW, H, done, () -> false, this::onClose);
		doneButton.setX(width - PAD - buttonW);
		doneButton.setY(by);
		addRenderableWidget(doneButton);
	}

	private void buildContent() {
		switch (tab) {
			case PARTS -> buildParts();
			case LOOK -> buildLook();
			case PRESET -> buildPreset();
		}
	}

	// ---- 幅の分け方 ----

	/** 幅 total の行を columns 等分したときの、index 番目の部品の幅（余りは左の部品から 1px ずつ足して行いっぱいにする）。 */
	private static int rowWidth(int total, int columns, int index) {
		int usable = total - GAP * (columns - 1);
		return usable / columns + (index < usable % columns ? 1 : 0);
	}

	private static int rowX(int total, int columns, int index) {
		int x = 0;
		for (int i = 0; i < index; i++) {
			x += rowWidth(total, columns, i) + GAP;
		}
		return x;
	}

	private static Component anchorName(HudAnchor anchor) {
		return Component.translatable("tidbithud.config.anchor." + anchor.name());
	}

	// ---- タブ: パーツ ----

	/** 選んでいるパーツ（一覧の中のものだけ。無ければ先頭を選ぶ）。 */
	private static HudPart resolveSelected() {
		List<HudPart> parts = config().parts;
		if (selected == NONE_SELECTED) {
			return null;
		}
		if (selected != null) {
			for (HudPart part : parts) {
				if (part == selected) {
					return part;
				}
			}
		}
		selected = parts.isEmpty() ? null : parts.get(0);
		return selected;
	}

	private void buildParts() {
		Column list = columns.get(0);
		Column edit = columns.size() > 1 && columns.get(1) != nudgeColumn ? columns.get(1) : list;
		list.hint(Component.translatable("tidbithud.config.parts.hint"));
		buildPartList(list);
		if (edit == list) {
			list.cursor += GAP;
			int lineY = list.cursor;
			list.paintAt(lineY, (g, px, py) -> g.fill(px, py, px + list.innerW, py + 1, 0x30FFFFFF));
			list.cursor += GAP * 2;
		}
		buildPartEditor(edit);
	}

	/** パーツの名前。グループは、まとめる情報の名前を「・」でつなぐ。 */
	private static Component partName(HudPart part) {
		if (part.kind == PartKind.GROUP) {
			List<PartKind> items = part.infoKinds();
			if (items.isEmpty()) {
				return Component.translatable("tidbithud.config.part.group.empty");
			}
			List<String> names = new ArrayList<>();
			for (PartKind item : items) {
				names.add(I18n.get("tidbithud.config.part." + item.id()));
			}
			return Component.translatable("tidbithud.config.part.group.named",
					String.join(I18n.get("tidbithud.config.part.group.sep"), names));
		}
		return Component.translatable("tidbithud.config.part." + part.kind.id());
	}

	/**
	 * 一覧の 2 行目: 置き場所 · 見た目（コンパスはデザイン名） · 大きさ（微調整があれば「ずらし」）。
	 * withLook = false は、行の幅に入らないとき用に、見た目を省く。
	 */
	private static Component partSummary(HudPart part, boolean withLook) {
		Component look = part.kind == PartKind.COMPASS
				? Component.translatable("tidbithud.config.compass." + part.design().id())
				: Component.translatable("tidbithud.config.look." + part.look.id());
		Component place = part.anchor == HudAnchor.HOTBAR ? Component.translatable("tidbithud.config.anchor.HOTBAR.short")
				: anchorName(part.anchor);
		Component summary = withLook
				? Component.translatable("tidbithud.config.part.summary", place, look, part.sizePercent)
				: Component.translatable("tidbithud.config.part.summary.short", place, part.sizePercent);
		return part.dx != 0 || part.dy != 0 ? Component.translatable("tidbithud.config.part.nudged", summary) : summary;
	}

	private void buildPartList(Column c) {
		int arrowsH = ConfigWidgets.Arrow.HEIGHT * 2 + 2;
		for (HudPart part : new ArrayList<>(config().parts)) {
			int top = c.cursor;
			int leftInset = 4 + Switch.WIDTH + 6;
			int rightInset = ConfigWidgets.Arrow.WIDTH + 8;
			c.place(new ConfigWidgets.PartRow(c.innerW, ROW_H, partName(part), () -> partName(part),
					() -> partSummary(part, true), () -> partSummary(part, false), leftInset, rightInset,
					() -> part == selected, () -> part.enabled, () -> {
						// 選んでいるパーツをもう一度押したら、選択を外す
						selected = part == resolveSelected() ? NONE_SELECTED : part;
						scrollValues[1] = 0;
						rebuildWidgets();
					}), 0, top, null);
			c.place(new Switch(Component.translatable("tidbithud.config.part.on", partName(part)), () -> part.enabled,
					() -> {
						part.enabled = !part.enabled;
						save();
					}), 4, top + (ROW_H - Switch.HEIGHT) / 2, null);
			Component up = Component.translatable("tidbithud.config.move_up", partName(part));
			Component down = Component.translatable("tidbithud.config.move_down", partName(part));
			int arrowX = c.innerW - ConfigWidgets.Arrow.WIDTH - 3;
			int arrowTop = top + (ROW_H - arrowsH) / 2;
			c.place(new ConfigWidgets.Arrow(true, up, () -> movePart(part, -1)), arrowX, arrowTop,
					() -> config().parts.indexOf(part) > 0);
			c.place(new ConfigWidgets.Arrow(false, down, () -> movePart(part, 1)), arrowX,
					arrowTop + ConfigWidgets.Arrow.HEIGHT + 2,
					() -> config().parts.indexOf(part) < config().parts.size() - 1);
			c.cursor = top + ROW_H + 2;
		}
		// ＋ パーツを追加
		c.cursor += GAP;
		Component addLabel = Component.translatable(addOpen ? "tidbithud.config.parts.add.close"
				: "tidbithud.config.parts.add");
		c.place(new ConfigWidgets.Choice(c.innerW, H, addLabel, () -> addOpen, () -> {
			addOpen = !addOpen;
			if (addOpen) {
				// 開いた種類の一覧が見えるように、いちばん下までスクロールする
				scrollValues[0] = Integer.MAX_VALUE / 2;
			}
			rebuildWidgets();
		}), 0, c.cursor, config().parts.size() < HudParts.MAX ? null : () -> false);
		c.cursor += H + GAP;
		if (addOpen) {
			List<PartKind> kinds = List.of(PartKind.values());
			List<Component> labels = new ArrayList<>();
			for (PartKind kind : kinds) {
				labels.add(Component.translatable("tidbithud.config.part." + kind.id()));
			}
			c.choiceRow(labels, i -> false, i -> {
				HudPart created = HudParts.create(kinds.get(i));
				config().parts.add(created);
				selected = created;
				addOpen = false;
				save();
				scrollValues[0] = Integer.MAX_VALUE / 2;
				scrollValues[1] = 0;
				rebuildWidgets();
			});
		}
	}

	private void movePart(HudPart part, int delta) {
		if (HudParts.move(config().parts, config().parts.indexOf(part), delta)) {
			save();
			rebuildWidgets();
		}
	}

	private void buildPartEditor(Column c) {
		HudPart part = resolveSelected();
		if (part == null) {
			c.hint(Component.translatable("tidbithud.config.parts.select"));
			return;
		}
		// 名前と「削除」
		Component name = partName(part);
		Component remove = Component.translatable("tidbithud.config.parts.remove");
		int removeW = UiText.width(font, remove) + 16;
		c.paintAt(c.cursor, (g, px, py) -> ConfigWidgets.label(g, font, name, px, py + UiText.centerTop(H),
				c.innerW - removeW - GAP, ConfigWidgets.TEXT, false));
		c.place(new ConfigWidgets.Choice(removeW, H, remove, () -> false, () -> {
			config().parts.remove(part);
			selected = null;
			save();
			scrollValues[1] = 0;
			rebuildWidgets();
		}), c.innerW - removeW, c.cursor, null);
		c.cursor += H + GAP;

		// 置き場所（9 マス + ホットバーの上）
		c.heading("tidbithud.config.edit.place");
		int cellW = (c.innerW - GAP * 2) / 3;
		int gridX = (c.innerW - (cellW * 3 + GAP * 2)) / 2;
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				HudAnchor anchor = anchorAt(column, row);
				Component label = anchor == null ? Component.translatable("tidbithud.config.edit.place.center")
						: anchorName(anchor);
				ConfigWidgets.GridCell cell = new ConfigWidgets.GridCell(cellW, H, label, anchor == null,
						() -> anchor != null && part.anchor == anchor, () -> {
							part.anchor = anchor;
							part.dx = 0;
							part.dy = 0;
							save();
						});
				c.place(cell, gridX + column * (cellW + GAP), c.cursor + row * (H + GAP),
						anchor == null ? () -> false : null);
			}
		}
		c.cursor += H * 3 + GAP * 3;
		c.place(new ConfigWidgets.Choice(c.innerW, H, anchorName(HudAnchor.HOTBAR), () -> part.anchor == HudAnchor.HOTBAR,
				() -> {
					part.anchor = HudAnchor.HOTBAR;
					part.dx = 0;
					part.dy = 0;
					save();
				}), 0, c.cursor, null);
		c.cursor += H + GAP;

		// 微調整（プレビューの下に板があればそこへ。addNudgeColumn）
		buildNudge(nudgeColumn != null ? nudgeColumn : c, part);

		// 見た目（コンパスはデザインで決まる）
		if (part.kind != PartKind.COMPASS) {
			c.heading("tidbithud.config.edit.look");
			PartLook[] looks = PartLook.values();
			List<Component> labels = new ArrayList<>();
			for (PartLook look : looks) {
				labels.add(Component.translatable("tidbithud.config.look." + look.id()));
			}
			c.choiceRow(labels, i -> part.look == looks[i], i -> {
				part.look = looks[i];
				save();
			});
		}

		// 大きさ（5% 刻み。いまの GUI スケールでドットが画素にぴったりそろう値には「くっきり」の印）
		// （見出しは付けない。スライダーの名前が「大きさ: 100%」）
		int guiScale = HudRenderer.guiScale();
		List<Integer> steps = TextScale.sliderSteps(guiScale, part.sizePercent);
		Component crisp = Component.translatable("tidbithud.config.edit.size.crisp");
		Component blurry = Component.translatable("tidbithud.config.edit.size.blurry");
		c.place(new ConfigWidgets.IntSlider(c.innerW, "tidbithud.config.edit.size.slider", 0, steps.size() - 1,
				TextScale.nearestIndex(steps, part.sizePercent), steps::get, i -> part.sizePercent = steps.get(i),
				TidbitHudConfigScreen::save).marks(i -> TextScale.isCrisp(steps.get(i), guiScale),
						i -> TextScale.isCrisp(steps.get(i), guiScale) ? new ConfigWidgets.Note(crisp, ConfigWidgets.ACCENT)
								: new ConfigWidgets.Note(blurry, ConfigWidgets.WARN)),
				0, c.cursor, null);
		c.cursor += ConfigWidgets.sliderHeight() + GAP;

		// そのパーツの切り替え
		buildPartOptions(c, part);
	}

	/** 微調整の見出しの行の高さ（「0 に戻す」のボタンの高さ）。 */
	private static int nudgeHeadingHeight() {
		return lh() + 2;
	}

	/** X と Y の微調整。幅があれば左右に、狭ければ上下に並べる。見出しの行の右端に「0 に戻す」。 */
	private void buildNudge(Column c, HudPart part) {
		int headH = nudgeHeadingHeight();
		int top = c.cursor + (c.cursor == 0 ? 0 : GAP);
		Component title = Component.translatable("tidbithud.config.edit.nudge");
		c.paintAt(top, (g, px, py) -> UiText.draw(g, font, title, px, py + UiText.centerTop(headH),
				ConfigWidgets.ACCENT, false));
		Component reset = Component.translatable("tidbithud.config.edit.nudge.reset");
		int resetW = UiText.width(font, reset) + 8;
		c.place(new ConfigWidgets.Choice(resetW, headH, reset, () -> false, () -> {
			part.dx = 0;
			part.dy = 0;
			save();
		}).dimWhenInactive(), c.innerW - resetW, top, () -> part.dx != 0 || part.dy != 0);
		c.cursor = top + headH + 2;
		if (nudgeSideBySide(c.innerW)) {
			addNudge(c, part, true, 0, 2);
			addNudge(c, part, false, 1, 2);
		} else {
			addNudge(c, part, true, 0, 1);
			c.cursor += H + GAP;
			addNudge(c, part, false, 0, 1);
		}
		c.cursor += H + GAP;
	}

	/** 幅 innerW に X と Y の 2 軸を左右に並べられるか（値がいちばん広いときの幅で判定し、入力で重ならないようにする）。 */
	private boolean nudgeSideBySide(int innerW) {
		int valueW = Math.max(ConfigWidgets.NudgeValue.widthFor(font, NudgeInput.format(HudPart.OFFSET_MAX)),
				ConfigWidgets.NudgeValue.widthFor(font, NudgeInput.format(-HudPart.OFFSET_MAX)));
		return rowWidth(innerW, 2, 1) >= nudgeClusterWidth(valueW);
	}

	/** 微調整の 1 軸の幅: [X] [−] [値] [＋] を数 px の間隔で詰めたもの（値の欄は余白を含む幅）。 */
	private static int nudgeClusterWidth(int valueW) {
		return NUDGE_LABEL_W + NUDGE_GAP + (H + 2) + NUDGE_VALUE_GAP + valueW + NUDGE_VALUE_GAP + (H + 2);
	}

	/** 微調整の 1 行（X か Y）: [X] [−] [値] [＋]。count 等分した column 番目に置く。 */
	private void addNudge(Column c, HudPart part, boolean xAxis, int column, int count) {
		int x0 = rowX(c.innerW, count, column);
		int labelW = NUDGE_LABEL_W;
		int buttonW = H + 2;
		int top = c.cursor;
		String axis = xAxis ? "X" : "Y";
		c.paintAt(top, (g, px, py) -> UiText.draw(g, font, Component.literal(axis), px + x0,
				py + UiText.centerTop(H), ConfigWidgets.MUTED, false));
		c.place(new ConfigWidgets.Choice(buttonW, H, Component.literal("\u2212"), () -> false,
				() -> nudge(part, xAxis, -1)), x0 + labelW + NUDGE_GAP, top, null);
		int valueX = x0 + labelW + NUDGE_GAP + buttonW + NUDGE_VALUE_GAP;
		ConfigWidgets.NudgeValue value = c.place(new ConfigWidgets.NudgeValue(axis, () -> xAxis ? part.dx : part.dy,
				v -> {
					if (xAxis) {
						part.dx = v;
					} else {
						part.dy = v;
					}
					save();
				}), valueX, top, null);
		// 値の欄は、内容の文字幅に合わせる。＋ボタンは欄の右へ（値が変わると描画のたびに動かす）
		ConfigWidgets.Choice plus = c.place(new ConfigWidgets.Choice(buttonW, H, Component.literal("\uFF0B"),
				() -> false, () -> nudge(part, xAxis, 1)), valueX + value.getWidth() + NUDGE_VALUE_GAP, top, null);
		c.paintAt(top, (g, px, py) -> {
			value.fit(font);
			plus.setX(px + valueX + value.getWidth() + NUDGE_VALUE_GAP);
		});
	}

	private static void nudge(HudPart part, boolean xAxis, int direction) {
		int step = direction * NUDGE_STEP;
		if (xAxis) {
			part.dx = Math.max(-HudPart.OFFSET_MAX, Math.min(HudPart.OFFSET_MAX, part.dx + step));
		} else {
			part.dy = Math.max(-HudPart.OFFSET_MAX, Math.min(HudPart.OFFSET_MAX, part.dy + step));
		}
		save();
	}

	/** 種類ごとの切り替え（ネザー換算・XYZ の色・方角の表記・バイオーム名・日数と時刻・明るさ・FPS の色と小数・コンパスのデザインと方位磁針の見た目・グループのまとめる情報）。 */
	private void buildPartOptions(Column c, HudPart part) {
		if (part.kind == PartKind.GROUP) {
			c.heading("tidbithud.config.edit.items");
			List<PartKind> kinds = PartKind.INFO;
			List<Component> labels = new ArrayList<>();
			for (PartKind kind : kinds) {
				labels.add(Component.translatable("tidbithud.config.part." + kind.id()));
			}
			c.choiceRow(labels, i -> part.items.contains(kinds.get(i)), i -> {
				PartKind kind = kinds.get(i);
				if (!part.items.remove(kind)) {
					part.items.add(kind);
				}
				save();
				rebuildWidgets();
			});
		}
		if (part.infoKinds().contains(PartKind.COORDS)) {
			c.heading("tidbithud.config.edit.nether");
			c.choiceRow(List.of(Component.translatable("tidbithud.config.edit.nether.on"),
					Component.translatable("tidbithud.config.edit.nether.off")), i -> part.nether() == (i == 0), i -> {
						part.options.put(HudPart.OPT_NETHER, i == 0 ? HudPart.ON : HudPart.OFF);
						save();
					});
			c.heading("tidbithud.config.edit.axis");
			c.choiceRow(List.of(Component.translatable("tidbithud.config.edit.axis.on"),
					Component.translatable("tidbithud.config.edit.axis.off")), i -> part.axisColor() == (i == 0), i -> {
						part.options.put(HudPart.OPT_AXIS_COLOR, i == 0 ? HudPart.ON : HudPart.OFF);
						save();
					});
		}
		if (part.infoKinds().contains(PartKind.BIOME)) {
			c.heading("tidbithud.config.edit.biome");
			BiomeNameMode[] modes = BiomeNameMode.values();
			List<Component> labels = new ArrayList<>();
			for (BiomeNameMode mode : modes) {
				labels.add(Component.translatable("tidbithud.config.edit.biome." + mode.id()));
			}
			c.choiceRow(labels, i -> part.biomeName() == modes[i], i -> {
				part.options.put(HudPart.OPT_BIOME_NAME, modes[i].name());
				save();
			});
		}
		if (part.infoKinds().contains(PartKind.TIME)) {
			c.heading("tidbithud.config.edit.daytime");
			DayTimeMode[] modes = DayTimeMode.values();
			List<Component> labels = new ArrayList<>();
			for (DayTimeMode mode : modes) {
				labels.add(Component.translatable("tidbithud.config.edit.daytime." + mode.id()));
			}
			c.choiceRow(labels, i -> part.dayTime() == modes[i], i -> {
				part.options.put(HudPart.OPT_DAY_TIME, modes[i].name());
				save();
			});
		}
		if (part.infoKinds().contains(PartKind.LIGHT)) {
			c.heading("tidbithud.config.edit.light");
			c.choiceRow(List.of(Component.translatable("tidbithud.config.edit.light.on"),
					Component.translatable("tidbithud.config.edit.light.off")), i -> part.spawnLabel() == (i == 0), i -> {
						part.options.put(HudPart.OPT_SPAWN_LABEL, i == 0 ? HudPart.ON : HudPart.OFF);
						save();
					});
		}
		if (part.infoKinds().contains(PartKind.FPS)) {
			c.heading("tidbithud.config.edit.fps");
			c.choiceRow(List.of(Component.translatable("tidbithud.config.edit.fps.on"),
					Component.translatable("tidbithud.config.edit.fps.off")), i -> part.fpsColor() == (i == 0), i -> {
						part.options.put(HudPart.OPT_FPS_COLOR, i == 0 ? HudPart.ON : HudPart.OFF);
						save();
					});
			c.heading("tidbithud.config.edit.fps_decimal");
			c.choiceRow(List.of(Component.translatable("tidbithud.config.edit.fps_decimal.on"),
					Component.translatable("tidbithud.config.edit.fps_decimal.off")), i -> part.fpsDecimal() == (i == 0), i -> {
						part.options.put(HudPart.OPT_FPS_DECIMAL, i == 0 ? HudPart.ON : HudPart.OFF);
						save();
					});
		}
		if (part.kind == PartKind.COMPASS) {
			c.heading("tidbithud.config.edit.design");
			CompassDesign[] designs = CompassDesign.values();
			List<Component> labels = new ArrayList<>();
			for (CompassDesign design : designs) {
				labels.add(Component.translatable("tidbithud.config.compass." + design.id()));
			}
			c.choiceRow(labels, i -> part.design() == designs[i], i -> {
				part.options.put(HudPart.OPT_DESIGN, designs[i].name());
				save();
				// 方位磁針だけの項目を出し入れする
				rebuildWidgets();
			}, true);
			if (part.design() == CompassDesign.NEEDLE) {
				c.heading("tidbithud.config.edit.needle");
				NeedleStyle[] styles = NeedleStyle.values();
				List<Component> styleLabels = new ArrayList<>();
				for (NeedleStyle style : styles) {
					styleLabels.add(Component.translatable("tidbithud.config.needle." + style.id()));
				}
				c.choiceRow(styleLabels, i -> part.needleStyle() == styles[i], i -> {
					part.options.put(HudPart.OPT_NEEDLE_STYLE, styles[i].name());
					save();
				}, true);
			}
		}
		if (part.kind == PartKind.COMPASS || part.infoKinds().contains(PartKind.FACING)) {
			c.heading("tidbithud.config.edit.notation");
			CompassNotation[] notations = CompassNotation.values();
			List<Component> labels = new ArrayList<>();
			for (CompassNotation notation : notations) {
				labels.add(Component.translatable("tidbithud.config.notation." + notation.name()));
			}
			// 方位磁針は、横の方角の文字を消す「なし」を足す
			boolean needle = part.kind == PartKind.COMPASS && part.design() == CompassDesign.NEEDLE;
			if (needle) {
				labels.add(Component.translatable("tidbithud.config.notation.off"));
			}
			c.choiceRow(labels, i -> {
				if (needle && !part.headingLabel()) {
					return i == notations.length;
				}
				return i < notations.length && part.notation() == notations[i];
			}, i -> {
				// 「なし」は表記を残したまま文字だけ消す
				if (i < notations.length) {
					part.options.put(HudPart.OPT_NOTATION, notations[i].name());
				}
				if (needle) {
					part.options.put(HudPart.OPT_HEADING_LABEL, i < notations.length ? HudPart.ON : HudPart.OFF);
				}
				save();
			}, true);
		}
	}

	/** 3x3 のマス (column, row) に当たる位置。中央（照準と重なる）は null。 */
	private static HudAnchor anchorAt(int column, int row) {
		for (HudAnchor a : HudAnchor.SCREEN_SPOTS) {
			int c = a.isLeft() ? 0 : a.isRight() ? 2 : 1;
			int r = a.isTop() ? 0 : a.isBottom() ? 2 : 1;
			if (c == column && r == row) {
				return a;
			}
		}
		return null;
	}

	// ---- タブ: 全体の見た目 ----

	private static final int[] PALETTE = {0xE8E8E8, 0xE6C35C, 0x8BD17C, 0x7FD6E0, 0xE89B5A, 0xE58FB8};
	private static final String[] PALETTE_NAMES = {"white", "yellow", "green", "aqua", "orange", "pink"};
	/** 色の 16 進の欄の幅。 */
	private static final int HEX_BOX_W = 72;

	private void buildLook() {
		Column c = columns.get(0);
		// フォント
		c.heading("tidbithud.config.look.font");
		FontChoice[] fonts = FontChoice.values();
		List<Component> fontLabels = new ArrayList<>();
		for (FontChoice choice : fonts) {
			fontLabels.add(Component.translatable(choice.getKey()));
		}
		c.choiceRow(fontLabels, i -> config().text.font == fonts[i], i -> {
			config().text.font = fonts[i];
			save();
			// 行の高さが変わるので、並べ直す
			rebuildWidgets();
		});
		c.hint(Component.translatable("tidbithud.config.look.font.desc"));

		// 文字の色（6 色と「カスタム」を行いっぱいに等分。狭ければ 4 列 2 段）
		colorTop = c.cursor;
		c.heading("tidbithud.config.look.color");
		customOpen |= !inPalette(config().text.color);
		int count = PALETTE.length + 1;
		int perRow = c.innerW >= 200 ? count : (count + 1) / 2;
		for (int i = 0; i < PALETTE.length; i++) {
			int rgb = PALETTE[i];
			c.place(new ConfigWidgets.Swatch(rowWidth(c.innerW, perRow, i % perRow),
					Component.translatable("tidbithud.config.color." + PALETTE_NAMES[i]), rgb,
					() -> !customOpen && config().text.color == rgb, () -> pickPalette(rgb)),
					rowX(c.innerW, perRow, i % perRow), c.cursor + (i / perRow) * (H + GAP), null);
		}
		int last = PALETTE.length;
		c.place(new ConfigWidgets.CustomSwatch(rowWidth(c.innerW, perRow, last % perRow),
				Component.translatable("tidbithud.config.color.custom"), () -> customOpen, this::pickCustom),
				rowX(c.innerW, perRow, last % perRow), c.cursor + (last / perRow) * (H + GAP), null);
		c.cursor += ((count + perRow - 1) / perRow) * (H + GAP);
		if (customOpen) {
			buildCustomColor(c);
		}
		colorBottom = c.cursor;
		c.hint(Component.translatable("tidbithud.config.look.color.desc"));
		c.cursor += GAP;
		c.toggleLine(Component.translatable("tidbithud.config.look.mono"), () -> config().text.mono,
				() -> config().text.mono = !config().text.mono);
		c.hint(Component.translatable("tidbithud.config.look.mono.desc"));

		// 影・縁取り、板
		c.cursor += GAP;
		c.heading("tidbithud.config.look.edge");
		EdgeStyle[] edges = EdgeStyle.values();
		List<Component> edgeLabels = new ArrayList<>();
		for (EdgeStyle edge : edges) {
			edgeLabels.add(Component.translatable(edge.getKey()));
		}
		c.choiceRow(edgeLabels, i -> config().text.edge == edges[i], i -> {
			config().text.edge = edges[i];
			save();
		});
		c.hint(Component.translatable("tidbithud.config.look.edge.desc"));
		c.cursor += GAP;
		c.toggleLine(Component.translatable("tidbithud.config.look.bg"), () -> config().background.enabled,
				() -> config().background.enabled = !config().background.enabled);
		c.hint(Component.translatable("tidbithud.config.look.bg.desc"));
		c.cursor += GAP;
		c.place(new ConfigWidgets.IntSlider(c.innerW, "tidbithud.config.look.opacity", 0, 100,
				config().background.opacity, v -> config().background.opacity = v, TidbitHudConfigScreen::save), 0,
				c.cursor, null);
		c.cursor += ConfigWidgets.sliderHeight() + 2;
		c.hint(Component.translatable("tidbithud.config.look.opacity.desc"));

		// 端からの距離
		c.cursor += GAP;
		c.place(new ConfigWidgets.IntSlider(c.innerW, "tidbithud.config.look.margin", 0, HudAnchor.MARGIN_MAX,
				config().position.margin, v -> config().position.margin = v, TidbitHudConfigScreen::save), 0, c.cursor,
				null);
		c.cursor += ConfigWidgets.sliderHeight() + 2;
		c.hint(Component.translatable("tidbithud.config.look.margin.desc"));

		buildKeys(c);
	}

	// ---- タブ: 全体の見た目（キー操作）----

	/** 「HUD の表示切り替え」「設定を開く」の割り当て。名前とボタンが 1 行に入らなければ、名前の下にボタンを置く。 */
	private void buildKeys(Column c) {
		c.cursor += GAP;
		c.heading("tidbithud.config.look.keys");
		c.hint(Component.translatable("tidbithud.config.look.keys.desc"));
		KeyMapping[] mappings = {TidbitHudKeys.toggleHudKey(), TidbitHudKeys.openConfigKey()};
		Component reset = Component.translatable("tidbithud.config.look.keys.reset");
		Component prompt = Component.translatable("tidbithud.config.look.keys.listening");
		int resetW = UiText.width(font, reset) + 12;
		int nameW = 0;
		int keyW = Math.max(64, UiText.width(font, prompt) + 12);
		for (KeyMapping mapping : mappings) {
			nameW = Math.max(nameW, UiText.width(font, Component.translatable(mapping.getName())));
			keyW = Math.max(keyW, UiText.width(font, keyName(mapping)) + 12);
		}
		boolean oneLine = nameW + GAP * 2 + keyW + GAP + resetW <= c.innerW;
		if (!oneLine) {
			keyW = c.innerW - GAP - resetW;
		}
		for (KeyMapping mapping : mappings) {
			Component name = Component.translatable(mapping.getName());
			List<String> others = conflicts(mapping);
			if (oneLine) {
				c.paintAt(c.cursor, (g, px, py) -> UiText.draw(g, font, name, px, py + UiText.centerTop(H),
						ConfigWidgets.TEXT, false));
			} else {
				c.hint(name, ConfigWidgets.TEXT);
			}
			ConfigWidgets.KeyButton button = c.place(new ConfigWidgets.KeyButton(keyW,
					Component.translatable("tidbithud.config.look.keys.narration", name, keyName(mapping)),
					keyName(mapping), prompt, !others.isEmpty(), () -> capturing == mapping,
					() -> capturing = mapping), c.innerW - resetW - GAP - keyW, c.cursor, null);
			keyButtons.put(mapping, button);
			c.place(new ConfigWidgets.Choice(resetW, H, reset, () -> false,
					() -> assignKey(mapping, mapping.getDefaultKey())).dimWhenInactive(), c.innerW - resetW, c.cursor,
					() -> !mapping.isDefault());
			c.cursor += H + 2;
			if (!others.isEmpty()) {
				c.hint(Component.translatable("tidbithud.config.look.keys.conflict",
						String.join(I18n.get("tidbithud.config.look.keys.conflict.sep"), others)), ConfigWidgets.ERROR);
			}
			c.cursor += 2;
		}
		if (TidbitHudKeys.openConfigKey().isUnbound()) {
			c.hint(Component.translatable("tidbithud.config.look.keys.open_unbound"), ConfigWidgets.WARN);
		}
	}

	private static Component keyName(KeyMapping mapping) {
		return mapping.isUnbound() ? Component.translatable("tidbithud.config.look.keys.unbound")
				: mapping.getTranslatedKeyMessage();
	}

	/**
	 * 同じキーを使っているほかの操作の名前。割り当てなしは重なりにしない。初期値どうしで重なるデバッグの操作
	 * （H は F3 + H にも使われる）は、標準のキー割り当て画面と同じく除く。
	 */
	private List<String> conflicts(KeyMapping mapping) {
		List<String> names = new ArrayList<>();
		if (mapping.isUnbound()) {
			return names;
		}
		for (KeyMapping other : minecraft.options.keyMappings) {
			if (other != mapping && mapping.same(other) && !(mapping.isDefault() && other.isDefault()
					&& other.getCategory() == KeyMapping.Category.DEBUG)) {
				names.add(I18n.get(other.getName()));
			}
		}
		return names;
	}

	/** 標準のキー割り当て画面と同じく、割り当てて対応表を作り直し、options.txt に保存する。 */
	private void assignKey(KeyMapping mapping, InputConstants.Key key) {
		mapping.setKey(key);
		KeyMapping.resetMapping();
		minecraft.options.save();
		// 重なりの表示の行が増減するので、並べ直す（スクロール位置とフォーカスは保つ）
		int scroll = scrollValues[0];
		rebuildWidgets();
		columns.get(0).scrollTo(scroll);
		focusAfterInput = keyButtons.get(mapping);
	}

	// ---- タブ: 全体の見た目（文字の色のカスタム）----

	private static boolean inPalette(int rgb) {
		for (int color : PALETTE) {
			if (color == rgb) {
				return true;
			}
		}
		return false;
	}

	/** いまの文字の色の HSV。色がほか（16 進の欄など）で変わっていたら作り直す。 */
	private HsvColor hsv() {
		int rgb = config().text.color;
		if (hsvColor == null || hsvColor.rgb() != rgb) {
			hsvColor = HsvColor.of(rgb, hsvColor);
		}
		return hsvColor;
	}

	private void pickPalette(int rgb) {
		TidbitHudConfig.Text text = config().text;
		// 6 色に戻したあとも「カスタム」で戻せるように覚える
		if (!inPalette(text.color)) {
			text.customColor = text.color;
		}
		text.color = rgb;
		save();
		if (customOpen) {
			customOpen = false;
			rebuildWidgets();
		}
	}

	/** 覚えている色があれば戻す（無ければ今の色から始める）。下に開く調節が見えるところまで送る。 */
	private void pickCustom() {
		if (customOpen) {
			return;
		}
		TidbitHudConfig.Text text = config().text;
		if (text.customColor != null) {
			text.color = text.customColor;
			save();
		}
		customOpen = true;
		rebuildWidgets();
		Column c = columns.get(0);
		if (colorBottom > c.scroll + c.h) {
			// 入りきらなければ、色の見出しを上端にする
			c.scrollTo(Math.min(colorTop, colorBottom - c.h));
		}
	}

	private static void setCustomColor(int rgb) {
		config().text.color = rgb;
		config().text.customColor = rgb;
	}

	/** 色合い・鮮やかさ・明るさのスライダーと、#RRGGBB の欄。 */
	private void buildCustomColor(Column c) {
		colorSlider(c, "hue", HsvColor.HUE_MAX, HsvColor::hueDegrees, HsvColor::withHue);
		colorSlider(c, "saturation", 100, HsvColor::saturationPercent, HsvColor::withSaturation);
		colorSlider(c, "value", 100, HsvColor::valuePercent, HsvColor::withValue);
		int top = c.cursor;
		ConfigWidgets.HexBox box = c.place(new ConfigWidgets.HexBox(font, HEX_BOX_W, H,
				Component.translatable("tidbithud.config.look.color.hex"), () -> config().text.color, rgb -> {
					setCustomColor(rgb);
					save();
				}), H + GAP, top, null);
		c.paintAt(top, (g, px, py) -> {
			box.sync();
			// 欄の左に、いまの色の見本
			g.fill(px, py, px + H, py + H, 0xFF000000 | config().text.color);
			g.outline(px, py, H, H, ConfigWidgets.BORDER);
		});
		c.cursor = top + H + GAP;
	}

	private void colorSlider(Column c, String id, int max, ToIntFunction<HsvColor> read,
			BiFunction<HsvColor, Integer, HsvColor> write) {
		ConfigWidgets.IntSlider slider = c.place(new ConfigWidgets.IntSlider(c.innerW,
				"tidbithud.config.look.color." + id, 0, max, read.applyAsInt(hsv()), v -> {
					// つまみの位置が変わっただけで値が同じなら、色を丸め直さない
					if (v != read.applyAsInt(hsv())) {
						hsvColor = write.apply(hsv(), v);
						setCustomColor(hsvColor.rgb());
					}
				}, TidbitHudConfigScreen::save), 0, c.cursor, null);
		c.paintAt(c.cursor, (g, px, py) -> slider.show(read.applyAsInt(hsv())));
		c.cursor += ConfigWidgets.sliderHeight() + GAP;
	}

	// ---- タブ: プリセット ----

	private void buildPreset() {
		Column c = columns.get(0);
		c.hint(Component.translatable("tidbithud.config.preset.hint"));
		c.cursor += 2;
		Component badge = Component.translatable("tidbithud.config.preset.active");
		int perRow = c.innerW >= 300 ? 2 : 1;
		HudPreset[] presets = HudPreset.values();
		for (int start = 0; start < presets.length; start += perRow) {
			// 1 行ぶんのカード（高さは、行の中でいちばん説明の行数が多いものに合わせる）
			int rowH = 0;
			List<List<FormattedCharSequence>> descriptions = new ArrayList<>();
			for (int i = start; i < Math.min(presets.length, start + perRow); i++) {
				List<FormattedCharSequence> lines = UiText.wrap(font,
						Component.translatable("tidbithud.config.preset." + presets[i].id + ".desc"),
						rowWidth(c.innerW, perRow, i - start) - 12);
				descriptions.add(lines);
				rowH = Math.max(rowH, 5 + lh() + 1 + lines.size() * lh() + 4);
			}
			for (int i = start; i < Math.min(presets.length, start + perRow); i++) {
				HudPreset preset = presets[i];
				Component title = Component.translatable("tidbithud.config.preset." + preset.id);
				c.place(new ConfigWidgets.Card(rowWidth(c.innerW, perRow, i - start), rowH, title, badge,
						descriptions.get(i - start), () -> preset.matches(config()), () -> {
							preset.apply(config());
							selected = null;
							save();
						}), rowX(c.innerW, perRow, i - start), c.cursor, null);
			}
			c.cursor += rowH + GAP;
		}
		buildSlowLifeClock(c);
		buildUserPresets(c, badge);
	}

	/** プリセットの下: 時計で大きく出す時刻（リアル / ゲーム内）の切り替え。切り替えたとき、時計が適用中なら置き直す。 */
	private void buildSlowLifeClock(Column c) {
		c.heading("tidbithud.config.preset.slowlife.clock");
		SlowLifeClock[] clocks = SlowLifeClock.values();
		List<Component> labels = new ArrayList<>();
		for (SlowLifeClock clock : clocks) {
			labels.add(Component.translatable("tidbithud.config.preset.slowlife.clock." + clock.id));
		}
		c.choiceRow(labels, i -> SlowLifeClock.orDefault(config().slowLifeClock) == clocks[i], i -> {
			boolean active = HudPreset.SLOW_LIFE.matches(config());
			config().slowLifeClock = clocks[i];
			if (active) {
				HudPreset.SLOW_LIFE.apply(config());
				selected = null;
			}
			save();
		});
		c.hint(Component.translatable("tidbithud.config.preset.slowlife.clock.desc"));
	}

	// ---- タブ: プリセット（自分のプリセット）----

	private static Component userText(String key, Object... args) {
		return Component.translatable("tidbithud.config.preset.user" + key, args);
	}

	private void buildUserPresets(Column c, Component badge) {
		c.cursor += GAP;
		c.heading(userText(""));
		c.choiceRow(List.of(userText(".save"), userText(".import"), userText(".folder")), i -> false, i -> {
			switch (i) {
				case 0 -> {
					userPresets.saveNew(config());
					showNewPreset();
				}
				case 1 -> {
					userPresets.importText(clipboardReader.get());
					showNewPreset();
				}
				default -> userPresets.openFolder();
			}
		});
		if (userPresets.entries().isEmpty()) {
			c.hint(userText(".empty"));
		}
		for (PresetStore.Entry entry : userPresets.entries()) {
			c.cursor += GAP;
			buildUserPreset(c, entry, badge);
		}
	}

	/** 足したプリセットは一覧の最後に出るので、下の端まで送る。 */
	private void showNewPreset() {
		rebuildWidgets();
		columns.get(0).scrollTo(Integer.MAX_VALUE);
	}

	/** 自分のプリセット 1 つ: 押すと適用する札と、その下の操作。 */
	private void buildUserPreset(Column c, PresetStore.Entry entry, Component badge) {
		Path file = entry.file();
		int top = c.cursor;
		int cardH = 5 + lh() + 1 + lh() + 4;
		List<HudPart> parts = entry.preset().settings().parts;
		List<FormattedCharSequence> description = UiText.wrap(font, Component.translatable("tidbithud.config.summary",
				parts.size(), HudParts.enabledOnly(parts).size()), c.innerW - 12);
		int nameW = c.innerW - 12 - UiText.width(font, badge) - 6;
		ConfigWidgets.Card card = c.place(new ConfigWidgets.Card(c.innerW, cardH,
				UiText.ellipsize(font, entry.name(), nameW), badge, description, () -> {
					PresetStore.Entry now = userPresets.find(file);
					return now != null && UserPresets.matches(now.preset().settings(), config());
				}, () -> applyUserPreset(file)), 0, top, null);
		// 名前を変えたあとは、並べ直さずに札の文字だけを直す
		c.paintAt(top, (g, px, py) -> {
			PresetStore.Entry now = userPresets.find(file);
			if (now != null) {
				card.setMessage(UiText.ellipsize(font, now.name(), nameW));
			}
		});
		// 名前の欄は隠して置き、「名前を変える」で札と入れ替える。
		// 大きさも札と同じにする（小さいと、欄の外を押して確定したときに、同じ所へ出た札まで押される）
		ConfigWidgets.NameBox box = c.place(new ConfigWidgets.NameBox(font, c.innerW, cardH, userText(".name"),
				name -> userPresets.rename(file, name), () -> card.setVisible(true)), 0, top, null);
		c.cursor = top + cardH + 2;

		Component overwrite = userText(".overwrite");
		Component overwriteAgain = userText(".overwrite.confirm");
		Component rename = userText(".rename");
		Component export = userText(".export");
		Component delete = userText(".delete");
		Component deleteAgain = userText(".delete.confirm");
		// 押して文字が変わっても並びが動かないように、確かめの文字も入れて列の数を決める
		int perRow = c.columnsFor(List.of(overwrite, overwriteAgain, rename, export, delete, deleteAgain), 4, true);
		actionButton(c, 0, perRow, overwrite, button -> confirmed(button, overwriteAgain, () -> {
			userPresets.overwrite(file, config());
			rebuildWidgets();
		}));
		actionButton(c, 1, perRow, rename, button -> {
			PresetStore.Entry now = userPresets.find(file);
			if (now != null) {
				card.setVisible(false);
				box.begin(now.name());
				focusAfterInput = box;
			}
		});
		actionButton(c, 2, perRow, export, button -> userPresets.export(file)
				.ifPresent(clipboardWriter));
		actionButton(c, 3, perRow, delete, button -> {
			confirmed(button, deleteAgain, () -> {
				userPresets.delete(file);
				rebuildWidgets();
			});
			if (armed == button) {
				button.danger();
			}
		});
		c.cursor += (4 + perRow - 1) / perRow * (H + GAP);
	}

	private void actionButton(Column c, int index, int perRow, Component label,
			Consumer<ConfigWidgets.Choice> action) {
		int column = index % perRow;
		ConfigWidgets.Choice[] self = new ConfigWidgets.Choice[1];
		self[0] = c.place(new ConfigWidgets.Choice(rowWidth(c.innerW, perRow, column), H, label, () -> false,
				() -> action.accept(self[0])), rowX(c.innerW, perRow, column),
				c.cursor + index / perRow * (H + GAP), null);
	}

	private void applyUserPreset(Path file) {
		PresetStore.Entry entry = userPresets.find(file);
		if (entry == null) {
			return;
		}
		FontChoice font = config().text.font;
		UserPresets.apply(entry.preset().settings(), config());
		selected = null;
		save();
		if (config().text.font != font) {
			// 行の高さが変わるので、並べ直す
			rebuildWidgets();
		}
	}

	/** 取り消せない操作: 1 回目は文字を confirm に変え、2 回目で実行する。 */
	private void confirmed(ConfigWidgets.Choice button, Component confirm, Runnable action) {
		if (armed == button) {
			disarm();
			action.run();
			return;
		}
		disarm();
		armed = button;
		armedLabel = button.getMessage();
		button.setMessage(confirm);
		button.warn(true);
	}

	private void disarm() {
		if (armed != null) {
			armed.setMessage(armedLabel);
			armed.warn(false);
			armed = null;
		}
	}

	// ---- スクロール・入力 ----

	private Column columnAt(double x, double y) {
		for (Column c : columns) {
			if (c.contains(x, y)) {
				return c;
			}
		}
		return null;
	}

	/** 位置を指定してスクロールするための入口（自動撮影が反射で呼ぶ。列 0 を動かす）。 */
	private void scrollTo(int value) {
		columns.get(0).scrollTo(value);
	}

	/** columns の index 番目を指定の位置までスクロールする（自動撮影が反射で呼ぶ。無ければ何もしない）。 */
	private void scrollColumn(int index, int value) {
		if (index < columns.size()) {
			columns.get(index).scrollTo(value);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		Column c = columnAt(x, y);
		if (c != null && c.maxScroll() > 0) {
			c.scrollTo(c.scroll - (int) Math.round(scrollY * 18));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	/** 値・名前・色の欄の外を押したら、先に入力を確定してから、押された部品の操作をする。 */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// 入力待ちなら、どこを押しても、そのマウスボタンを割り当てるだけ
		if (capturing != null) {
			assignKey(capturing, InputConstants.Type.MOUSE.getOrCreate(event.button()));
			moveRequestedFocus();
			return true;
		}
		GuiEventListener target = getChildAt(event.x(), event.y()).orElse(null);
		if (target != armed) {
			disarm();
		}
		GuiEventListener input = getFocused();
		if ((input instanceof ConfigWidgets.NudgeValue || input instanceof ConfigWidgets.NameBox) && target != input) {
			setFocused(null);
			// 確定した値で「押せる」状態を直す（位置は直さない。＋は描いた位置のまま当たりを調べる）
			for (Column c : columns) {
				c.refreshActive();
			}
		}
		boolean handled = super.mouseClicked(event, doubleClick);
		if (getFocused() != null && !children().contains(getFocused())) {
			// 押して並べ直したあとは、消えた部品にフォーカスを残さない（Enter でもう一度押せてしまう）
			setFocused(null);
		}
		moveRequestedFocus();
		return handled;
	}

	/** 値・名前・色の入力中の Esc は、入力の取り消しだけ（画面は閉じない）。キーの入力待ちの Esc は割り当てなし。 */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (capturing != null) {
			// 入力待ちを始めた Enter の押しっぱなしは拾わない
			if (!event.repeat()) {
				InputConstants.Key key = event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event);
				if (event.isEscape() || !key.equals(InputConstants.UNKNOWN)) {
					assignKey(capturing, key);
					moveRequestedFocus();
				}
			}
			return true;
		}
		// 割り当てたキーを押したままでも、入力待ちに戻ったり画面が閉じたりしない
		if (event.repeat() && (event.isSelection() || event.isEscape())
				&& getFocused() instanceof ConfigWidgets.KeyButton) {
			return true;
		}
		if (event.isEscape() && getFocused() instanceof ConfigWidgets.NudgeValue value && value.isEditing()) {
			value.cancel();
			return true;
		}
		if (getFocused() instanceof ConfigWidgets.NameBox box && box.isEditing()) {
			// 変換中のキーは日本語入力のもの（届いても、確定や取り消しにしない）
			if (box.isComposing()) {
				return true;
			}
			if (event.isEscape()) {
				box.finish(false);
				setFocused(null);
				return true;
			}
			if (event.isConfirmation()) {
				setFocused(null);
				return true;
			}
		}
		// 押しっぱなしのキーで、確かめを飛ばして実行しない
		if (armed != null && event.repeat() && event.isSelection()) {
			return true;
		}
		boolean handled = super.keyPressed(event);
		moveRequestedFocus();
		return handled;
	}

	private void moveRequestedFocus() {
		if (focusAfterInput != null) {
			GuiEventListener next = focusAfterInput;
			focusAfterInput = null;
			setFocused(next);
			setDragging(false);
		}
	}

	/** 列の部品は、あとに置いたものを上として当たりを調べる。列からはみ出した（見えていない）部分は押せない。 */
	@Override
	public Optional<GuiEventListener> getChildAt(double x, double y) {
		Column c = columnAt(x, y);
		if (c != null) {
			for (int i = c.placed.size() - 1; i >= 0; i--) {
				AbstractWidget widget = c.placed.get(i).widget;
				if (widget.isMouseOver(x, y)) {
					return Optional.of(widget);
				}
			}
		}
		for (GuiEventListener child : children()) {
			if (!isInColumn(child) && child.isMouseOver(x, y)) {
				return Optional.of(child);
			}
		}
		return Optional.empty();
	}

	private boolean isInColumn(GuiEventListener child) {
		for (Column c : columns) {
			for (Placed p : c.placed) {
				if (p.widget == child) {
					return true;
				}
			}
		}
		return false;
	}

	/** Tab キーでフォーカスが移ったとき、その部品が見える位置までスクロールする。 */
	@Override
	public void setFocused(GuiEventListener focused) {
		if (focused != armed) {
			disarm();
		}
		super.setFocused(focused);
		for (Column c : columns) {
			for (Placed p : c.placed) {
				if (p.widget == focused) {
					int top = p.relY;
					int bottom = p.relY + p.widget.getHeight();
					if (top < c.scroll) {
						c.scrollTo(top - 4);
					} else if (bottom > c.scroll + c.h) {
						c.scrollTo(bottom - c.h + 4);
					}
					return;
				}
			}
		}
	}

	// ---- 描画 ----

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		for (Column c : columns) {
			c.position();
		}
		// 背景の面
		g.fill(0, 0, width, HEADER_HEIGHT, 0xB0101216);
		g.fill(0, HEADER_HEIGHT - 1, width, HEADER_HEIGHT, ConfigWidgets.BORDER);
		g.fill(0, height - FOOTER_HEIGHT, width, height, 0xB0101216);
		g.fill(0, height - FOOTER_HEIGHT, width, height - FOOTER_HEIGHT + 1, ConfigWidgets.BORDER);
		for (Column c : columns) {
			g.fill(c.panelX, c.panelY, c.panelX + c.panelW, c.panelY + c.panelH, 0x90101216);
			g.outline(c.panelX, c.panelY, c.panelW, c.panelH, ConfigWidgets.BORDER);
		}

		// 固定の部品（スイッチ・タブ・ボタン）
		super.extractRenderState(g);

		// 見出し
		int titleY = (HEADER_HEIGHT - lh() * 2) / 2;
		UiText.draw(g, font, title, PAD, titleY, ConfigWidgets.TEXT, true);
		UiText.draw(g, font, summary(), PAD, titleY + lh(), ConfigWidgets.MUTED, false);
		Component hudLabel = Component.translatable("tidbithud.config.hud_switch");
		UiText.draw(g, font, hudLabel, width - PAD - Switch.WIDTH - 6 - UiText.width(font, hudLabel),
				(HEADER_HEIGHT - UiText.inkHeight()) / 2, config().enabled ? ConfigWidgets.TEXT : ConfigWidgets.MUTED,
				false);

		for (Column c : columns) {
			extractColumn(g, c);
		}
		extractPreview(g);
		extractStatus(g);
	}

	/** 自分のプリセットの操作の結果を、下の 2 つのボタンの間に出す（長ければ 2 行）。 */
	private void extractStatus(GuiGraphicsExtractor g) {
		Component status = userPresets.status();
		if (tab != Tab.PRESET || status == null) {
			return;
		}
		int left = PAD + footerButtonW + GAP;
		int room = width - left * 2;
		int color = userPresets.failed() ? ConfigWidgets.WARN : ConfigWidgets.TEXT;
		List<FormattedCharSequence> lines = UiText.wrap(font, status, room);
		lines = lines.subList(0, Math.min(2, lines.size()));
		int top = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - lines.size() * lh()) / 2;
		if (lines.size() == 1) {
			UiText.draw(g, font, status, left + (room - UiText.width(font, status)) / 2, top, color, false);
		} else {
			UiText.drawLines(g, font, lines, left, top, color);
		}
	}

	/** 「7 パーツ中 5 を表示 · 標準」。組み込みに一致しなければ、一致する自分のプリセットの名前。 */
	private Component summary() {
		TidbitHudConfig c = config();
		int shown = HudParts.enabledOnly(c.parts).size();
		for (HudPreset preset : HudPreset.values()) {
			if (preset.matches(c)) {
				return Component.translatable("tidbithud.config.summary.preset", c.parts.size(), shown,
						Component.translatable("tidbithud.config.preset." + preset.id));
			}
		}
		for (PresetStore.Entry entry : userPresets.entries()) {
			if (UserPresets.matches(entry.preset().settings(), c)) {
				// 右上のスイッチの名前に重ならない幅で切る
				int room = width - PAD * 2 - Switch.WIDTH - 6 - GAP * 2
						- UiText.width(font, Component.translatable("tidbithud.config.hud_switch"))
						- UiText.width(font, Component.translatable("tidbithud.config.summary.preset", c.parts.size(),
								shown, ""));
				return Component.translatable("tidbithud.config.summary.preset", c.parts.size(), shown,
						UiText.ellipsize(font, entry.name(), room));
			}
		}
		return Component.translatable("tidbithud.config.summary", c.parts.size(), shown);
	}

	/** 列の中身。はみ出す部分は scissor で切る。 */
	private void extractColumn(GuiGraphicsExtractor g, Column c) {
		g.enableScissor(c.x, c.y, c.x + c.w, c.y + c.h);
		for (Painted p : c.painted) {
			p.painter.paint(g, c.x, c.y - c.scroll + p.relY);
		}
		for (Placed p : c.placed) {
			p.widget.extractRenderState(g);
		}
		g.disableScissor();
		if (c.maxScroll() > 0) {
			int trackX = c.x + c.w - 3;
			g.fill(trackX, c.y, trackX + 2, c.y + c.h, 0x40FFFFFF);
			int thumbH = Math.max(12, c.h * c.h / c.contentHeight);
			int thumbY = c.y + (c.h - thumbH) * c.scroll / c.maxScroll();
			g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xC0FFFFFF);
		}
	}

	/** 画面を縮めた枠の中に、いまの設定で HUD を描く。ワールドの外では見本の値、中では実データ。 */
	private void extractPreview(GuiGraphicsExtractor g) {
		if (!showPreview) {
			return;
		}
		TidbitHudConfig config = config();
		HudData live = HudData.fromGame(minecraft);
		boolean inWorld = live != null;
		HudData data = inWorld ? live : HudData.sample();

		UiText.draw(g, font, Component.translatable("tidbithud.config.preview"), frameX, frameY - lh() - 1,
				ConfigWidgets.TEXT, false);
		// 枠の背景: ワールドの中では半透明（後ろが透ける）、外では暗い空色
		if (inWorld) {
			g.fill(frameX, frameY, frameX + frameW, frameY + frameH, 0x70000000);
		} else {
			g.fillGradient(frameX, frameY, frameX + frameW, frameY + frameH, 0xFF2B3A55, 0xFF182030);
		}
		// 画面の 1 / zoom の大きさの仮の画面に HUD を置き、zoom 倍に縮めて枠に描く。
		// 実際の画面と同じ割合（枠の幅 / 画面の幅）に近い整数画素にして、置き場所の重なりを本物の画面に近く見せる。
		// 文字が小さくなりすぎるときは、仮の画面を縮めて 2 倍の整数画素で描く（くっきり。PreviewScale）
		int guiScale = HudRenderer.guiScale();
		// 2 画素にすると仮の画面が狭くなり、本物の画面で重ならない配置が重なることがある。そのときは割合どおりに戻す
		boolean realOverlaps = PreviewScale.anyOverlap(HudRenderer.spotBoxes(g, font, config, data, width, height));
		int dots = PreviewScale.dots(frameW, guiScale, width, d -> {
			float z = d / (float) guiScale;
			return PreviewScale.anyOverlap(HudRenderer.spotBoxes(g, font, config, data, Math.round(frameW / z),
					Math.round(frameH / z)));
		}, realOverlaps);
		float zoom = dots / (float) guiScale;
		int virtualW = Math.round(frameW / zoom);
		int virtualH = Math.round(frameH / zoom);
		g.enableScissor(frameX, frameY, frameX + frameW, frameY + frameH);
		g.pose().pushMatrix();
		g.pose().translate(frameX, frameY);
		g.pose().scale(zoom, zoom);
		// 照準（中央は HUD の位置に選べない場所）
		int cx = virtualW / 2;
		int cy = virtualH / 2;
		g.fill(cx - 7, cy, cx + 8, cy + 1, 0x66FFFFFF);
		g.fill(cx, cy - 7, cx + 1, cy + 8, 0x66FFFFFF);
		// パーツのタブで選んでいるパーツは、プレビューの中でも枠をつける（下で、画面の 1 画素の枠を描く）
		HudPart highlight = tab == Tab.PARTS ? resolveSelected() : null;
		float[] bounds = new float[4];
		HudRenderer.draw(g, font, config, data, virtualW, virtualH, HudOverlays.Offsets.NONE, highlight, bounds);
		g.pose().popMatrix();
		if (highlight != null && highlight.enabled && bounds[2] > 0) {
			int x0 = Math.round(frameX + bounds[0] * zoom) - 1;
			int y0 = Math.round(frameY + bounds[1] * zoom) - 1;
			int x1 = Math.round(frameX + (bounds[0] + bounds[2]) * zoom) + 1;
			int y1 = Math.round(frameY + (bounds[1] + bounds[3]) * zoom) + 1;
			// 枠の縁（BORDER）に重なって消えないよう、プレビューの内側 1 画素に収める
			x0 = Math.max(x0, frameX + 1);
			y0 = Math.max(y0, frameY + 1);
			x1 = Math.min(x1, frameX + frameW - 1);
			y1 = Math.min(y1, frameY + frameH - 1);
			g.outline(x0, y0, x1 - x0, y1 - y0, ConfigWidgets.ACCENT);
		}
		if (!config.enabled) {
			g.fill(frameX, frameY, frameX + frameW, frameY + frameH, 0xB0000000);
			Component off = Component.translatable("tidbithud.config.preview.off");
			UiText.draw(g, font, off, frameX + (frameW - UiText.width(font, off)) / 2,
					frameY + UiText.centerTop(frameH), ConfigWidgets.MUTED, false);
		}
		g.disableScissor();
		g.outline(frameX, frameY, frameW, frameH, ConfigWidgets.BORDER);
		Component caption = Component.translatable(inWorld ? "tidbithud.config.preview.live"
				: "tidbithud.config.preview.sample");
		UiText.drawLines(g, font, UiText.wrap(font, caption, frameW), frameX, frameY + frameH + 4, ConfigWidgets.MUTED);
	}

	// ---- 閉じる ----

	@Override
	public void onClose() {
		capturing = null;
		// 入力中の値を確定する
		setFocused(null);
		save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		capturing = null;
		setFocused(null);
		save();
	}
}
