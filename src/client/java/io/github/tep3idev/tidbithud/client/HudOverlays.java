package io.github.tep3idev.tidbithud.client;

import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import io.github.tep3idev.tidbithud.HudOverlap;
import io.github.tep3idev.tidbithud.TidbitHud;

/**
 * 本体の HUD のうち、MOD の HUD と重なりやすいもの（ポーション効果のアイコン・ボスのバー）の占める場所を調べる。
 * 計算は {@link HudOverlap}（純粋）、ここはゲームから数を読むだけ。
 */
final class HudOverlays {
	/**
	 * 右上・上中央に置くものの上端の最小値（GUI の座標。0 は本体のものが無い）と、ホットバーの上に置くものの下端の y
	 * （{@link #DEFAULT_HOTBAR_BOTTOM} は、体力の行だけが出ている標準の高さ）。
	 */
	record Offsets(int topRight, int topCenter, int hotbarBottom) {
		static final Offsets NONE = new Offsets(0, 0, DEFAULT_HOTBAR_BOTTOM);
	}

	/** ホットバーの上の高さを決めていない（見本・プレビュー）ことを表す値。標準の高さを使う。 */
	static final int DEFAULT_HOTBAR_BOTTOM = Integer.MIN_VALUE;

	private static Field overlayMessageField;
	private static Field overlayMessageTimeField;
	/** 反射で読めなかったら、以後は試さずアクションバーの文字は無いものとする。 */
	private static boolean overlayMessageUnavailable;
	private static Field toolTimerField;
	private static Field toolStackField;
	/** 反射で読めなかったら、以後は試さずアイテム名は出ていないものとする。 */
	private static boolean itemNameUnavailable;
	private static Field bossOverlayField;
	private static Field bossEventsField;
	/** 反射で読めなかったら、以後は試さずボスのバーは無いものとする。 */
	private static boolean bossUnavailable;

	private HudOverlays() {
	}

	static Offsets current(Minecraft mc, int guiHeight) {
		return new Offsets(HudOverlap.topRightStart(hasBeneficialEffect(mc), hasHarmfulEffect(mc)),
				HudOverlap.topCenterStart(bossBarCount(mc), guiHeight), hotbarBottom(mc, guiHeight));
	}

	/**
	 * ホットバーの上に置くものの下端の y。体力・満腹度の行（サバイバル・アドベンチャーだけ）・防具の段・酸素の泡の段・
	 * アクションバーの文字に合わせて動く（計算は {@link HudOverlap#hotbarBottom}）。
	 */
	static int hotbarBottom(Minecraft mc, int guiHeight) {
		LocalPlayer player = mc.player;
		boolean statusBars = player != null && mc.gameMode != null && mc.gameMode.canHurtPlayer();
		int rows = 1;
		boolean armor = false;
		boolean air = false;
		if (statusBars) {
			rows = HudOverlap.heartRows(player.getMaxHealth(), player.getAbsorptionAmount());
			armor = player.getArmorValue() > 0;
			air = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
		}
		return HudOverlap.hotbarBottom(guiHeight, statusBars, rows, armor, air, actionBarShown(mc), itemNameShown(mc),
				vehicleRows(mc));
	}

	/** 乗っている乗り物の体力のハートの段数（本体は体力を出す乗り物だけ。乗っていなければ 0）。 */
	private static int vehicleRows(Minecraft mc) {
		if (mc.player != null && mc.player.getVehicle() instanceof LivingEntity vehicle) {
			return HudOverlap.vehicleHeartRows(vehicle.getMaxHealth(), vehicle.showVehicleHealth());
		}
		return 0;
	}

	/**
	 * 持ち替えたときに出る本体のアイテム名（toolHighlightTimer が正で、lastToolHighlight が空でない間）が出ているか。
	 * 本体は公開していないので反射で読む。読めなければ避けない。
	 */
	private static boolean itemNameShown(Minecraft mc) {
		if (itemNameUnavailable) {
			return false;
		}
		try {
			if (toolTimerField == null) {
				Field timer = Hud.class.getDeclaredField("toolHighlightTimer");
				timer.setAccessible(true);
				Field stack = Hud.class.getDeclaredField("lastToolHighlight");
				stack.setAccessible(true);
				toolStackField = stack;
				toolTimerField = timer;
			}
			return toolTimerField.getInt(mc.gui.hud) > 0 && !((ItemStack) toolStackField.get(mc.gui.hud)).isEmpty();
		} catch (ReflectiveOperationException | RuntimeException e) {
			itemNameUnavailable = true;
			TidbitHud.LOGGER.warn("アイテム名の表示状態を読めないので、ホットバーの上の表示は避けない", e);
			return false;
		}
	}

	/** 本体のアクションバーの文字（「ベッドで寝られません」など）が出ているか（本体は公開していないので反射で読む）。 */
	private static boolean actionBarShown(Minecraft mc) {
		if (overlayMessageUnavailable) {
			return false;
		}
		try {
			if (overlayMessageTimeField == null) {
				Field message = Hud.class.getDeclaredField("overlayMessageString");
				message.setAccessible(true);
				Field time = Hud.class.getDeclaredField("overlayMessageTime");
				time.setAccessible(true);
				overlayMessageField = message;
				overlayMessageTimeField = time;
			}
			return overlayMessageField.get(mc.gui.hud) != null && overlayMessageTimeField.getInt(mc.gui.hud) > 0;
		} catch (ReflectiveOperationException | RuntimeException e) {
			overlayMessageUnavailable = true;
			TidbitHud.LOGGER.warn("アクションバーの文字を読めないので、ホットバーの上の表示は避けない", e);
			return false;
		}
	}

	/** 本体は、効果があって、効果を出す画面（インベントリ）でないときだけアイコンを右上に出す。 */
	private static boolean showsEffects(Minecraft mc) {
		if (mc.player == null || mc.player.getActiveEffects().isEmpty()) {
			return false;
		}
		return mc.gui.screen() == null || !mc.gui.screen().showsActiveEffects();
	}

	private static boolean hasBeneficialEffect(Minecraft mc) {
		return hasEffect(mc, true);
	}

	private static boolean hasHarmfulEffect(Minecraft mc) {
		return hasEffect(mc, false);
	}

	private static boolean hasEffect(Minecraft mc, boolean beneficial) {
		if (!showsEffects(mc)) {
			return false;
		}
		for (MobEffectInstance effect : mc.player.getActiveEffects()) {
			if (effect.showIcon() && effect.getEffect().value().isBeneficial() == beneficial) {
				return true;
			}
		}
		return false;
	}

	/** 画面に出ているボスのバーの数（本体の BossHealthOverlay は数を公開していないので、反射で読む）。 */
	@SuppressWarnings("unchecked")
	private static int bossBarCount(Minecraft mc) {
		if (bossUnavailable) {
			return 0;
		}
		try {
			if (bossEventsField == null) {
				Field overlayField = Hud.class.getDeclaredField("bossOverlay");
				overlayField.setAccessible(true);
				Field eventsField = BossHealthOverlay.class.getDeclaredField("events");
				eventsField.setAccessible(true);
				bossOverlayField = overlayField;
				bossEventsField = eventsField;
			}
			Object overlay = bossOverlayField.get(mc.gui.hud);
			return ((Map<?, ?>) bossEventsField.get(overlay)).size();
		} catch (ReflectiveOperationException | RuntimeException e) {
			bossUnavailable = true;
			TidbitHud.LOGGER.warn("ボスのバーの数を読めないので、ボスのバーとの重なりは避けない", e);
			return 0;
		}
	}
}
