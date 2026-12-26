package io.github.tep3idev.tidbithud.client;

/**
 * 不透明な丸い盤の絵（フラット・文字盤）。向きによらない層（縁・盤・固定の印）を 1 度だけ計算し、
 * 向きに合わせて回る図形は、その写しの上に図形が収まる範囲だけ重ねる。縁取り・影の黒は外周に付ける。
 */
abstract class DiscArt extends NeedleArt {
	/** 図形の色。(x, y) は回す前の座標。 */
	interface Paint {
		int at(double x, double y);
	}

	/**
	 * 回す前（北が上）の座標で決めた図形。filled なら凸の多角形、そうでなければ折れ線で、
	 * どちらも radius だけ太らせて角を丸める。points は x, y の順に並べる。
	 */
	record Shape(double[] points, boolean filled, double radius, Paint paint) {
		static Shape polygon(int color, double round, double... points) {
			return new Shape(points, true, round, (x, y) -> color);
		}

		static Shape line(int color, double half, double... points) {
			return new Shape(points, false, half, (x, y) -> color);
		}

		static Shape dot(int color, double radius) {
			return new Shape(new double[] {0, 0, 0, 0}, false, radius, (x, y) -> color);
		}

		/** 縁までの距離（内側は負）。 */
		double distance(double x, double y) {
			int n = points.length;
			double nearest = Double.MAX_VALUE;
			int last = filled ? n : n - 2;
			boolean inside = filled;
			double turn = 0;
			for (int i = 0; i < last; i += 2) {
				double ax = points[i];
				double ay = points[i + 1];
				double ex = points[(i + 2) % n] - ax;
				double ey = points[(i + 3) % n] - ay;
				double px = x - ax;
				double py = y - ay;
				double length = ex * ex + ey * ey;
				double t = length > 0 ? Math.clamp((px * ex + py * ey) / length, 0, 1) : 0;
				double dx = px - ex * t;
				double dy = py - ey * t;
				nearest = Math.min(nearest, dx * dx + dy * dy);
				if (inside) {
					// 凸なので、どの辺から見ても同じ側なら内側
					double cross = ex * py - ey * px;
					inside = cross * turn >= 0;
					turn = cross == 0 ? turn : Math.signum(cross);
				}
			}
			double d = Math.sqrt(nearest);
			return (inside ? -d : d) - radius;
		}
	}

	final Layout layout;
	/** 向きによらない層の画素。 */
	private int[] base;

	DiscArt(Layout layout) {
		this.layout = layout;
	}

	/**
	 * 向きによらない層を作る。外周の円の中を、縁（幅 rim。右下の半分は rimDark）と盤（右下の半分は faceDark）で塗り、
	 * その上に shapes を置く。2 色の境は右上から左下への斜めの線。
	 */
	final void base(double rim, int rimLight, int rimDark, int faceLight, int faceDark, Shape... shapes) {
		int width = layout.width();
		int pad = layout.pad();
		double radius = layout.radius();
		double grow = layout.grow();
		double shift = layout.shift();
		double strength = layout.strength();
		base = new int[width * width];
		Blend blend = new Blend();
		for (int i = 0; i < base.length; i++) {
			double x = i % width - pad + 0.5 - radius;
			double y = i / width - pad + 0.5 - radius;
			double r = Math.sqrt(x * x + y * y);
			double lower = Math.clamp((x + y) * Math.sqrt(0.5) + 0.5, 0, 1);
			blend.red = blend.green = blend.blue = blend.alpha = blend.covered = 0;
			blend.over(mix(rimLight, rimDark, lower), coverage(r - radius));
			blend.over(mix(faceLight, faceDark, lower), coverage(r - (radius - rim)));
			double edge = strength > 0 ? coverage(Math.hypot(x - shift, y - shift) - radius - grow) : 0;
			base[i] = blend.color(edge, strength);
		}
		for (Shape shape : shapes) {
			paint(base, shape, 0);
		}
	}

	/** 向きによらない層の写し。 */
	final int[] copy() {
		return base.clone();
	}

	/** shape を angle（度。時計回り）だけ回して、不透明な画素の上に重ねる。 */
	final void paint(int[] pixels, Shape shape, double angle) {
		double sin = Math.sin(Math.toRadians(angle));
		double cos = Math.cos(Math.toRadians(angle));
		double[] points = shape.points();
		double minX = Double.MAX_VALUE;
		double minY = Double.MAX_VALUE;
		double maxX = -Double.MAX_VALUE;
		double maxY = -Double.MAX_VALUE;
		for (int i = 0; i < points.length; i += 2) {
			double x = points[i] * cos - points[i + 1] * sin;
			double y = points[i] * sin + points[i + 1] * cos;
			minX = Math.min(minX, x);
			minY = Math.min(minY, y);
			maxX = Math.max(maxX, x);
			maxY = Math.max(maxY, y);
		}
		int width = layout.width();
		double center = layout.pad() + layout.radius();
		double margin = shape.radius() + 1;
		int left = Math.max(0, (int) (center + minX - margin));
		int right = Math.min(width, (int) (center + maxX + margin) + 1);
		int top = Math.max(0, (int) (center + minY - margin));
		int bottom = Math.min(width, (int) (center + maxY + margin) + 1);
		for (int row = top; row < bottom; row++) {
			double y = row + 0.5 - center;
			for (int column = left; column < right; column++) {
				double x = column + 0.5 - center;
				double u = x * cos + y * sin;
				double v = y * cos - x * sin;
				double cover = coverage(shape.distance(u, v));
				if (cover > 0) {
					int i = row * width + column;
					pixels[i] = mix(pixels[i], shape.paint().at(u, v), cover);
				}
			}
		}
	}
}
