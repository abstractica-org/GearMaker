# GearMaker
Create gears using JavaCSG


## Tests

`mvn package` runs the pure-math tests (`InvoluteProfileTest`): flank
offset, tooth thickness, tip/root radii, helical convention, racks.

The meshing test (`MeshingTest`, tag `manifold`) intersects real gear
pairs and measures their backlash. It needs JavaCSG's Manifold backend
(branch AIDev, installed locally as `org.abstractica:JavaCSG:aidev-SNAPSHOT`)
and Intel TBB on the library path:

```
LD_LIBRARY_PATH=/path/to/tbb/lib mvn -Pmanifold verify
```

The `manifold` profile swaps in that JavaCSG build, adds
`--enable-native-access=ALL-UNNAMED` and runs all tests.
