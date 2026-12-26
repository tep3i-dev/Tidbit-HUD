package io.github.tep3idev.tidbithud.client;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import io.github.tep3idev.tidbithud.FpsMeter;
import io.github.tep3idev.tidbithud.HudAnchor;
import io.github.tep3idev.tidbithud.HudOverlap;
import io.github.tep3idev.tidbithud.HudPart;
import io.github.tep3idev.tidbithud.PartKind;
import io.github.tep3idev.tidbithud.PartLook;
import io.github.tep3idev.tidbithud.TidbitHud;
import io.github.tep3idev.tidbithud.TextScale;
import io.github.tep3idev.tidbithud.client.HudOverlays.Offsets;
import io.github.tep3idev.tidbithud.client.HudRows.Row;
import io.github.tep3idev.tidbithud.client.HudRows.Segment;

/**
 * パーツの一覧から HUD を描く。置き場所（8 か所 + ホットバーの上）ごとに、そこに置いたパーツを
 * 一覧の順に上から積み、パーツごとの微調整（dx / dy）を足して描く。パーツの描き方は、グループ・1 つの情報は
 * カード（板 + アイコン）・文字だけ・「│」区切りの 1 行、コンパスはデザイン（A〜F）。
 *
 * <p>文字の大きさはパーツごとに持つので、配置は画面の画素（px）で計算する。1 つの大きさは「画素の倍率 k」
 * （フォントの 1 ドット = 画面の k 画素。{@link TextScale#dots}）。設計上の寸法 × k = 画面の画素数で、GUI 座標にするときは
 * GUI スケールで割る。k は整数（くっきり）とは限らず、5% 刻みの大きさでは小数になる（ドットが少し不揃いになる）。
 */
public final class HudRenderer {
	/** カードの内側の余白。 */
	private static final int CARD_PADDING = 4;
	/** 文字だけ・1 行に背景をつけるときの余白。 */
	private static final int PLAIN_PADDING = 2;
	private static final int CARD_GAP = 3;
	private static final int PLAIN_GAP = 2;
	/** 同じ場所に積むパーツどうしのすき間（文字だけどうしは PLAIN_GAP）。 */
	private static final int PIECE_GAP = 3;

	/** 小数の FPS の計測。数えるのはここ（本物の HUD）だけで、設定画面のプレビューは読むだけ。 */
	static final FpsMeter FPS = new FpsMeter();

	private HudRenderer() {
	}

	public static void register() {
		HudElementRegistry.addLast(TidbitHud.id("hud"), HudRenderer::render);
	}

	private static void render(GuiGraphicsExtractor graphics) {
		// HUD を描かないとき（F1・F3 など）もフレームは数える
		FPS.frame(System.nanoTime());
		TidbitHudConfig config = TidbitHudConfig.get();
		if (!config.enabled) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		// F1 で HUD を消しているとき、F3 のデバッグ画面を開いているときは描かない
		if (mc.gui.hud.isHidden() || mc.gui.hud.getDebugOverlay().showDebugScreen()) {
			return;
		}
		// 設定画面にはプレビューがあるので、本物の HUD は重ねない
		if (mc.gui.screen() instanceof TidbitHudConfigScreen) {
			return;
		}
		HudData data = HudData.fromGame(mc);
		if (data == null) {
			return;
		}
		// 右上は効果のアイコンの下から、上中央はボスのバーの下から始める
		Offsets offsets = HudOverlays.current(mc, graphics.guiHeight());
		draw(graphics, mc.font, config, data, graphics.guiWidth(), graphics.guiHeight(), offsets);
	}

	static int guiScale() {
		return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
	}

	/**
	 * 値と設定から描く。screenWidth x screenHeight の画面に置いたものとして位置を計算するので、
	 * 設定画面のプレビュー（縮めた枠の中）からも使える。
	 */
	public static void draw(GuiGraphicsExtractor graphics, Font font, TidbitHudConfig config, HudData data,
			int screenWidth, int screenHeight) {
		draw(graphics, font, config, data, screenWidth, screenHeight, Offsets.NONE);
	}

	/** offsets は、本体の HUD（効果のアイコン・ボスのバー）と重ならないよう、右上・上中央を下げる量。 */
	static void draw(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudData data, int screenWidth,
			int screenHeight, Offsets offsets) {
		draw(g, font, config, data, screenWidth, screenHeight, offsets, null, null);
	}

	/**
	 * highlight が描かれたとき、そのパーツの外枠を bounds に {x, y, 幅, 高さ}（GUI 座標。微調整込み）で書く。
	 * 設定画面のプレビューが、選んでいるパーツに枠をつけるために使う。
	 */
	static void draw(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudData data, int screenWidth,
			int screenHeight, Offsets offsets, HudPart highlight, float[] bounds) {
		int guiScale = guiScale();
		for (SpotLayout layout : layout(g, font, config, data, screenWidth, screenHeight, offsets, guiScale)) {
			HudAnchor spot = layout.spot();
			List<Placed> placed = layout.placed();
			float width = layout.width();
			int[] origin = layout.origin();
			int top = layout.top();
			Canvas canvas = new Canvas(g, guiScale, origin[0], top);
			float y = 0;
			for (int i = 0; i < placed.size(); i++) {
				Piece piece = placed.get(i).piece();
				HudPart part = placed.get(i).part();
				if (i > 0) {
					y += gapBefore(placed.get(i - 1).piece(), piece);
				}
				// 微調整は、このパーツだけを動かす（ほかのパーツの積み方・寄せ方は変えない）
				piece.drawer().draw(canvas, part.dx * guiScale, y + part.dy * guiScale, width);
				if (part == highlight && bounds != null) {
					bounds[0] = origin[0] + (part.dx * guiScale + alignOffset(spot, width, piece.width())) / guiScale;
					bounds[1] = top + (y + part.dy * guiScale) / guiScale;
					bounds[2] = piece.width() / guiScale;
					bounds[3] = piece.height() / guiScale;
				}
				y += piece.height();
			}
		}
	}

	/** 置き場所ごとの配置（積んだパーツ・幅・左上）。width は px、origin・top は GUI 座標。 */
	private record SpotLayout(HudAnchor spot, List<Placed> placed, float width, int boxW, int boxH, int[] origin, int top) {
	}

	private static List<SpotLayout> layout(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudData data,
			int screenWidth, int screenHeight, Offsets offsets, int guiScale) {
		List<SpotLayout> layouts = new ArrayList<>();
		for (HudAnchor spot : HudAnchor.PLACES) {
			List<Placed> placed = new ArrayList<>();
			for (HudPart part : config.parts) {
				if (!part.enabled || part.anchor != spot) {
					continue;
				}
				Piece piece = pieceOf(g, font, config, data, part, spot, guiScale);
				if (piece != null) {
					placed.add(new Placed(part, piece));
				}
			}
			if (placed.isEmpty()) {
				continue;
			}
			float width = 0;
			float height = 0;
			for (int i = 0; i < placed.size(); i++) {
				Piece piece = placed.get(i).piece();
				width = Math.max(width, piece.width());
				height += piece.height() + (i > 0 ? gapBefore(placed.get(i - 1).piece(), piece) : 0);
			}
			int boxW = Math.round(width / guiScale);
			int boxH = Math.round(height / guiScale);
			int[] origin;
			if (spot == HudAnchor.HOTBAR) {
				// ホットバーの上: 下の真ん中。体力の行・防具・酸素・アクションバーに合わせて、下端の y が決まる
				int bottom = offsets.hotbarBottom() == HudOverlays.DEFAULT_HOTBAR_BOTTOM
						? HudOverlap.hotbarBottom(screenHeight, true, 1, false, false, false)
						: offsets.hotbarBottom();
				origin = HudAnchor.placeAbove(boxW, boxH, bottom, screenWidth);
			} else {
				origin = spot.place(boxW, boxH, config.position.margin, screenWidth, screenHeight);
			}
			int top = Math.max(origin[1], topLimit(offsets, spot));
			layouts.add(new SpotLayout(spot, placed, width, boxW, boxH, origin, top));
		}
		return layouts;
	}

	/**
	 * 置き場所ごとの外枠 {x, y, 幅, 高さ}（GUI 座標。微調整は含まない）。描かずに、重なりの判定に使う
	 * （設定画面のプレビューが、仮の画面で重なるか確かめる）。
	 */
	static List<int[]> spotBoxes(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudData data, int screenWidth,
			int screenHeight) {
		List<int[]> boxes = new ArrayList<>();
		for (SpotLayout layout : layout(g, font, config, data, screenWidth, screenHeight, Offsets.NONE, guiScale())) {
			boxes.add(new int[] {layout.origin()[0], layout.top(), layout.boxW(), layout.boxH()});
		}
		return boxes;
	}

	/** 置き場所 spot の上端 y の最小値（右上は効果のアイコンの下、上中央はボスのバーの下）。 */
	private static int topLimit(Offsets offsets, HudAnchor spot) {
		return spot == HudAnchor.TOP_RIGHT ? offsets.topRight() : spot == HudAnchor.TOP ? offsets.topCenter() : 0;
	}

	// ---- パーツ → 部品 ----

	/** 描き先。px 座標（場所の左上が原点）を GUI 座標にして、倍率 k で描く。 */
	private record Canvas(GuiGraphicsExtractor g, int guiScale, int originX, int originY) {
		void draw(float px, float py, float k, Runnable body) {
			g.pose().pushMatrix();
			g.pose().translate(originX + px / guiScale, originY + py / guiScale);
			float factor = k / guiScale;
			g.pose().scale(factor, factor);
			body.run();
			g.pose().popMatrix();
		}
	}

	/** (x, y) を上端、areaWidth を場所の幅として、列の寄せ方で描く。 */
	private interface PieceDrawer {
		void draw(Canvas canvas, float x, float y, float areaWidth);
	}

	/** 1 つのパーツの描く形。designWidth・designHeight は設計上の寸法（フォントの 1 ドット = 1）、k はそのパーツの画素の倍率。 */
	private record Piece(int designWidth, int designHeight, float k, PartLook look, PieceDrawer drawer) {
		/** 画面の画素（px）での大きさ。 */
		float width() {
			return designWidth * k;
		}

		float height() {
			return designHeight * k;
		}
	}

	private record Placed(HudPart part, Piece piece) {
	}

	/** 積むとき、前の部品との間のすき間（px。下の部品の大きさ k で数える）。 */
	private static float gapBefore(Piece previous, Piece next) {
		boolean bothPlain = previous.look() == PartLook.TEXT && next.look() == PartLook.TEXT;
		return (bothPlain ? PLAIN_GAP : PIECE_GAP) * next.k();
	}

	/** パーツを描く部品にする。出す中身が無い（行が無い）ときは null。 */
	private static Piece pieceOf(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudData data, HudPart part,
			HudAnchor spot, int guiScale) {
		float k = TextScale.dots(part.sizePercent, guiScale);
		if (part.kind == PartKind.COMPASS) {
			CompassRenderer.Spec spec = CompassRenderer.Spec.of(part);
			int dw = CompassRenderer.width(font, config, spec);
			// 目盛りは画素の倍率で高さが変わる。設定画面の縮めたプレビュー（pose に倍率が掛かっている）では、描くときの倍率に合わせる
			int dh = CompassRenderer.height(font, config, spec, k * g.pose().m00());
			return new Piece(dw, dh, k, PartLook.CARD, (canvas, x, y, areaW) -> canvas.draw(
					x + alignOffset(spot, areaW, dw * k), y, k,
					() -> CompassRenderer.draw(g, font, config, spec, 0, 0, data.yaw())));
		}
		List<Row> rows = HudRows.rowsOf(part, data, config);
		if (rows.isEmpty()) {
			return null;
		}
		return switch (part.look) {
			case CARD -> cardPiece(g, font, config, spot, k, HudBlock.ofRows(rows, true, CARD_GAP, config.text.font));
			case TEXT -> plainPiece(g, font, config, spot, k, PartLook.TEXT,
					HudBlock.ofRows(rows, false, PLAIN_GAP, config.text.font), alignOf(spot));
			case LINE -> plainPiece(g, font, config, spot, k, PartLook.LINE, oneLineBlock(config, rows), HudBlock.LEFT);
		};
	}

	/** カード: 板 + 行ごとのアイコン。板の濃さは背景の濃さ設定（背景の有無にかかわらず出す）。 */
	private static Piece cardPiece(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudAnchor spot, float k,
			HudBlock block) {
		int dw = block.width(font) + CARD_PADDING * 2;
		int dh = block.height(font) + CARD_PADDING * 2;
		return new Piece(dw, dh, k, PartLook.CARD, (canvas, x, y, areaW) -> {
			float px = x + alignOffset(spot, areaW, dw * k);
			float pad = CARD_PADDING * k;
			canvas.draw(px, y, k, () -> HudBlock.drawPlate(g, 0, 0, dw, dh, plateAlpha(config)));
			canvas.draw(px + pad, y + pad, k,
					() -> block.draw(g, font, 0, 0, HudBlock.LEFT, HudText.shade(config)));
		});
	}

	/** 文字だけ・1 行の部品。背景は設定で有無を決める。 */
	private static Piece plainPiece(GuiGraphicsExtractor g, Font font, TidbitHudConfig config, HudAnchor spot, float k,
			PartLook look, HudBlock block, int align) {
		boolean plate = config.background.enabled;
		int padDesign = plate ? PLAIN_PADDING : 0;
		int dw = block.width(font) + padDesign * 2;
		int dh = block.height(font) + padDesign * 2;
		return new Piece(dw, dh, k, look, (canvas, x, y, areaW) -> {
			float px = x + alignOffset(spot, areaW, dw * k);
			float pad = padDesign * k;
			if (plate) {
				canvas.draw(px, y, k, () -> HudBlock.drawPlate(g, 0, 0, dw, dh, plateAlpha(config)));
			}
			canvas.draw(px + pad, y + pad, k,
					() -> block.draw(g, font, 0, 0, align, HudText.shade(config)));
		});
	}

	/** 行を「│」区切りで 1 行にしたブロック。 */
	private static HudBlock oneLineBlock(TidbitHudConfig config, List<Row> rows) {
		List<Segment> segments = new ArrayList<>();
		for (Row row : rows) {
			if (!segments.isEmpty()) {
				segments.add(new Segment(" \u2502 ", HudRows.COLOR_DIM));
			}
			segments.addAll(row.main());
		}
		return new HudBlock(List.of(new HudBlock.Line(null, segments, false)), false, PLAIN_GAP, config.text.font);
	}

	private static int alignOf(HudAnchor anchor) {
		return anchor.isRight() ? HudBlock.RIGHT : anchor.isLeft() ? HudBlock.LEFT : HudBlock.CENTER;
	}

	/** 場所の幅 areaWidth（px）の中で、幅 width の部品を置く左端（左の列は左、右の列は右、中央の列は中央）。 */
	private static float alignOffset(HudAnchor spot, float areaWidth, float width) {
		return spot.isLeft() ? 0 : spot.isRight() ? areaWidth - width : (areaWidth - width) / 2f;
	}

	/** 背景（板）の不透明度 0〜255。 */
	static int plateAlpha(TidbitHudConfig config) {
		return Math.round(config.background.opacity * 255 / 100f);
	}
}
