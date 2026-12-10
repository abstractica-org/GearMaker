package org.abstractica.gears.involutegears;

import java.util.ArrayList;
import java.util.List;

/**
 * Plain-Java outline maths for involute gears and racks, independent of any
 * CSG backend. {@link InvoluteGears} turns these point lists into geometry.
 * <p>
 * All outlines lie in the transverse plane and use the transverse module and
 * pressure angle of {@link GearData}.
 *
 * <h2>Backlash and tip clearance</h2>
 * Every method takes two clearance parameters, in mm:
 * <ul>
 * <li>{@code backlash} – the <em>total circumferential backlash</em> of a mesh
 * between two parts that both use this value: the arc, measured on the pitch
 * circle (pitch line for a rack), through which one part can turn while the
 * other is held. Each part takes half of it: its tooth thickness on the pitch
 * circle is {@code pitch/2 - backlash/2}, so each flank moves in by
 * {@code backlash/4} along the pitch circle, which is
 * {@code backlash/4 * cos(αt)} along the flank normal. The flank stays an
 * exact involute (an involute offset along its normal is the same involute
 * rotated).</li>
 * <li>{@code tipClearance} – the radial gap between the tip circle of one part
 * and the root circle of its mate when both use this value. The addendum stays
 * the normal module mn; the dedendum is {@code mn + tipClearance}.</li>
 * </ul>
 * There are no hidden defaults; {@link #FDM_BACKLASH} and
 * {@link #FDM_TIP_CLEARANCE} are suggested starting values for FDM printing.
 *
 * <h2>Root and undercut</h2>
 * The flank below the involute is what a straight-sided generating rack with a
 * sharp tip corner (the rack cutter a hob approximates) leaves when it rolls on
 * the pitch circle: its trochoidal fillet and, for few teeth, the undercut.
 * The outline is computed in polar form: at each radius r the material of the
 * tooth centred on the +x axis spans the angles
 * {@code [lowerFlankAngle(r), -lowerFlankAngle(r)]}.
 */
public final class InvoluteProfile
{
	/** Suggested total backlash for FDM-printed gears, mm. */
	public static final double FDM_BACKLASH = 0.4;
	/** Suggested tip clearance for FDM-printed gears, mm. */
	public static final double FDM_TIP_CLEARANCE = 0.4;

	/** Radial samples per flank. */
	private static final int FLANK_SAMPLES = 64;
	/** Largest angular step on the tip and root arcs, radians. */
	private static final double MAX_ARC_STEP = Math.toRadians(2.0);

	private InvoluteProfile()
	{
	}

	/** A point in the plane, mm. */
	public record Point(double x, double y)
	{
		public double radius()
		{
			return Math.hypot(x, y);
		}

		public double angle()
		{
			return Math.atan2(y, x);
		}
	}

	/** Root circle radius: pitchRadius - (mn + tipClearance). */
	public static double rootRadius(GearData g, double tipClearance)
	{
		return g.pitchRadius - g.addendum - tipClearance;
	}

	/** How far each flank moves along its normal for the given total backlash. */
	public static double flankNormalOffset(GearData g, double backlash)
	{
		return 0.25 * backlash * Math.cos(g.transversePressureAngle);
	}

	/**
	 * The lower edge (negative angle side) of the tooth centred on the +x axis
	 * at radius r, root radius &lt;= r &lt;= tip radius: the largest angle the
	 * generating rack reaches at that radius.
	 * <p>
	 * The generating rack's flank that cuts this edge is, at rack shift 0, the
	 * line {@code Y(X) = -p/4 + backlash/4 - (rp - X) tan αt} for
	 * {@code X >= rootRadius} (its tip corner). Shifting the rack by s turns the
	 * gear by s/rp, so a world point (r, φ) on that line has gear angle
	 * {@code θ(φ) = φ - (r sin φ - Y(r cos φ)) / rp}. The edge is the maximum of
	 * θ over the φ where the circle meets the flank: either the stationary point
	 * {@code φ = αt - acos(rb / r)} (contact on the flank: the offset involute,
	 * {@link #involuteFlankAngle}) or an end of the range (the tip corner: the
	 * trochoidal fillet or undercut).
	 */
	public static double lowerFlankAngle(GearData g, double r, double backlash, double tipClearance)
	{
		double rp = g.pitchRadius;
		double rf = rootRadius(g, tipClearance);
		double alpha = g.transversePressureAngle;
		double tanAlpha = Math.tan(alpha);
		double y0 = -0.25 * g.pitch + 0.25 * backlash - rp * tanAlpha;
		if (r <= rf)
		{
			return theta(r, 0.0, rp, y0, tanAlpha);
		}
		double phiC = Math.acos(rf / r);
		double best = Math.max(theta(r, phiC, rp, y0, tanAlpha), theta(r, -phiC, rp, y0, tanAlpha));
		double phiContact = r >= g.baseRadius ? alpha - Math.acos(g.baseRadius / r) : Double.NaN;
		if (phiContact >= -phiC && phiContact <= phiC)
		{
			// The rack flank touches this radius: the edge is the involute,
			// moved along its normal by the backlash share.
			best = Math.max(best, involuteFlankAngle(g, r, backlash));
		}
		return best;
	}

	/**
	 * The lower flank's involute at radius r &gt;= baseRadius, offset into the
	 * tooth along its normal by {@link #flankNormalOffset}. Unrotated, the
	 * involute at roll angle ρ is {@code B(ρ) + rb ρ (sin ρ, -cos ρ)} with
	 * {@code B(ρ) = rb (cos ρ, sin ρ)}; its normal is the base tangent through
	 * B(ρ). Moving every point a distance d along that normal gives the same
	 * involute turned by {@code d / rb}, so the offset is exact and has polar
	 * angle {@code inv(acos(rb / r)) + d / rb}. The tooth frame turns it by
	 * {@code -baseToothAngle / 2}.
	 */
	public static double involuteFlankAngle(GearData g, double r, double backlash)
	{
		double rho = Math.acos(g.baseRadius / r);
		return -0.5 * g.baseToothAngle + (Math.tan(rho) - rho) + flankNormalOffset(g, backlash) / g.baseRadius;
	}

	private static double theta(double r, double phi, double rp, double y0, double tanAlpha)
	{
		double x = r * Math.cos(phi);
		double rackY = y0 + x * tanAlpha;
		return phi - (r * Math.sin(phi) - rackY) / rp;
	}

	/**
	 * One tooth centred on the +x axis, counter-clockwise: lower flank from the
	 * root circle up, tip arc, upper flank down to the root circle. No root arc.
	 */
	public static List<Point> toothOutline(GearData g, double backlash, double tipClearance)
	{
		double rf = rootRadius(g, tipClearance);
		double ra = g.tipRadius;
		List<Point> lower = new ArrayList<>();
		for (int i = 0; i <= FLANK_SAMPLES; ++i)
		{
			double u = (double) i / FLANK_SAMPLES;
			// Denser near the root, where the fillet turns quickly.
			double r = rf + (ra - rf) * u * u;
			double theta = Math.min(0.0, lowerFlankAngle(g, r, backlash, tipClearance));
			lower.add(polar(r, theta));
		}
		List<Point> res = new ArrayList<>(lower);
		double tipStart = lower.getLast().angle();
		int tipSteps = Math.max(1, (int) Math.ceil(-2.0 * tipStart / MAX_ARC_STEP));
		for (int i = 1; i < tipSteps; ++i)
		{
			res.add(polar(ra, tipStart - 2.0 * tipStart * i / tipSteps));
		}
		for (int i = lower.size() - 1; i >= 0; --i)
		{
			Point p = lower.get(i);
			if (i == lower.size() - 1 && tipStart == 0.0)
			{
				continue; // pointed tooth: do not repeat the tip point
			}
			res.add(new Point(p.x(), -p.y()));
		}
		return res;
	}

	/** The whole gear outline, counter-clockwise, tooth 0 centred on the +x axis. */
	public static List<Point> gearOutline(GearData g, double backlash, double tipClearance)
	{
		List<Point> tooth = toothOutline(g, backlash, tipClearance);
		double rf = rootRadius(g, tipClearance);
		double rootEnd = tooth.getFirst().angle();          // lower flank start, negative
		double rootStart = tooth.getLast().angle();         // upper flank end, positive
		double rootSpan = g.pitchAngle + rootEnd - rootStart;
		int rootSteps = Math.max(1, (int) Math.ceil(rootSpan / MAX_ARC_STEP));
		List<Point> res = new ArrayList<>();
		for (int k = 0; k < g.numberOfTeeth; ++k)
		{
			double rot = k * g.pitchAngle;
			for (Point p : tooth)
			{
				res.add(rotate(p, rot));
			}
			for (int i = 1; i < rootSteps; ++i)
			{
				res.add(polar(rf, rot + rootStart + rootSpan * i / rootSteps));
			}
		}
		return res;
	}

	/**
	 * A rack that meshes with gears of this GearData, counter-clockwise. The
	 * pitch line is y = 0, tooth k is centred on x = k * pitch, the outline runs
	 * from x = -pitch/2 to x = (teeth - 1/2) * pitch (so racks tile end to end)
	 * and its back is at y = -pitchHeight. Tooth thickness on the pitch line is
	 * {@code pitch/2 - backlash/2}, addendum mn, dedendum mn + tipClearance,
	 * flank angle αt: the gear's transverse rack. For helical data this is the
	 * transverse section; the rack must then be extruded with its teeth skewed
	 * by the helix angle to mesh along its width.
	 */
	public static List<Point> rackOutline(GearData g, int teeth, double pitchHeight, double backlash, double tipClearance)
	{
		double p = g.pitch;
		double tanAlpha = Math.tan(g.transversePressureAngle);
		double top = g.addendum;
		double bottom = -(g.addendum + tipClearance);
		if (pitchHeight <= -bottom)
		{
			throw new IllegalArgumentException("pitchHeight must exceed the dedendum " + (-bottom));
		}
		double halfAtPitch = 0.25 * p - 0.25 * backlash;
		double halfTip = halfAtPitch - top * tanAlpha;
		double halfRoot = halfAtPitch - bottom * tanAlpha;
		if (halfTip < 0 || 2 * halfRoot > p)
		{
			throw new IllegalArgumentException("Rack teeth are pointed or overlap at the root for these parameters");
		}
		double xMin = -0.5 * p;
		double xMax = (teeth - 0.5) * p;
		List<Point> res = new ArrayList<>();
		res.add(new Point(xMin, -pitchHeight));
		res.add(new Point(xMax, -pitchHeight));
		res.add(new Point(xMax, bottom));
		for (int k = teeth - 1; k >= 0; --k)
		{
			double c = k * p;
			res.add(new Point(c + halfRoot, bottom));
			res.add(new Point(c + halfTip, top));
			res.add(new Point(c - halfTip, top));
			res.add(new Point(c - halfRoot, bottom));
		}
		res.add(new Point(xMin, bottom));
		return res;
	}

	private static Point polar(double r, double angle)
	{
		return new Point(r * Math.cos(angle), r * Math.sin(angle));
	}

	private static Point rotate(Point p, double angle)
	{
		double ca = Math.cos(angle);
		double sa = Math.sin(angle);
		return new Point(ca * p.x() - sa * p.y(), sa * p.x() + ca * p.y());
	}
}
