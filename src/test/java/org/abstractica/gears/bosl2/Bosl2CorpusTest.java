package org.abstractica.gears.bosl2;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The port against BOSL2 itself: outline points and values that BOSL2's
 * gears.scad computed in OpenSCAD (src/test/resources/bosl2/corpus.json, made
 * by src/test/bosl2/generate_corpus.py), compared point by point.
 */
class Bosl2CorpusTest
{
	/** Largest allowed distance between a ported point and BOSL2's, mm. */
	private static final double POINT_TOLERANCE = 1e-6;
	/** Relative tolerance for scalar values. */
	private static final double VALUE_TOLERANCE = 1e-12;

	private static Map<String, Object> corpus;
	private static double worst;
	private static String worstWhere = "";

	@BeforeAll
	@SuppressWarnings("unchecked")
	static void load() throws IOException
	{
		try (InputStream in = Bosl2CorpusTest.class.getResourceAsStream("/bosl2/corpus.json"))
		{
			assertNotNull(in, "corpus.json missing");
			corpus = (Map<String, Object>) MiniJson.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	@AfterAll
	static void report()
	{
		System.out.printf("BOSL2 corpus: worst point deviation %.3g mm (%s)%n", worst, worstWhere);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> cases(String kind)
	{
		List<Map<String, Object>> list = (List<Map<String, Object>>) corpus.get(kind);
		assertFalse(list.isEmpty(), kind);
		return list;
	}

	private static double num(Map<String, Object> c, String key)
	{
		Object v = c.get(key);
		return v == null ? Double.NaN : (Double) v;
	}

	private static int integer(Map<String, Object> c, String key)
	{
		return (int) num(c, key);
	}

	private static boolean bool(Map<String, Object> c, String key)
	{
		return (Boolean) c.get(key);
	}

	@SuppressWarnings("unchecked")
	private static void assertPoints(String where, Object expected, List<double[]> actual)
	{
		List<List<Double>> exp = (List<List<Double>>) expected;
		assertEquals(exp.size(), actual.size(), where + ": number of points");
		for (int i = 0; i < exp.size(); ++i)
		{
			double dx = exp.get(i).get(0) - actual.get(i)[0];
			double dy = exp.get(i).get(1) - actual.get(i)[1];
			double d = Math.sqrt(dx * dx + dy * dy);
			if (d > worst)
			{
				worst = d;
				worstWhere = where + " point " + i;
			}
			assertTrue(d <= POINT_TOLERANCE, where + ": point " + i + " is " + d + " mm from BOSL2's");
		}
	}

	private static void assertValue(String where, double expected, double actual)
	{
		if (Double.isNaN(expected))
		{
			assertTrue(Double.isNaN(actual), where);
			return;
		}
		assertEquals(expected, actual, VALUE_TOLERANCE * Math.max(1, Math.abs(expected)), where);
	}

	private static String describe(Map<String, Object> c)
	{
		Map<String, Object> copy = new java.util.LinkedHashMap<>(c);
		copy.remove("points");
		return copy.toString();
	}

	@Test
	void toothProfiles()
	{
		for (Map<String, Object> c : cases("tooth"))
		{
			String where = "tooth " + describe(c);
			int teeth = integer(c, "teeth");
			double pa = num(c, "pa");
			double helical = num(c, "helical");
			if ("auto".equals(c.get("shift_given")))
			{
				assertValue(where + " auto shift", num(c, "shift"),
					Bosl2Gears.autoProfileShift(teeth, pa, helical, Bosl2Gears.AUTO));
			}
			List<double[]> tooth = Bosl2Gears.gearToothProfile(Bosl2Gears.circularPitch(num(c, "mod")), teeth, pa,
				num(c, "clearance"), num(c, "backlash"), bool(c, "internal"), helical, num(c, "shift"),
				num(c, "shorten"), new Bosl2Gears.Settings(integer(c, "steps"), 5, 1, true, false, false));
			assertPoints(where, c.get("points"), tooth);
		}
	}

	private static double shiftGiven(Map<String, Object> c)
	{
		return "auto".equals(c.get("shift_given")) ? Bosl2Gears.AUTO : num(c, "shift_given");
	}

	@Test
	void spurGear2dOutlines()
	{
		for (Map<String, Object> c : cases("spur2d"))
		{
			List<double[]> outline = Bosl2Gears.spurGear2d(Bosl2Gears.circularPitch(num(c, "mod")),
				integer(c, "teeth"), num(c, "pa"), shiftGiven(c), num(c, "shorten"), num(c, "backlash"),
				num(c, "helical"), num(c, "clearance"), bool(c, "internal"), Bosl2Gears.Settings.BOSL2);
			assertPoints("spur_gear2d " + describe(c), c.get("points"), outline);
		}
	}

	@Test
	void ringGear2d()
	{
		for (Map<String, Object> c : cases("ring2d"))
		{
			String where = "ring_gear2d " + describe(c);
			Bosl2Gears.Ring ring = Bosl2Gears.ringGear2d(Bosl2Gears.circularPitch(num(c, "mod")), integer(c, "teeth"),
				num(c, "backing"), num(c, "helical"), num(c, "pa"), num(c, "shift"), num(c, "clearance"),
				num(c, "backlash"), 0, Bosl2Gears.Settings.BOSL2);
			assertValue(where + " outer radius", num(c, "outer_radius"), ring.outerRadius());
			assertPoints(where, c.get("points"), ring.mask());
		}
	}

	@Test
	void rack2d()
	{
		for (Map<String, Object> c : cases("rack2d"))
		{
			List<double[]> rack = Bosl2Gears.rack2d(Bosl2Gears.circularPitch(num(c, "mod")), integer(c, "teeth"),
				num(c, "backing"), num(c, "bottom"), num(c, "width"), num(c, "helical"), num(c, "pa"),
				num(c, "shift"), num(c, "backlash"), num(c, "clearance"), bool(c, "rounding"));
			assertPoints("rack2d " + describe(c), c.get("points"), rack);
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	void helperValues()
	{
		for (Map<String, Object> c : cases("value"))
		{
			List<Object> a = (List<Object>) c.get("args");
			String where = (String) c.get("call");
			double expected = num(c, "value");
			double actual = switch ((String) c.get("fn"))
			{
				case "circular_pitch" -> Bosl2Gears.circularPitch(d(a, 0));
				case "diametral_pitch" -> Bosl2Gears.diametralPitch(Bosl2Gears.circularPitch(d(a, 0)));
				case "circular_pitch_dp" -> Bosl2Gears.circularPitchFromDiametralPitch(d(a, 0));
				case "module_value_dp" -> Bosl2Gears.moduleValue(Bosl2Gears.circularPitchFromDiametralPitch(d(a, 0)));
				case "pitch_radius" -> Bosl2Gears.pitchRadius(Bosl2Gears.circularPitch(d(a, 0)), d(a, 1), d(a, 2));
				case "_base_radius" -> Bosl2Gears.baseRadius(Bosl2Gears.circularPitch(d(a, 0)), i(a, 1), d(a, 2), d(a, 3));
				case "outer_radius" -> Bosl2Gears.outerRadius(Bosl2Gears.circularPitch(d(a, 0)), i(a, 1), d(a, 2),
					d(a, 3), d(a, 4), d(a, 5), d(a, 6), b(a, 7));
				case "root_radius" -> Bosl2Gears.rootRadius(Bosl2Gears.circularPitch(d(a, 0)), i(a, 1), d(a, 2),
					d(a, 3), d(a, 4), d(a, 5), d(a, 6), b(a, 7));
				case "auto_profile_shift" -> Bosl2Gears.autoProfileShift(d(a, 0), d(a, 1), d(a, 2), Bosl2Gears.DEFAULT,
					b(a, 3), Bosl2Gears.AUTO);
				case "gear_dist" -> Bosl2Gears.gearDist(d(a, 0), i(a, 1), i(a, 2), d(a, 3), d(a, 4), d(a, 5), b(a, 6),
					b(a, 7), d(a, 8), d(a, 9));
				case "gear_dist_skew" -> Bosl2Gears.gearDistSkew(d(a, 0), i(a, 1), i(a, 2), d(a, 3), d(a, 4), d(a, 5),
					d(a, 6), d(a, 7), d(a, 8));
				case "get_profile_shift" -> Bosl2Gears.getProfileShift(d(a, 0), d(a, 1), i(a, 2), i(a, 3), d(a, 4),
					b(a, 5), b(a, 6), d(a, 7));
				case "gear_shorten" -> Bosl2Gears.gearShorten(i(a, 0), i(a, 1), d(a, 2), d(a, 3), d(a, 4), d(a, 5));
				case "_invol" -> Bosl2Gears.invol(d(a, 0));
				case "_gear_inverse_involute" -> Bosl2Gears.gearInverseInvolute(d(a, 0));
				case "_gear_spacing_backlash" -> Bosl2Gears.gearSpacingBacklash(d(a, 0), d(a, 1), d(a, 2));
				default -> throw new IllegalArgumentException("unknown function " + c.get("fn"));
			};
			assertValue(where, expected, actual);
		}
	}

	private static double d(List<Object> a, int k)
	{
		Object v = a.get(k);
		return v == null ? Double.NaN : (Double) v;
	}

	private static int i(List<Object> a, int k)
	{
		return (int) d(a, k);
	}

	private static boolean b(List<Object> a, int k)
	{
		return (Boolean) a.get(k);
	}
}
