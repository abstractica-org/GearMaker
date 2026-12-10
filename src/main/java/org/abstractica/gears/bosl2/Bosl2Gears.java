/*
 * Translated to Java from BOSL2's gears.scad (https://github.com/BelfrySCAD/BOSL2),
 * commit 8158a705 (2026-12-04): _gear_tooth_profile, spur_gear2d,
 * ring_gear2d, rack2d, the twist of spur_gear and the skew of rack, and the
 * size and spacing functions. See LICENSE-BOSL2. gears.scad was "originally
 * inspired by code by Leemon Baird, 2011, Leemon@Leemon.com".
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

import static org.abstractica.gears.bosl2.Bosl2Std.*;

/**
 * BOSL2's involute spur, helical, herringbone and ring gears and racks, as
 * plain Java that reproduces BOSL2's outline points. Each method is the BOSL2
 * function of the same name (snake_case to camelCase, leading underscore
 * dropped) and computes the same expressions in the same order.
 * <p>
 * Conventions are BOSL2's: angles in degrees; the tooth size is the
 * <em>normal</em> circular pitch {@code circPitch} (use
 * {@link #circularPitch(double)} to get it from the normal module);
 * {@code helical} is the helix angle; {@code profileShift} is the profile
 * shift coefficient, {@link #AUTO} where BOSL2 accepts {@code "auto"} (or
 * leaves it undefined); {@code clearance} is the extra root depth below
 * {@code mod*(1-profileShift)}, {@link #DEFAULT} for BOSL2's
 * {@code 0.25*mod}; {@code backlash} narrows <em>each</em> tooth by that arc
 * on the pitch circle (so two meshing gears both given b have total play 2b).
 * A gear's tooth 0 points along +y and outlines run clockwise.
 * <p>
 * Only the 2D outlines and the numbers are here; extrusion is left to the
 * caller (see {@link #spurGearTwist} and {@link #rackSkew} for what BOSL2's
 * {@code spur_gear()} and {@code rack()} do).
 */
public final class Bosl2Gears
{
	/** BOSL2's {@code profile_shift="auto"}. */
	public static final double AUTO = Double.NaN;
	/** An omitted optional argument (BOSL2's {@code undef}) with a numeric default. */
	public static final double DEFAULT = Double.NaN;

	/**
	 * How {@link #gearToothProfile} samples, and two corrections.
	 * {@link #BOSL2} is BOSL2 itself: {@code $gear_steps=16}, the involute
	 * table every 5 degrees of roll angle, the undercut every 1 degree, the
	 * finished tooth resampled to {@code 2*steps} points, the undercut cut by a
	 * rack without backlash, and a ring's root depth taken with the default
	 * clearance. All but the first are fixed in BOSL2; they are parameters here
	 * so that a caller can refine the sampling and correct the two
	 * departures from the given backlash and clearance.
	 *
	 * @param steps              BOSL2's {@code $gear_steps}
	 * @param involuteStep       roll angle step of the involute lookup table, degrees
	 * @param undercutStep       rack rolling angle step of the undercut table, degrees
	 * @param resample           whether to resample the tooth to {@code 2*steps}
	 *                           points (BOSL2 does); resampled points lie on
	 *                           chords of the sampled outline
	 * @param backlashInUndercut BOSL2 (false) cuts the undercut with a rack that
	 *                           has no backlash, so near the root the tooth keeps
	 *                           the thickness the backlash took off its flanks;
	 *                           true widens that rack's teeth by the backlash, so
	 *                           the whole flank gives it up
	 * @param clearanceInRingRoot BOSL2 (false) makes a ring gear's tooth spaces
	 *                           {@code mod*(1+profile_shift) + 0.25*mod} deep
	 *                           whatever {@code clearance} is given (its
	 *                           {@code outer_radius} call omits it); true uses
	 *                           the given clearance there too
	 */
	public record Settings(int steps, double involuteStep, double undercutStep, boolean resample,
	                       boolean backlashInUndercut, boolean clearanceInRingRoot)
	{
		public static final Settings BOSL2 = new Settings(16, 5, 1, true, false, false);
	}

	private Bosl2Gears()
	{
	}

	private static double dflt(double v, double d)
	{
		return Double.isNaN(v) ? d : v;
	}

	// ---------------------------------------------------------------
	// Tooth size
	// ---------------------------------------------------------------

	/** {@code circular_pitch(mod=mod)}. */
	public static double circularPitch(double mod)
	{
		return mod * Math.PI;
	}

	/** {@code circular_pitch(diam_pitch=diamPitch)}. */
	public static double circularPitchFromDiametralPitch(double diamPitch)
	{
		return Math.PI * INCH / diamPitch;
	}

	/** {@code diametral_pitch(circ_pitch=circPitch)}. */
	public static double diametralPitch(double circPitch)
	{
		return Math.PI / circPitch * INCH;
	}

	/** {@code module_value(circ_pitch=circPitch)}. */
	public static double moduleValue(double circPitch)
	{
		return circPitch / Math.PI;
	}

	/** {@code _adendum(profile_shift, circ_pitch, shorten)}. */
	public static double adendum(double profileShift, double circPitch, double shorten)
	{
		double mod = moduleValue(circPitch);
		return mod * (1 + profileShift - shorten);
	}

	/** {@code _dedendum(clearance, profile_shift, circ_pitch)}. */
	public static double dedendum(double clearance, double profileShift, double circPitch)
	{
		double mod = moduleValue(circPitch);
		clearance = dflt(clearance, 0.25 * mod);
		return mod * (1 - profileShift) + clearance;
	}

	/** {@code pitch_radius(circ_pitch, teeth, helical)}. */
	public static double pitchRadius(double circPitch, double teeth, double helical)
	{
		checkHelical(helical);
		return circPitch * teeth / Math.PI / 2 / cos(helical);
	}

	/**
	 * {@code outer_radius(circ_pitch, teeth, clearance, profile_shift,
	 * pressure_angle, helical, shorten, internal)}. For an internal gear it is
	 * the radius of the tooth spaces' bottoms.
	 */
	public static double outerRadius(double circPitch, int teeth, double clearance, double profileShift,
	                                 double pressureAngle, double helical, double shorten, boolean internal)
	{
		profileShift = autoProfileShift(teeth, pressureAngle, helical, profileShift);
		return pitchRadius(circPitch, teeth, helical) + (internal
			? dedendum(clearance, -profileShift, circPitch)
			: adendum(profileShift, circPitch, shorten));
	}

	/**
	 * {@code root_radius(...)}: the radius of the first point of the tooth
	 * profile. For an internal gear it is the radius of the tooth tips.
	 */
	public static double rootRadius(double circPitch, int teeth, double helical, double profileShift,
	                                double pressureAngle, double clearance, double backlash, boolean internal)
	{
		profileShift = autoProfileShift(teeth, pressureAngle, helical, profileShift);
		List<double[]> tooth = gearToothProfile(circPitch, teeth, pressureAngle, clearance, backlash, internal,
			helical, profileShift, 0, Settings.BOSL2);
		return norm(tooth.getFirst());
	}

	/** {@code _root_radius_basic(teeth, circ_pitch, clearance, internal, helical, profile_shift)}. */
	public static double rootRadiusBasic(double circPitch, int teeth, double clearance, boolean internal,
	                                     double helical, double profileShift)
	{
		return pitchRadius(circPitch, teeth, helical) - (internal
			? adendum(-profileShift, circPitch, 0)
			: dedendum(clearance, profileShift, circPitch));
	}

	/** {@code _base_radius(teeth, pressure_angle, helical, circ_pitch)}. */
	public static double baseRadius(double circPitch, int teeth, double pressureAngle, double helical)
	{
		double transPa = atan(tan(pressureAngle) / cos(helical));
		return pitchRadius(circPitch, teeth, helical) * cos(transPa);
	}

	private static void checkHelical(double helical)
	{
		if (!(Double.isFinite(helical) && Math.abs(helical) < 90))
		{
			throw new IllegalArgumentException("helical must be finite and strictly between -90 and 90 degrees; got " + helical);
		}
	}

	// ---------------------------------------------------------------
	// Spacing, profile shift, backlash
	// ---------------------------------------------------------------

	/** {@code _gear_backlash(value)} with {@code $backlash = 0}. */
	public static double gearBacklash(double value)
	{
		double b = dflt(value, 0);
		if (!(Double.isFinite(b) && b >= 0))
		{
			throw new IllegalArgumentException("backlash (or $backlash) must be nonnegative and finite");
		}
		return b;
	}

	/** {@code _gear_spacing_backlash(backlash, pressure_angle, helical)}. */
	public static double gearSpacingBacklash(double backlash, double pressureAngle, double helical)
	{
		if (!(Double.isFinite(backlash) && backlash >= 0))
		{
			throw new IllegalArgumentException("backlash must be finite and nonnegative");
		}
		if (backlash == 0)
		{
			return 0;
		}
		if (!(pressureAngle > 0))
		{
			throw new IllegalArgumentException("Positive spacing backlash requires pressure_angle > 0");
		}
		return backlash * cos(helical) / tan(pressureAngle);
	}

	/** {@code _invol(a)}: tan(a) - a in radians, a in degrees; a series below 5 degrees. */
	public static double invol(double a)
	{
		if (Math.abs(a) >= 5)
		{
			return tan(a) - a * Math.PI / 180;
		}
		double x = a * Math.PI / 180;
		double x2 = x * x;
		return x * x2 * (1.0 / 3 + x2 * (2.0 / 15 + x2 * (17.0 / 315 + x2 * (62.0 / 2835 + x2 * (1382.0 / 155925 + x2 * 21844.0 / 6081075)))));
	}

	/** {@code _gear_inverse_involute(v)}, degrees. */
	public static double gearInverseInvolute(double v)
	{
		if (!(Double.isFinite(v) && v >= 0))
		{
			throw new IllegalArgumentException("Total profile shift gives no finite nonnegative working pressure angle");
		}
		if (v == 0)
		{
			return 0;
		}
		double a = v < 0.5
			? rootFind(aa -> invol(aa) - v, 0, Math.pow(4 * v, 1.0 / 3) * 180 / Math.PI, 1e-12)
			: atan(rootFind(t -> t - atan(t) * Math.PI / 180 - v, v, v + Math.PI / 2, 1e-12));
		if (!(a < 90))
		{
			throw new IllegalArgumentException("Working pressure angle is too close to 90 degrees for stable calculation");
		}
		return a;
	}

	/** {@code _working_pressure_angle(teeth1, profile_shift1, teeth2, profile_shift2, pressure_angle, helical)}. */
	public static double workingPressureAngle(double teeth1, double profileShift1, double teeth2, double profileShift2,
	                                          double pressureAngle, double helical)
	{
		pressureAngle = atan(tan(pressureAngle) / cos(helical));
		if (teeth1 == 0 || teeth2 == 0 || profileShift1 + profileShift2 == 0)
		{
			return pressureAngle;
		}
		double rhs = 2 * (profileShift1 + profileShift2) / (teeth1 + teeth2) * cos(helical) * tan(pressureAngle) + invol(pressureAngle);
		return gearInverseInvolute(rhs);
	}

	/**
	 * {@code gear_dist(teeth1, teeth2, helical, profile_shift1, profile_shift2,
	 * mod, internal1, internal2, pressure_angle, backlash)}: the centre distance
	 * of two meshing gears (teeth 0 for a rack: then the distance from the gear
	 * centre to the rack's pitch line). Profile shifts of external gears may be
	 * {@link #AUTO}; a ring's shift {@link #AUTO} means BOSL2's default 0. A
	 * non-zero {@code backlash} moves the gears apart until there is that much
	 * play along the pitch circle.
	 */
	public static double gearDist(double mod, int teeth1, int teeth2, double helical, double profileShift1,
	                              double profileShift2, boolean internal1, boolean internal2, double pressureAngle,
	                              double backlash)
	{
		checkHelical(helical);
		if (teeth1 < 0 || teeth2 < 0)
		{
			throw new IllegalArgumentException("Must give nonnegative values for teeth");
		}
		if (!(teeth1 > 0 || teeth2 > 0))
		{
			throw new IllegalArgumentException("One of the teeth counts must be nonzero");
		}
		if (internal1 && internal2)
		{
			throw new IllegalArgumentException("Cannot specify both gears as internal");
		}
		if ((internal1 || internal2) && !(teeth1 > 0 && teeth2 > 0))
		{
			throw new IllegalArgumentException("Cannot specify internal gear with rack (zero tooth count)");
		}
		mod = moduleValue(circularPitch(mod));
		double spacingBacklash = gearSpacingBacklash(backlash, pressureAngle, helical);
		double ringGiven = internal1 ? profileShift1 : profileShift2;
		double spurGiven = internal1 ? profileShift2 : profileShift1;
		double ringPs = dflt(ringGiven, 0);
		double spurPs = autoProfileShift(internal1 ? teeth2 : teeth1, pressureAngle, helical, spurGiven);
		double ps1 = internal1 ? ringPs : autoProfileShift(teeth1, pressureAngle, helical, profileShift1);
		double ps2 = internal2 ? ringPs : autoProfileShift(teeth2, pressureAngle, helical, profileShift2);
		int signedTeeth1 = internal2 ? -teeth1 : teeth1;
		int signedTeeth2 = internal1 ? -teeth2 : teeth2;
		if (!(signedTeeth1 + signedTeeth2 > 0))
		{
			throw new IllegalArgumentException("Internal gear must have more teeth than the mated external gear");
		}
		if ((internal1 || internal2) && !(ringPs + 1e-12 >= spurPs))
		{
			throw new IllegalArgumentException("Ring gear profile_shift=" + ringPs + " is less than the mating spur gear shift=" + spurPs);
		}
		double t1 = signedTeeth1;
		double t2 = signedTeeth2;
		ps1 = internal2 ? -ps1 : ps1;
		ps2 = internal1 ? -ps2 : ps2;
		if (t1 == 0 || t2 == 0)
		{
			return pitchRadius(circularPitch(mod), t1 + t2, helical) + (ps1 + ps2) * mod + spacingBacklash;
		}
		double paEff = workingPressureAngle(t1, ps1, t2, ps2, pressureAngle, helical);
		double paTransv = atan(tan(pressureAngle) / cos(helical));
		return mod * (t1 + t2) * cos(paTransv) / cos(paEff) / cos(helical) / 2
			+ (internal1 || internal2 ? -1 : 1) * spacingBacklash;
	}

	/** {@code _working_normal_pressure_angle_skew(...)}. */
	public static double workingNormalPressureAngleSkew(double teeth1, double profileShift1, double helical1,
	                                                    double teeth2, double profileShift2, double helical2,
	                                                    double pressureAngle)
	{
		if (profileShift1 + profileShift2 == 0)
		{
			return pressureAngle;
		}
		return gearInverseInvolute(2 * (profileShift1 + profileShift2)
			/ (teeth1 / Math.pow(cos(helical1), 3) + teeth2 / Math.pow(cos(helical2), 3)) * tan(pressureAngle) + invol(pressureAngle));
	}

	/**
	 * {@code gear_dist_skew(teeth1, teeth2, helical1, helical2, profile_shift1,
	 * profile_shift2, mod, pressure_angle, backlash)}: centre distance of
	 * crossed-axis helical gears.
	 */
	public static double gearDistSkew(double mod, int teeth1, int teeth2, double helical1, double helical2,
	                                  double profileShift1, double profileShift2, double pressureAngle, double backlash)
	{
		profileShift1 = autoProfileShift(teeth1, pressureAngle, helical1, profileShift1);
		profileShift2 = autoProfileShift(teeth2, pressureAngle, helical2, profileShift2);
		mod = moduleValue(circularPitch(mod));
		double spacingBacklash = gearSpacingBacklash(backlash, pressureAngle,
			teeth1 == 0 ? helical2 : teeth2 == 0 ? helical1 : (helical1 - helical2) / 2);
		if (teeth1 == 0 || teeth2 == 0)
		{
			return pitchRadius(circularPitch(mod), teeth1 + teeth2, teeth1 != 0 ? helical1 : helical2)
				+ (profileShift1 + profileShift2) * mod + spacingBacklash;
		}
		double paNormalEff = workingNormalPressureAngleSkew(teeth1, profileShift1, helical1, teeth2, profileShift2,
			helical2, pressureAngle);
		double distAdj = 0.5 * (teeth1 / Math.pow(cos(helical1), 3) + teeth2 / Math.pow(cos(helical2), 3))
			* (cos(pressureAngle) / cos(paNormalEff) - 1);
		return mod * (teeth1 / 2.0 / cos(helical1) + teeth2 / 2.0 / cos(helical2) + distAdj) + spacingBacklash;
	}

	/**
	 * {@code get_profile_shift(desired, teeth1, teeth2, helical, mod,
	 * internal1, internal2, pressure_angle)}: the total profile shift that puts
	 * two gears at centre distance {@code desired}.
	 */
	public static double getProfileShift(double desired, double mod, int teeth1, int teeth2, double helical,
	                                     boolean internal1, boolean internal2, double pressureAngle)
	{
		double t1 = internal2 ? -teeth1 : teeth1;
		double t2 = internal1 ? -teeth2 : teeth2;
		mod = moduleValue(circularPitch(mod));
		double teethsum = t1 + t2;
		double pressureAngleTrans = atan(tan(pressureAngle) / cos(helical));
		double y = desired / mod - teethsum / 2 / cos(helical);
		double paEff = acos(teethsum * cos(pressureAngleTrans) / (teethsum + 2 * y * cos(helical)));
		return teethsum * (invol(paEff) - invol(pressureAngleTrans)) / 2 / tan(pressureAngle);
	}

	/**
	 * {@code auto_profile_shift(teeth, pressure_angle, helical, profile_shift)}:
	 * a given (non-{@link #AUTO}) shift is returned unchanged; otherwise 0 when
	 * the gear has more than {@code floor(min_teeth)} teeth, else the shift
	 * {@code (1 - teeth/min_teeth)/cos(helical)} that just avoids undercut,
	 * {@code min_teeth = 2/sin(transverse pressure angle)^2}.
	 */
	public static double autoProfileShift(double teeth, double pressureAngle, double helical, double profileShift)
	{
		return autoProfileShift(teeth, pressureAngle, helical, DEFAULT, false, profileShift);
	}

	/** {@code auto_profile_shift(teeth, pressure_angle, helical, min_teeth, get_min, profile_shift)}. */
	public static double autoProfileShift(double teeth, double pressureAngle, double helical, double minTeeth,
	                                      boolean getMin, double profileShift)
	{
		if (!Double.isNaN(profileShift))
		{
			return profileShift;
		}
		if (teeth == 0)
		{
			return 0;
		}
		pressureAngle = atan(tan(pressureAngle) / cos(helical));
		minTeeth = dflt(minTeeth, 2 / Math.pow(sin(pressureAngle), 2));
		if (!getMin && teeth > Math.floor(minTeeth))
		{
			return 0;
		}
		return (1 - (teeth / minTeeth)) / cos(helical);
	}

	/**
	 * {@code gear_shorten(teeth1, teeth2, helical, profile_shift1,
	 * profile_shift2, pressure_angle)}: how much (in modules) to shorten the
	 * tips of a profile-shifted external pair so that the clearance stays as
	 * for the unshifted pair.
	 */
	public static double gearShorten(int teeth1, int teeth2, double helical, double profileShift1,
	                                 double profileShift2, double pressureAngle)
	{
		if (teeth1 == 0 || teeth2 == 0)
		{
			return 0;
		}
		profileShift1 = autoProfileShift(teeth1, pressureAngle, helical, profileShift1);
		profileShift2 = autoProfileShift(teeth2, pressureAngle, helical, profileShift2);
		double ax = gearDist(1, teeth1, teeth2, helical, profileShift1, profileShift2, false, false, pressureAngle, 0);
		double y = ax - (teeth1 + teeth2) / 2.0 / cos(helical);
		return profileShift1 + profileShift2 - y;
	}

	// ---------------------------------------------------------------
	// Outlines
	// ---------------------------------------------------------------

	/** One row of an involute or undercut lookup table: [radius, angle]. */
	private static double[] row(double a, double b)
	{
		return v(a, b);
	}

	/** {@code _involute(base_r, a)}: a point of the involute by roll angle a (degrees). */
	private static double[] involute(double baseR, double a)
	{
		double b = a * Math.PI / 180;
		return v(baseR * (cos(a) + b * sin(a)), baseR * (sin(a) - b * cos(a)));
	}

	/**
	 * The circles, tables and angles that {@code _gear_tooth_profile} sets up
	 * (its first {@code let} block) before it samples the tooth.
	 */
	private record ToothSetup(boolean internal, int teeth, double clear, double arad, double prad, double rrad,
	                          double tang, List<double[]> involuteLup, double soff, double maRad, double maAng,
	                          double capSteps, double capStep, List<double[]> undercutLup, double ucStart,
	                          double maxTipAngle)
	{
		/** The polar angle {@code a} of the tooth's left edge at radius r (involute, or undercut where that cuts deeper). */
		double angle(double r)
		{
			double a1 = lookup(r, involuteLup) + soff;
			double a2 = lookup(r, undercutLup);
			return internal || r < ucStart ? a1 : Math.min(a1, a2);
		}
	}

	private static ToothSetup toothSetup(double circPitch, int teeth, double pressureAngle, double clearance,
	                                     double backlash, boolean internal, double helical, double profileShift,
	                                     double shorten, Settings settings)
	{
		double mod = moduleValue(circPitch);
		double clear = dflt(clearance, 0.25 * mod);
		// Calculate the important circle radii
		// BOSL2 passes no clearance here, so a ring's root depth uses the default 0.25*mod.
		double arad = outerRadius(circPitch, teeth, settings.clearanceInRingRoot() ? clearance : DEFAULT,
			profileShift, 20, helical, shorten, internal);
		double prad = pitchRadius(circPitch, teeth, helical);
		double brad = baseRadius(circPitch, teeth, pressureAngle, helical);
		double rrad = rootRadiusBasic(circPitch, teeth, clear, internal, helical, profileShift);
		double tthick = circPitch / Math.PI / cos(helical) * (Math.PI / 2 + 2 * profileShift * tan(pressureAngle))
			+ (internal ? backlash : -backlash);
		double tang = tthick / prad / 2 * 180 / Math.PI;
		// Generate a lookup table for the involute curve angles, by radius
		List<double[]> involuteLup = new ArrayList<>();
		for (double i : range(0, settings.involuteStep(), arad / Math.PI / brad * 360))
		{
			double[] pol = xyToPolar(involute(brad, i));
			if (pol[0] <= arad * 1.1)
			{
				involuteLup.add(row(pol[0], 90 - pol[1]));
			}
		}
		// Generate reverse lookup table for involute radii, by angle
		List<double[]> involuteRlup = mirror(v(-1, 1), involuteLup); // swaps X and Y columns.
		double pAng = lookup(prad, involuteLup);
		double bAng = lookup(brad, involuteLup);
		double soff = tang + (bAng - pAng);
		double maRad = Math.min(arad, lookup(90 - soff + 0.05 * 360 / teeth / 2, involuteRlup));
		double maAng = lookup(maRad, involuteLup);
		double capSteps = Math.ceil((maAng + soff - 90) / 5);
		double capStep = (maAng + soff - 90) / capSteps;
		double ax = circPitch / 4 - angAdjToOpp(pressureAngle, circPitch / Math.PI);
		if (settings.backlashInUndercut() && !internal)
		{
			// Not BOSL2: widen the generating rack's tooth by the backlash this tooth gave up.
			ax += backlash / 2;
		}
		// Calculate the undercut a meshing rack might carve out of this tooth.
		List<double[]> undercut = new ArrayList<>();
		for (double a : range(atan2(ax, rrad), -settings.undercutStep(), -90))
		{
			double bx = -a / 360 * 2 * Math.PI * prad;
			double x = bx + ax;
			double y = prad - circPitch / Math.PI + profileShift * circPitch / Math.PI;
			double[] pol = xyToPolar(x, y);
			if (pol[0] < arad * 1.05)
			{
				undercut.add(row(pol[0], pol[1] - a + 180.0 / teeth));
			}
		}
		double[] ucRadii = new double[undercut.size()];
		for (int i = 0; i < ucRadii.length; ++i)
		{
			ucRadii[i] = undercut.get(i)[0];
		}
		int ucMin = minIndex(ucRadii);
		// Generate a fast lookup table for the undercut.
		List<double[]> undercutLup = new ArrayList<>(undercut.subList(ucMin, undercut.size()));
		double ucStart = undercutLup.getFirst()[0];
		double maxTipAngle = 90 + 180.0 / teeth;
		return new ToothSetup(internal, teeth, clear, arad, prad, rrad, tang, involuteLup, soff, maRad, maAng,
			capSteps, capStep, undercutLup, ucStart, maxTipAngle);
	}

	/**
	 * The polar angle (degrees, tooth along +y) of the left edge of the tooth
	 * that {@link #gearToothProfile} outlines, at radius r: the value {@code a}
	 * that {@code _gear_tooth_profile} computes for its sample at that radius
	 * (from the involute table, or the undercut table where that is smaller).
	 * At the pitch radius it is {@code 90 + tooth thickness / pitch radius / 2}
	 * in degrees.
	 */
	public static double gearToothEdgeAngle(double circPitch, int teeth, double pressureAngle, double clearance,
	                                        double backlash, boolean internal, double helical, double profileShift,
	                                        double shorten, Settings settings, double r)
	{
		return toothSetup(circPitch, teeth, pressureAngle, clearance, backlash, internal, helical, profileShift,
			shorten, settings).angle(r);
	}

	/**
	 * {@code _gear_tooth_profile(teeth, pressure_angle, clearance, backlash,
	 * internal, circ_pitch, helical, profile_shift, shorten)}: the outline of one
	 * tooth, pointing along +y, clockwise from the left tooth space to the right
	 * one. With {@code internal} it is the outline of one tooth of the mask that
	 * is cut from a disc to make a ring gear (one tooth space of the ring).
	 */
	public static List<double[]> gearToothProfile(double circPitch, int teeth, double pressureAngle, double clearance,
	                                              double backlash, boolean internal, double helical,
	                                              double profileShift, double shorten, Settings settings)
	{
		int steps = settings.steps();
		ToothSetup t = toothSetup(circPitch, teeth, pressureAngle, clearance, backlash, internal, helical,
			profileShift, shorten, settings);
		double clear = t.clear();
		double rrad = t.rrad();
		double tang = t.tang();
		double soff = t.soff();
		double maRad = t.maRad();
		double maAng = t.maAng();
		double capSteps = t.capSteps();
		double capStep = t.capStep();
		double ucStart = t.ucStart();
		List<double[]> involuteLup = t.involuteLup();
		List<double[]> undercutLup = t.undercutLup();
		// The u values to use when generating the tooth.
		double[] us = new double[steps * 2 + 1];
		for (int i = 0; i <= steps * 2; ++i)
		{
			us[i] = (double) i / steps / 2;
		}
		double maxTipAngle = t.maxTipAngle();
		// Find top of undercut.
		double undercutMax = 0;
		for (double u : us)
		{
			double r = lerp(rrad, maRad, u);
			double a1 = lookup(r, involuteLup) + soff;
			double a2 = lookup(r, undercutLup);
			double a = internal || r < ucStart ? a1 : Math.min(a1, a2);
			boolean b = !(internal || r < ucStart) && a1 > a2;
			if (a < maxTipAngle && b)
			{
				undercutMax = Math.max(undercutMax, r);
			}
		}
		// Generate the left half of the tooth.
		List<double[]> raw = new ArrayList<>();
		for (double u : us)
		{
			double r = lerp(rrad, maRad, u);
			double a1 = lookup(r, involuteLup) + soff;
			double a2 = lookup(r, undercutLup);
			double a = internal || r < ucStart ? a1 : Math.min(a1, a2);
			if ((internal || r > (rrad + clear)) && (!internal || r < (maRad - clear)) && a < maxTipAngle)
			{
				raw.add(polarToXy(r, a));
			}
		}
		if (!internal)
		{
			for (int i = 0; i <= capSteps - 1; ++i)
			{
				double a = maAng + soff - i * (capStep - 1);
				raw.add(polarToXy(maRad, a));
			}
		}
		List<double[]> toothHalfRaw = deduplicate(raw);
		// Round out the clearance valley
		double rcircum = 2 * Math.PI * (internal ? maRad : rrad);
		double rpart = (180.0 / teeth - tang) / 360;
		List<double[]> line1 = internal ? select(toothHalfRaw, -2, -1) : select(toothHalfRaw, 0, 1);
		List<double[]> line2 = internal
			? List.of(v(0, maRad), v(-1, maRad))
			: zrot(180.0 / teeth, List.of(v(0, rrad), v(1, rrad)));
		double[] isectPt = lineIntersection(line1, line2);
		List<double[]> rcorner = internal
			? List.of(line1.getLast(), isectPt, line2.getFirst())
			: List.of(line2.getFirst(), isectPt, line1.getFirst());
		// Max radius that will actually fit on the corner
		double maxr = norm(sub(rcorner.get(0), rcorner.get(1))) * tan(vectorAngle(rcorner.get(0), rcorner.get(1), rcorner.get(2)) / 2);
		double roundR = Math.min(Math.min(maxr, clear), rcircum * rpart);
		List<double[]> rounded = new ArrayList<>();
		if (!internal && roundR > 0)
		{
			rounded.addAll(arcCorner(8, roundR, rcorner));
		}
		if (!internal && roundR <= 0)
		{
			rounded.add(isectPt);
		}
		rounded.addAll(toothHalfRaw);
		if (internal && roundR > 0)
		{
			rounded.addAll(arcCorner(8, roundR, rcorner));
		}
		if (internal && roundR <= 0)
		{
			rounded.add(isectPt);
		}
		List<double[]> roundedToothHalf = deduplicate(rounded);
		// Strip "jaggies" if found.
		List<double[]> toothHalf = undercutMax == 0 ? roundedToothHalf : stripLeft(roundedToothHalf, undercutMax);
		// look for self-intersections in the gear profile.  If found, clip them off
		int lastInvalid = -1;
		for (int i = 0; i < toothHalf.size(); ++i)
		{
			if (atan2(toothHalf.get(i)[1], toothHalf.get(i)[0]) > maxTipAngle)
			{
				lastInvalid = i;
			}
		}
		List<double[]> clipped;
		if (lastInvalid < 0)
		{
			clipped = toothHalf;
		}
		else
		{
			int ind = lastInvalid;
			double[] ipt = lineIntersection(List.of(v(0, 0), polarToXy(1, maxTipAngle)), select(toothHalf, ind, ind + 1));
			clipped = new ArrayList<>();
			clipped.add(ipt);
			clipped.addAll(slice(toothHalf, ind + 1, -1));
		}
		// Mirror the tooth to complete it.
		List<double[]> full = new ArrayList<>(clipped);
		full.addAll(reverse(xflip(clipped)));
		List<double[]> fullTooth = deduplicate(full);
		// Reduce number of vertices.
		List<double[]> sampled = settings.resample()
			? resamplePath(fullTooth, (int) Math.ceil(2 * steps), 30)
			: fullTooth;
		return pathMergeCollinear(sampled);
	}

	/** The {@code strip_left} closure of {@code _gear_tooth_profile}. */
	private static List<double[]> stripLeft(List<double[]> path, double undercutMax)
	{
		List<double[]> out = new ArrayList<>();
		int i = 0;
		while (true)
		{
			if (i > path.size())
			{
				return out;
			}
			if (i == path.size())
			{
				// BOSL2 would append path[len] (undef) here; it never happens for a valid tooth.
				throw new IllegalStateException("strip_left ran past the end of the tooth");
			}
			if (norm(path.get(i)) >= undercutMax)
			{
				out.addAll(path.subList(i, path.size()));
				return out;
			}
			List<Double> angs = new ArrayList<>();
			for (int j = i + 1; j <= path.size() - 1; ++j)
			{
				double[] p = path.get(i);
				double[] np = path.get(j);
				double r = norm(np);
				double a = vTheta(sub(np, p));
				if (r < undercutMax)
				{
					angs.add(a);
				}
			}
			int mti = 0;
			if (!angs.isEmpty())
			{
				double[] arr = new double[angs.size()];
				for (int k = 0; k < arr.length; ++k)
				{
					arr[k] = angs.get(k);
				}
				mti = minIndex(arr);
			}
			out.add(path.get(i));
			i = i + mti + 1;
		}
	}

	/**
	 * {@code spur_gear2d(teeth, circ_pitch, pressure_angle, profile_shift,
	 * shorten, backlash, helical, clearance, internal)} without hide,
	 * gear_spin or shaft: the closed outline of the whole gear (clockwise,
	 * tooth 0 along +y). An {@link #AUTO} profile shift is resolved with
	 * {@link #autoProfileShift}.
	 */
	public static List<double[]> spurGear2d(double circPitch, int teeth, double pressureAngle, double profileShift,
	                                        double shorten, double backlash, double helical, double clearance,
	                                        boolean internal, Settings settings)
	{
		if (teeth < 4)
		{
			throw new IllegalArgumentException("teeth must be an integer at least 4; got " + teeth);
		}
		checkHelical(helical);
		backlash = gearBacklash(backlash);
		profileShift = autoProfileShift(teeth, pressureAngle, helical, profileShift);
		List<double[]> tooth = gearToothProfile(circPitch, teeth, pressureAngle, clearance, backlash, internal,
			helical, profileShift, shorten, settings);
		List<double[]> perim = new ArrayList<>();
		for (int i = 0; i <= teeth - 1; ++i)
		{
			perim.addAll(zrot(-i * 360.0 / teeth + 0, tooth));
		}
		return listUnwrap(deduplicate(perim));
	}

	/** A ring gear's 2D form: the disc of {@code outerRadius} minus the {@code mask}. */
	public record Ring(double outerRadius, List<double[]> mask)
	{
	}

	/**
	 * {@code ring_gear2d(teeth, backing, circ_pitch, helical, pressure_angle,
	 * profile_shift, clearance, backlash, shorten)}: {@code circle(r=or)} minus
	 * {@code spur_gear2d(..., internal=true)}. BOSL2's ring profile shift
	 * defaults to 0 (pass 0, not {@link #AUTO}); {@code backing}
	 * {@link #DEFAULT} gives BOSL2's default outer radius {@code 2*ar - rr}.
	 */
	public static Ring ringGear2d(double circPitch, int teeth, double backing, double helical, double pressureAngle,
	                              double profileShift, double clearance, double backlash, double shorten,
	                              Settings settings)
	{
		if (Double.isNaN(profileShift))
		{
			throw new IllegalArgumentException("Profile shift for ring gears must be numerical");
		}
		backlash = gearBacklash(backlash);
		double ar = outerRadius(circPitch, teeth, DEFAULT, profileShift, 20, helical, 0, true);
		double rr = rootRadius(circPitch, teeth, helical, profileShift, pressureAngle, clearance, backlash, true);
		double or = ringGearOuterRadius(ar, rr, backing, DEFAULT, DEFAULT, DEFAULT);
		List<double[]> mask = spurGear2d(circPitch, teeth, pressureAngle, profileShift, shorten, backlash, helical,
			clearance, true, settings);
		return new Ring(or, mask);
	}

	/** {@code _ring_gear_outer_radius(ar, rr, backing, or, od, width)}. */
	public static double ringGearOuterRadius(double ar, double rr, double backing, double or, double od, double width)
	{
		if (!Double.isNaN(or))
		{
			if (!(or > ar))
			{
				throw new IllegalArgumentException("or must exceed " + ar + " for this ring; got " + or);
			}
			return or;
		}
		if (!Double.isNaN(od))
		{
			if (!(od > 2 * ar))
			{
				throw new IllegalArgumentException("od must exceed " + 2 * ar + " for this ring; got " + od);
			}
			return od / 2;
		}
		if (!Double.isNaN(width))
		{
			if (!(width > ar - rr))
			{
				throw new IllegalArgumentException("width must be greater than " + (ar - rr) + "; got " + width);
			}
			return rr + width;
		}
		if (!Double.isNaN(backing))
		{
			if (!(backing > 0))
			{
				throw new IllegalArgumentException("backing must be a positive value");
			}
			return ar + backing;
		}
		return 2 * ar - rr;
	}

	/**
	 * {@code rack2d(teeth, backing, circ_pitch, bottom, width, helical,
	 * pressure_angle, profile_shift, backlash, clearance, rounding)}: the closed
	 * outline of a rack (clockwise), pitch line on the x axis, centred on x = 0,
	 * {@code teeth * trans_pitch} long, bottom at y = -bottom. Give at most one
	 * of backing, bottom and width (the others {@link #DEFAULT}); none gives
	 * BOSL2's default {@code bottom = 2*dedendum + adendum}.
	 */
	public static List<double[]> rack2d(double circPitch, int teeth, double backing, double bottom, double width,
	                                    double helical, double pressureAngle, double profileShift, double backlash,
	                                    double clearance, boolean rounding)
	{
		if (teeth < 1)
		{
			throw new IllegalArgumentException("teeth must be a positive integer; got " + teeth);
		}
		checkHelical(helical);
		backlash = gearBacklash(backlash);
		profileShift = dflt(profileShift, 0);
		double pitch = circPitch;
		double pa = pressureAngle;
		double mod = moduleValue(pitch);
		double adendum = adendum(profileShift, pitch, 0);
		double dedendum = dedendum(clearance, profileShift, pitch);
		double clear = dflt(clearance, 0.25 * mod);
		if (!Double.isNaN(bottom))
		{
			if (!(bottom > dedendum))
			{
				throw new IllegalArgumentException("bottom must be greater than " + dedendum + "; got " + bottom);
			}
		}
		else if (!Double.isNaN(width))
		{
			if (!(width > adendum + dedendum))
			{
				throw new IllegalArgumentException("width must be greater than " + (adendum + dedendum) + "; got " + width);
			}
			bottom = width - adendum;
		}
		else if (!Double.isNaN(backing))
		{
			if (!(backing > 0))
			{
				throw new IllegalArgumentException("backing must be a positive value");
			}
			bottom = backing + dedendum;
		}
		else
		{
			bottom = 2 * dedendum + adendum;
		}
		double transPitch = pitch / cos(helical);
		double transPa = atan(tan(pa) / cos(helical));
		double tthick = transPitch / Math.PI * (Math.PI / 2 + 2 * profileShift * tan(pa)) - backlash;
		double ax = angAdjToOpp(transPa, adendum);
		double dx = dedendum * tan(transPa);
		double poff = tthick / 2;
		double[] p0 = v(-transPitch / 2, -dedendum);
		double[] p1 = v(-poff - dx, -dedendum);
		double[] p2 = v(-poff + ax, +adendum);
		double[] p3 = v(+poff - ax, +adendum);
		double[] p4 = v(+poff + dx, -dedendum);
		double[] p5 = v(+transPitch / 2, -dedendum);
		List<double[]> tooth = new ArrayList<>();
		tooth.add(p0);
		if (rounding)
		{
			tooth.addAll(arcCorner(4, clear, List.of(p0, p1, p2)));
			tooth.addAll(arcCorner(4, transPitch / 16, List.of(p1, p2, p3)));
			tooth.addAll(arcCorner(4, transPitch / 16, List.of(p2, p3, p4)));
			tooth.addAll(arcCorner(4, clear, List.of(p3, p4, p5)));
		}
		else
		{
			tooth.add(p1);
			tooth.add(p2);
			tooth.add(p3);
			tooth.add(p4);
		}
		tooth.add(p5);
		List<double[]> path2 = new ArrayList<>();
		double spos = -(teeth - 1) / 2.0 * transPitch;
		for (int i = 0; i <= teeth - 1; ++i)
		{
			path2.addAll(move(i * transPitch + spos, 0, tooth));
		}
		List<double[]> path = new ArrayList<>();
		path.add(v(path2.getFirst()[0], -bottom));
		path.addAll(path2);
		path.add(v(path2.getLast()[0], -bottom));
		return move(0, 0, path);
	}

	// ---------------------------------------------------------------
	// Extrusion (what spur_gear() and rack() do with the 2D outlines)
	// ---------------------------------------------------------------

	/**
	 * The twist of {@code spur_gear()}, degrees: {@code 360 * thickness *
	 * tan(helical) / (2 * PI * pitch radius)}. BOSL2 extrudes the outline
	 * with this twist (centred, so the mid-plane has the 2D outline); a
	 * herringbone gear is the lower half twisted by twist/2 and its mirror
	 * image above.
	 */
	public static double spurGearTwist(double circPitch, int teeth, double helical, double thickness)
	{
		double pr = pitchRadius(circPitch, teeth, helical);
		double circum = 2 * Math.PI * pr;
		return 360 * thickness * tan(helical) / circum;
	}

	/**
	 * The skew of {@code rack()}: BOSL2 sweeps {@link #rack2d} along the rack's
	 * width w and skews it by {@code -helical}, so the section at depth w is
	 * moved {@code w * tan(helical)} along the rack (this method returns
	 * {@code tan(helical)}). A herringbone rack bends the same way from both
	 * faces to the middle.
	 */
	public static double rackSkew(double helical)
	{
		return tan(helical);
	}
}
