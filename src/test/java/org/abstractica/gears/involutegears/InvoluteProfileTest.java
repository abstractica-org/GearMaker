package org.abstractica.gears.involutegears;

import org.abstractica.gears.involutegears.InvoluteProfile.Point;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pure-math checks of the outlines; no CSG backend needed. */
class InvoluteProfileTest
{
	private static final double BACKLASH = 0.4;
	private static final double CLEARANCE = 0.3;

	private static GearData[] gears()
	{
		return new GearData[]{
			new GearData(12, 20, 48, 20, 0),
			new GearData(36, 20, 48, 20, 0),
			new GearData(12, 20, 48, 20, 20),
			new GearData(36, 20, 48, 20, -20),
			new GearData(16, 24, 24, 20, 0),
			new GearData(24, 30, 48, 25, 15),
		};
	}

	/** The lower flank of tooth 0, root to tip. */
	private static List<Point> lowerFlank(GearData g)
	{
		List<Point> tooth = InvoluteProfile.toothOutline(g, BACKLASH, CLEARANCE);
		int n = 0;
		while (n + 1 < tooth.size() && tooth.get(n + 1).radius() > tooth.get(n).radius())
		{
			n++;
		}
		return tooth.subList(0, n + 1);
	}

	/**
	 * Signed distance from q to the ideal (backlash-free) lower-flank involute,
	 * measured along that involute's normal, positive into the tooth. The
	 * normal at roll angle ρ is the base-circle tangent at B(ρ); q lies on it
	 * when q·(cos ρ, sin ρ) = rb.
	 */
	private static double normalDistanceToIdealInvolute(GearData g, Point q)
	{
		double rb = g.baseRadius;
		double turn = 0.5 * g.baseToothAngle; // undo the tooth-frame rotation
		double x = Math.cos(turn) * q.x() - Math.sin(turn) * q.y();
		double y = Math.sin(turn) * q.x() + Math.cos(turn) * q.y();
		double r = Math.hypot(x, y);
		double rho = Math.atan2(y, x) + Math.acos(rb / r);
		double px = rb * (Math.cos(rho) + rho * Math.sin(rho));
		double py = rb * (Math.sin(rho) - rho * Math.cos(rho));
		return (x - px) * -Math.sin(rho) + (y - py) * Math.cos(rho);
	}

	@Test
	void flankIsTheInvoluteOffsetAlongItsNormalByTheBacklashShare()
	{
		for (GearData g : gears())
		{
			double expected = BACKLASH * Math.cos(g.transversePressureAngle) / 4.0;
			// Above this radius the flank must be pure involute (no fillet or undercut).
			double from = Math.max(g.baseRadius, g.pitchRadius - 0.25 * g.normalModule);
			int checked = 0;
			for (Point q : lowerFlank(g))
			{
				if (q.radius() >= from)
				{
					assertEquals(expected, normalDistanceToIdealInvolute(g, q), 1e-6,
						"z=" + g.numberOfTeeth + " r=" + q.radius());
					checked++;
				}
			}
			assertTrue(checked >= 10, "too few flank points checked: " + checked);
		}
	}

	@Test
	void toothThicknessOnPitchCircleIsHalfPitchMinusHalfBacklash()
	{
		for (GearData g : gears())
		{
			double expected = 0.5 * g.pitch - 0.5 * BACKLASH;
			double theta = InvoluteProfile.lowerFlankAngle(g, g.pitchRadius, BACKLASH, CLEARANCE);
			assertEquals(expected, -2.0 * theta * g.pitchRadius, 1e-9);
			// And the emitted outline crosses the pitch circle there too.
			List<Point> flank = lowerFlank(g);
			for (int i = 1; i < flank.size(); ++i)
			{
				Point a = flank.get(i - 1);
				Point b = flank.get(i);
				if (a.radius() <= g.pitchRadius && b.radius() > g.pitchRadius)
				{
					double t = (g.pitchRadius - a.radius()) / (b.radius() - a.radius());
					double angle = a.angle() + t * (b.angle() - a.angle());
					assertEquals(expected, -2.0 * angle * g.pitchRadius, 1e-3); // chord error
				}
			}
		}
	}

	@Test
	void tipAndRootRadiiFollowTheClearanceDefinition()
	{
		for (GearData g : gears())
		{
			List<Point> outline = InvoluteProfile.gearOutline(g, BACKLASH, CLEARANCE);
			double min = Double.MAX_VALUE;
			double max = 0;
			for (Point p : outline)
			{
				min = Math.min(min, p.radius());
				max = Math.max(max, p.radius());
			}
			assertEquals(g.pitchRadius + g.normalModule, max, 1e-9);
			assertEquals(g.pitchRadius - g.normalModule - CLEARANCE, min, 1e-9);
			// The mate's tip circle clears this root circle by exactly CLEARANCE.
			GearData mate = new GearData(g.totalTeeth - g.numberOfTeeth, g.gearDist, g.totalTeeth,
				Math.toDegrees(g.pressureAngle), -Math.toDegrees(g.helixAngle));
			assertEquals(CLEARANCE, g.gearDist - mate.tipRadius - min, 1e-9);
		}
	}

	@Test
	void helicalDataUsesNormalModuleAddendumAndExactCentreDistance()
	{
		double beta = Math.toRadians(20);
		GearData g1 = new GearData(12, 20, 48, 20, 20);
		GearData g2 = new GearData(36, 20, 48, 20, -20);
		double mt = 2.0 * 20 / 48;
		assertEquals(mt, g1.transverseModule, 1e-12);
		assertEquals(mt * Math.cos(beta), g1.normalModule, 1e-12);
		assertEquals(g1.normalModule, g1.addendum, 1e-12);
		assertEquals(g1.pitchRadius + mt * Math.cos(beta), g1.tipRadius, 1e-12);
		assertEquals(20.0, g1.pitchRadius + g2.pitchRadius, 1e-12);
		assertEquals(Math.atan(Math.tan(Math.toRadians(20)) / Math.cos(beta)), g1.transversePressureAngle, 1e-12);
		assertEquals(g1.pitchRadius * Math.cos(g1.transversePressureAngle), g1.baseRadius, 1e-12);
		assertEquals(Math.PI * mt, g1.pitch, 1e-12);
		// Opposite hands: same transverse geometry, so the transverse sections mesh.
		assertEquals(g1.transversePressureAngle, g2.transversePressureAngle, 1e-12);
		assertEquals(g1.normalModule, g2.normalModule, 1e-12);
	}

	@Test
	void rackMatchesTheGearsTransverseRack()
	{
		for (GearData g : gears())
		{
			List<Point> rack = InvoluteProfile.rackOutline(g, 5, 10.0, BACKLASH, CLEARANCE);
			double tanAlpha = Math.tan(g.transversePressureAngle);
			// Tooth 2 is centred on x = 2 * pitch; its right flank is the segment
			// root corner -> tip corner. Thickness on the pitch line (y = 0):
			Point root = null;
			Point tip = null;
			for (int i = 0; i + 1 < rack.size(); ++i)
			{
				Point a = rack.get(i);
				Point b = rack.get(i + 1);
				if (a.x() > 2 * g.pitch && a.x() < 2.5 * g.pitch && b.y() > a.y())
				{
					root = a;
					tip = b;
				}
			}
			assertNotNull(root);
			assertEquals(g.normalModule, tip.y(), 1e-12);
			assertEquals(-(g.normalModule + CLEARANCE), root.y(), 1e-12);
			assertEquals(tanAlpha, (root.x() - tip.x()) / (tip.y() - root.y()), 1e-12);
			double xAtPitch = root.x() + (tip.x() - root.x()) * (-root.y()) / (tip.y() - root.y());
			assertEquals(0.5 * g.pitch - 0.5 * BACKLASH, 2.0 * (xAtPitch - 2 * g.pitch), 1e-12);
			assertEquals(5 * g.pitch, rack.get(1).x() - rack.get(0).x(), 1e-12);
		}
	}

	@Test
	void unitRack4HasFourTeethPerUnit()
	{
		double unit = 10.0;
		GearData mate = InvoluteGears.unitRack4Mate(unit, 15);
		assertEquals(unit / 4.0, mate.pitch, 1e-12);
		List<Point> rack = InvoluteProfile.rackOutline(mate, 4 * 3, unit, 0.2, 0.2);
		assertEquals(3 * unit, rack.get(1).x() - rack.get(0).x(), 1e-12);
	}
}
