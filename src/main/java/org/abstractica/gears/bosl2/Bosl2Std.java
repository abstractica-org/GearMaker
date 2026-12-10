/*
 * Translated to Java from BOSL2 (https://github.com/BelfrySCAD/BOSL2),
 * commit 8158a705 (2026-12-04): helpers from math.scad, lists.scad,
 * comparisons.scad, vectors.scad, coords.scad, geometry.scad, paths.scad,
 * drawing.scad, trigonometry.scad, transforms.scad and affine.scad, plus the
 * OpenSCAD built-ins they rely on. See LICENSE-BOSL2.
 *
 * Copyright (c) 2017-2019, Revar Desmera. All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * * Redistributions of source code must retain the above copyright notice,
 *   this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright notice,
 *   this list of conditions and the following disclaimer in the documentation
 *   and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 */
package org.abstractica.gears.bosl2;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * The parts of BOSL2's standard library (and of OpenSCAD's built-ins) that
 * {@link Bosl2Gears} needs, translated one function at a time. Methods carry
 * the BOSL2 name in camelCase. Points are {@code double[2]}, paths are
 * {@code List<double[]>}; angles are in degrees, as in OpenSCAD.
 * <p>
 * Arithmetic follows the OpenSCAD expressions term by term (same operation
 * order), and the degree trigonometry reproduces OpenSCAD's own (exact values
 * at multiples of 30 and 45 degrees), so results normally agree with BOSL2 to
 * the last bit or two.
 */
public final class Bosl2Std
{
	/** BOSL2's {@code _EPSILON}. */
	public static final double EPSILON = 1e-9;
	/** BOSL2's {@code INCH}. */
	public static final double INCH = 25.4;

	private static final double SQRT1_2 = 0.70710678118654752440;
	private static final double SQRT3_4 = 0.86602540378443864676;

	private Bosl2Std()
	{
	}

	// ---------------------------------------------------------------
	// OpenSCAD built-ins
	// ---------------------------------------------------------------

	private static double deg2rad(double x)
	{
		return x * (Math.PI / 180.0);
	}

	private static double rad2deg(double x)
	{
		return x * (180.0 / Math.PI);
	}

	private static double reduce360(double x)
	{
		if (x < 360.0 && x >= 0.0)
		{
			return x;
		}
		x = x % 360.0;
		if (x < 0.0)
		{
			x += 360.0;
		}
		return x;
	}

	/** OpenSCAD {@code sin} (degrees). */
	public static double sin(double x)
	{
		if (!Double.isFinite(x))
		{
			return Double.NaN;
		}
		x = reduce360(x);
		boolean oppose = x >= 180.0;
		if (oppose)
		{
			x -= 180.0;
		}
		if (x > 90.0)
		{
			x = 180.0 - x;
		}
		if (x < 45.0)
		{
			x = x == 30.0 ? 0.5 : Math.sin(deg2rad(x));
		}
		else if (x == 45.0)
		{
			x = SQRT1_2;
		}
		else if (x == 60.0)
		{
			x = SQRT3_4;
		}
		else
		{
			x = Math.cos(deg2rad(90.0 - x));
		}
		return oppose ? -x : x;
	}

	/** OpenSCAD {@code cos} (degrees). */
	public static double cos(double x)
	{
		if (!Double.isFinite(x))
		{
			return Double.NaN;
		}
		x = reduce360(x);
		boolean oppose = x >= 180.0;
		if (oppose)
		{
			x -= 180.0;
		}
		if (x > 90.0)
		{
			x = 180.0 - x;
			oppose = !oppose;
		}
		if (x > 45.0)
		{
			x = x == 60.0 ? 0.5 : Math.sin(deg2rad(90.0 - x));
		}
		else if (x == 45.0)
		{
			x = SQRT1_2;
		}
		else if (x == 30.0)
		{
			x = SQRT3_4;
		}
		else
		{
			x = Math.cos(deg2rad(x));
		}
		return oppose ? -x : x;
	}

	/** OpenSCAD {@code tan} (degrees). */
	public static double tan(double x)
	{
		if (!Double.isFinite(x))
		{
			return Double.NaN;
		}
		x = reduce360(x);
		if (x == 90.0)
		{
			return Double.POSITIVE_INFINITY;
		}
		if (x == 270.0)
		{
			return Double.NEGATIVE_INFINITY;
		}
		if (x >= 180.0)
		{
			x -= 180.0;
		}
		boolean oppose = x > 90.0;
		if (oppose)
		{
			x = 180.0 - x;
		}
		double r;
		if (x == 45.0)
		{
			r = 1.0;
		}
		else if (x == 60.0)
		{
			r = Math.sqrt(3.0);
		}
		else
		{
			r = Math.tan(deg2rad(x));
		}
		return oppose ? -r : r;
	}

	/** OpenSCAD {@code asin} (degrees). */
	public static double asin(double x)
	{
		if (x == 0.5)
		{
			return 30.0;
		}
		if (x == -0.5)
		{
			return -30.0;
		}
		return rad2deg(Math.asin(x));
	}

	/** OpenSCAD {@code acos} (degrees). */
	public static double acos(double x)
	{
		if (x == 0.5)
		{
			return 60.0;
		}
		if (x == -0.5)
		{
			return 120.0;
		}
		return rad2deg(Math.acos(x));
	}

	/** OpenSCAD {@code atan} (degrees). */
	public static double atan(double x)
	{
		return rad2deg(Math.atan(x));
	}

	/** OpenSCAD {@code atan2} (degrees). */
	public static double atan2(double y, double x)
	{
		return rad2deg(Math.atan2(y, x));
	}

	/** OpenSCAD {@code round}: halves away from zero (C's round). */
	public static double round(double x)
	{
		return x < 0 ? -Math.floor(-x + 0.5) : Math.floor(x + 0.5);
	}

	/** OpenSCAD {@code norm} of a 2D vector: sqrt of the sum of squares. */
	public static double norm(double[] v)
	{
		return Math.sqrt(v[0] * v[0] + v[1] * v[1]);
	}

	/**
	 * OpenSCAD {@code lookup(key, table)}: linear interpolation in a table of
	 * [key, value] rows, which need not be sorted; clamps outside the keys.
	 */
	public static double lookup(double p, List<double[]> vec)
	{
		double lowP = vec.getFirst()[0];
		double lowV = vec.getFirst()[1];
		double highP = lowP;
		double highV = lowV;
		for (int i = 1; i < vec.size(); ++i)
		{
			double thisP = vec.get(i)[0];
			double thisV = vec.get(i)[1];
			if (thisP <= p && (thisP > lowP || lowP > p))
			{
				lowP = thisP;
				lowV = thisV;
			}
			if (thisP >= p && (thisP < highP || highP < p))
			{
				highP = thisP;
				highV = thisV;
			}
		}
		if (p <= lowP)
		{
			return highV;
		}
		if (p >= highP)
		{
			return lowV;
		}
		double f = (p - lowP) / (highP - lowP);
		return highV * f + lowV * (1 - f);
	}

	/**
	 * The values of an OpenSCAD range {@code [begin:step:end]}: begin + i*step
	 * for i = 0 .. floor((end - begin) / step).
	 */
	public static double[] range(double begin, double step, double end)
	{
		if (step > 0 ? begin > end : begin < end)
		{
			return new double[0];
		}
		long n = (long) Math.floor((end - begin) / step) + 1;
		double[] res = new double[(int) n];
		for (int i = 0; i < n; ++i)
		{
			res[i] = begin + step * i;
		}
		return res;
	}

	// ---------------------------------------------------------------
	// Vectors (2D)
	// ---------------------------------------------------------------

	public static double[] v(double x, double y)
	{
		return new double[]{x, y};
	}

	public static double[] add(double[] a, double[] b)
	{
		return v(a[0] + b[0], a[1] + b[1]);
	}

	public static double[] sub(double[] a, double[] b)
	{
		return v(a[0] - b[0], a[1] - b[1]);
	}

	public static double[] mul(double s, double[] a)
	{
		return v(s * a[0], s * a[1]);
	}

	public static double[] div(double[] a, double s)
	{
		return v(a[0] / s, a[1] / s);
	}

	public static double dot(double[] a, double[] b)
	{
		return a[0] * b[0] + a[1] * b[1];
	}

	/** OpenSCAD {@code cross} of two 2D vectors (a scalar). */
	public static double cross(double[] a, double[] b)
	{
		return a[0] * b[1] - a[1] * b[0];
	}

	/** vectors.scad {@code unit(v)}. */
	public static double[] unit(double[] v)
	{
		double n = norm(v);
		if (n < EPSILON)
		{
			throw new IllegalArgumentException("Cannot normalize a zero vector.");
		}
		return div(v, n);
	}

	/** math.scad {@code lerp(a, b, u)} for numbers. */
	public static double lerp(double a, double b, double u)
	{
		return (1 - u) * a + u * b;
	}

	/** math.scad {@code lerp(a, b, u)} for points. */
	public static double[] lerp(double[] a, double[] b, double u)
	{
		return v((1 - u) * a[0] + u * b[0], (1 - u) * a[1] + u * b[1]);
	}

	/** vectors.scad {@code v_theta(v)}. */
	public static double vTheta(double[] v)
	{
		return atan2(v[1], v[0]);
	}

	/** vectors.scad {@code vector_angle(v1, v2)} for two vectors. */
	public static double vectorAngle(double[] v1, double[] v2)
	{
		double norm0 = norm(v1);
		double norm1 = norm(v2);
		if (!(norm0 > 0 && norm1 > 0))
		{
			throw new IllegalArgumentException("Zero length vector.");
		}
		return acos(constrain(dot(v1, v2) / (norm0 * norm1), -1, 1));
	}

	/** vectors.scad {@code vector_angle([p0, p1, p2])}: the angle at p1. */
	public static double vectorAngle(double[] p0, double[] p1, double[] p2)
	{
		return vectorAngle(sub(p0, p1), sub(p2, p1));
	}

	/** math.scad {@code constrain(v, min, max)}. */
	public static double constrain(double v, double minval, double maxval)
	{
		return Math.max(minval, Math.min(v, maxval));
	}

	/** math.scad {@code posmod(x, m)}. */
	public static double posmod(double x, double m)
	{
		return (x % m + m) % m;
	}

	/** math.scad {@code modang(x)}. */
	public static double modang(double x)
	{
		double xx = posmod(x, 360);
		return xx < 180 ? xx : xx - 360;
	}

	/** trigonometry.scad {@code adj_ang_to_opp(adj, ang)}. */
	public static double adjAngToOpp(double adj, double ang)
	{
		return adj * tan(ang);
	}

	/** trigonometry.scad {@code ang_adj_to_opp(ang, adj)}. */
	public static double angAdjToOpp(double ang, double adj)
	{
		return adjAngToOpp(adj, ang);
	}

	/** coords.scad {@code polar_to_xy(r, theta)}. */
	public static double[] polarToXy(double r, double theta)
	{
		return v(r * cos(theta), r * sin(theta));
	}

	/** coords.scad {@code xy_to_polar(x, y)}: [radius, angle]. */
	public static double[] xyToPolar(double x, double y)
	{
		return v(norm(v(x, y)), atan2(y, x));
	}

	/** coords.scad {@code xy_to_polar(p)}. */
	public static double[] xyToPolar(double[] p)
	{
		return xyToPolar(p[0], p[1]);
	}

	// ---------------------------------------------------------------
	// Transforms (affine.scad / transforms.scad applied to 2D points)
	// ---------------------------------------------------------------

	/**
	 * transforms.scad {@code apply(M, p)} of a 4x4 affine matrix to 2D points,
	 * as BOSL2's {@code _apply} computes it: {@code [x, y, 0, 1] * M^T}.
	 */
	public static List<double[]> apply(double[][] m, List<double[]> points)
	{
		List<double[]> res = new ArrayList<>(points.size());
		for (double[] p : points)
		{
			double[] q = new double[2];
			for (int j = 0; j < 2; ++j)
			{
				q[j] = p[0] * m[j][0] + p[1] * m[j][1] + 0 * m[j][2] + 1 * m[j][3];
			}
			res.add(q);
		}
		return res;
	}

	/** affine.scad {@code affine3d_zrot(ang)}. */
	public static double[][] affine3dZrot(double ang)
	{
		return new double[][]{
			{cos(ang), -sin(ang), 0, 0},
			{sin(ang), cos(ang), 0, 0},
			{0, 0, 1, 0},
			{0, 0, 0, 1}};
	}

	/** affine.scad {@code affine3d_mirror(v)} for a 2D v (z = 0). */
	public static double[][] affine3dMirror(double[] v2)
	{
		double[] v = unit(v2);
		double a = v[0];
		double b = v[1];
		double c = 0;
		return new double[][]{
			{1 - 2 * a * a, -2 * a * b, -2 * a * c, 0},
			{-2 * b * a, 1 - 2 * b * b, -2 * b * c, 0},
			{-2 * c * a, -2 * c * b, 1 - 2 * c * c, 0},
			{0, 0, 0, 1}};
	}

	/** affine.scad {@code affine3d_translate([x, y, 0])}. */
	public static double[][] affine3dTranslate(double x, double y)
	{
		return new double[][]{
			{1, 0, 0, x},
			{0, 1, 0, y},
			{0, 0, 1, 0},
			{0, 0, 0, 1}};
	}

	/** transforms.scad {@code zrot(a, p)}. */
	public static List<double[]> zrot(double a, List<double[]> p)
	{
		return apply(affine3dZrot(a), p);
	}

	/** transforms.scad {@code mirror(v, p)}. */
	public static List<double[]> mirror(double[] v, List<double[]> p)
	{
		return apply(affine3dMirror(v), p);
	}

	/** transforms.scad {@code xflip(p)}. */
	public static List<double[]> xflip(List<double[]> p)
	{
		return mirror(v(1, 0), p);
	}

	/** transforms.scad {@code move([x, y], p)} (also right(), fwd()). */
	public static List<double[]> move(double x, double y, List<double[]> p)
	{
		return apply(affine3dTranslate(x, y), p);
	}

	// ---------------------------------------------------------------
	// Lists and comparisons
	// ---------------------------------------------------------------

	/** lists.scad {@code select(list, i)}: index with wrap-around. */
	public static <T> T select(List<T> list, int i)
	{
		int l = list.size();
		return list.get(((i % l) + l) % l);
	}

	/** lists.scad {@code select(list, start, end)}: inclusive, with wrap-around. */
	public static <T> List<T> select(List<T> list, int start, int end)
	{
		int l = list.size();
		List<T> res = new ArrayList<>();
		if (l == 0)
		{
			return res;
		}
		int s = ((start % l) + l) % l;
		int e = ((end % l) + l) % l;
		if (s <= e)
		{
			for (int i = s; i <= e; ++i)
			{
				res.add(list.get(i));
			}
		}
		else
		{
			for (int i = s; i <= l - 1; ++i)
			{
				res.add(list.get(i));
			}
			for (int i = 0; i <= e; ++i)
			{
				res.add(list.get(i));
			}
		}
		return res;
	}

	/** lists.scad {@code slice(list, start, end)}: inclusive, negative from the end. */
	public static <T> List<T> slice(List<T> list, int start, int end)
	{
		List<T> res = new ArrayList<>();
		if (list.isEmpty())
		{
			return res;
		}
		int l = list.size();
		start = start + (start < 0 ? l : 0);
		end = end + (end < 0 ? l : 0);
		if (start <= end && end >= 0 && start <= l)
		{
			for (int i = Math.max(start, 0); i <= Math.min(end, l - 1); ++i)
			{
				res.add(list.get(i));
			}
		}
		return res;
	}

	/** lists.scad {@code reverse(list)}. */
	public static <T> List<T> reverse(List<T> list)
	{
		return new ArrayList<>(list.reversed());
	}

	/** comparisons.scad {@code min_index(vals)}: first index of the minimum. */
	public static int minIndex(double[] vals)
	{
		int best = 0;
		for (int i = 1; i < vals.length; ++i)
		{
			if (vals[i] < vals[best])
			{
				best = i;
			}
		}
		return best;
	}

	/** comparisons.scad {@code max_index(vals)}: first index of the maximum. */
	public static int maxIndex(double[] vals)
	{
		int best = 0;
		for (int i = 1; i < vals.length; ++i)
		{
			if (vals[i] > vals[best])
			{
				best = i;
			}
		}
		return best;
	}

	/** comparisons.scad {@code approx(a, b, eps)} for points. */
	public static boolean approx(double[] a, double[] b, double eps)
	{
		if (a[0] == b[0] && a[1] == b[1])
		{
			return true;
		}
		return !(Math.abs(a[0] - b[0]) > eps) && !(Math.abs(a[1] - b[1]) > eps);
	}

	/** comparisons.scad {@code deduplicate(list, closed=false, eps)}. */
	public static List<double[]> deduplicate(List<double[]> list, double eps)
	{
		int l = list.size();
		int end = l - 1;
		List<double[]> res = new ArrayList<>();
		for (int i = 0; i < l; ++i)
		{
			if (i == end || !approx(list.get(i), list.get((i + 1) % l), eps))
			{
				res.add(list.get(i));
			}
		}
		if (l > 0 && res.isEmpty())
		{
			res.add(list.get(l - 1));
		}
		return res;
	}

	public static List<double[]> deduplicate(List<double[]> list)
	{
		return deduplicate(list, EPSILON);
	}

	/** comparisons.scad {@code list_unwrap(list)}: drops a last point equal to the first. */
	public static List<double[]> listUnwrap(List<double[]> list)
	{
		if (list.size() >= 2 && approx(list.getFirst(), list.getLast(), EPSILON))
		{
			return new ArrayList<>(list.subList(0, list.size() - 1));
		}
		return list;
	}

	// ---------------------------------------------------------------
	// Geometry
	// ---------------------------------------------------------------

	/** geometry.scad {@code _dist2line(d, n)}. */
	private static double dist2line(double[] d, double[] n)
	{
		return norm(sub(d, mul(dot(d, n), n)));
	}

	/** geometry.scad {@code is_collinear(a, b, c, eps)} via {@code _noncollinear_triple}. */
	public static boolean isCollinear(double[] a, double[] b, double[] c, double eps)
	{
		double[][] points = {a, b, c};
		double[] pa = points[0];
		double[] dists = new double[3];
		for (int i = 0; i < 3; ++i)
		{
			dists[i] = norm(sub(points[i], pa));
		}
		double[] pb = points[maxIndex(dists)];
		double nrm = norm(sub(pa, pb));
		if (nrm <= eps)
		{
			return true;
		}
		double[] n = div(sub(pb, pa), nrm);
		double max = Double.NEGATIVE_INFINITY;
		for (double[] p : points)
		{
			max = Math.max(max, dist2line(sub(p, pa), n));
		}
		return max <= eps * nrm;
	}

	public static boolean isCollinear(double[] a, double[] b, double[] c)
	{
		return isCollinear(a, b, c, EPSILON);
	}

	/**
	 * geometry.scad {@code line_intersection(line1, line2)} for unbounded
	 * lines, each given by two points; null where BOSL2 returns undef.
	 */
	public static double[] lineIntersection(List<double[]> line1, List<double[]> line2)
	{
		return generalLineIntersection(line1, line2, EPSILON);
	}

	/** geometry.scad {@code _general_line_intersection(s1, s2, eps)}: the point only. */
	private static double[] generalLineIntersection(List<double[]> s1, List<double[]> s2, double eps)
	{
		double denominator = cross(sub(s1.get(0), s1.get(1)), sub(s2.get(0), s2.get(1)));
		if (Math.abs(denominator) <= eps * norm(sub(s1.get(1), s1.get(0))) * norm(sub(s2.get(1), s2.get(0))))
		{
			return null;
		}
		double t = cross(sub(s1.get(0), s2.get(0)), sub(s2.get(0), s2.get(1))) / denominator;
		return add(s1.get(0), mul(t, sub(s1.get(1), s1.get(0))));
	}

	/**
	 * geometry.scad {@code circle_2tangents(r, pt1, pt2, pt3, tangents=true)}
	 * in 2D: {cp, tp1, tp2}, or null if the points are collinear.
	 */
	public static double[][] circle2tangents(double r, double[] pt1, double[] pt2, double[] pt3)
	{
		if (isCollinear(pt1, pt2, pt3))
		{
			return null;
		}
		double[] v1 = unit(sub(pt1, pt2));
		double[] v2 = unit(sub(pt3, pt2));
		double[] vmid = unit(div(v(1 * v1[0] + 1 * v2[0], 1 * v1[1] + 1 * v2[1]), 2));
		double a = vectorAngle(v1, v2);
		double hyp = r / sin(a / 2);
		double[] cp = add(pt2, mul(hyp, vmid));
		double x = hyp * cos(a / 2);
		double[] tp1 = add(pt2, mul(x, v1));
		double[] tp2 = add(pt2, mul(x, v2));
		return new double[][]{cp, tp1, tp2};
	}

	/**
	 * drawing.scad {@code arc(n, r, corner=[p0, p1, p2])}: n points on the arc
	 * of radius r tangent to both legs of the corner, from the leg p0-p1 to the
	 * leg p1-p2.
	 */
	public static List<double[]> arcCorner(int n, double r, List<double[]> corner)
	{
		if (isCollinear(corner.get(0), corner.get(1), corner.get(2)))
		{
			throw new IllegalArgumentException("Collinear inputs do not define an arc");
		}
		if (!(Double.isFinite(r) && r > 0))
		{
			throw new IllegalArgumentException("Must specify r= or d= when corner= is given.");
		}
		double[][] ci = circle2tangents(r, corner.get(0), corner.get(1), corner.get(2));
		double[] cp = ci[0];
		double[] tp1 = ci[1];
		double[] tp2 = ci[2];
		boolean dir = cross(sub(corner.get(1), corner.get(0)), sub(corner.get(2), corner.get(1))) > 0;
		double[] c0 = dir ? tp1 : tp2;
		double[] c1 = dir ? tp2 : tp1;
		double thetaStart = atan2(c0[1] - cp[1], c0[0] - cp[0]);
		double thetaEnd = atan2(c1[1] - cp[1], c1[0] - cp[0]);
		double angle = posmod(thetaEnd - thetaStart, 360);
		double a0 = dir ? thetaStart : thetaStart + angle;
		double a1 = dir ? thetaStart + angle : thetaStart;
		return arcAngle(n, cp, r, a0, a1);
	}

	/** drawing.scad {@code arc(n, cp, r, angle=[a0, a1])}. */
	public static List<double[]> arcAngle(int n, double[] cp, double r, double a0, double a1)
	{
		double start = a0;
		double angle = a1 - a0;
		if (angle == 0)
		{
			throw new IllegalArgumentException("Arc has zero length");
		}
		List<double[]> res = new ArrayList<>(n);
		for (int i = 0; i <= n - 1; ++i)
		{
			double theta = start + i * angle / (n - 1);
			res.add(v(r * cos(theta) + cp[0], r * sin(theta) + cp[1]));
		}
		return res;
	}

	// ---------------------------------------------------------------
	// Paths
	// ---------------------------------------------------------------

	/** paths.scad {@code path_length(path, closed=false)}. */
	public static double pathLength(List<double[]> path)
	{
		if (path.size() < 2)
		{
			return 0;
		}
		double sum = 0;
		for (int i = 0; i <= path.size() - 2; ++i)
		{
			sum += norm(sub(path.get(i + 1), path.get(i)));
		}
		return sum;
	}

	/** paths.scad {@code _sum_preserving_round(data)}. */
	public static double[] sumPreservingRound(double[] data)
	{
		double[] d = data.clone();
		for (int index = 0; index < d.length - 1; ++index)
		{
			double newval = round(d[index]);
			double error = newval - d[index];
			d[index] = newval;
			d[index + 1] = d[index + 1] - error;
		}
		d[d.length - 1] = round(d[d.length - 1]);
		return d;
	}

	/** paths.scad {@code _path_cut_single(path, dist, closed=false, ind)}: {point, next index}. */
	private static Object[] pathCutSingle(List<double[]> path, double dist, int ind)
	{
		double eps = 1e-7;
		while (true)
		{
			if (ind == path.size() - 1)
			{
				if (!(dist < eps))
				{
					throw new IllegalArgumentException("Path is too short for specified cut distance.");
				}
				return new Object[]{select(path, ind), ind + 1};
			}
			double d = norm(sub(path.get(ind), select(path, ind + 1)));
			if (d > dist)
			{
				return new Object[]{lerp(path.get(ind), select(path, ind + 1), dist / d), ind + 1};
			}
			dist = dist - d;
			ind = ind + 1;
		}
	}

	/** paths.scad {@code path_cut_points(path, cutdist, closed=false)}: the points only. */
	public static List<double[]> pathCutPoints(List<double[]> path, double[] dists)
	{
		List<double[]> result = new ArrayList<>();
		int pind = 0;
		double dtotal = 0;
		for (double dist : dists)
		{
			double[] lastpt = result.isEmpty() ? null : result.getLast();
			double dpartial = result.isEmpty() ? 0 : norm(sub(lastpt, select(path, pind)));
			if (dist < dpartial + dtotal)
			{
				result.add(lerp(lastpt, select(path, pind), (dist - dtotal) / dpartial));
			}
			else
			{
				Object[] next = pathCutSingle(path, dist - dtotal - dpartial, pind);
				result.add((double[]) next[0]);
				pind = (Integer) next[1];
			}
			dtotal = dist;
		}
		return result;
	}

	/**
	 * paths.scad {@code resample_path(path, n, keep_corners, closed=false)}:
	 * n points spread evenly along the open path, keeping every vertex whose
	 * deflection is at least keepCorners degrees.
	 */
	public static List<double[]> resamplePath(List<double[]> path, int n, double keepCorners)
	{
		List<Integer> corners = new ArrayList<>();
		corners.add(0);
		for (int i = 1; i <= path.size() - 2; ++i)
		{
			double ang = Math.abs(modang(vectorAngle(path.get(i - 1), path.get(i), path.get(i + 1)) - 180));
			if (ang >= keepCorners)
			{
				corners.add(i);
			}
		}
		corners.add(path.size() - 1);
		int pcnt = path.size();
		double plen = pathLength(path);
		List<List<double[]>> subpaths = new ArrayList<>();
		for (int k = 0; k + 1 < corners.size(); ++k)
		{
			List<double[]> sp = new ArrayList<>();
			for (int i = corners.get(k); i <= corners.get(k + 1); ++i)
			{
				sp.add(path.get(i % pcnt));
			}
			subpaths.add(sp);
		}
		if (n < corners.size())
		{
			throw new IllegalArgumentException("There are more than `n=` corners whose angle is greater than `keep_corners=`.");
		}
		double[] lens = new double[subpaths.size()];
		double[] parts = new double[subpaths.size()];
		int ccnt = corners.size();
		for (int i = 0; i < subpaths.size(); ++i)
		{
			lens[i] = pathLength(subpaths.get(i));
			parts[i] = (n - ccnt) * lens[i] / plen;
		}
		double[] partNs = sumPreservingRound(parts);
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < subpaths.size(); ++i)
		{
			double splen = lens[i];
			int pn = (int) partNs[i] + 1;
			double[] distlist = new double[pn];
			for (int k = 0; k < pn; ++k)
			{
				double u = (double) k / pn;
				distlist[k] = (1 - u) * 0 + u * splen;
			}
			out.addAll(pathCutPoints(subpaths.get(i), distlist));
		}
		out.add(path.getLast());
		return out;
	}

	/** paths.scad {@code path_merge_collinear(path, closed=false, eps)}. */
	public static List<double[]> pathMergeCollinear(List<double[]> path, double eps)
	{
		path = deduplicate(path, eps);
		if (path.size() <= 2)
		{
			return path;
		}
		List<double[]> res = new ArrayList<>();
		res.add(path.getFirst());
		for (int i = 0; i <= path.size() - 3; ++i)
		{
			double[] t0 = path.get(i);
			double[] t1 = path.get(i + 1);
			double[] t2 = path.get(i + 2);
			if (!isCollinear(t0, t1, t2, eps) || dot(sub(t1, t0), sub(t2, t1)) < 0)
			{
				res.add(t1);
			}
		}
		res.add(path.getLast());
		return res;
	}

	public static List<double[]> pathMergeCollinear(List<double[]> path)
	{
		return pathMergeCollinear(path, EPSILON);
	}

	// ---------------------------------------------------------------
	// Root finding
	// ---------------------------------------------------------------

	/** math.scad {@code root_find(f, x0, x1, tol)}. */
	public static double rootFind(DoubleUnaryOperator f, double x0, double x1, double tol)
	{
		double y0 = f.applyAsDouble(x0);
		double y1 = f.applyAsDouble(x1);
		double[] yrange = y0 < y1 ? new double[]{y0, y1} : new double[]{y1, y0};
		if (y0 == 0 || rfcheck(x0, y0, yrange, tol))
		{
			return x0;
		}
		if (y1 == 0 || rfcheck(x1, y1, yrange, tol))
		{
			return x1;
		}
		if (!(y0 * y1 < 0))
		{
			throw new IllegalArgumentException("Sign of function must be different at the interval endpoints.");
		}
		return rootfind(f, new double[]{x0, x1}, new double[]{y0, y1}, yrange, tol);
	}

	private static boolean rfcheck(double x, double y, double[] range, double tol)
	{
		if (!Double.isFinite(y))
		{
			throw new IllegalArgumentException("Function not finite at " + x);
		}
		return Math.abs(y) < tol * (range[1] - range[0]);
	}

	private static double rootfind(DoubleUnaryOperator f, double[] xpts, double[] ypts, double[] yrange, double tol)
	{
		for (int i = 0; ; ++i)
		{
			if (!(i < 100))
			{
				throw new IllegalStateException("root_find did not converge to a solution.");
			}
			double xmid = (xpts[0] + xpts[1]) / 2;
			double ymid = f.applyAsDouble(xmid);
			yrange = new double[]{Math.min(ymid, yrange[0]), Math.max(ymid, yrange[1])};
			if (rfcheck(xmid, ymid, yrange, tol))
			{
				return xmid;
			}
			double[] y = ymid * ypts[0] < 0 ? new double[]{ypts[0], ymid, ypts[1]} : new double[]{ypts[1], ymid, ypts[0]};
			double[] x = ymid * ypts[0] < 0 ? new double[]{xpts[0], xmid, xpts[1]} : new double[]{xpts[1], xmid, xpts[0]};
			double v = y[2] * (y[2] - y[0]) - 2 * y[1] * (y[1] - y[0]);
			if (v <= 0)
			{
				xpts = x;
				ypts = y;
				continue;
			}
			double bb = (x[1] - x[0]) / (y[1] - y[0]);
			double cc = (y[0] * -1 + y[1] * 2 + y[2] * -1) / (y[2] - y[1]) / (y[2] - y[0]);
			double newx = x[0] - bb * y[0] * (1 - cc * y[1]);
			double newy = f.applyAsDouble(newx);
			double[] newYrange = {Math.min(yrange[0], newy), Math.max(yrange[1], newy)};
			double[] yinterval = newy * y[0] < 0 ? new double[]{y[0], newy} : new double[]{newy, y[1]};
			double[] xinterval = newy * y[0] < 0 ? new double[]{x[0], newx} : new double[]{newx, x[1]};
			if (rfcheck(newx, newy, newYrange, tol))
			{
				return newx;
			}
			xpts = xinterval;
			ypts = yinterval;
			yrange = newYrange;
		}
	}
}
