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
  golden in **five ordered gates, each able to fail on its own**:

  0. **identity — is this even the right file?** Runs first, because everything
     after it compares values, and values compared across two different charts
     differ for reasons that have nothing to do with a regression. Two checks:
     *content* (chart type, shape, mode set, read from both files) and *path*
     (the exporter filename). Fails as `WRONG FILE`;
  1. **geometry** — with identity established, a `.sphere` mismatch can only mean
     the reference frame moved, so it now says that rather than offering
     "wrong tunnel or wrong reference frame" as alternatives;
  2. **record count** — a mismatch makes the columns incomparable cell for cell;
  3. **all four value columns** — `overlap`, `radius`, `radiusChange`,
     `fluctuation`, collected into one message naming every column that moved.
     `radiusChange` is nominally a control column but it is the quantity the case
     study rests on, so it fails the test on its own rather than only appearing
     inside some other failure's report;
  4. **non-column bytes** — every column bit-identical, record count matching, and
     the whole-file CRC32 still moved. This is the ONLY evidence available for a
     change confined to the per-record phase floats, which the parser discards.

  Reads the candidate from `-Dnma.candidate.dat`. Every expected value comes from
  the manifest, not from constants in the test (see **Golden** below).

  **Without a candidate nothing is compared, and the run says so loudly.** The
  test prints a banner to stderr — from the test itself, so it survives any
  runner — because an `OK (N tests)` line that covered no chart value reads as
  proof the chart is unchanged when in fact nothing was read. Set
  `-Dnma.candidate.required=true` to turn the absence into a hard failure; that is opt-in
  rather than the default so the routine compile-and-test command does not go
  permanently red, which is the fastest way to train a reader to ignore it.

- `Pass2DeformationKernelTest` (4c): app-free unit test of the Pass-2 deformation
  arithmetic (radial projection, per-sphere mean removal, square, average) on a
  hand-verified fixture, plus the production averaging tail
  `SphereOverlapPair.fromSums`. The full clean-path method is bound to the live
  controller and cannot be isolated; the CRC regression above covers production
  end-to-end.

- `DatDifferenceVerdictTest`: unit test of `classifyDat`, the pure classifier
  behind gate 4. Primitives in, `DatVerdict` out — no fixture, no file.

- `CandidateIdentityTest`: unit test of the gate-0 identity logic —
  `parseExporterFilename` and the `WRONG_FILE` precedence.

## What identity a chart file carries

**None of the provenance you would want.** The `.dat` header is three fixed
`writeUTF` strings, then the shape and the mode numbers:

```
"# Combine Normal Mode Chart from NMAnalyst"
"# Description: "                                  <- description is "" at the call site
"# Format: Binary. Each entry corresponds to the sphere data for each normal mode"
int modeCombinationCount, int sphereCount, int nModes, int[nModes] modeNumbers
```

So the file gives: chart type, mode-combination count, sphere count, and the mode
set (**zero-based** — `NMA.getNumber()` verbatim; the UI shows these +1). The
`.dat.sphere` is bare serialized `Vector4f`s with no labels.

**No structure name. No tunnel name or id. No amplitude. No reference snapshot
id.** None of it is written.

The consequence is measured, not theoretical: `outp_combine-nma_tunnel_1.dat` and
the `tunnel_2` golden agree on *every* header field — 64 combinations, 64 spheres,
modes `[10,21,22,29,48,73]` — and the standalone comparator called it
`VALUE_COLUMNS_DIFFER`. A wrong file reading as a regression.

The tunnel index survives in exactly one place: the exporter's filename,
`<structureDir>_combine-nma_tunnel_<N>.dat`. Hence gate 0 validates the path
against the manifest's `structure.dir` and `tunnel.index`, and a candidate whose
name is not in exporter form is refused rather than guessed at.

### Legacy filenames

Both export sites write `tunnel.getId()` — the CAVER cluster id, stable across
save/load — with no branch. The loader nevertheless carries an internal-id
fallback, documented as a guard for a historical **save-side bug** where
`getInternalId()` was written instead. A workspace from such a build would carry a
volatile id in its filename and could trip gate 0 falsely.

That case is handled without weakening the gate: if only the tunnel index
disagrees and the `.dat.sphere` is **byte-identical**, the geometry proves the same
tunnel and the same reference frame — which no filename convention can fake — so
the harness warns about the legacy name and continues. A mismatched index with
differing geometry still fails.

### Triage of a value-column difference

Amplitude, reference snapshot and wall-sway state are not in the file, so no gate
can check them, and the commonest operator error — the wrong screening amplitude —
arrives looking like a regression. The failure message triages on the PATTERN:

| pattern | reading |
| --- | --- |
| all four columns moved, weakest relative difference ≥ 0.10 | PARAMETER MISMATCH far more likely; check amplitude, then reference snapshot, then wall sway |
| a subset of columns moved, or all four only slightly | genuine code change; treat as a regression |

**The column count is the discriminator, not the magnitude.** Measured against
this golden: wrong amplitude 4/4 columns (weakest 0.489), wrong tunnel 4/4
(0.520), and the genuine `d3dc7bef` radius-convention change 2/4 — moving *harder*
(0.582) than either operator error. Magnitude alone would have mislabelled it. The
0.10 floor is only a safety valve so a uniform hairline shift is not shouted at as
an operator error.

Every failure message also prints the golden's expected parameters — structure,
tunnel, modes, screening amplitude, reference snapshot, wall-sway variant — read
from the manifest, so they can be checked by eye without opening it.

## What it compares, and what it does not

The per-column check covers the sphere geometry, the `overlap` column, and the
three control columns (`radius`, `radiusChange`, `fluctuation`) for every record.
It does **not** compare the CNMV per-record phase floats value by value: the
parser reads and discards them. Gate 4 covers them indirectly and completely, by
CRC32: if every column matches and the file still differs, the difference is in
bytes the columns cannot see, and for a CNMV `.dat` those are the phase floats,
the combination's mode-number ints, and the header strings. So a phase-only change
now FAILS the test, but it fails as `NON_COLUMN_BYTES_DIFFER` and the message does
not say which of those three moved. Read a gate-4 failure as "metadata ordering
moved", not as "a computed value moved".

## Interpreting a run

| outcome | verdict | meaning |
| --- | --- | --- |
| wrong structure, tunnel, mode set or shape | `WRONG_FILE` | you compared the wrong chart; not a regression |
| all four columns moved substantially | `VALUE_COLUMNS_DIFFER` + triage | almost certainly a PARAMETER mismatch — check amplitude, reference snapshot, wall sway |
| nothing differs | `IDENTICAL` | no chart value and no metadata moved |
| phase bytes only | `NON_COLUMN_BYTES_DIFFER` | mode-to-phase ordering or mode-number order changed; no computed value moved |
| `overlap` moved | `VALUE_COLUMNS_DIFFER` | the deformation computation changed |
| `radiusChange` moved | `VALUE_COLUMNS_DIFFER` | the case-study quantity moved; a regression until explained |
| `.sphere` moved | gate 1 | wrong tunnel or a deformed reference frame; fix before reading anything else |

## Running the comparison

Everything here is driven by **system properties on the test JVM**, so it works
from any runner. The `-D` forms below are the portable interface and the one a
fresh clone can use.

| property | effect |
| --- | --- |
| `-Dnma.candidate.workspace=<.cws or dir>` | find the right chart in a workspace (preferred) |
| `-Dnma.candidate.dat=<file.dat>` | compare one explicit chart |
| `-Dnma.golden.dat=<file.dat>` | override the fixture; its manifest is looked for beside it |
| `-Dnma.candidate.required=true` | a missing candidate FAILS instead of skipping |

**Preferred — point at the whole workspace** and let the test find the chart:

```
-Dnma.candidate.workspace=/abs/path/saved.cws
```

It extracts every `*_combine-nma_tunnel_*.dat` the workspace holds and selects the
one whose structure directory and tunnel index equal the manifest's
`structure.dir` and `tunnel.index`. A workspace with several structures is
therefore never ambiguous. No match, or more than one, is a hard failure that
lists every chart found.

**Explicit chart**, when you already have the file:

```
-Dnma.candidate.dat=/abs/path/outp_combine-nma_tunnel_2.dat
```

Keep the exporter's filename: it is the only carrier of the tunnel index, so a
renamed file is refused by gate 0. `nma.candidate.workspace` wins if both are set.

**See what a workspace holds** before choosing. This is a `main` on the tracked
comparator, so it needs no test runner and no build wrapper — just the compiled
class and `vecmath.jar`:

```
java -cp <test-classes>:core/release/modules/ext/vecmath.jar \
     cz.caver.nma.verify.NMAChartDatComparator --list /abs/path/saved.cws
```

```
STRUCTURE                TUNNEL  TYPE   COMBS    SPHERES  MODES (as displayed)
outp                     2       CNMV   64       64       [10, 21, 22, 29, 48, 73]
```

The same `main` also localizes a difference (`<candidate.dat> <golden.dat>`) or
dumps one file's identity and CRCs (`<file.dat>`).

### Local shorthand

`build-nma.sh` at the suite root is the developer wrapper, **tracked** since
`80c75659b`, so a clone gets it. It forwards these environment variables to
the properties above, and its `list-charts` target is a thin wrapper around the
`--list` main:

| shorthand | equivalent |
| --- | --- |
| `CANDIDATE_WORKSPACE=…` | `-Dnma.candidate.workspace=…` |
| `CANDIDATE=…` | `-Dnma.candidate.dat=…` |
| `GOLDEN=…` | `-Dnma.golden.dat=…` |
| `CANDIDATE_REQUIRED=1` | `-Dnma.candidate.required=true` |

```
CANDIDATE_WORKSPACE=/abs/path/saved.cws MODULE=NMA bash build-nma.sh test
MODULE=NMA bash build-nma.sh list-charts /abs/path/saved.cws
```

## Workspace container layout

A `.cws` is a zip with four members: `extra`, `state`, `data`, `state-meta`.
`data` is **itself a zip**, holding **one directory per structure**, named by
`PathSanitizer.sanitizeWorkspaceFilename(structure.getName())`:

```
saved.cws
└── data                                    (a nested zip)
    └── outp/                               one per structure
        ├── outp_combine-nma_tunnel_2.dat
        ├── outp_combine-nma_tunnel_2.dat.sphere
        └── outp_single-nma_tunnel_2.dat …
```

The trailing `<N>` is `tunnel.getId()` — the **CAVER cluster id**, not the
internal id. The exporter builds the name as
`cleanStructureName + "_combine-nma" + "_tunnel_" + tunnel.getId()`; the loader
looks for that first and falls back to `getInternalId()` with a warning. One
`.dat` is written per cached tunnel chart, so a structure directory can hold
several.

## Re-verify at any time

1. On a build that contains `712e3a930`, load the manifest's `source.workspace`,
   `NMAnalyst_4TPO_FG-BC-Loops_modes_10_21_-22_-29_-48_-73_tun_cl_002_SNMV_CNMV-amplitude-6_new-build_fixed-sphere-radius_6.cws`.
   `712e3a930` makes a load that restores a stored mode trajectory read one C-alpha
   base from the loaded positions and restore the structure reference to the
   zero-coefficient frame; on an older build a chart recomputed after this load
   depends on thread timing and is measured from frame 0, so it cannot reproduce
   the golden. The preferred way to run steps 1 to 4 is the verification session's
   plan G1, a fresh start with the NMA and Tunnel windows set closed:
   `MODULE=NMA bash build-nma.sh "-Drun.args=-J-Dnma.verification.session=<new folder>" "-Drun.args.ide=-J-Dnma.verification.plan=G1" run`.
   It loads a copy of `source.workspace`, computes the CNMV at 7 then 6, records the
   C-alpha base (`all loaded positions`) and both reference snapshots (4) before
   each compute, and saves `<new folder>/workspaces/..._fixed-sphere-radius_6_BZ12.cws`
   for step 5.

   Since the **2026-09-30 re-baseline** the golden is a fresh compute from a copy of
   this workspace (plan G1); the chart stored in the workspace itself is the
   2026-09-28 value, computed after a racing load, and no longer matches. The manifest
   keeps two earlier values for recognition only: `source.workspace.superseded`
   (`..._fixed-sphere-radius_4.cws`, the pre-rebaseline byte source, IDENTICAL at
   `f05b38a9c`) and `source.workspace.superseded.original`
   (`..._SNMV-CNMV_Fig-2_TEST_6-1.cws`, an even earlier value corrected as WRONG,
   overlap maxRel 0.998). Neither is the current source.
2. Confirm the log reports reference snapshot ID 4 and
   `sphere[0]=(50.137,20.023,71.007,r=3.130)`.
3. Recompute the CNMV for modes `[10, 21, 22, 29, 48, 73]` at amplitude 6. A compute
   done right after a load returns the CACHED chart, so it does NOT defeat the cache:
   set the CNMV chart-amplitude to 7 and compute, then back to 6 and compute. Since
   `d0994a69b` the CNMV has its OWN chart-amplitude field
   (`NMAController.cnmvChartAmplitude`, default 5.0) that reaches the chart through
   `screeningAmplitudeFor(true)` and therefore `TunnelChartResult`'s cache identity,
   so it MUST read 6, and a fresh compute logs `CNMV amplitude scaling: raw=6.0`
   (a `raw=5.0` means the field was left at its default and the `.dat` is wrong),
   along with `No matching TunnelChartResult found, using new one`, `amplitude=6.0`
   and `CNMV: Using reference snapshot ID=4`. Two controls remain irrelevant: the
   wall-sway checkbox, because the persisted `.dat` always stores the deformation
   value, and the CNMV TRAJECTORY/conformer amplitude, which `ModeTrajectory` reads
   and no chart path does (distinct from the chart-amplitude field above).
4. Save, so the `.dat` and `.dat.sphere` are written into the workspace's nested
   `data` zip under `outp/`.
5. Run the comparison straight against the saved workspace — no extraction by
   hand:

   ```
   -Dnma.candidate.workspace=/abs/path/to/saved.cws
   ```

   The test prints the full per-column verdict against the golden, gate by gate.
   With the local wrapper present that is
   `CANDIDATE_WORKSPACE=… MODULE=NMA bash build-nma.sh test`.
6. On a pass, append a dated line to the manifest's **verification log** naming
   the HEAD commit, the workspace and the verdict. A green suite alone is not
   evidence: without a candidate the comparison skips.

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
regression into a silent no-op.

**A missing golden fixture is a hard failure as well**, and by the same argument
one step further: the golden is *committed*, so its absence means it was deleted,
renamed or never checked out — a repository defect, not the environmental
condition an `Assume` expresses. Skipping there would be silent in both channels a
reader has, because JUnit4 counts an assumption-skipped test inside its
`OK (N tests)` line: the executed count would not move and nothing would be
printed. It also runs *before* the candidate is resolved, so a skip would step
over `-Dnma.candidate.required=true` — the release gate whose entire purpose is to
make an absent comparison fatal — and report green from the one run meant to
guarantee otherwise. The failure prints a banner and names the path it looked for.

Exactly **one** `Assume`-based skip now remains, by design: no
`-Dnma.candidate.dat`, which is announced by the banner above.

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
