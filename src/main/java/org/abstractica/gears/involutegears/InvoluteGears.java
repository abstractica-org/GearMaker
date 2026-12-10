package org.abstractica.gears.involutegears;

import org.abstractica.javacsg.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Involute gears and racks as JavaCSG geometry. The outlines come from
 * {@link InvoluteProfile}; see there for the meaning of {@code backlash} and
 * {@code tipClearance} (both in mm, {@link InvoluteProfile#FDM_BACKLASH} and
 * {@link InvoluteProfile#FDM_TIP_CLEARANCE} are suggested values for FDM).
 */
public class InvoluteGears
{
	private final JavaCSG csg;

	public InvoluteGears(JavaCSG csg)
	{
		this.csg = csg;
	}

	/**
	 * The GearData of a gear with the given number of teeth that meshes with
	 * {@link #unitRack4}: 20° pressure angle, spur, transverse pitch unit / 4
	 * (module unit / (4π)).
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
	 * The gear extruded to {@code height}. A helical gear is extruded with
	 * twist {@code height * tan(β) / pitchRadius}: a point on the pitch circle
	 * advances the arc {@code height * tan(β)}, so the teeth make the angle β
	 * with the axis there. Positive β gives a positive twist angle to
	 * {@code linearExtrude}; in OpenSCAD's convention a positive twist turns
	 * clockwise seen from +z as z grows (a left-hand helix). Gears with +β and
	 * -β mesh either way. The direction of twist may differ between JavaCSG
	 * backends (OpenSCAD and Manifold); that is unverified.
	 */
	public Geometry3D involuteGear3D(GearData gearData, double height, double backlash, double tipClearance, boolean centerZ)
	{
		Geometry2D gear2D = involuteGear2D(gearData, backlash, tipClearance);
		if (gearData.helixAngle == 0)
		{
			return csg.linearExtrude(height, centerZ, gear2D);
		}
		double twist = height * Math.tan(gearData.helixAngle) / gearData.pitchRadius;
		int slices = (int) Math.ceil(height / 0.2);
		return csg.linearExtrude(height, csg.radians(twist), 1.0, slices, centerZ, gear2D);
	}

	/** The transverse outline of the gear, tooth 0 centred on the +x axis. */
	public Geometry2D involuteGear2D(GearData gearData, double backlash, double tipClearance)
	{
		return polygon(InvoluteProfile.gearOutline(gearData, backlash, tipClearance));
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
