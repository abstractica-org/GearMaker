#!/usr/bin/env python3
"""Generate the BOSL2 reference corpus for Bosl2CorpusTest.

Runs BOSL2's own gears.scad in OpenSCAD for a grid of gears, ring gears,
racks and helper calls, and writes their outline points and values to
src/test/resources/bosl2/corpus.json. The Java tests read that file; they do
not need OpenSCAD.

    python3 src/test/bosl2/generate_corpus.py [--openscad PATH] [--bosl2 DIR]

OpenSCAD's echo() prints only 6 significant digits, so every number is sent
as an exact binary decomposition (exponent and three 18-bit pieces of the
53-bit mantissa) and rebuilt here bit for bit. Inputs are written to the
.scad file as Python reprs, which OpenSCAD and Java parse to the same doubles.

BOSL2 is BSD-2-Clause (see LICENSE-BOSL2); the corpus was made from commit
8158a705 (2026-12-04).
"""
import argparse
import json
import math
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "resources", "bosl2", "corpus.json")

ENCODER = r"""
function _enc(x) = !is_num(x) ? "nan" : x!=x ? "nan" : x==0 ? [0,0,0,0] :
  abs(x)==1/0 ? (x>0?"inf":"-inf") :
  let(s = x<0?-1:1, ax=abs(x), e0=floor(ln(ax)/ln(2)),
      e = ax < pow(2,e0) ? e0-1 : ax >= pow(2,e0+1) ? e0+1 : e0,
      m = ax * pow(2, 52-e),
      c0 = floor(m / pow(2,36)), r0 = m - c0*pow(2,36),
      c1 = floor(r0 / pow(2,18)), c2 = r0 - c1*pow(2,18))
  [e, s*c0, c1, c2];
function _encv(v) = is_num(v) ? _enc(v) : [for (x=v) _encv(x)];
"""


def lit(v):
    """An OpenSCAD literal for a Python value; None is undef."""
    if v is None:
        return "undef"
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, str):
        return '"' + v + '"'
    if isinstance(v, int):
        return str(v)
    return repr(float(v))


def call(fn, **kw):
    return fn + "(" + ", ".join(k + "=" + lit(v) for k, v in kw.items()) + ")"


def dec(t):
    if isinstance(t, str):
        return {"nan": math.nan, "inf": math.inf, "-inf": -math.inf}[t]
    e, c0, c1, c2 = t
    if c0 == 0:
        return 0.0
    s = -1 if c0 < 0 else 1
    return s * math.ldexp(abs(c0) * 2 ** 36 + c1 * 2 ** 18 + c2, e - 52)


def decv(v):
    if isinstance(v, str) or (len(v) == 4 and all(isinstance(a, int) for a in v)):
        return dec(v)
    return [decv(x) for x in v]


# ---------------------------------------------------------------- cases

def tooth_cases():
    """External gears: every tooth count with each pressure angle, cycling the
    other parameters, so each value meets many others."""
    teeth = [5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 17, 18, 20, 24, 30, 37, 50, 72, 100]
    mods = [0.5, 1, 2, 3, 5, 0.8, 1.25]
    helicals = [0, 15, 30, 45]
    shifts = ["auto", 0, 0.3, -0.2, 0.5]
    backlashes = [0, 0.1, 0.05, 0.2]
    clearances = [None, 0.2, 0.4, 0.1]
    k = 0
    cases = []
    for t in teeth:
        for pa in [14.5, 20, 25]:
            shift = shifts[k % 5]
            if shift == -0.2 and t < 20:
                shift = 0.1   # BOSL2 cannot cut such teeth: it clips them to nothing useful
            cases.append(dict(mod=mods[k % 7], teeth=t, pa=pa, helical=helicals[(k // 2) % 4],
                              shift=shift, backlash=backlashes[k % 4], clearance=clearances[(k // 3) % 4],
                              internal=False, shorten=0, steps=16))
            k += 1
    # tip shortening, and BOSL2's $gear_steps knob
    cases.append(dict(mod=2, teeth=9, pa=20, helical=0, shift="auto", backlash=0.1, clearance=None,
                      internal=False, shorten=0.12, steps=16))
    cases.append(dict(mod=1, teeth=14, pa=20, helical=20, shift=0.4, backlash=0, clearance=None,
                      internal=False, shorten=0.3, steps=16))
    cases.append(dict(mod=1, teeth=12, pa=20, helical=0, shift=0, backlash=0.1, clearance=0.3,
                      internal=False, shorten=0, steps=32))
    cases.append(dict(mod=1, teeth=7, pa=20, helical=0, shift="auto", backlash=0.1, clearance=0.3,
                      internal=False, shorten=0, steps=8))
    # internal (ring gear masks)
    k = 0
    for t in [12, 18, 24, 30, 36, 45, 60, 80, 100]:
        for pa in [14.5, 20, 25][: 2 if t > 40 else 3]:
            cases.append(dict(mod=mods[k % 7], teeth=t, pa=pa, helical=helicals[k % 4],
                              shift=[0, 0.3, 0.6, 0.1][k % 4], backlash=backlashes[(k + 1) % 4],
                              clearance=clearances[k % 4], internal=True, shorten=0, steps=16))
            k += 1
    return cases


def spur_cases():
    """Whole spur_gear2d outlines (tooth repetition and joining)."""
    return [
        dict(mod=1, teeth=5, pa=20, helical=0, shift="auto", backlash=0.1, clearance=None, internal=False, shorten=0),
        dict(mod=2, teeth=7, pa=20, helical=0, shift="auto", backlash=0.2, clearance=0.4, internal=False, shorten=0),
        dict(mod=0.8, teeth=12, pa=25, helical=30, shift=0, backlash=0.05, clearance=0.2, internal=False, shorten=0),
        dict(mod=1.5, teeth=17, pa=14.5, helical=15, shift="auto", backlash=0, clearance=None, internal=False, shorten=0),
        dict(mod=1, teeth=30, pa=20, helical=45, shift=-0.2, backlash=0.1, clearance=0.3, internal=False, shorten=0),
        dict(mod=1, teeth=36, pa=20, helical=0, shift=0.4, backlash=0.1, clearance=None, internal=True, shorten=0),
    ]


def ring_cases():
    return [
        dict(mod=1, teeth=30, pa=20, helical=0, shift=0, backlash=0.1, clearance=None, backing=None),
        dict(mod=2, teeth=24, pa=25, helical=20, shift=0.3, backlash=0.05, clearance=0.4, backing=3),
        dict(mod=0.8, teeth=48, pa=14.5, helical=0, shift=0.6, backlash=0, clearance=0.2, backing=None),
    ]


def rack_cases():
    base = dict(mod=1, teeth=5, backing=None, bottom=None, width=None, helical=0, pa=20, shift=0,
                backlash=0, clearance=None, rounding=True)
    out = []
    for i, d in enumerate([
        {},
        dict(rounding=False),
        dict(mod=2, teeth=7, helical=30, backlash=0.1, clearance=0.3),
        dict(mod=0.5, teeth=12, pa=14.5, shift=0.3, backing=2, rounding=False),
        dict(mod=3, teeth=3, pa=25, helical=15, shift=-0.2, bottom=8, backlash=0.2),
        dict(mod=1.25, teeth=4, helical=45, width=5, clearance=0.1, rounding=False),
        dict(mod=1, teeth=1, backlash=0.05, clearance=0.4),
    ]):
        c = dict(base)
        c.update(d)
        out.append(c)
    return out


def value_cases():
    """[name, OpenSCAD call, Java argument list]."""
    v = []
    for m in [0.5, 1, 1.25, 2, 5]:
        v.append(["circular_pitch", call("circular_pitch", mod=m), [m]])
        v.append(["diametral_pitch", call("diametral_pitch", mod=m), [m]])
    for dp in [8, 12, 24.5]:
        v.append(["circular_pitch_dp", call("circular_pitch", diam_pitch=dp), [dp]])
        v.append(["module_value_dp", call("module_value", diam_pitch=dp), [dp]])
    for t in [5, 12, 37]:
        for h in [0, 15, 30, 45]:
            v.append(["pitch_radius", call("pitch_radius", mod=1.5, teeth=t, helical=h), [1.5, t, h]])
            v.append(["_base_radius", call("_base_radius", mod=1.5, teeth=t, pressure_angle=20, helical=h),
                      [1.5, t, 20, h]])
    for (t, ps, pa, h, sh, internal, cl) in [(7, None, 20, 0, 0, False, None), (12, 0.3, 25, 15, 0.1, False, 0.4),
                                             (30, 0.2, 20, 30, 0, True, None), (40, 0, 14.5, 0, 0, True, 0.3),
                                             (9, None, 14.5, 45, 0, False, 0.2)]:
        v.append(["outer_radius", call("outer_radius", mod=2, teeth=t, clearance=cl, profile_shift=ps,
                                       pressure_angle=pa, helical=h, shorten=sh, internal=internal),
                  [2, t, cl, ps, pa, h, sh, internal]])
    for (t, h, ps, pa, cl, b, internal) in [(7, 0, None, 20, None, 0, False), (12, 20, 0.3, 25, 0.4, 0.1, False),
                                            (40, 0, 0.2, 20, None, 0.05, True), (17, 30, None, 14.5, 0.2, 0, False)]:
        v.append(["root_radius", call("root_radius", mod=1.5, teeth=t, helical=h, profile_shift=ps,
                                      pressure_angle=pa, clearance=cl, backlash=b, internal=internal),
                  [1.5, t, h, ps, pa, cl, b, internal]])
    for t in [3, 5, 8, 12, 13, 14, 17, 18, 20, 25, 31, 32, 33, 40]:
        for pa in [14.5, 20, 25]:
            for h in [0, 30]:
                v.append(["auto_profile_shift", call("auto_profile_shift", teeth=t, pressure_angle=pa, helical=h),
                          [t, pa, h, False]])
        v.append(["auto_profile_shift", call("auto_profile_shift", teeth=t, pressure_angle=20, helical=0,
                                             get_min=True), [t, 20, 0, True]])
    pairs = [(12, 36, 0, None, None, False, False, 20, 0), (7, 30, 0, None, None, False, False, 20, 0),
             (7, 30, 20, None, None, False, False, 20, 0.1), (10, 25, 15, 0.3, -0.1, False, False, 25, 0),
             (5, 9, 0, None, None, False, False, 14.5, 0.2), (15, 0, 0, None, None, False, False, 20, 0),
             (0, 8, 30, None, None, False, False, 20, 0.1), (12, 0, 0, 0.4, None, False, False, 20, 0),
             (60, 20, 0, 0, 0, True, False, 20, 0), (18, 54, 0, 0.2, 0.3, False, True, 20, 0.1),
             (60, 8, 15, 0.6, None, True, False, 20, 0), (24, 24, 0, 0.5, 0.5, False, False, 20, 0),
             (40, 60, 45, 0.25, 0.1, False, False, 25, 0.05)]
    for (t1, t2, h, p1, p2, i1, i2, pa, b) in pairs:
        v.append(["gear_dist", call("gear_dist", mod=1.25, teeth1=t1, teeth2=t2, helical=h, profile_shift1=p1,
                                    profile_shift2=p2, internal1=i1, internal2=i2, pressure_angle=pa, backlash=b),
                  [1.25, t1, t2, h, p1, p2, i1, i2, pa, b]])
    for (t1, t2, h1, h2, p1, p2, pa, b) in [(12, 36, 20, -20, None, None, 20, 0), (10, 30, 30, 15, 0.2, 0, 20, 0.1),
                                            (7, 25, 45, 45, None, None, 25, 0), (15, 0, 20, 0, None, None, 20, 0)]:
        v.append(["gear_dist_skew", call("gear_dist_skew", mod=2, teeth1=t1, teeth2=t2, helical1=h1, helical2=h2,
                                         profile_shift1=p1, profile_shift2=p2, pressure_angle=pa, backlash=b),
                  [2, t1, t2, h1, h2, p1, p2, pa, b]])
    for (d, t1, t2, h, i1, i2, pa) in [(25.5, 12, 36, 0, False, False, 20), (20.4, 7, 30, 15, False, False, 20),
                                       (19.9, 12, 28, 0, False, False, 25), (20.3, 60, 20, 0, True, False, 20)]:
        v.append(["get_profile_shift", call("get_profile_shift", desired=d, mod=1, teeth1=t1, teeth2=t2, helical=h,
                                            internal1=i1, internal2=i2, pressure_angle=pa),
                  [d, 1, t1, t2, h, i1, i2, pa]])
    for (t1, t2, h, p1, p2, pa) in [(7, 30, 0, None, None, 20), (5, 9, 20, None, None, 20), (12, 36, 0, 0.3, 0.2, 25),
                                    (10, 0, 0, None, None, 20), (40, 60, 30, 0.5, 0.5, 14.5)]:
        v.append(["gear_shorten", call("gear_shorten", teeth1=t1, teeth2=t2, helical=h, profile_shift1=p1,
                                       profile_shift2=p2, pressure_angle=pa), [t1, t2, h, p1, p2, pa]])
    for a in [0, 1, 4.99, 5, 14.5, 20, 25, 30, 45]:
        v.append(["_invol", call("_invol", a=a), [a]])
    for x in [0, 1e-6, 0.001, 0.0149, 0.1, 0.49, 0.5, 1.2]:
        v.append(["_gear_inverse_involute", "_gear_inverse_involute(" + lit(x) + ")", [x]])
    for (b, pa, h) in [(0, 20, 0), (0.1, 20, 0), (0.2, 14.5, 30), (0.05, 25, 45)]:
        v.append(["_gear_spacing_backlash", "_gear_spacing_backlash(" + ", ".join(lit(a) for a in (b, pa, h)) + ")",
                  [b, pa, h]])
    return v


# ---------------------------------------------------------------- run

def tooth_expr(c, fn="_gear_tooth_profile"):
    shift = ("auto_profile_shift(teeth=%d, pressure_angle=%s, helical=%s)" % (c["teeth"], lit(c["pa"]), lit(c["helical"]))
             if c["shift"] == "auto" else lit(c["shift"]))
    return shift, call(fn, mod=c["mod"], teeth=c["teeth"], pressure_angle=c["pa"], clearance=c["clearance"],
                       backlash=c["backlash"], internal=c["internal"], helical=c["helical"],
                       shorten=c["shorten"]).replace(")", ", profile_shift=" + shift + ")")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--openscad", default=os.path.expanduser("~/.local/opt/openscad/openscad"))
    ap.add_argument("--bosl2", default=os.path.expanduser("~/.local/share/OpenSCAD/libraries"),
                    help="directory that contains BOSL2/")
    args = ap.parse_args()

    lines = ["include <BOSL2/std.scad>", "include <BOSL2/gears.scad>", ENCODER]
    teeth, spurs, rings, racks, values = tooth_cases(), spur_cases(), ring_cases(), rack_cases(), value_cases()
    for i, c in enumerate(teeth):
        shift, expr = tooth_expr(c)
        if c["steps"] != 16:
            expr = "let($gear_steps=%d) %s" % (c["steps"], expr)
        lines.append('echo("tooth", %d, _encv([%s, %s]));' % (i, shift, expr))
    for i, c in enumerate(spurs):
        shift, expr = tooth_expr(c, "spur_gear2d")
        lines.append('echo("spur2d", %d, _encv([%s, %s[0]]));' % (i, shift, expr))
    for i, c in enumerate(rings):
        kw = dict(mod=c["mod"], teeth=c["teeth"], helical=c["helical"], profile_shift=c["shift"],
                  pressure_angle=c["pa"], clearance=c["clearance"], backlash=c["backlash"])
        ar = call("outer_radius", mod=c["mod"], teeth=c["teeth"], helical=c["helical"], profile_shift=c["shift"],
                  internal=True)
        rr = call("root_radius", internal=True, **kw)
        orad = "_ring_gear_outer_radius(%s, %s, %s, undef, undef, undef)" % (ar, rr, lit(c["backing"]))
        mask = call("spur_gear2d", internal=True, **kw)
        lines.append('echo("ring2d", %d, _encv([%s, %s[0]]));' % (i, orad, mask))
    for i, c in enumerate(racks):
        expr = call("rack2d", mod=c["mod"], teeth=c["teeth"], backing=c["backing"], bottom=c["bottom"],
                    width=c["width"], helical=c["helical"], pressure_angle=c["pa"], profile_shift=c["shift"],
                    backlash=c["backlash"], clearance=c["clearance"], rounding=c["rounding"])
        lines.append('echo("rack2d", %d, _encv(%s));' % (i, expr))
    for i, (name, expr, _) in enumerate(values):
        lines.append('echo("value", %d, _encv(%s));' % (i, expr))

    with tempfile.TemporaryDirectory() as tmp:
        scad = os.path.join(tmp, "corpus.scad")
        echo = os.path.join(tmp, "corpus.echo")
        with open(scad, "w") as f:
            f.write("\n".join(lines) + "\n")
        env = dict(os.environ, OPENSCADPATH=args.bosl2)
        r = subprocess.run([args.openscad, "-o", echo, scad], env=env, capture_output=True, text=True)
        if r.returncode != 0 or not os.path.exists(echo):
            sys.exit("OpenSCAD failed:\n" + r.stdout + r.stderr)
        got = {}
        echoed = open(echo).read().splitlines()
        problems = [l for l in echoed if l.startswith(("ERROR", "WARNING"))]
        if problems:
            sys.exit("OpenSCAD reported:\n" + "\n".join(problems))
        for line in echoed:
            m = re.match(r'ECHO: "(\w+)", (\d+), (.*)$', line.strip())
            if m:
                got[(m.group(1), int(m.group(2)))] = decv(json.loads(m.group(3)))
        warnings = [l for l in (r.stdout + r.stderr).splitlines() if "WARNING" in l or "ERROR" in l]
        if warnings:
            sys.exit("OpenSCAD reported:\n" + "\n".join(warnings))
        version = subprocess.run([args.openscad, "--version"], capture_output=True, text=True)
        version = (version.stdout + version.stderr).strip()

    def need(kind, i):
        if (kind, i) not in got:
            sys.exit("no result for %s %d" % (kind, i))
        return got[(kind, i)]

    out = {"source": "BOSL2 gears.scad, commit 8158a705 (2026-12-04), BSD-2-Clause; see LICENSE-BOSL2",
           "openscad": version, "tooth": [], "spur2d": [], "ring2d": [], "rack2d": [], "value": []}
    for i, c in enumerate(teeth):
        shift, pts = need("tooth", i)
        out["tooth"].append(dict(c, shift_given=c["shift"], shift=shift, points=pts))
    for i, c in enumerate(spurs):
        shift, pts = need("spur2d", i)
        out["spur2d"].append(dict(c, shift_given=c["shift"], shift=shift, points=pts))
    for i, c in enumerate(rings):
        orad, pts = need("ring2d", i)
        out["ring2d"].append(dict(c, outer_radius=orad, points=pts))
    for i, c in enumerate(racks):
        out["rack2d"].append(dict(c, points=need("rack2d", i)))
    for i, (name, expr, jargs) in enumerate(values):
        out["value"].append(dict(fn=name, call=expr, args=jargs, value=need("value", i)))

    with open(OUT, "w") as f:
        json.dump(out, f, separators=(",", ":"), allow_nan=False)
        f.write("\n")
    n = sum(len(c["points"]) for k in ("tooth", "spur2d", "ring2d", "rack2d") for c in out[k])
    print("wrote %s: %d tooth, %d spur2d, %d ring2d, %d rack2d, %d values, %d points, %d bytes"
          % (os.path.relpath(OUT), len(teeth), len(spurs), len(rings), len(racks), len(values), n,
             os.path.getsize(OUT)))


if __name__ == "__main__":
    main()
