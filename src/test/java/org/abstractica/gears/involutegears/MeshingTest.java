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
		GearData d1 = new GearData(z1, dist, z1 + z2, 20, helix);
		GearData d2 = new GearData(z2, dist, z1 + z2, 20, -helix);
		Geometry3D g1 = csg.linearExtrude(1, false, gears.involuteGear2D(d1, BACKLASH, CLEARANCE));
		Geometry3D g2 = csg.linearExtrude(1, false, gears.involuteGear2D(d2, BACKLASH, CLEARANCE));
		try
		{
			for (int k = 0; k < STEPS; k++)
			{
				double a1 = k * (360.0 / z1) / STEPS;
				assertEquals(0.0, overlap(g1, a1, g2, gear2Angle(z1, z2, a1), dist), EPS_VOLUME,
					z1 + "/" + z2 + ": gear1 at " + a1 + " deg");
			}
			// Gear 2 sits in the middle of its play; turn it back until it touches.
			double centred = gear2Angle(z1, z2, 0);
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
			System.out.printf("%d/%d helix %.0f: one-side play %.4f..%.4f mm, requested %.4f mm%n",
				z1, z2, helix, before, touch, half);
			assertTrue(half > before - chordTolerance && half <= touch + chordTolerance,
				"one-side play " + before + ".." + touch + " mm, requested " + half + " mm");
		}
		catch (Exception ex)
		{
			throw new RuntimeException(ex);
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
