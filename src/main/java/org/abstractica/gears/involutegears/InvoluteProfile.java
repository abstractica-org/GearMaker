package org.abstractica.gears.involutegears;

import org.abstractica.gears.bosl2.Bosl2Gears;

import java.util.ArrayList;
import java.util.List;

/**
 * Outlines of involute gears and racks in GearMaker's terms, independent of
 * any CSG backend; {@link InvoluteGears} turns these point lists into
 * geometry. The outlines are BOSL2's ({@link Bosl2Gears}, a port of BOSL2's
 * gears.scad), turned into GearMaker's frame: counter-clockwise, tooth 0
 * centred on the +x axis.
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
 * involute (an involute offset along its normal is the same involute
 * rotated).
 * <br>BOSL2's {@code backlash} is defined per part: it narrows that part's
 * teeth by the given arc on the pitch circle, so two parts both given b have
 * play 2b. GearMaker therefore passes {@code backlash / 2} to BOSL2. (BOSL2's
 * {@code gear_dist(backlash=)}, which moves gears apart instead, is not
 * used.)</li>
 * <li>{@code tipClearance} – the radial gap between the tip circle of one part
 * and the root circle of its mate when both use this value: BOSL2's
 * {@code clearance}, passed unchanged. The dedendum is
 * {@code mn (1 - x) + tipClearance}. For profile-shifted external pairs the
 * tips are shortened ({@link GearData#shorten}) so the gap stays
 * tipClearance.</li>
 * </ul>
 * There are no hidden defaults; {@link #FDM_BACKLASH} and
 * {@link #FDM_TIP_CLEARANCE} are suggested starting values for FDM printing.
 *
 * <h2>Root and undercut</h2>
 * BOSL2's tooth: involute flanks, cut back where a rack with a sharp tip
 * corner at depth {@code mn (1 - x)} below the pitch line would undercut
 * them, then a rounded valley of radius up to {@code tipClearance} down to
 * the root circle.
 *
 * <h2>Where GearMaker departs from BOSL2's defaults</h2>
 * {@link #SETTINGS} differs from {@link Bosl2Gears.Settings#BOSL2} in three
 * ways; the first two were found by MeshingTest (backlash 0.4, so 0.2 mm play
 * per side):
 * <ul>
 * <li>Sampling. BOSL2 interpolates the involute in a table spaced 5° of roll
 * angle (up to about 3.7e-4 × base radius off the involute, outside it) and
 * then resamples the tooth to 32 points on chords of that outline (inside
 * it). The play of an 8/16 pair came out 0.201–0.204 mm. GearMaker samples
 * the involute table every 0.02°, samples 65 radii from root to tip and keeps
 * those points, so they lie on the involute to well under 1e-6 mm.</li>
 * <li>Backlash in the undercut. BOSL2 cuts the undercut with a rack that has
 * no backlash, so where the undercut is the edge (small gears) the tooth
 * keeps the thickness that the backlash took off the involute; a 12/36 pair
 * then had 0.196–0.199 mm of play. GearMaker widens that rack's teeth by the
 * backlash ({@link Bosl2Gears.Settings#backlashInUndercut}).</li>
 * <li>Ring root. BOSL2 makes a ring gear's tooth spaces {@code 0.25 mn}
 * deeper than {@code mn (1 + x)} whatever clearance is given; GearMaker uses
 * tipClearance there as everywhere
 * ({@link Bosl2Gears.Settings#clearanceInRingRoot}).</li>
 * </ul>
 * With the first two, the measured play matches the request within the test's
 * resolution, as it did with GearMaker's earlier exact outline maths.
 * <p>
 * One limit remains, from BOSL2's undercut being cut by a rack: a ring gear's
 * tooth tips reach deeper into a planet's fillets than a rack's, so with an
 * unshifted, undercut planet they touch there before the flanks do (ring 36 /
 * planet 12: 0.175 mm of play per side for 0.2 requested; no overlap). Shift
 * such a planet out of undercut, and the ring by as much
 * ({@link GearData#ring}, {@link GearData#AUTO_SHIFT}); then the play is as
 * requested.
 */
public final class InvoluteProfile
{
	/** Suggested total backlash for FDM-printed gears, mm. */
	public static final double FDM_BACKLASH = 0.4;
	/** Suggested tip clearance for FDM-printed gears, mm. */
	public static final double FDM_TIP_CLEARANCE = 0.4;

	/** The settings GearMaker uses; see the class comment. */
	public static final Bosl2Gears.Settings SETTINGS = new Bosl2Gears.Settings(32, 0.02, 1, false, true, true);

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

	/** BOSL2's per-part backlash for GearMaker's total backlash. */
	public static double bosl2Backlash(double backlash)
	{
		return 0.5 * backlash;
	}

	/**
	 * Root circle radius: pitchRadius - mn (1 - x) - tipClearance (BOSL2's
	 * {@code _root_radius_basic}). For a ring gear, the radius of its tooth
	 * tips (inner radius).
	 */
	public static double rootRadius(GearData g, double tipClearance)
	{
		return Bosl2Gears.rootRadiusBasic(g.circularPitch, g.numberOfTeeth, tipClearance, g.internal,
			g.helixAngleDegrees, g.profileShift);
	}

	/** How far each flank moves along its normal for the given total backlash. */
	public static double flankNormalOffset(GearData g, double backlash)
	{
		return 0.25 * backlash * Math.cos(g.transversePressureAngle);
	}

	/**
	 * The lower edge (negative angle side) of the tooth centred on the +x axis
	 * at radius r, in radians: BOSL2's tooth edge at that radius (the offset
	 * involute, or the undercut where that cuts deeper), see
	 * {@link Bosl2Gears#gearToothEdgeAngle}.
	 */
	public static double lowerFlankAngle(GearData g, double r, double backlash, double tipClearance)
	{
		return lowerFlankAngle(g, r, backlash, tipClearance, SETTINGS);
	}

	public static double lowerFlankAngle(GearData g, double r, double backlash, double tipClearance,
	                                     Bosl2Gears.Settings settings)
	{
		double a = Bosl2Gears.gearToothEdgeAngle(g.circularPitch, g.numberOfTeeth, g.pressureAngleDegrees,
			tipClearance, bosl2Backlash(backlash), g.internal, g.helixAngleDegrees, g.profileShift, g.shorten,
			settings, r);
		return -Math.toRadians(a - 90);
	}

	/**
	 * One tooth centred on the +x axis, counter-clockwise: from the middle of
	 * the tooth space below it, up the lower flank, over the tip, down the
	 * upper flank to the middle of the space above. For a ring gear: one tooth
	 * space of the ring.
	 */
	public static List<Point> toothOutline(GearData g, double backlash, double tipClearance)
	{
		return toothOutline(g, backlash, tipClearance, SETTINGS);
	}

	public static List<Point> toothOutline(GearData g, double backlash, double tipClearance,
	                                       Bosl2Gears.Settings settings)
	{
		return toGearMaker(Bosl2Gears.gearToothProfile(g.circularPitch, g.numberOfTeeth, g.pressureAngleDegrees,
			tipClearance, bosl2Backlash(backlash), g.internal, g.helixAngleDegrees, g.profileShift, g.shorten,
			settings));
	}

	/**
	 * The whole gear outline, counter-clockwise, tooth 0 centred on the +x
	 * axis (BOSL2's {@code spur_gear2d}). For a ring gear this is the mask that
	 * {@link InvoluteGears#ringGear2D} cuts from a disc: its "teeth" are the
	 * ring's tooth spaces.
	 */
	public static List<Point> gearOutline(GearData g, double backlash, double tipClearance)
	{
		return gearOutline(g, backlash, tipClearance, SETTINGS);
	}

	public static List<Point> gearOutline(GearData g, double backlash, double tipClearance,
	                                      Bosl2Gears.Settings settings)
	{
		return toGearMaker(Bosl2Gears.spurGear2d(g.circularPitch, g.numberOfTeeth, g.pressureAngleDegrees,
			g.profileShift, g.shorten, bosl2Backlash(backlash), g.helixAngleDegrees, tipClearance, g.internal,
			settings));
	}

	/**
	 * Outer radius of a ring gear: its root radius plus the given backing (wall
	 * behind the tooth spaces), or BOSL2's default ({@code 2 * root radius -
	 * inner radius}) for NaN.
	 */
	public static double ringOuterRadius(GearData g, double tipClearance, double backing)
	{
		if (!g.internal)
		{
			throw new IllegalArgumentException("not a ring gear");
		}
		double ar = Bosl2Gears.outerRadius(g.circularPitch, g.numberOfTeeth,
			SETTINGS.clearanceInRingRoot() ? tipClearance : Bosl2Gears.DEFAULT, g.profileShift, 20,
			g.helixAngleDegrees, 0, true);
		double rr = rootRadius(g, tipClearance);
		return Bosl2Gears.ringGearOuterRadius(ar, rr, backing, Bosl2Gears.DEFAULT, Bosl2Gears.DEFAULT,
			Bosl2Gears.DEFAULT);
	}

	/**
	 * A rack that meshes with gears of this GearData, counter-clockwise
	 * (BOSL2's {@code rack2d} with sharp corners). The pitch line is y = 0,
	 * tooth k is centred on x = k * pitch, the outline runs from x = -pitch/2
	 * to x = (teeth - 1/2) * pitch (so racks tile end to end) and its back is
	 * at y = -pitchHeight. Tooth thickness on the pitch line is
	 * {@code pitch/2 - backlash/2}, addendum mn, dedendum mn + tipClearance,
	 * flank angle αt: the gear's transverse rack. The rack is not profile
	 * shifted; a gear with shift x meshes with it at {@code pitchRadius + x mn}
	 * from the pitch line ({@code gear_dist} with a rack). For helical data this
	 * is the transverse section; {@link InvoluteGears#rack3D} skews it along its
	 * width.
	 */
	public static List<Point> rackOutline(GearData g, int teeth, double pitchHeight, double backlash, double tipClearance)
	{
		double p = g.pitch;
		double tanAlpha = Math.tan(g.transversePressureAngle);
		double halfAtPitch = 0.25 * p - 0.25 * backlash;
		double halfTip = halfAtPitch - g.normalModule * tanAlpha;
		double halfRoot = halfAtPitch + (g.normalModule + tipClearance) * tanAlpha;
		if (halfTip < 0 || 2 * halfRoot > p)
		{
			throw new IllegalArgumentException("Rack teeth are pointed or overlap at the root for these parameters");
		}
		List<double[]> bosl2 = Bosl2Gears.rack2d(g.circularPitch, teeth, Bosl2Gears.DEFAULT, pitchHeight,
			Bosl2Gears.DEFAULT, g.helixAngleDegrees, g.pressureAngleDegrees, 0, bosl2Backlash(backlash),
			tipClearance, false);
		// BOSL2's rack is centred on x = 0 and runs clockwise from its bottom left
		// corner; shift tooth 0 to x = 0 and start counter-clockwise from there.
		double shift = 0.5 * (teeth - 1) * p;
		// BOSL2 repeats the point where two teeth meet; drop the repeats.
		List<Point> res = new ArrayList<>(bosl2.size());
		res.add(new Point(bosl2.getFirst()[0] + shift, bosl2.getFirst()[1]));
		for (int i = bosl2.size() - 1; i >= 1; --i)
		{
			Point q = new Point(bosl2.get(i)[0] + shift, bosl2.get(i)[1]);
			Point last = res.getLast();
			if (Math.hypot(q.x() - last.x(), q.y() - last.y()) > 1e-9)
			{
				res.add(q);
			}
		}
		return res;
	}

	/** BOSL2 (clockwise, tooth along +y) to GearMaker (counter-clockwise, tooth along +x). */
	private static List<Point> toGearMaker(List<double[]> bosl2)
	{
		List<Point> res = new ArrayList<>(bosl2.size());
		for (int i = bosl2.size() - 1; i >= 0; --i)
		{
			double[] p = bosl2.get(i);
			res.add(new Point(p[1], -p[0])); // rotate by -90 degrees
		}
		return res;
	}
}
