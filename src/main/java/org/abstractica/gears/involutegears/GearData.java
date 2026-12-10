package org.abstractica.gears.involutegears;

/**
 * The geometry of one gear of a pair (or of a gear meshing with a rack).
 * <p>
 * The pair is defined by its centre distance: two gears with
 * {@code numberOfTeeth} z1 and z2, both created with the same
 * {@code gearDist} and with {@code totalTeeth = z1 + z2}, have pitch radii
 * that add up to exactly {@code gearDist}. (In general the pitch radius is
 * {@code gearDist * numberOfTeeth / totalTeeth}.)
 * <p>
 * Helical convention (ISO 21771): the given pressure angle is the
 * <em>normal</em> pressure angle αn, the angle a hob or rack cutter has.
 * The centre distance stays exact, so the <em>transverse</em> module is
 * {@code mt = 2 * gearDist / totalTeeth}; the normal module is
 * {@code mn = mt * cos(β)}, and the addendum is {@code mn}. The transverse
 * pressure angle is {@code αt = atan(tan(αn) / cos(β))}. All profile maths
 * happens in the transverse plane (the plane of the 2D outline) with
 * {@code mt} and {@code αt}. For a spur gear (β = 0) the two coincide.
 * <p>
 * A pair of external helical gears meshes when their helix angles are equal
 * and opposite (one +β, the other -β).
 */
public class GearData
{
	public final int numberOfTeeth;
	public final double gearDist;
	public final int totalTeeth;
	/** Normal pressure angle αn in radians (the constructor takes degrees). */
	public final double pressureAngle;
	/** Helix angle β at the pitch circle in radians (the constructor takes degrees). */
	public final double helixAngle;
	/** Transverse pressure angle αt = atan(tan αn / cos β), radians. */
	public final double transversePressureAngle;
	/** Transverse module mt = 2 * gearDist / totalTeeth. */
	public final double transverseModule;
	/** Normal module mn = mt * cos β. */
	public final double normalModule;
	/** Transverse circular pitch on the pitch circle, π * mt. */
	public final double pitch;
	/** Angle between two neighbouring teeth, 2π / numberOfTeeth. */
	public final double pitchAngle;
	public final double pitchRadius;
	/** Base circle radius, pitchRadius * cos αt. */
	public final double baseRadius;
	/** Angular tooth thickness at the base circle (without backlash), radians. */
	public final double baseToothAngle;
	/** Addendum: mn. */
	public final double addendum;
	/** Tip circle radius: pitchRadius + addendum. */
	public final double tipRadius;

	/**
	 * @param numberOfTeeth teeth on this gear
	 * @param gearDist      centre distance of the pair when totalTeeth = z1 + z2
	 * @param totalTeeth    z1 + z2
	 * @param pressureAngle normal pressure angle in degrees (20 is standard)
	 * @param helixAngle    helix angle in degrees (0 for spur gears); the mating
	 *                      gear uses the negated value
	 */
	public GearData(int numberOfTeeth, double gearDist, int totalTeeth, double pressureAngle, double helixAngle)
	{
		this.numberOfTeeth = numberOfTeeth;
		this.gearDist = gearDist;
		this.totalTeeth = totalTeeth;
		this.pressureAngle = Math.toRadians(pressureAngle);
		this.helixAngle = Math.toRadians(helixAngle);
		this.transversePressureAngle = Math.atan(Math.tan(this.pressureAngle) / Math.cos(this.helixAngle));
		this.transverseModule = (2.0 * gearDist) / totalTeeth;
		this.normalModule = transverseModule * Math.cos(this.helixAngle);
		this.pitch = Math.PI * transverseModule;
		this.pitchAngle = (Math.PI * 2.0) / numberOfTeeth;
		this.pitchRadius = (gearDist * numberOfTeeth) / totalTeeth;
		this.baseRadius = pitchRadius * Math.cos(transversePressureAngle);
		double alpha = transversePressureAngle;
		this.baseToothAngle = pitchAngle * 0.5 + 2.0 * (Math.tan(alpha) - alpha);
		this.addendum = normalModule;
		this.tipRadius = pitchRadius + addendum;
	}

	public String getStringID()
	{
		return "_" + ((int) gearDist) +
			"_" + totalTeeth +
			"_" + numberOfTeeth +
			"_" + ((int) Math.round(Math.toDegrees(pressureAngle))) +
			"_" + ((int) Math.round(Math.toDegrees(helixAngle)));
	}
}
