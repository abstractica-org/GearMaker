package org.abstractica.gears.involutegears;

import org.abstractica.gears.bosl2.Bosl2Gears;

/**
 * The geometry of one gear of a pair (or of a gear meshing with a rack),
 * designed from the centre distance of the pair.
 * <p>
 * Two gears with {@code numberOfTeeth} z1 and z2, both created with the same
 * {@code gearDist}, mesh at exactly that centre distance. The module follows
 * from BOSL2's {@code gear_dist()} ({@link Bosl2Gears#gearDist}), which is
 * linear in the module:
 * <pre>
 *   gearDist = gear_dist(mod = mn, z1, z2, β, x1, x2)   so   mn = gearDist / gear_dist(mod = 1, ...)
 * </pre>
 * For an unshifted pair this is {@code gearDist = mn (z1 + z2) / (2 cos β)},
 * and the pitch radii add up to {@code gearDist}, as they always did here
 * (pitch radius {@code gearDist * numberOfTeeth / totalTeeth}). With profile
 * shift x1 + x2 &ne; 0 the gears mesh at a working pressure angle other than
 * the standard one, at the same {@code gearDist}, so the module is a little
 * different; the tips are then shortened by BOSL2's {@code gear_shorten()}
 * so that the tip clearance stays as requested.
 * <p>
 * Helical convention (ISO 21771, also BOSL2's): the given pressure angle is
 * the <em>normal</em> pressure angle αn, the angle a hob or rack cutter has;
 * the normal module is mn, the transverse module {@code mt = mn / cos(β)}, the
 * addendum {@code mn (1 + x - shorten)}. The transverse pressure angle is
 * {@code αt = atan(tan(αn) / cos(β))}. All profile maths happens in the
 * transverse plane (the plane of the 2D outline). For a spur gear (β = 0)
 * the two coincide. A pair of external helical gears meshes when their helix
 * angles are equal and opposite (one +β, the other -β); a ring gear and its
 * planet have equal helix angles.
 * <p>
 * BOSL2 parameters of this gear: {@code mod = normalModule},
 * {@code teeth = numberOfTeeth}, {@code pressure_angle} and {@code helical}
 * in degrees ({@link #pressureAngleDegrees}, {@link #helixAngleDegrees}),
 * {@code profile_shift = profileShift}, {@code shorten = shorten},
 * {@code internal = internal}.
 */
public class GearData
{
	/** Pass as a profile shift to let BOSL2 choose it ({@code profile_shift="auto"}): see {@link Bosl2Gears#autoProfileShift}. */
	public static final double AUTO_SHIFT = Bosl2Gears.AUTO;

	public final int numberOfTeeth;
	/** Teeth on the mating gear. */
	public final int mateTeeth;
	/** True for a ring (internal) gear. */
	public final boolean internal;
	/** True if the mate is a ring gear (this gear is a planet). */
	public final boolean mateInternal;
	public final double gearDist;
	/** z1 + z2 for an external pair; ring teeth - planet teeth for a ring and its planet. */
	public final int totalTeeth;
	/** Normal pressure angle αn in radians. */
	public final double pressureAngle;
	/** Helix angle β at the pitch circle in radians. */
	public final double helixAngle;
	/** Normal pressure angle in degrees, as given. */
	public final double pressureAngleDegrees;
	/** Helix angle in degrees, as given. */
	public final double helixAngleDegrees;
	/** Profile shift coefficient x of this gear (resolved if {@link #AUTO_SHIFT} was given). */
	public final double profileShift;
	/** Profile shift coefficient of the mate. */
	public final double mateProfileShift;
	/** Tip shortening in modules (BOSL2's {@code gear_shorten}); 0 for unshifted pairs and ring pairs. */
	public final double shorten;
	/** Transverse pressure angle αt = atan(tan αn / cos β), radians. */
	public final double transversePressureAngle;
	/** Normal module mn = gearDist / gear_dist(mod = 1, ...). */
	public final double normalModule;
	/** Transverse module mt = mn / cos β. */
	public final double transverseModule;
	/** BOSL2's {@code circ_pitch}: the normal circular pitch π * mn. */
	public final double circularPitch;
	/** Transverse circular pitch on the pitch circle, π * mt. */
	public final double pitch;
	/** Angle between two neighbouring teeth, 2π / numberOfTeeth. */
	public final double pitchAngle;
	/** Reference pitch radius mt * numberOfTeeth / 2. */
	public final double pitchRadius;
	/** Base circle radius, pitchRadius * cos αt. */
	public final double baseRadius;
	/**
	 * Angular tooth thickness at the base circle (without backlash), radians:
	 * {@code s / pitchRadius + 2 inv(αt)} with the tooth thickness
	 * {@code s = mt (π/2 + 2 x tan αn)} on the pitch circle. For a ring gear,
	 * the same for its tooth spaces.
	 */
	public final double baseToothAngle;
	/** Addendum mn (1 + x - shorten); for a ring gear the inward tooth height mn (1 - x). */
	public final double addendum;
	/**
	 * Tip circle radius: pitchRadius + addendum; for a ring gear pitchRadius -
	 * addendum (its inner radius). Where a tooth would come to a point below
	 * this radius (few, strongly shifted teeth), BOSL2's outline stops lower.
	 */
	public final double tipRadius;

	/**
	 * One gear of an unshifted external pair.
	 *
	 * @param numberOfTeeth teeth on this gear
	 * @param gearDist      centre distance of the pair when totalTeeth = z1 + z2
	 * @param totalTeeth    z1 + z2
	 * @param pressureAngle normal pressure angle in degrees (20 is standard)
	 * @param helixAngle    helix angle in degrees (0 for spur gears); the mating
	 *                      gear uses the negated value
	 */
	public GearData(int numberOfTeeth, double gearDist, int totalTeeth, double pressureAngle, double helixAngle)
	{
		this(numberOfTeeth, totalTeeth - numberOfTeeth, false, false, gearDist, pressureAngle, helixAngle, 0, 0);
	}

	/**
	 * One gear of an external pair with profile shift.
	 *
	 * @param shift     profile shift coefficient of this gear, or {@link #AUTO_SHIFT}
	 * @param mateShift profile shift coefficient of the mate, or {@link #AUTO_SHIFT}
	 */
	public static GearData pair(int teeth, int mateTeeth, double gearDist, double pressureAngle, double helixAngle,
	                            double shift, double mateShift)
	{
		return new GearData(teeth, mateTeeth, false, false, gearDist, pressureAngle, helixAngle, shift, mateShift);
	}

	/**
	 * The ring gear of a ring and planet at centre distance {@code gearDist}.
	 * As in BOSL2, the ring's shift must be at least the planet's; equal shifts
	 * keep the standard spacing {@code gearDist = mn (ringTeeth - planetTeeth) / (2 cos β)}.
	 *
	 * @param ringShift   profile shift of the ring (BOSL2's default is 0)
	 * @param planetShift profile shift of the planet, or {@link #AUTO_SHIFT}
	 */
	public static GearData ring(int ringTeeth, int planetTeeth, double gearDist, double pressureAngle,
	                            double helixAngle, double ringShift, double planetShift)
	{
		return new GearData(ringTeeth, planetTeeth, true, false, gearDist, pressureAngle, helixAngle, ringShift,
			planetShift);
	}

	/** The planet that meshes with {@link #ring} (same arguments, from the planet's side). */
	public static GearData planet(int planetTeeth, int ringTeeth, double gearDist, double pressureAngle,
	                              double helixAngle, double planetShift, double ringShift)
	{
		return new GearData(planetTeeth, ringTeeth, false, true, gearDist, pressureAngle, helixAngle, planetShift,
			ringShift);
	}

	private GearData(int numberOfTeeth, int mateTeeth, boolean internal, boolean mateInternal, double gearDist,
	                 double pressureAngle, double helixAngle, double shift, double mateShift)
	{
		this.numberOfTeeth = numberOfTeeth;
		this.mateTeeth = mateTeeth;
		this.internal = internal;
		this.mateInternal = mateInternal;
		this.gearDist = gearDist;
		this.totalTeeth = internal || mateInternal ? Math.abs(numberOfTeeth - mateTeeth) : numberOfTeeth + mateTeeth;
		this.pressureAngleDegrees = pressureAngle;
		this.helixAngleDegrees = helixAngle;
		this.pressureAngle = Math.toRadians(pressureAngle);
		this.helixAngle = Math.toRadians(helixAngle);
		this.profileShift = resolveShift(numberOfTeeth, internal, shift);
		this.mateProfileShift = resolveShift(mateTeeth, mateInternal, mateShift);
		double distPerModule = Bosl2Gears.gearDist(1, numberOfTeeth, mateTeeth, helixAngle, profileShift,
			mateProfileShift, internal, mateInternal, pressureAngle, 0);
		this.normalModule = gearDist / distPerModule;
		this.shorten = internal || mateInternal ? 0
			: Bosl2Gears.gearShorten(numberOfTeeth, mateTeeth, helixAngle, profileShift, mateProfileShift, pressureAngle);
		this.circularPitch = Bosl2Gears.circularPitch(normalModule);
		this.transversePressureAngle = Math.atan(Math.tan(this.pressureAngle) / Math.cos(this.helixAngle));
		this.transverseModule = normalModule / Math.cos(this.helixAngle);
		this.pitch = Math.PI * transverseModule;
		this.pitchAngle = (Math.PI * 2.0) / numberOfTeeth;
		this.pitchRadius = Bosl2Gears.pitchRadius(circularPitch, numberOfTeeth, helixAngle);
		this.baseRadius = Bosl2Gears.baseRadius(circularPitch, numberOfTeeth, pressureAngle, helixAngle);
		double alpha = transversePressureAngle;
		double thickness = transverseModule * (Math.PI / 2 + 2 * profileShift * Math.tan(this.pressureAngle));
		this.baseToothAngle = thickness / pitchRadius + 2.0 * (Math.tan(alpha) - alpha);
		this.addendum = internal ? normalModule * (1 - profileShift) : normalModule * (1 + profileShift - shorten);
		this.tipRadius = internal ? pitchRadius - addendum : pitchRadius + addendum;
	}

	private double resolveShift(int teeth, boolean ring, double shift)
	{
		if (ring)
		{
			return Double.isNaN(shift) ? 0 : shift;
		}
		return Bosl2Gears.autoProfileShift(teeth, pressureAngleDegrees, helixAngleDegrees, shift);
	}

	public String getStringID()
	{
		String id = "_" + ((int) gearDist) +
			"_" + totalTeeth +
			"_" + numberOfTeeth +
			"_" + ((int) Math.round(Math.toDegrees(pressureAngle))) +
			"_" + ((int) Math.round(Math.toDegrees(helixAngle)));
		if (internal || mateInternal || profileShift != 0 || mateProfileShift != 0)
		{
			id += (internal ? "_ring" : mateInternal ? "_planet" : "") +
				"_" + Math.round(profileShift * 1000) + "_" + Math.round(mateProfileShift * 1000);
		}
		return id;
	}
}
