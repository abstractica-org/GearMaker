# GearMaker
Create gears using JavaCSG

Spur, helical, herringbone and ring gears and racks, with profile shift.
The outline maths is a Java port of BOSL2's `gears.scad`
(`org.abstractica.gears.bosl2`); `GearData`, `InvoluteProfile` and
`InvoluteGears` build GearMaker's centre-distance design, backlash and tip
clearance on top of it.


## Tests

`mvn package` runs the pure tests:

- `Bosl2CorpusTest` compares the port point by point with BOSL2 itself:
  `src/test/resources/bosl2/corpus.json` holds outlines and values that
  BOSL2 computed in OpenSCAD. Regenerate it (needs OpenSCAD and BOSL2) with
  `python3 src/test/bosl2/generate_corpus.py`; the tests do not need OpenSCAD.
- `InvoluteProfileTest`: flank offset, tooth thickness, tip/root radii,
  helical convention, profile shift, ring root, racks.

The meshing test (`MeshingTest`, tag `manifold`) intersects real gear
pairs, rings with planets and gears with racks, and measures their backlash.
It needs JavaCSG's Manifold backend (branch AIDev, installed locally as
`org.abstractica:JavaCSG:aidev-SNAPSHOT`) and Intel TBB on the library path:

```
LD_LIBRARY_PATH=/path/to/tbb/lib mvn -Pmanifold verify
```

The `manifold` profile swaps in that JavaCSG build, adds
`--enable-native-access=ALL-UNNAMED` and runs all tests.


## Credits

The gear outlines are translated from [BOSL2](https://github.com/BelfrySCAD/BOSL2)
(`gears.scad`, commit 8158a705), Copyright (c) 2017-2019 Revar Desmera,
BSD-2-Clause; see `LICENSE-BOSL2`.

## Licence

Apache License 2.0 — see LICENSE. Copyright 2023-2026 Tog Grundtvig.

- Contains a Java port of BOSL2's gear maths (BSD-2-Clause, Copyright (c) 2017-2019 Revar Desmera) in `org.abstractica.gears.bosl2`; licence text in `LICENSE-BOSL2`.
