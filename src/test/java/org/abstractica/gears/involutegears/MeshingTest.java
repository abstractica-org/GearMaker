package org.abstractica.gears.involutegears;

import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real-geometry meshing checks. Needs JavaCSG's Manifold backend, so it runs
 * only in the {@code manifold} Maven profile (see README).
 */
@Tag("manifold")
class MeshingTest
{
	private static final double BACKLASH = InvoluteProfile.FDM_BACKLASH;
	private static final double CLEARANCE = InvoluteProfile.FDM_TIP_CLEARANCE;
	private static final int STEPS = 12;
	/** Angular step when turning gear 2 back until it touches, degrees. */
	private static final double BACK_STEP = 0.01;
	/** Overlap below this (mm^3 per mm of face width) counts as none. */
	private static final double EPS_VOLUME = 1e-6;

	private static JavaCSG csg;
	private static InvoluteGears gears;

	@BeforeAll
	static void setUp() throws Exception
	{
		// createManifold exists only in the AIDev build of JavaCSG; called
		// reflectively so this file also compiles against JavaCSG v1.6.0.
		csg = (JavaCSG) JavaCSGFactory.class.getMethod("createManifold").invoke(null);
		gears = new InvoluteGears(csg);
	}

	@Test
	void spur12to36()
	{
		checkTransverseMesh(12, 36, 20, 0);
	}

	@Test
	void spur8to16()
	{
		checkTransverseMesh(8, 16, 24, 0);
	}

	@Test
	void helical12to36TransverseSections()
	{
		checkTransverseMesh(12, 36, 20, 20);
	}

	@Test
	void helical12to36Extruded() throws Exception
	{
		GearData d1 = new GearData(12, 20, 48, 20, 20);
		GearData d2 = new GearData(36, 20, 48, 20, -20);
		Geometry3D g1 = gears.involuteGear3D(d1, 5, BACKLASH, CLEARANCE, false);
		Geometry3D g2 = gears.involuteGear3D(d2, 5, BACKLASH, CLEARANCE, false);
		for (int k = 0; k < STEPS; k++)
		{
			double a1 = k * (360.0 / 12) / STEPS;
			assertEquals(0.0, overlap(g1, a1, g2, gear2Angle(12, 36, a1), 20), EPS_VOLUME, "gear1 at " + a1 + " deg");
		}
	}

	/** Gear 2's angle that puts a tooth space opposite gear 1's tooth 0 and rolls with gear 1. */
	private static double gear2Angle(int z1, int z2, double a1)
	{
		return 180.0 + 180.0 / z2 - a1 * z1 / z2;
	}

	private void checkTransverseMesh(int z1, int z2, double dist, double helix)
	{
		checkTransverseMesh(new GearData(z1, dist, z1 + z2, 20, helix), new GearData(z2, dist, z1 + z2, 20, -helix));
	}

	/** An external pair, d1 at the origin and d2 at (gearDist, 0). */
	private void checkTransverseMesh(GearData d1, GearData d2)
	{
		Geometry3D g1 = csg.linearExtrude(1, false, gears.involuteGear2D(d1, BACKLASH, CLEARANCE));
		Geometry3D g2 = csg.linearExtrude(1, false, gears.involuteGear2D(d2, BACKLASH, CLEARANCE));
		int z1 = d1.numberOfTeeth;
		int z2 = d2.numberOfTeeth;
		checkMesh(z1 + "/" + z2 + " helix " + Math.round(d1.helixAngleDegrees), g1, g2, d2, d1.gearDist,
			a1 -> gear2Angle(z1, z2, a1), 360.0 / z1, true);
	}

	/**
	 * Turns gear 1 through one tooth pitch (gear 2 following at angle(a1)) and
	 * expects no overlap; then, at a1 = 0, turns gear 2 back until it touches
	 * and measures the one-side play on its pitch circle, which must be
	 * backlash / 2 if {@code checkPlay}.
	 */
	private void checkMesh(String name, Geometry3D g1, Geometry3D g2, GearData d2, double dist,
	                       java.util.function.DoubleUnaryOperator angle, double toothPitch, boolean checkPlay)
	{
		try
		{
			for (int k = 0; k < STEPS; k++)
			{
				double a1 = k * toothPitch / STEPS;
				assertEquals(0.0, overlap(g1, a1, g2, angle.applyAsDouble(a1), dist), EPS_VOLUME,
					name + ": gear1 at " + a1 + " deg");
			}
			// Gear 2 sits in the middle of its play; turn it back until it touches.
			double centred = angle.applyAsDouble(0);
			double e = 0;
			while (overlap(g1, 0, g2, centred + e, dist) <= EPS_VOLUME)
			{
				e += BACK_STEP;
				assertTrue(e < 10, "never touched");
			}
			// Contact lies in (e - step, e]; the play on one side is backlash / 2.
			double touch = Math.toRadians(e) * d2.pitchRadius;
			double before = Math.toRadians(e - BACK_STEP) * d2.pitchRadius;
			double chordTolerance = 5e-4; // polygon chords sit slightly inside the flanks
			double half = 0.5 * BACKLASH;
			System.out.printf("%s: one-side play %.4f..%.4f mm, requested %.4f mm%n", name, before, touch, half);
			if (checkPlay)
			{
				assertTrue(half > before - chordTolerance && half <= touch + chordTolerance,
					"one-side play " + before + ".." + touch + " mm, requested " + half + " mm");
			}
		}
		catch (Exception ex)
		{
			throw new RuntimeException(ex);
		}
	}

	@Test
	void profileShifted7to30()
	{
		// 7 teeth would undercut badly; BOSL2's automatic shift (about 0.59) avoids it,
		// the 30-tooth mate stays unshifted, and the centre distance stays 20 mm.
		GearData d1 = GearData.pair(7, 30, 20, 20, 0, GearData.AUTO_SHIFT, GearData.AUTO_SHIFT);
		GearData d2 = GearData.pair(30, 7, 20, 20, 0, GearData.AUTO_SHIFT, GearData.AUTO_SHIFT);
		assertTrue(d1.profileShift > 0.5 && d2.profileShift == 0, "shifts " + d1.profileShift + ", " + d2.profileShift);
		assertTrue(d1.shorten > 0, "shorten " + d1.shorten);
		// The mate's tip clears the root circle by the tip clearance.
		assertEquals(CLEARANCE, 20 - d2.tipRadius - InvoluteProfile.rootRadius(d1, CLEARANCE), 1e-9);
		checkTransverseMesh(d1, d2);
	}

	@Test
	void ring36withPlanet12()
	{
		GearData ring = GearData.ring(36, 12, 12, 20, 0, 0, 0);
		GearData planet = GearData.planet(12, 36, 12, 20, 0, 0, 0);
		assertEquals(12.0, ring.pitchRadius - planet.pitchRadius, 1e-9);
		// No play check: the unshifted 12-tooth planet is undercut by BOSL2's rack,
		// and the ring's tooth tips, which reach deeper into its fillets than a
		// rack's, touch there before the flanks do (one-side play about 0.175 mm).
		checkRing(ring, planet, false);
	}

	@Test
	void ring36withShiftedPlanet12()
	{
		// With the planet shifted out of undercut (and the ring by as much) the
		// flanks touch first and the play is as requested.
		double x = GearData.planet(12, 36, 12, 20, 0, GearData.AUTO_SHIFT, 1).profileShift;
		assertTrue(x > 0.25, "shift " + x);
		GearData ring = GearData.ring(36, 12, 12, 20, 0, x, x);
		GearData planet = GearData.planet(12, 36, 12, 20, 0, x, x);
		assertEquals(12.0, ring.pitchRadius - planet.pitchRadius, 1e-9);
		checkRing(ring, planet, true);
	}

	/** Ring at the origin, planet at (gearDist, 0): ring tooth space 0 and planet tooth 0 on +x, both turning the same way. */
	private void checkRing(GearData ring, GearData planet, boolean checkPlay)
	{
		Geometry3D g1 = csg.linearExtrude(1, false, gears.ringGear2D(ring, BACKLASH, CLEARANCE, 2));
		Geometry3D g2 = csg.linearExtrude(1, false, gears.involuteGear2D(planet, BACKLASH, CLEARANCE));
		int zr = ring.numberOfTeeth;
		int zp = planet.numberOfTeeth;
		checkMesh("ring " + zr + " / planet " + zp + " shift " + planet.profileShift, g1, g2, planet, ring.gearDist,
			a1 -> a1 * zr / zp, 360.0 / zr, checkPlay);
	}

	@Test
	void ring30withShiftedPlanet9Helical() throws Exception
	{
		// A small planet with automatic shift needs the ring shifted at least as much.
		GearData probe = GearData.planet(9, 30, 10, 20, 15, GearData.AUTO_SHIFT, 1);
		double shift = probe.profileShift;
		GearData ring = GearData.ring(30, 9, 10, 20, 15, shift, shift);
		GearData planet = GearData.planet(9, 30, 10, 20, 15, shift, shift);
		Geometry3D g1 = gears.ringGear3D(ring, 4, BACKLASH, CLEARANCE, 2, false);
		Geometry3D g2 = gears.involuteGear3D(planet, 4, BACKLASH, CLEARANCE, false);
		for (int k = 0; k < STEPS; k++)
		{
			double a1 = k * (360.0 / 30) / STEPS;
			assertEquals(0.0, overlap(g1, a1, g2, a1 * 30 / 9, 10), EPS_VOLUME, "ring at " + a1 + " deg");
		}
	}

	@Test
	void herringbone12to36() throws Exception
	{
		GearData d1 = new GearData(12, 20, 48, 20, 25);
		GearData d2 = new GearData(36, 20, 48, 20, -25);
		Geometry3D g1 = gears.herringboneGear3D(d1, 6, BACKLASH, CLEARANCE, false);
		Geometry3D g2 = gears.herringboneGear3D(d2, 6, BACKLASH, CLEARANCE, false);
		for (int k = 0; k < STEPS; k++)
		{
			double a1 = k * (360.0 / 12) / STEPS;
			assertEquals(0.0, overlap(g1, a1, g2, gear2Angle(12, 36, a1), 20), EPS_VOLUME, "gear1 at " + a1 + " deg");
		}
	}

	@Test
	void helicalRack() throws Exception
	{
		checkRack(false);
	}

	@Test
	void herringboneRack() throws Exception
	{
		checkRack(true);
	}

	/** A helical gear rolling on its rack: gear tooth 0 points down into the rack space below the centre. */
	private void checkRack(boolean herringbone) throws Exception
	{
		GearData d = new GearData(15, 20, 40, 20, 20);
		double width = 5;
		Geometry3D gear = herringbone
			? gears.herringboneGear3D(d, width, BACKLASH, CLEARANCE, false)
			: gears.involuteGear3D(d, width, BACKLASH, CLEARANCE, false);
		Geometry3D rack = gears.rack3D(d, 8, 2 * d.normalModule + 1, width, BACKLASH, CLEARANCE, herringbone);
		// rack tooth k is centred on x = k * pitch; put a space under the gear centre
		Geometry3D placed = csg.translate3D(-4.5 * d.pitch, -d.pitchRadius, 0).transform(rack);
		for (int k = 0; k < STEPS; k++)
		{
			double a = k * (360.0 / 15) / STEPS;
			Geometry3D g = csg.rotate3DZ(csg.degrees(a - 90)).transform(gear);
			Geometry3D r = csg.translate3DX(Math.toRadians(a) * d.pitchRadius).transform(placed);
			assertEquals(0.0, volume(csg.intersection3D(g, r)), EPS_VOLUME, "gear at " + a + " deg");
		}
	}

	private double overlap(Geometry3D g1, double a1, Geometry3D g2, double a2, double dist) throws Exception
	{
		Geometry3D r1 = csg.rotate3DZ(csg.degrees(a1)).transform(g1);
		Geometry3D r2 = csg.translate3DX(dist).transform(csg.rotate3DZ(csg.degrees(a2)).transform(g2));
		return volume(csg.intersection3D(r1, r2));
	}

	/** Volume from the binary STL (signed tetrahedra against the origin); there is no volume API. */
	private static double volume(Geometry3D g) throws Exception
	{
		Path p = Files.createTempFile("meshing", ".stl");
		try
		{
			try
			{
				csg.saveSTL(p.toString(), g);
			}
			catch (NullPointerException empty)
			{
				// Manifold's saveSTL throws NPE for an empty solid: no overlap.
				return 0;
			}
			byte[] b = Files.readAllBytes(p);
			if (b.length < 84)
			{
				return 0;
			}
			ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
			long n = bb.getInt(80) & 0xffffffffL;
			double v = 0;
			float[] f = new float[9];
			for (int i = 0; i < n; i++)
			{
				int o = 84 + i * 50 + 12;
				for (int k = 0; k < 9; k++)
				{
					f[k] = bb.getFloat(o + 4 * k);
				}
				v += (f[0] * ((double) f[4] * f[8] - (double) f[5] * f[7])
					- f[1] * ((double) f[3] * f[8] - (double) f[5] * f[6])
					+ f[2] * ((double) f[3] * f[7] - (double) f[4] * f[6])) / 6.0;
			}
			return v;
		}
		finally
		{
			Files.deleteIfExists(p);
		}
	}
}
