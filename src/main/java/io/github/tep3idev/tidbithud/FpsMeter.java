package io.github.tep3idev.tidbithud;

import java.util.Locale;

/**
 * FPS を小数で出すための計測。フレームを 1 つ描くたびに {@link #frame} を呼ぶと、約 1 秒ごとに
 * 「フレーム数 / 実際の経過時間」を出す。時刻（ナノ秒）は引数で受け取るので、Minecraft に依らずテストできる。
 */
public final class FpsMeter {
	private static final long WINDOW_NANOS = 1_000_000_000L;
	/** フレームの間がこれ以上あいたら（ワールドを出た・HUD が呼ばれなかった）、数え直す。 */
	private static final long GAP_NANOS = 2_000_000_000L;

	private boolean started;
	private long windowStart;
	private long lastFrame;
	private int frames;
	/** 直近の値。まだ無いときは負。 */
	private double fps = -1;

	public void frame(long nanos) {
		if (!started || nanos - lastFrame >= GAP_NANOS) {
			started = true;
			windowStart = nanos;
			lastFrame = nanos;
			frames = 0;
			fps = -1;
			return;
		}
		lastFrame = nanos;
		frames++;
		long elapsed = nanos - windowStart;
		if (elapsed >= WINDOW_NANOS) {
			fps = frames * 1e9 / elapsed;
			windowStart = nanos;
			frames = 0;
		}
	}

	/** 直近の FPS。まだ値が無いときは fallback。 */
	public double fps(double fallback) {
		return fps < 0 ? fallback : fps;
	}

	/** 小数点 1 位までの文字にする（小数点は言語によらず「.」）。 */
	public static String format(double fps) {
		return String.format(Locale.ROOT, "%.1f", fps);
	}

	/** 色分けに使う整数の FPS。画面に出る値（小数点 1 位に丸めたもの）の整数部分（59.96 は「60.0」なので 60）。 */
	public static int wholeShown(double fps) {
		return (int) (Math.round(fps * 10) / 10);
	}
}
