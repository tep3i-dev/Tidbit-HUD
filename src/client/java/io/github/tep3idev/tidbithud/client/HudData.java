package io.github.tep3idev.tidbithud.client;

import java.time.LocalTime;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;

import io.github.tep3idev.tidbithud.HudMath.DimensionKind;

/**
 * HUD に出す元の値（ゲームから読んだもの）。描画・行の組み立てはこの値だけを見るので、
 * ワールドに入っていないとき（設定画面のプレビュー）は {@link #sample()} の見本の値を使える。
 */
public record HudData(
		int x,
		int y,
		int z,
		DimensionKind dimension,
		float yaw,
		/** ゲームの言語でのバイオーム名。 */
		String biomeName,
		/** バイオームのコード名（minecraft:plains の形）。 */
		String biomeId,
		long clockTicks,
		int blockLight,
		int fps,
		/** 小数で出すときの FPS（自前の計測。まだ値が無ければ fps と同じ）。 */
		double fpsPrecise,
		/** 時間が流れるディメンションか（ネザー・エンドは流れない）。 */
		boolean timeFlows,
		/** PC の時計の、0 時からの分（0〜1439）。 */
		int realMinuteOfDay) {

	/** ゲームから読む。プレイヤー・ワールドが無いときは null。 */
	public static HudData fromGame(Minecraft mc) {
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null) {
			return null;
		}
		BlockPos pos = player.blockPosition();
		DimensionKind dimension = level.dimension() == Level.OVERWORLD ? DimensionKind.OVERWORLD
				: level.dimension() == Level.NETHER ? DimensionKind.NETHER
						: DimensionKind.OTHER;
		return new HudData(
				pos.getX(), pos.getY(), pos.getZ(),
				dimension,
				player.getYRot(),
				biomeName(level.getBiome(pos.getX(), pos.getY(), pos.getZ())),
				biomeId(level.getBiome(pos.getX(), pos.getY(), pos.getZ())),
				level.getOverworldClockTime(),
				level.getBrightness(LightLayer.BLOCK, pos),
				mc.getFps(),
				HudRenderer.FPS.fps(mc.getFps()),
				!level.dimensionType().hasFixedTime(),
				nowMinuteOfDay());
	}

	/** ワールドに入っていないとき用の見本の値。 */
	public static HudData sample() {
		return new HudData(128, 64, -256, DimensionKind.OVERWORLD, -135f,
				I18n.get("tidbithud.hud.sample_biome"), "minecraft:plains", 8417L, 0, 144, 143.8, true, 20 * 60 + 45);
	}

	private static int nowMinuteOfDay() {
		LocalTime now = LocalTime.now();
		return now.getHour() * 60 + now.getMinute();
	}

	/** バイオームのコード名。分からなければ minecraft:unknown。 */
	private static String biomeId(Holder<Biome> biome) {
		return biome.unwrapKey().map(key -> key.identifier().toString()).orElse("minecraft:unknown");
	}

	/** バイオームの翻訳名（biome.<namespace>.<path>）。訳が無ければ id の path。 */
	private static String biomeName(Holder<Biome> biome) {
		return biome.unwrapKey().map(key -> {
			String langKey = key.identifier().toLanguageKey("biome");
			String translated = I18n.get(langKey);
			return translated.equals(langKey) ? key.identifier().getPath() : translated;
		}).orElseGet(() -> I18n.get("tidbithud.hud.biome_unknown"));
	}
}
