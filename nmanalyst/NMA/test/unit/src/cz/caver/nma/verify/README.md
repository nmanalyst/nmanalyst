# NMA chart-data regression verification

This package makes the two recurring failure modes for NMA chart data instant to
catch:

1. **The overlap computation changed** (a per-cell deformation value moved).
2. **The chart was computed on the wrong reference frame** (wrong tunnel or a
   deformed snapshot instead of the undeformed frame).

## Pieces

- `NMAChartDatComparator` (4a): a platform-free engine that parses two chart
  `.dat` files and their sibling `.dat.sphere` files and reports, per column
  (`overlap` = TEST; `radius`, `radiusChange`, `fluctuation` = CONTROL): record
  count, bit-identity, max absolute and max relative difference, and the first
  differing cell; plus a geometry verdict from the `.sphere` files. It has no
  NetBeans or controller dependency, so it is unit-testable and runs as a
  standalone localizer:

  ```
  java -cp <test-classes> cz.caver.nma.verify.NMAChartDatComparator candidate.dat golden.dat
  java -cp <test-classes> cz.caver.nma.verify.NMAChartDatComparator file.dat
  ```

- `NMAChartGoldenRegressionTest` (4b): compares a candidate against the committed
  golden, checking geometry first (a `.sphere` mismatch is reported as a
  wrong-tunnel/wrong-reference-frame failure), then the overlap column. Reads the
  candidate from `-Dnma.candidate.dat`; without it the suite stays green by
  self-checking the golden against its manifest. Every expected value comes from
  the manifest, not from constants in the test (see **Golden** below).

- `Pass2DeformationKernelTest` (4c): app-free unit test of the Pass-2 deformation
  arithmetic (radial projection, per-sphere mean removal, square, average) on a
  hand-verified fixture, plus the production averaging tail
  `SphereOverlapPair.fromSums`. The full clean-path method is bound to the live
  controller and cannot be isolated; the CRC regression above covers production
  end-to-end.

## What it compares, and what it does not

The per-column check covers the sphere geometry, the `overlap` column, and the
three control columns (`radius`, `radiusChange`, `fluctuation`) for every record.
It does **not** compare the CNMV per-record phase floats: the parser reads and
discards them. So a change isolated to the phase metadata would not be flagged by
the per-column verdict directly. In practice such a change still surfaces, because
cells are compared in index order and a shift in the phase block moves the overlap
values, which then mismatch. Do not read a green overlap column as proof the phase
floats are unchanged.

## Re-verify at any time

1. On the shipping build, load the workspace named in the golden manifest.
2. Confirm the log reports reference snapshot ID 4 and
   `sphere[0]=(50.137,20.023,71.007,r=3.130)`.
3. Recompute the CNMV for modes `[10, 21, 22, 29, 48, 73]` at amplitude 6 (this
   defeats the cache; the wall-sway checkbox is irrelevant to the persisted
   `.dat`, which always stores the deformation value).
4. Save, so the `.dat` and `.dat.sphere` are written to the save-time data
   directory.
5. Copy `outp_combine-nma_tunnel_2.dat` and its `.dat.sphere` to a candidate
   path, then run:

   ```
   MODULE=NMA bash build-nma.sh test
   ```

   with `-Dnma.candidate.dat=/abs/path/to/outp_combine-nma_tunnel_2.dat` passed to
   the test JVM. The test prints a per-column verdict against the golden:
   geometry first, then the overlap column.

## Golden

`golden/golden_cnmv_4tpo_tun002_amp6.dat` (+ `.dat.sphere`) with
`golden/golden_cnmv_4tpo_tun002_amp6.properties`. The golden is the amplitude-6
CNMV on the standard 4TPO `tunnel_002` workspace, deformation variant, reference
frame ID 4.

**The manifest is the single source of truth.** `NMAChartGoldenRegressionTest`
reads its expected values from the `.properties` beside the golden, never from
constants in the test source:

| manifest key | asserted against |
| --- | --- |
| `record.count` | records parsed out of the `.dat` |
| `record.bytes` | self-consistency (`record.count * record.bytes` must fit inside `dat.bytes` with a header) |
| `dat.bytes` | `.dat` file length |
| `sphere.bytes` | `.dat.sphere` file length |
| `dat.crc32` | CRC32 of the `.dat` |
| `sphere.crc32` | CRC32 of the `.dat.sphere` |

`structure`, `tunnel` and `reference.snapshot.id` are read too, to keep the
wrong-reference-frame advice in the failure message accurate.

The manifest is located by taking the resolved golden path and replacing the
`.dat` suffix with `.properties`, so a `-Dnma.golden.dat` override brings its own
manifest. Because the manifest is load-bearing it fails loudly and never skips:
absent, unreadable, unparseable, key-less, a missing required key, or a
non-numeric value are all hard failures naming the file and the key.

A `-Dnma.golden.dat` that does not resolve to a readable file is a hard failure
too, for the same reason: a typo in the path would otherwise turn the entire
regression into a silent no-op. Only two `Assume`-based skips remain, both by
design: no override given **and** no committed golden present, and no
`-Dnma.candidate.dat`.

### Regenerating the golden

1. Produce the new `.dat` and `.dat.sphere` by the procedure in the manifest's
   own `regenerate` entry, and copy them over the committed pair.
2. Update `dat.bytes`, `sphere.bytes`, `dat.crc32` and `sphere.crc32` in the
   manifest to the new files' values. `record.count` and `record.bytes` move only
   if the chart shape or the record layout changed.
3. Append a dated note to the manifest saying why the fixture legitimately moved,
   as the `d3dc7bef` note there does.
4. Re-run the suite. Nothing in the test source needs editing: there is no
   constant to keep in lockstep, and a manifest updated without a fixture (or the
   reverse) fails with a message naming the disagreeing key.

Two invariants on any regeneration: `sphere.crc32` must not move unless the
reference frame was meant to move, and the `overlap` column must stay
bit-identical unless the change was supposed to touch overlap.
