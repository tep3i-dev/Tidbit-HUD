package io.github.tep3idev.tidbithud.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;

import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.HudParts;
import io.github.tep3idev.tidbithud.LegacyConfig;
import io.github.tep3idev.tidbithud.LookRanges;
import io.github.tep3idev.tidbithud.OldConfigCarryOver;
import io.github.tep3idev.tidbithud.SlowLifeClock;
import io.github.tep3idev.tidbithud.TextScale;
import io.github.tep3idev.tidbithud.TidbitHud;

/**
 * HUD の設定。config/tidbithud.json に保存される（Cloth Config の AutoConfig。画面は自前なので保存だけに使う）。
 * 読み込みが壊れていても {@link #get()} は既定値を返す。
 *
 * <p>HUD の中身は「パーツの一覧」{@link #parts}（段 6a の形、schema 4）。全体に効く見た目（フォント・文字の色・影・板・端からの距離）は
 * ここに別に持つ。段 5 まで（schema 0〜3）のスタイル・項目・並び・分割は、読み込み時にパーツへ変換する
 * （変換は {@link LegacyConfig}。変換したあと、古い項目は null に戻して保存し直すと消える）。
 */
@Config(name = TidbitHud.MOD_ID)
public class TidbitHudConfig implements ConfigData {
	/**
	 * 設定の形の版。0 = 段 4 まで（または新規）、1 = 段 5a、2 = 段 5b、3 = 段 5c 以降、4 = 段 6a（パーツ）、
	 * 5 = 段 6b（縁取り text.edge。古い text.shadow は読み込み時に移す）、
	 * 6 = XYZ の色をパーツごとに（古い text.plainAxes は読み込み時に座標のパーツの axisColor へ移す）。
	 * 古い設定は読み込み時にパーツへ変換し、最新の版にして保存し直す。
	 */
	public int schema;

	/** 現在の版。 */
	public static final int SCHEMA = 6;

	/** HUD 全体の表示/非表示（H キーで切り替える）。 */
	public boolean enabled = true;

	/** 画面に置くパーツ（同じ置き場所では、この順に上から積む）。 */
	public List<HudPart> parts = HudParts.defaults();

	/** プリセット「時計」で大きく出す時刻（無い = ゲーム内）。 */
	public SlowLifeClock slowLifeClock = SlowLifeClock.GAME;

	public Position position = new Position();

	public Text text = new Text();

	public Background background = new Background();

	// ---- 段 5 までの設定（読み込み時にパーツへ変換して消える。新しいファイルには書かれない）----
	/** 表示スタイル（CARD / TEXT / ONE_LINE / COMPASS / SPLIT）。これが入っていたら段 5 までの設定。 */
	public String style;
	public LegacyConfig.Lines lines;
	/** 項目の並び順（上から）。 */
	public List<String> order;
	public LegacyConfig.Split split;

	/**
	 * フォント。英数字は Minecraft のドット文字のままで、日本語（かな・漢字・全角記号）だけを差し替える。
	 * lineHeight は行の送り（インクの高さ + 1）、topOffset は文字を描く y から基準線の 7 px 上までの余り
	 * （マスの上端が描く y より上に出る分を、描く側が下げる）。
	 * 保存済みの設定に、いまは無いフォント名が入っていたら Gson が null にするので、読み込み後に PMPLUS10 へ読み替える。
	 */
	public enum FontChoice {
		/** PixelMplus 10（10px。M+ FONT LICENSE）。インクの高さ 10、行の送りは 11、基準線の余りは 2。 */
		PMPLUS10("pmplus10", 11, 2),
		/** k8x12（8x12 のゴシック。字間が詰まっている。フリーソフトウェア）。インクの高さ 11（基準線の上 10・下 1）、行の送りは 12、基準線の余りは 3。 */
		K8X12("k8x12", 12, 3),
		/** Minecraft 標準（日本語は unifont）。 */
		MINECRAFT(null, 9, 0);

		/** フォント定義（assets/tidbithud/font/*.json）の名前。標準は null。 */
		public final String fontName;
		public final int lineHeight;
		public final int topOffset;

		FontChoice(String fontName, int lineHeight, int topOffset) {
			this.fontName = fontName;
			this.lineHeight = lineHeight;
			this.topOffset = topOffset;
		}

		/** 名前から読む。無い・知らない名前は PMPLUS10。 */
		static FontChoice parse(String name) {
			for (FontChoice choice : values()) {
				if (choice.name().equals(name)) {
					return choice;
				}
			}
			return PMPLUS10;
		}

		/** 言語ファイルのキー。 */
		public String getKey() {
			return "tidbithud.config.font." + name();
		}
	}

	/** 文字の縁取り・影。細い縁は画面の 1 px の少し透けた黒、太い縁はフォントの 1 ドットぶんの黒（段 6a までの縁取り）。 */
	public enum EdgeStyle {
		THIN, THICK, SHADOW, NONE;

		/** 名前から読む。無い・知らない名前は THIN。 */
		static EdgeStyle parse(String name) {
			for (EdgeStyle edge : values()) {
				if (edge.name().equals(name)) {
					return edge;
				}
			}
			return THIN;
		}

		/** 言語ファイルのキー。 */
		public String getKey() {
			return "tidbithud.config.edge." + name();
		}
	}

	public static class Position {
		/** 画面の端からの距離（px、0〜64）。すべてのパーツに効く（中央の列・行では使わない）。 */
		public int margin = HudAnchor.MARGIN_DEFAULT;

		// ---- 段 5 までの設定（読み込み時にパーツへ変換して消える）----
		/** 段 3〜5 のカード・文字だけ・1 行のスタイルの位置（HudAnchor の名前）。 */
		public String anchor;
		/** 段 2 までの設定（corner・offsetX/Y）。読み込み時に anchor / margin へ移す。 */
		public String corner;
		public Integer offsetX;
		public Integer offsetY;
	}

	public static class Text {
		/** RGB（0xRRGGBB）。 */
		public int color = 0xE8E8E8;
		/** 最後に作ったカスタムの色（設定画面で 6 色に切り替えても戻せるように覚える）。まだ作っていなければ null。 */
		public Integer customColor;
		/** 文字の縁取り・影（既定は細い縁）。 */
		public EdgeStyle edge = EdgeStyle.THIN;
		/** true = HUD の文字の色をすべて輝度の灰色にする（既定はオフ）。 */
		public boolean mono = false;
		/** 文字のフォント（HUD と設定画面のすべての文字）。 */
		public FontChoice font = FontChoice.PMPLUS10;

		// ---- 段 6a までの設定（読み込み時に edge へ移して消える）----
		/** 影・縁取りのオン・オフ。true = 細い縁、false = なし。 */
		public Boolean shadow;

		// ---- schema 5 までの設定（読み込み時に座標のパーツの axisColor へ移して消える）----
		/** true = 座標の X / Y / Z の文字も color で描く。null = 移行済み・新規。 */
		public Boolean plainAxes;

		// ---- 段 5 までの設定（全体の文字の大きさ。パーツごとの大きさに変換して消える）----
		public Integer sizePercent;
		/** 段 4 までの設定（SMALL / NORMAL / LARGE）。 */
		public String size;
	}

	public static class Background {
		/** 文字だけ・1 行の見た目にも板を敷くか（カードは常に板つき）。 */
		public boolean enabled = false;
		/** 板の濃さ（%）。 */
		public int opacity = 40;
	}

	/** 旧設定から移行したとき true（登録の直後に保存し直す）。保存はされない。 */
	private transient boolean migrated;

	@Override
	public void validatePostLoad() {
		if (position == null) {
			position = new Position();
		}
		if (text == null) {
			text = new Text();
		}
		if (background == null) {
			background = new Background();
		}
		// 段 2 までの設定（corner・offsetX/Y）があれば anchor / margin へ移す。大きい方のずらしを「端からの距離」にする
		if (position.corner != null || position.offsetX != null || position.offsetY != null) {
			position.anchor = HudAnchor.fromLegacyCorner(position.corner).name();
			position.margin = HudAnchor.fromLegacyOffsets(position.offsetX, position.offsetY);
			position.corner = null;
			position.offsetX = null;
			position.offsetY = null;
			migrated = true;
		}
		position.margin = HudAnchor.clampMargin(position.margin);
		if (text.font == null) {
			text.font = FontChoice.PMPLUS10;
		}
		text.color = LegacyConfig.textColor(schema, LookRanges.rgb(text.color));
		if (text.customColor != null) {
			text.customColor = LookRanges.rgb(text.customColor);
		}
		if (text.shadow != null) {
			// 段 6a までの影・縁取りのオン・オフ: 縁取りだった人は細い縁へ、オフはなしへ
			text.edge = text.shadow ? EdgeStyle.THIN : EdgeStyle.NONE;
			text.shadow = null;
			migrated = true;
		}
		if (text.edge == null) {
			text.edge = EdgeStyle.THIN;
		}
		background.opacity = LookRanges.opacity(background.opacity);

		if (style != null) {
			// 段 5 まで（スタイル・項目・並び・分割）の設定: パーツへ変換する
			int size = text.sizePercent != null ? text.sizePercent : TextScale.NORMAL_PERCENT;
			if (schema < 1 && text.size != null) {
				// 段 4 までは小・標準・大
				size = TextScale.legacyPercent(text.size);
			}
			parts = LegacyConfig.toParts(new LegacyConfig.Input(schema, style, lines, order, split, position.anchor,
					TextScale.clampPercent(size)));
			style = null;
			lines = null;
			order = null;
			split = null;
			migrated = true;
			TidbitHud.LOGGER.info("段 5 までの設定をパーツへ変換した");
		}
		position.anchor = null;
		text.sizePercent = null;
		text.size = null;
		parts = HudParts.normalize(parts);
		if (text.plainAxes != null) {
			// 段 5 までの変換のあと（座標のパーツがそろってから）移す
			HudParts.moveAxisColor(text.plainAxes, parts);
			text.plainAxes = null;
			migrated = true;
		}
		slowLifeClock = SlowLifeClock.orDefault(slowLifeClock);
		if (schema != SCHEMA) {
			// 版を上げる。保存し直す
			schema = SCHEMA;
			migrated = true;
		}
	}

	// ---- 登録・取得 ----

	private static ConfigHolder<TidbitHudConfig> holder;

	/** クライアント初期化で 1 回だけ呼ぶ。 */
	public static void register() {
		carryOverOldNames(FabricLoader.getInstance().getConfigDir());
		holder = AutoConfig.register(TidbitHudConfig.class, GsonConfigSerializer::new);
		TidbitHudConfig config = get();
		if (config.migrated) {
			config.migrated = false;
			save();
			TidbitHud.LOGGER.info("旧い設定を新しい形へ移して保存し直した");
		}
	}

	/** 旧名の設定とプリセットを写す。失敗しても起動は止めない。 */
	private static void carryOverOldNames(Path configDir) {
		try {
			String from = OldConfigCarryOver.run(configDir);
			if (from != null) {
				TidbitHud.LOGGER.info("旧名の設定（{}）を {} へ引き継いだ", from, OldConfigCarryOver.NEW_FILE);
			}
		} catch (IOException | RuntimeException e) {
			TidbitHud.LOGGER.warn("旧名の設定を引き継げなかった", e);
		}
		try {
			int copied = OldConfigCarryOver.runPresets(configDir);
			if (copied > 0) {
				TidbitHud.LOGGER.info("旧名の自分のプリセットを {} 個引き継いだ", copied);
			}
		} catch (IOException | RuntimeException e) {
			TidbitHud.LOGGER.warn("旧名の自分のプリセットを引き継げなかった", e);
		}
	}

	/** 設定を返す。登録前や読み込みの失敗時は既定値。 */
	public static TidbitHudConfig get() {
		try {
			if (holder != null) {
				TidbitHudConfig config = holder.getConfig();
				if (config != null) {
					return config;
				}
			}
		} catch (RuntimeException e) {
			TidbitHud.LOGGER.warn("設定を取得できなかったので既定値を使う", e);
		}
		return new TidbitHudConfig();
	}

	public static void save() {
		if (holder != null) {
			holder.save();
		}
	}

	/** 設定をすべて初期値に戻して保存する（設定画面の「初期値に戻す」）。 */
	public static void resetToDefault() {
		if (holder != null) {
			holder.resetToDefault();
			holder.save();
		}
	}

	/** H キー用。HUD の表示/非表示を反転して保存する。 */
	public static void toggleEnabled() {
		TidbitHudConfig config = get();
		config.enabled = !config.enabled;
		save();
	}
}
