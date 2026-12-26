package io.github.tep3idev.tidbithud.client;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;

import io.github.tep3idev.tidbithud.Monochrome;
import io.github.tep3idev.tidbithud.NeedleStyle;

/**
 * 方位磁針の盤を画像に焼いて貼る。画面の画素を単位に計算してテクスチャに焼き、毎フレームはそれを 1 回貼るだけにする。
 * 見た目・向き（1 度単位）・大きさ・縁取り・モノクロが同じ間は焼き直さない。画素の色は見た目ごとの {@link NeedleArt} が決める。
 * テクスチャは TextureManager に登録しないので、リソースの読み直しでは消えない。
 */
final class NeedleDial {
	/** 焼いた画像の数の上限。大きさの違うパーツやプレビューは別の画像になり、向きを変えるぶんもここに残る。 */
	private static final int IMAGE_LIMIT = 16;
	/** 向きによらない部分を覚えておく、見た目・大きさ・縁の組み合わせの数。 */
	private static final int ART_LIMIT = 4;

	private record Key(NeedleArt.Layout layout, int degrees, boolean mono) {
	}

	private record ArtKey(NeedleArt.Layout layout, boolean mono) {
	}

	/** 焼いた画像。最近に使ったものほど後ろ。 */
	private static final Map<Key, TextureResources> IMAGES = new LinkedHashMap<>(IMAGE_LIMIT * 2, 0.75f, true);
	private static final Map<ArtKey, NeedleArt> ARTS = new LinkedHashMap<>(ART_LIMIT * 2, 0.75f, true);

	private NeedleDial() {
	}

	/**
	 * 直径 size 画素の盤を、左上が原点になるように貼る。座標の 1 が画面の 1 画素の状態で呼ぶ。
	 * degrees は北を指す向き（画面の上から反時計回り = プレイヤーの方位）。
	 */
	static void draw(GuiGraphicsExtractor g, TidbitHudConfig config, NeedleStyle style, int size, int dots, int degrees) {
		NeedleArt.Layout layout = new NeedleArt.Layout(style, size, dots, HudText.shade(config));
		TextureResources image = image(new Key(layout, Math.floorMod(degrees, 360), config.text.mono));
		int pad = layout.pad();
		g.blit(image.textureView(), image.sampler(), -pad, -pad, size + pad, size + pad, 0f, 1f, 0f, 1f);
	}

	private static TextureResources image(Key key) {
		TextureResources image = IMAGES.get(key);
		if (image != null) {
			return image;
		}
		// 上限なら、いちばん長く使っていない画像を捨てる。大きさが同じならテクスチャは使い回す
		TextureResources old = null;
		if (IMAGES.size() >= IMAGE_LIMIT) {
			Iterator<TextureResources> eldest = IMAGES.values().iterator();
			old = eldest.next();
			eldest.remove();
		}
		int width = key.layout().width();
		if (old != null && old.texture().getWidth(0) != width) {
			old.close();
			old = null;
		}
		int[] pixels = art(new ArtKey(key.layout(), key.mono())).bake(key.degrees());
		try (NativeImage source = new NativeImage(width, width, false)) {
			for (int i = 0; i < pixels.length; i++) {
				source.setPixel(i % width, i / width, Monochrome.apply(key.mono(), pixels[i]));
			}
			if (old == null) {
				image = TextureResources.from2dImage(() -> "Tidbit HUD compass needle", source,
						RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			} else {
				source.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), old.texture());
				image = old;
			}
		}
		IMAGES.put(key, image);
		return image;
	}

	private static NeedleArt art(ArtKey key) {
		NeedleArt art = ARTS.get(key);
		if (art == null) {
			if (ARTS.size() >= ART_LIMIT) {
				Iterator<NeedleArt> eldest = ARTS.values().iterator();
				eldest.next();
				eldest.remove();
			}
			art = NeedleArt.create(key.layout(), key.mono());
			ARTS.put(key, art);
		}
		return art;
	}
}
