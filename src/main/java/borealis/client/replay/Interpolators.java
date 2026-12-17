package borealis.client.replay;

/**
 * Smooth curves through keyframe values over time (one channel at a time): Catmull-Rom
 * (passes through every keyframe, tangents from the neighbours), a natural cubic spline
 * (smoothest, the whole path bends together) and straight lines.
 */
public final class Interpolators {

	public static final int CATMULL = 0, CUBIC = 1, LINEAR = 2;
	public static final String[] NAMES = { "Catmull-Rom", "Cubic", "Linear" };

	private Interpolators() {
	}

	public static int parse(String s) {
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equalsIgnoreCase(s)) return i;
		return CATMULL;
	}

	/** The segment that holds {@code t} (0..n-2), for n >= 2 sorted times. */
	static int segment(double[] ts, double t) {
		int n = ts.length, i = 0;
		while (i < n - 2 && t >= ts[i + 1]) i++;
		return i;
	}

	/** Value of one channel at {@code t} inside segment {@code i}, with the given kind. */
	static double eval(int kind, double[] ts, double[] vs, double[] spline, int i, double t) {
		int n = ts.length;
		double t0 = ts[i], t1 = ts[i + 1], h = t1 - t0;
		if (h <= 0) return vs[i + 1];
		double u = Math.max(0, Math.min(1, (t - t0) / h));
		if (kind == LINEAR || n == 2 && kind != CUBIC) return vs[i] + (vs[i + 1] - vs[i]) * u;
		if (kind == CUBIC && spline != null) {
			// natural cubic spline with second derivatives M
			double a = 1 - u, b = u;
			return a * vs[i] + b * vs[i + 1] + ((a * a * a - a) * spline[i] + (b * b * b - b) * spline[i + 1]) * h * h / 6.0;
		}
		// Catmull-Rom (Hermite with tangents from the neighbours, aware of uneven spacing)
		double m0 = tangent(ts, vs, i), m1 = tangent(ts, vs, i + 1);
		double u2 = u * u, u3 = u2 * u;
		double h00 = 2 * u3 - 3 * u2 + 1, h10 = u3 - 2 * u2 + u, h01 = -2 * u3 + 3 * u2, h11 = u3 - u2;
		return h00 * vs[i] + h10 * h * m0 + h01 * vs[i + 1] + h11 * h * m1;
	}

	private static double tangent(double[] ts, double[] vs, int k) {
		int n = ts.length;
		int a = Math.max(0, k - 1), b = Math.min(n - 1, k + 1);
		double dt = ts[b] - ts[a];
		return dt <= 0 ? 0 : (vs[b] - vs[a]) / dt;
	}

	/** Second derivatives of the natural cubic spline through (ts, vs). */
	static double[] spline(double[] ts, double[] vs) {
		int n = ts.length;
		double[] m = new double[n];
		if (n < 3) return m;
		double[] a = new double[n], b = new double[n], c = new double[n], d = new double[n];
		for (int i = 1; i < n - 1; i++) {
			double h0 = Math.max(1e-6, ts[i] - ts[i - 1]), h1 = Math.max(1e-6, ts[i + 1] - ts[i]);
			a[i] = h0;
			b[i] = 2 * (h0 + h1);
			c[i] = h1;
			d[i] = 6 * ((vs[i + 1] - vs[i]) / h1 - (vs[i] - vs[i - 1]) / h0);
		}
		// Thomas algorithm (M[0] = M[n-1] = 0)
		for (int i = 2; i < n - 1; i++) {
			double w = a[i] / b[i - 1];
			b[i] -= w * c[i - 1];
			d[i] -= w * d[i - 1];
		}
		for (int i = n - 2; i >= 1; i--) m[i] = (d[i] - (i + 1 < n - 1 ? c[i] * m[i + 1] : 0)) / b[i];
		return m;
	}
}
