package org.abstractica.gears.involutegears;

import org.abstractica.gears.bosl2.Bosl2Gears;
import org.abstractica.javacsg.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Involute gears and racks as JavaCSG geometry. The outlines come from
 * {@link InvoluteProfile} (BOSL2's, via {@link Bosl2Gears}); see there for the
 * meaning of {@code backlash} and {@code tipClearance} (both in mm,
 * {@link InvoluteProfile#FDM_BACKLASH} and
 * {@link InvoluteProfile#FDM_TIP_CLEARANCE} are suggested values for FDM).
 */
public class InvoluteGears
{
	/** Segments of a ring gear's outer circle. */
	private static final int RING_SEGMENTS = 128;

	private final JavaCSG csg;

	public InvoluteGears(JavaCSG csg)
	{
		this.csg = csg;
	}

	/**
	 * The GearData of a gear with the given number of teeth that meshes with
	 * {@link #unitRack4}: 20° pressure angle, spur, transverse pitch unit / 4
	 * (module unit / (4π)), no profile shift, so its centre is
	 * {@code pitchRadius} from the rack's pitch line and stays on the grid.
	 * (Below 17 teeth BOSL2 would shift the profile to avoid undercut; here the
	 * undercut is cut instead.)
	 */
	public static GearData unitRack4Mate(double unit, int numberOfTeeth)
	{
		// mt = 2 * gearDist / totalTeeth = unit / (4π)  =>  pitch = π * mt = unit / 4
		return new GearData(numberOfTeeth, 3.0 * unit / Math.PI, 24, 20.0, 0.0);
	}

	/**
	 * A rack for a grid of size {@code unit}: {@code length} units long with 4
	 * teeth per unit (pitch unit / 4), back on y = 0, pitch line on y = unit,
	 * spanning x = 0 .. unit * length. It is {@link #rack2D} for
	 * {@link #unitRack4Mate}, so it meshes with those gears.
	 */
	public Geometry2D unitRack4(double unit, int length, double backlash, double tipClearance)
	{
		GearData data = unitRack4Mate(unit, 24);
		Geometry2D rack = rack2D(data, 4 * length, unit, backlash, tipClearance);
		return csg.translate2D(0.5 * data.pitch, unit).transform(rack);
	}

	/**
	 * A rack with {@code teeth} teeth that meshes with gears of this GearData;
	 * see {@link InvoluteProfile#rackOutline} for its placement. For helical
	 * data this is the transverse section (it matches the gear's transverse
	 * profile).
	 */
	public Geometry2D rack2D(GearData gearData, int teeth, double pitchHeight, double backlash, double tipClearance)
	{
		return polygon(InvoluteProfile.rackOutline(gearData, teeth, pitchHeight, backlash, tipClearance));
	}

	/**
	 * {@link #rack2D} extruded along +z to {@code width} (BOSL2's
	 * {@code rack()}). For helical data each section is moved along the rack by
	 * {@code z * tan(β)} so the teeth make the helix angle with the z axis and
	 * mesh with {@link #involuteGear3D} of the same data (whose 2D outline is at
	 * z = 0); with {@code herringbone} the section at mid-width is the 2D rack
	 * and sections move by {@code |z - width/2| * tan(β)}, matching
	 * {@link #herringboneGear3D} (whose 2D outline is at mid-height).
	 */
	public Geometry3D rack3D(GearData gearData, int teeth, double pitchHeight, double width, double backlash,
	                         double tipClearance, boolean herringbone)
	{
		Geometry2D rack = rack2D(gearData, teeth, pitchHeight, backlash, tipClearance);
		if (gearData.helixAngle == 0)
		{
			return csg.linearExtrude(width, false, rack);
		}
		double skew = Bosl2Gears.rackSkew(gearData.helixAngleDegrees);
		List<InvoluteProfile.Point> outline = InvoluteProfile.rackOutline(gearData, teeth, pitchHeight, backlash,
			tipClearance);
		if (!herringbone)
		{
			return skewedRack(outline, 0, width, skew, 0);
		}
		// The herringbone gear has its 2D outline at mid-height, twisting the same
		// way towards both faces; so the rack is unshifted at mid-width.
		double half = 0.5 * width;
		return csg.union3D(skewedRack(outline, 0, half, -skew, skew * half), skewedRack(outline, half, width, skew, 0));
	}

	/**
	 * The rack between z0 and z1 with the section at height z moved by
	 * {@code x0 + (z - z0) * skew} along x: a union of skewed convex prisms,
	 * one for the back and one per tooth (the outline is the sharp-cornered
	 * trapezoid rack of {@link InvoluteProfile#rackOutline}).
	 */
	private Geometry3D skewedRack(List<InvoluteProfile.Point> outline, double z0, double z1, double skew, double x0)
	{
		// outline: 0 = back left, 1 = back right, 2 = right end at the root, then
		// the teeth from right to left (root, tip, tip, root each) and the left
		// end at the root.
		double bottom = outline.get(0).y();
		double rootY = outline.get(2).y();
		double xMin = outline.get(0).x();
		double xMax = outline.get(1).x();
		List<Geometry3D> parts = new ArrayList<>();
		parts.add(skewedPrism(List.of(new InvoluteProfile.Point(xMin, bottom), new InvoluteProfile.Point(xMax, bottom),
			new InvoluteProfile.Point(xMax, rootY), new InvoluteProfile.Point(xMin, rootY)), z0, z1, skew, x0));
		List<InvoluteProfile.Point> teeth = new ArrayList<>();
		for (int i = 3; i < outline.size(); ++i)
		{
			if (outline.get(i).y() > rootY)
			{
				teeth.add(outline.get(i));
			}
		}
		for (int i = 0; i + 1 < teeth.size(); i += 2)
		{
			// tip corners right, left of one tooth; their root corners are on the flank lines
			InvoluteProfile.Point tr = teeth.get(i);
			InvoluteProfile.Point tl = teeth.get(i + 1);
			InvoluteProfile.Point rr = rootCorner(outline, tr);
			InvoluteProfile.Point rl = rootCorner(outline, tl);
			parts.add(skewedPrism(List.of(rl, rr, tr, tl), z0, z1, skew, x0));
		}
		return csg.union3D(parts);
	}

	/** The root corner next to a tip corner in the outline. */
	private static InvoluteProfile.Point rootCorner(List<InvoluteProfile.Point> outline, InvoluteProfile.Point tip)
	{
		int i = outline.indexOf(tip);
		InvoluteProfile.Point before = outline.get(i - 1);
		return before.y() < tip.y() ? before : outline.get(i + 1);
	}

	/** A convex counter-clockwise polygon between z0 and z1, each section shifted by x0 + (z - z0) * skew. */
	private Geometry3D skewedPrism(List<InvoluteProfile.Point> polygon, double z0, double z1, double skew, double x0)
	{
		int n = polygon.size();
		List<Vector3D> vertices = new ArrayList<>(2 * n);
		for (InvoluteProfile.Point p : polygon)
		{
			vertices.add(csg.vector3D(p.x() + x0, p.y(), z0));
		}
		double top = x0 + (z1 - z0) * skew;
		for (InvoluteProfile.Point p : polygon)
		{
			vertices.add(csg.vector3D(p.x() + top, p.y(), z1));
		}
		List<List<Integer>> faces = new ArrayList<>();
		List<Integer> bottom = new ArrayList<>();
		List<Integer> upper = new ArrayList<>();
		for (int i = 0; i < n; ++i)
		{
			bottom.add(n - 1 - i);
			upper.add(n + i);
			int j = (i + 1) % n;
			faces.add(List.of(i, j, n + j, n + i));
		}
		faces.add(bottom);
		faces.add(upper);
		return csg.polyhedron3D(vertices, faces);
	}

	/**
	 * The gear extruded to {@code height}. A helical gear is extruded with
	 * BOSL2's twist ({@link Bosl2Gears#spurGearTwist}: a point on the pitch
	 * circle advances the arc {@code height * tan(β)}, so the teeth make the
	 * angle β with the axis there). Positive β gives a positive twist angle to
	 * {@code linearExtrude}; in OpenSCAD's convention (and BOSL2's) a positive
	 * twist turns clockwise seen from +z as z grows (a left-hand helix). Gears
	 * with +β and -β mesh either way. The direction of twist may differ between
	 * JavaCSG backends (OpenSCAD and Manifold); that is unverified. Works for
	 * ring data too (then it is {@link #ringGear3D} with BOSL2's default
	 * backing).
	 */
	public Geometry3D involuteGear3D(GearData gearData, double height, double backlash, double tipClearance, boolean centerZ)
	{
		Geometry2D gear2D = gearData.internal
			? ringGear2D(gearData, backlash, tipClearance, Double.NaN)
			: involuteGear2D(gearData, backlash, tipClearance);
		return extrude(gearData, gear2D, height, centerZ);
	}

	private Geometry3D extrude(GearData gearData, Geometry2D gear2D, double height, boolean centerZ)
	{
		if (gearData.helixAngle == 0)
		{
			return csg.linearExtrude(height, centerZ, gear2D);
		}
		double twist = Bosl2Gears.spurGearTwist(gearData.circularPitch, gearData.numberOfTeeth,
			gearData.helixAngleDegrees, height);
		int slices = (int) Math.ceil(height / 0.2);
		return csg.linearExtrude(height, csg.degrees(twist), 1.0, slices, centerZ, gear2D);
	}

	/**
	 * A herringbone gear (BOSL2's {@code spur_gear(herringbone=true)}): the
	 * lower half twisted as {@link #involuteGear3D} twists a gear of half the
	 * height, the upper half its mirror image, so the teeth bend back at
	 * mid-height. Two herringbone gears with +β and -β mesh.
	 */
	public Geometry3D herringboneGear3D(GearData gearData, double height, double backlash, double tipClearance,
	                                    boolean centerZ)
	{
		Geometry2D gear2D = gearData.internal
			? ringGear2D(gearData, backlash, tipClearance, Double.NaN)
			: involuteGear2D(gearData, backlash, tipClearance);
		double half = 0.5 * height;
		Geometry3D upper = extrude(gearData, gear2D, half, false);
		Geometry3D lower = csg.mirror3D(0, 0, 1).transform(upper);
		Geometry3D gear = csg.union3D(lower, upper);
		return centerZ ? gear : csg.translate3DZ(half).transform(gear);
	}

	/** The transverse outline of the gear, tooth 0 centred on the +x axis. */
	public Geometry2D involuteGear2D(GearData gearData, double backlash, double tipClearance)
	{
		if (gearData.internal)
		{
			throw new IllegalArgumentException("ring gear data: use ringGear2D");
		}
		return polygon(InvoluteProfile.gearOutline(gearData, backlash, tipClearance));
	}

	/**
	 * A ring (internal) gear, BOSL2's {@code ring_gear2d}: a disc of
	 * {@link InvoluteProfile#ringOuterRadius} minus the mask
	 * {@link InvoluteProfile#gearOutline}, tooth space 0 centred on the +x
	 * axis. {@code backing} is the wall behind the tooth spaces, mm; NaN gives
	 * BOSL2's default. Use {@link GearData#ring} for the data.
	 */
	public Geometry2D ringGear2D(GearData ringData, double backlash, double tipClearance, double backing)
	{
		double or = InvoluteProfile.ringOuterRadius(ringData, tipClearance, backing);
		return csg.difference2D(csg.circle2D(2 * or, RING_SEGMENTS),
			polygon(InvoluteProfile.gearOutline(ringData, backlash, tipClearance)));
	}

	/** {@link #ringGear2D} extruded to {@code height}, twisted like {@link #involuteGear3D} when helical. */
	public Geometry3D ringGear3D(GearData ringData, double height, double backlash, double tipClearance,
	                             double backing, boolean centerZ)
	{
		return extrude(ringData, ringGear2D(ringData, backlash, tipClearance, backing), height, centerZ);
	}

	private Geometry2D polygon(List<InvoluteProfile.Point> points)
	{
		List<Vector2D> vertices = new ArrayList<>(points.size());
		for (InvoluteProfile.Point p : points)
		{
			vertices.add(csg.vector2D(p.x(), p.y()));
		}
		return csg.polygon2D(vertices);
	}
}
