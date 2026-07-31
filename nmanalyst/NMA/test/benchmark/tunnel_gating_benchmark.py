#!/usr/bin/env python3
"""Tunnel-gating benchmark: does the sign of the "Suggest mode ranking" score
predict the direction in which a mode changes the tunnel bottleneck?

WHAT IT DOES
    Reads one NMAnalyst session log, slices it to the most recent session, and
    for every mode that has a computed trajectory in that session reports:
      * the bottleneck radius as a function of the signed mode coefficient,
      * a trend class (MONOTONIC / SYMMETRIC / IRREGULAR) and a direction,
      * the ranking score for that mode and whether its SIGN agrees with the
        observed direction,
      * how far the catalytic residues move (CA-CA and CB-CB), so a side-chain
        driven gate is distinguishable from a backbone one.

    The headline is the sign-match count: it is the benchmark result.

TWO CORRECTIONS ARE BUILT IN AS DEFAULTS, NOT OPTIONS
    1. The coefficient-0 frame is EXCLUDED from every trend and swing figure.
       The trajectory's mid frame reuses the CAVER reference tunnel snapshot
       verbatim instead of re-fitting it, so its radius is a mode-independent
       constant (identical across all modes) drawn from a different estimator
       than every other frame. Including it inflates swings by up to ~50% and
       misclassifies otherwise monotonic modes. It is still parsed and recorded
       as `baseline_r` for provenance, and marked on the plot, but never used.
    2. Residue distances are reported at the CATALYTIC residues. The distances
       the app writes into TRAJ_FRAME are at the residue numbers compiled into
       NMAController.TRAJ_FRAME_RESIDUE_PAIRS, which for 1CQW are author
       numbers that are NOT the catalytic triad (1CQW chain A is numbered
       15-309, an offset from canonical DhaA numbering). This tool detects the
       offset by locating the ASP/GLU/HIS triad and reconstructs the distances
       at the real catalytic residues from the structure and the mode vectors.
       The reconstruction is VALIDATED against the distances the app already
       logged before any reconstructed value is reported (see --help).

PRODUCING A USABLE LOG: THE TAPS MUST BE ENABLED
    The RANK_DUMP and TRAJ_FRAME lines this tool parses come from instrumentation
    in NMAController that is OFF by default. Start the application with

        -Dnma.benchmark.taps=true

    or, for a packaged build, append -J-Dnma.benchmark.taps=true to default_options
    in Contents/Resources/caver_analyst/etc/caver_analyst.conf. For an IDE run, add
    it to run.args.extra in nbproject/project.properties. The flag is read once at
    class load, so it must be set before launch; it cannot be toggled in a running
    session.

    Every session states the tap state once, whether on or off. Check it first:

        grep BENCHMARK_TAPS <session log>

    "BENCHMARK_TAPS disabled" means the run produced no data and must be repeated
    with the flag set. Without it this tool will report that no trajectory blocks
    were found.

    The mode markers that attribute TRAJ_FRAME blocks to modes come from the
    cz.caver.nma logger, so log.cz.caver.nma must not be OFF, and the log must be
    the caversoft session log (CAVER_HOME/log/log_<stamp>.txt), not NetBeans
    messages.log, which does not carry them.

DEPENDENCIES
    Python 3.6+, numpy, matplotlib.  Everything else is the standard library.
    Install:  python3 -m pip install --user numpy matplotlib

INVOCATION
    # 1. run the app with the taps on:  -Dnma.benchmark.taps=true
    # 2. load the workspace, rank once, compute the trajectories, then:
    python3 NMA/test/benchmark/tunnel_gating_benchmark.py \
        --log ~/nmanalyst/log/log_2026-07-31-15-22-38.txt \
        --out NMA/test/benchmark/out

    Structure inputs default to files already tracked in this repo, so only the
    session log has to be supplied.

RERUNNING THE COMPARISON
    The metrics file has a fixed, stable column set. To compare a modified
    ranking against this baseline: rerun the app, run this tool against the new
    session log with a different --out, and diff the two metrics files:

        diff old/benchmark_metrics.csv new/benchmark_metrics.csv

    Columns never change position or name, so the diff is readable. `score`,
    `trend`, `direction` and `sign_match` are the ones that move when the
    ranking changes; `swing`, `directional_fraction` and the distance ranges
    describe the trajectory and should NOT move unless the trajectory compute
    changed.

This tool reads logs and structure files. It never writes into the application,
and it is not compiled into or shipped with it: NMA/src becomes the module JAR
and NMA/release becomes the cluster, while NMA/test is neither.
"""

import argparse
import csv
import json
import math
import os
import re
import sys
from collections import OrderedDict

import numpy as np
import matplotlib
matplotlib.use("Agg")            # never open a window; we only save files
import matplotlib.pyplot as plt

SCHEMA_VERSION = 1

# Catalytic triad of haloalkane dehalogenase DhaA, in CANONICAL numbering.
# The residue numbers actually present in a given PDB are found by offset
# detection against these, so a re-numbered deposition still resolves.
CANONICAL_TRIAD = {"nucleophile": 106, "acid": 130, "base": 272}
CANONICAL_TYPES = {"nucleophile": "ASP", "acid": "GLU", "base": "HIS"}
# Pairs measured, mirroring the pairing the app itself uses (both against the base).
CANONICAL_PAIRS = [(106, 272), (130, 272)]

# Displacement amplification in ModeTrajectory.displaceAtomByVecWithOriginalPositions:
#   newPos = (basePos * 0.1f + displacement) / 0.1f  ==  basePos + 10 * displacement
# Verified against the app's own JUMP_DIAG7 line and against logged distance slopes.
DISPLACEMENT_FACTOR = 10.0

# ModeTrajectory.rebuildSCKabsch alignment window: 1 + 2*span C-alphas, mass weighted.
KABSCH_SPAN = 2
DEFAULT_RESIDUE_MASS = 110.0

# NMA.rawModeToVibrational scaling constants.
TEMPERATURE_K = 300.0
UNITS_KB = 1.3806513e-23 * 6.0221367e23 / 1.0e3

THREE_TO_NAME = {
    "ALA": "alanine", "ARG": "arginine", "ASN": "asparagine", "ASP": "aspartic_acid",
    "CYS": "cysteine", "GLU": "glutamic_acid", "GLN": "glutamine", "GLY": "glycine",
    "HIS": "histidine", "ILE": "isoleucine", "LEU": "leucine", "LYS": "lysine",
    "MET": "methionine", "PHE": "phenylalanine", "PRO": "proline", "SER": "serine",
    "THR": "threonine", "TRP": "tryptophan", "TYR": "tyrosine", "VAL": "valine",
}

RX_SESSION = re.compile(r"^Log session:\s")
RX_WSLOAD = re.compile(r"Extracting workspace archive")
RX_RANKHDR = re.compile(r"RANK_DUMP header \|(.*)$")
RX_RANKROW = re.compile(r"RANK_DUMP rank=(\d+) mode=(\d+) score=(\S+)")
RX_MARK = re.compile(r"trajectory mode/sign order = \[([^\]]*)\]")
RX_SINGLE = re.compile(r"Computing trajectory for single mode: Mode#(\d+)")
RX_FRAME = re.compile(r"TRAJ_FRAME (.*)$")
RX_DIAG3 = re.compile(
    r"JUMP_DIAG3\] compSphereVecLocal: midTunnelSnapshotId=(\d+) "
    r"reads ref sphere\[0\]=\(([^)]*)\) name='([^']*)'")


class Fail(Exception):
    """Raised when the integrity gate cannot be satisfied."""


# --------------------------------------------------------------------------
# session slicing and log parsing
# --------------------------------------------------------------------------

def slice_last_session(lines):
    """Return (sliced_lines, description). The caversoft FileLog opens a new
    timestamped file per launch, so a file normally holds one launch; this
    still slices on the last launch banner or workspace load, whichever is
    later, so a re-loaded workspace inside one launch is handled too."""
    marks = [(i, "launch banner") for i, s in enumerate(lines) if RX_SESSION.search(s)]
    marks += [(i, "workspace load") for i, s in enumerate(lines) if RX_WSLOAD.search(s)]
    marks.sort()
    if not marks:
        return lines, "no boundary marker found; using whole file"
    idx, kind = marks[-1]
    return lines[idx:], "line %d [%s] of %d markers" % (idx + 1, kind, len(marks))


def parse_ranking(lines):
    headers = [m.group(1) for s in lines for m in [RX_RANKHDR.search(s)] if m]
    if len(headers) != 1:
        raise Fail("expected exactly 1 RANK_DUMP header in the session, found %d. "
                   "Rank once per session, or the scores cannot be attributed."
                   % len(headers))
    header = {}
    for part in headers[0].split("|"):
        if "=" in part:
            key, value = part.strip().split("=", 1)
            header[key.strip()] = value.strip()
    ranks = {}
    for s in lines:
        m = RX_RANKROW.search(s)
        if m:
            ranks[int(m.group(2))] = (int(m.group(1)), float(m.group(3)))
    if not ranks:
        raise Fail("RANK_DUMP header present but no RANK_DUMP rank= rows parsed.")
    return header, ranks


def parse_blocks(lines):
    """Segment the log into one block per computed trajectory.

    TRAJ_FRAME lines carry no mode field, so each block is opened by the
    ModeTrajectory marker line and closed by the next one."""
    marks = [(i, m.group(1).strip()) for i, s in enumerate(lines)
             for m in [RX_MARK.search(s)] if m]
    singles = [(i, int(m.group(1))) for i, s in enumerate(lines)
               for m in [RX_SINGLE.search(s)] if m]
    blocks = []
    for n, (start, spec) in enumerate(marks):
        end = marks[n + 1][0] if n + 1 < len(marks) else len(lines)
        segment = lines[start:end]
        frames, dropped = OrderedDict(), 0
        for s in segment:
            m = RX_FRAME.search(s)
            if not m:
                continue
            row = dict(tok.split("=", 1) for tok in m.group(1).split() if "=" in tok)
            if row.get("bottleneckFallback") == "1":
                dropped += 1
                continue
            # Mirrored frames repeat a coefficient; they are byte-copies of
            # their source frame, so the first occurrence wins.
            frames.setdefault(round(float(row["coeff"]), 4), row)
        refs = sorted({(m.group(1), m.group(3), m.group(2))
                       for s in segment for m in [RX_DIAG3.search(s)] if m})
        modes = [int(tok.strip().lstrip("-")) for tok in spec.split(",") if tok.strip()]
        cross = [mode for i, mode in singles if start - 12 <= i <= start + 12]
        blocks.append({
            "spec": spec, "modes": modes, "cross": cross, "frames": frames,
            "dropped": dropped, "refs": refs,
        })
    if not blocks:
        raise Fail("no trajectory blocks found. Check in this order: (1) was the "
                   "app started with -Dnma.benchmark.taps=true? grep BENCHMARK_TAPS "
                   "in the log to see the state it reported; (2) the mode markers "
                   "live on the cz.caver.nma logger, so keep log.cz.caver.nma=ALL; "
                   "(3) use the caversoft session log (CAVER_HOME/log/log_<stamp>.txt) "
                   "rather than NetBeans messages.log, which lacks the markers.")
    return blocks


def gate_block(block):
    """Integrity gate for one trajectory: crystal reference, single amplitude."""
    problems = []
    mid = {r[0] for r in block["refs"]}
    names = {r[1] for r in block["refs"]}
    spheres = {r[2] for r in block["refs"]}
    if not block["refs"]:
        problems.append("no JUMP_DIAG3 reference lines")
    else:
        if names != {"1cqw.pdb"}:
            problems.append("reference is not the crystal snapshot: %s" % sorted(names))
        if len(mid) != 1:
            problems.append("mixed mid snapshot ids: %s" % sorted(mid))
        if len(spheres) != 1:
            problems.append("reference sphere[0] differs between frames")
    coeffs = sorted(block["frames"])
    if not coeffs:
        problems.append("no surviving TRAJ_FRAME rows")
    if len(block["modes"]) != 1:
        problems.append("combined trajectory (%s); this tool scores single modes"
                        % block["spec"])
    if block["cross"] and block["modes"] and block["cross"][0] != block["modes"][0]:
        problems.append("marker disagreement: %s vs Mode#%s"
                        % (block["spec"], block["cross"][0]))
    amplitude = max(abs(c) for c in coeffs) if coeffs else None
    return amplitude, mid, names, spheres, problems


# --------------------------------------------------------------------------
# structure reconstruction for the catalytic-residue distances
# --------------------------------------------------------------------------

class Structure(object):
    """Reference coordinates, mode vectors and the machinery to displace them.

    Mirrors NMA.rawModeToVibrational (thermal, mass-weighted scaling),
    ModeTrajectory.displaceAtomByVecWithOriginalPositions (linear displacement
    with the x10 factor) and ModeTrajectory.rebuildSCKabsch (per-residue
    mass-weighted Kabsch fit over a C-alpha window) closely enough to be
    validated against the app's own logged distances; validate() enforces that.
    """

    def __init__(self, pdb_path, dat_path, residues_dir):
        self.res_name, self.atoms = {}, {}
        for line in open(pdb_path):
            if not line.startswith("ATOM") or line[21] != "A" or line[16] not in " A":
                continue
            num = int(line[22:26])
            self.res_name[num] = line[17:20].strip()
            self.atoms.setdefault(num, {})[line[12:16].strip()] = np.array([
                float(line[30:38]), float(line[38:46]), float(line[46:54])])

        rows = open(dat_path).read().splitlines()
        self.eigenvalues = np.array([float(x) for x in rows[4].split()])
        self.res_order = [int(re.match(r"[A-Za-z]\.[A-Za-z]{3}(-?\d+)", tok).group(1))
                          for tok in rows[5].split()]
        self.index_of = {num: i for i, num in enumerate(self.res_order)}
        self.vectors = np.array([[float(x) for x in row.split()] for row in rows[6:]])

        masses = {}
        for name in os.listdir(residues_dir):
            for line in open(os.path.join(residues_dir, name)):
                if line.startswith("mass"):
                    masses[name] = float(re.sub(r"[^0-9.]", "", line))
                    break
        self.mass = np.array([
            masses.get(THREE_TO_NAME.get(self.res_name[n], ""), DEFAULT_RESIDUE_MASS)
            for n in self.res_order])
        self.ca_ref = np.array([self.atoms[n]["CA"] for n in self.res_order])

    def detect_offset(self):
        """Offset between canonical DhaA numbering and this file's numbering."""
        hits = []
        for k in range(-60, 61):
            if all(self.res_name.get(CANONICAL_TRIAD[role] + k) == CANONICAL_TYPES[role]
                   for role in CANONICAL_TRIAD):
                hits.append(k)
        if len(hits) != 1:
            raise Fail("catalytic triad offset is ambiguous (candidates %s); the "
                       "structure may not be DhaA." % hits)
        return hits[0]

    def _vib(self, number):
        """Displacement per unit coefficient for every C-alpha, mode `number`
        (0-based, i.e. chart Mode#N has number N-1)."""
        lam = math.sqrt(abs(self.eigenvalues[number])) / (2 * math.pi)
        ampl = math.sqrt(2.0 * TEMPERATURE_K * UNITS_KB) / (2 * math.pi * lam)
        vec = self.vectors[:, number].reshape(-1, 3) * ampl
        return DISPLACEMENT_FACTOR * vec / np.sqrt(self.mass)[:, None]

    @staticmethod
    def _kabsch(src, dst, weights):
        weights = weights / weights.sum()
        c_src = (weights[:, None] * src).sum(0)
        c_dst = (weights[:, None] * dst).sum(0)
        cov = (src - c_src).T @ (weights[:, None] * (dst - c_dst))
        u, _, vt = np.linalg.svd(cov)
        sign = np.sign(np.linalg.det(vt.T @ u.T))
        return vt.T @ np.diag([1.0, 1.0, sign]) @ u.T, c_src, c_dst

    def distance(self, number, coeff, pair, atom):
        """Distance between `pair` at coefficient `coeff` for mode `number`.
        atom is 'CA' (displaced directly) or 'CB' (carried by the Kabsch fit)."""
        ca_disp = self.ca_ref + coeff * self._vib(number)
        points = []
        for num in pair:
            i = self.index_of[num]
            if atom == "CA":
                points.append(ca_disp[i])
                continue
            lo = max(0, i - KABSCH_SPAN)
            hi = min(len(self.res_order) - 1, i + KABSCH_SPAN)
            rot, c_src, c_dst = self._kabsch(
                self.ca_ref[lo:hi + 1], ca_disp[lo:hi + 1], self.mass[lo:hi + 1])
            src = self.atoms[num].get("CB", self.atoms[num]["CA"])
            points.append(rot @ (src - c_src) + c_dst)
        return float(np.linalg.norm(points[0] - points[1]))

    def validate(self, blocks, logged_pairs):
        """Compare the reconstruction against the distances the app logged.
        Returns worst absolute error per atom type."""
        worst = {"CA": 0.0, "CB": 0.0}
        for block in blocks:
            if len(block["modes"]) != 1:
                continue
            number = block["modes"][0] - 1
            for coeff, row in block["frames"].items():
                if coeff == 0.0:
                    continue
                for (a, b) in logged_pairs:
                    for atom, key in (("CA", "d%d_%d" % (a, b)),
                                      ("CB", "cb%d_%d" % (a, b))):
                        if key not in row:
                            continue
                        err = abs(self.distance(number, coeff, (a, b), atom)
                                  - float(row[key]))
                        worst[atom] = max(worst[atom], err)
        return worst


# --------------------------------------------------------------------------
# metrics
# --------------------------------------------------------------------------

def classify(radii):
    """Trend over the signed-coefficient series, baseline already removed."""
    rising = all(radii[i] < radii[i + 1] for i in range(len(radii) - 1))
    falling = all(radii[i] > radii[i + 1] for i in range(len(radii) - 1))
    swing = max(radii) - min(radii)
    ends = radii[-1] - radii[0]
    if rising:
        return "MONOTONIC", "opens as coeff rises", swing, ends
    if falling:
        return "MONOTONIC", "closes as coeff rises", swing, ends
    if swing > 0 and abs(ends) <= 0.25 * swing:
        return "SYMMETRIC", "no net direction (breathing)", swing, ends
    return "IRREGULAR", "net wider at +coeff" if ends > 0 else "net narrower at +coeff", \
        swing, ends


def build_metrics(block, ranks, structure, pairs):
    mode = block["modes"][0]
    frames = block["frames"]
    baseline = frames.get(0.0)
    coeffs = [c for c in sorted(frames) if c != 0.0]      # correction 1
    radii = [float(frames[c]["bottleneckR"]) for c in coeffs]
    trend, direction, swing, ends = classify(radii)
    rank, score = ranks.get(mode, (None, None))
    frac = abs(ends) / swing if swing else 0.0
    match = None if score is None or swing == 0 else ((score > 0) == (ends > 0))
    spheres = [frames[c]["bottleneckIdx"] for c in coeffs]
    path, seen = [], None
    for s in spheres:
        if s != seen:
            path.append(s)
            seen = s

    distances = OrderedDict()
    if structure is not None:
        for n, pair in enumerate(pairs, start=1):
            for atom in ("CA", "CB"):
                series = [structure.distance(mode - 1, c, pair, atom) for c in coeffs]
                distances["pair%d_%s" % (n, atom)] = {
                    "pair": "%d-%d" % pair,
                    "range": max(series) - min(series),
                    "first": series[0], "last": series[-1], "series": series,
                }
    return {
        "mode": mode, "rank": rank, "score": score, "trend": trend,
        "direction": direction, "swing": swing, "directional_fraction": frac,
        "sign_match": match, "ends": ends,
        "baseline_r": float(baseline["bottleneckR"]) if baseline else None,
        "frames_analysed": len(coeffs), "frames_dropped": block["dropped"],
        "bottleneck_spheres": ">".join(path),
        "coeffs": coeffs, "radii": radii, "distances": distances,
    }


CSV_COLUMNS = [
    "mode", "rank", "score", "trend", "direction", "swing",
    "directional_fraction", "sign_match", "baseline_r",
    "frames_analysed", "frames_dropped", "bottleneck_spheres",
    "pair1", "pair1_ca_range", "pair1_cb_range",
    "pair2", "pair2_ca_range", "pair2_cb_range",
]


def csv_row(m):
    def dist(key, field):
        entry = m["distances"].get(key)
        return "" if entry is None else entry[field]
    return {
        "mode": m["mode"], "rank": m["rank"],
        "score": "" if m["score"] is None else "%.6e" % m["score"],
        "trend": m["trend"], "direction": m["direction"],
        "swing": "%.4f" % m["swing"],
        "directional_fraction": "%.3f" % m["directional_fraction"],
        "sign_match": "" if m["sign_match"] is None else str(m["sign_match"]).lower(),
        "baseline_r": "" if m["baseline_r"] is None else "%.4f" % m["baseline_r"],
        "frames_analysed": m["frames_analysed"], "frames_dropped": m["frames_dropped"],
        "bottleneck_spheres": m["bottleneck_spheres"],
        "pair1": dist("pair1_CA", "pair"),
        "pair1_ca_range": "" if not m["distances"] else "%.3f" % dist("pair1_CA", "range"),
        "pair1_cb_range": "" if not m["distances"] else "%.3f" % dist("pair1_CB", "range"),
        "pair2": dist("pair2_CA", "pair"),
        "pair2_ca_range": "" if not m["distances"] else "%.3f" % dist("pair2_CA", "range"),
        "pair2_cb_range": "" if not m["distances"] else "%.3f" % dist("pair2_CB", "range"),
    }


# --------------------------------------------------------------------------
# plots
# --------------------------------------------------------------------------

def plot_bottleneck(metrics, out_dir):
    fig, ax = plt.subplots(figsize=(8.5, 5.5))
    for m in metrics:
        ax.plot(m["coeffs"], m["radii"], marker="o", linewidth=1.6,
                label="Mode#%d  (%s, %s)" % (m["mode"], m["trend"].lower(),
                                             "match" if m["sign_match"] else "no match"))
    baselines = {round(m["baseline_r"], 4) for m in metrics if m["baseline_r"]}
    for value in baselines:
        ax.axhline(value, color="0.45", linestyle="--", linewidth=1.0)
        ax.annotate("excluded baseline r=%.4f (CAVER reference, mode-independent)" % value,
                    xy=(0.01, value), xycoords=("axes fraction", "data"),
                    fontsize=8, color="0.30", va="bottom")
    ax.axvline(0.0, color="0.75", linewidth=1.0, zorder=0)
    ax.set_xlabel("signed mode coefficient")
    ax.set_ylabel("bottleneck radius  (A)")
    ax.set_title("Tunnel bottleneck vs mode coefficient (coefficient-0 frame excluded)")
    ax.grid(alpha=0.3)
    ax.legend(fontsize=8)
    fig.tight_layout()
    path = os.path.join(out_dir, "bottleneck_vs_coeff.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    return path


def plot_directional_fraction(metrics, out_dir):
    fig, ax = plt.subplots(figsize=(7.0, 4.6))
    ordered = sorted(metrics, key=lambda m: m["directional_fraction"])
    labels = ["Mode#%d" % m["mode"] for m in ordered]
    values = [m["directional_fraction"] for m in ordered]
    colors = ["#2c7fb8" if m["sign_match"] else "#d95f02" for m in ordered]
    ax.bar(labels, values, color=colors)
    for i, m in enumerate(ordered):
        ax.text(i, m["directional_fraction"] + 0.02, m["trend"][:4].lower(),
                ha="center", fontsize=8, color="0.25")
    ax.axhline(0.5, color="0.6", linestyle=":", linewidth=1.0)
    ax.set_ylim(0, 1.15)
    ax.set_ylabel("directional fraction  |r(+max)-r(-max)| / swing")
    ax.set_title("Directional vs breathing response\n"
                 "(blue = ranking sign matched, orange = did not)")
    ax.grid(axis="y", alpha=0.3)
    fig.tight_layout()
    path = os.path.join(out_dir, "directional_fraction.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    return path


# --------------------------------------------------------------------------

def main():
    here = os.path.dirname(os.path.abspath(__file__))
    root = os.path.abspath(os.path.join(here, "..", "..", ".."))
    ap = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--log", required=True,
                    help="caversoft session log (CAVER_HOME/log/log_<stamp>.txt)")
    ap.add_argument("--out", default=os.path.join(here, "out"),
                    help="output directory for metrics and plots")
    ap.add_argument("--pdb", default=os.path.join(
        root, "loader/test/unit/src/com/caversoft/loader/testdata/1cqw.pdb"))
    ap.add_argument("--nma-dat", default=os.path.join(root, "NMA/test/1cqw_nma.dat"))
    ap.add_argument("--residues-dir", default=os.path.join(
        root, "cz.caver.nma/Data/residues"))
    ap.add_argument("--tolerance", type=float, default=0.05,
                    help="max acceptable reconstruction error, A (default 0.05)")
    args = ap.parse_args()

    os.makedirs(args.out, exist_ok=True)
    lines = open(args.log, encoding="utf-8", errors="replace").read().splitlines()
    sliced, how = slice_last_session(lines)

    print("=" * 78)
    print("STEP 0  INTEGRITY GATE")
    print("=" * 78)
    print("log            : %s" % args.log)
    print("lines          : %d total, %d in slice" % (len(lines), len(sliced)))
    print("session slice  : %s" % how)

    try:
        header, ranks = parse_ranking(sliced)
        blocks = parse_blocks(sliced)
    except Fail as exc:
        print("\nGATE FAILED: %s" % exc)
        return 2

    print("ranking        : 1 header, %d rows" % len(ranks))
    print("                 tunnel=%s tunnelId=%s tier=%s amplitude=%s"
          % (header.get("tunnel"), header.get("tunnelId"),
             header.get("tier"), header.get("amplitude")))
    print("                 tunnelInitSnapshotId=%s structInitSnapshotId=%s"
          % (header.get("tunnelInitSnapshotId"), header.get("structInitSnapshotId")))

    rank_amp = float(header.get("amplitude", "nan"))
    print("\n%-8s %-7s %-8s %-10s %-11s %-7s %s"
          % ("mode", "frames", "dropped", "midSnapId", "refName", "ampl", "verdict"))
    accepted, amplitudes = [], set()
    for block in blocks:
        amplitude, mid, names, _spheres, problems = gate_block(block)
        if amplitude is not None and not math.isnan(rank_amp) \
                and abs(amplitude - rank_amp) > 1e-6:
            problems.append("amplitude %.4f differs from the ranking's %.4f"
                            % (amplitude, rank_amp))
        print("%-8s %-7d %-8d %-10s %-11s %-7s %s"
              % (block["spec"], len(block["frames"]), block["dropped"],
                 ",".join(sorted(mid)) or "-",
                 ",".join(sorted(names))[:11] or "-",
                 "%.1f" % amplitude if amplitude else "-",
                 "INCLUDE" if not problems else "EXCLUDE: " + "; ".join(problems)))
        if not problems:
            accepted.append(block)
            amplitudes.add(round(amplitude, 6))
    if not accepted:
        print("\nGATE FAILED: no trajectory survived the integrity gate.")
        return 2
    if len(amplitudes) != 1:
        print("\nGATE FAILED: analysed modes span amplitudes %s; swings are not "
              "on a comparable scale." % sorted(amplitudes))
        return 2
    print("\nall accepted modes share amplitude %.1f and the crystal reference."
          % list(amplitudes)[0])

    # --- correction 2: catalytic residues -------------------------------
    structure, pairs, offset = None, [], None
    logged_pairs = sorted({
        (int(a), int(b))
        for block in accepted for row in block["frames"].values()
        for key in row
        for m in [re.match(r"^d(\d+)_(\d+)$", key)] if m
        for a, b in [m.groups()]})
    try:
        structure = Structure(args.pdb, args.nma_dat, args.residues_dir)
        offset = structure.detect_offset()
        pairs = [(a + offset, b + offset) for a, b in CANONICAL_PAIRS]
        worst = structure.validate(accepted, logged_pairs)
        print("\ncatalytic-residue reconstruction")
        print("  numbering offset detected      : %+d  (canonical %s -> file %s)"
              % (offset, CANONICAL_PAIRS, pairs))
        print("  validated against logged pairs : CA %.4f A, CB %.4f A worst error"
              % (worst["CA"], worst["CB"]))
        if max(worst.values()) > args.tolerance:
            print("  VERDICT: outside --tolerance %.3f A; catalytic distances suppressed."
                  % args.tolerance)
            structure = None
        else:
            print("  VERDICT: within tolerance; catalytic distances reported.")
    except (Fail, IOError, OSError, KeyError) as exc:
        print("\ncatalytic-residue reconstruction unavailable (%s); "
              "distance columns will be blank." % exc)
        structure = None

    metrics = [build_metrics(b, ranks, structure, pairs) for b in accepted]
    metrics.sort(key=lambda m: (m["rank"] is None, m["rank"]))

    # --- report ----------------------------------------------------------
    print("\n" + "=" * 78)
    print("PER-MODE RESULT  (coefficient-0 baseline excluded from every figure)")
    print("=" * 78)
    print("%-6s %-5s %-13s %-11s %-26s %-8s %-8s %s"
          % ("mode", "rank", "score", "trend", "direction", "swing", "dirfrac", "match"))
    for m in metrics:
        print("%-6d %-5s %+13.6e %-11s %-26s %-8.4f %-8.2f %s"
              % (m["mode"], m["rank"], m["score"], m["trend"], m["direction"],
                 m["swing"], m["directional_fraction"],
                 "YES" if m["sign_match"] else "NO"))
        print("       spheres %-14s baseline(excluded) %.4f   frames %d kept / %d dropped"
              % (m["bottleneck_spheres"], m["baseline_r"] or float("nan"),
                 m["frames_analysed"], m["frames_dropped"]))
        for key, entry in m["distances"].items():
            print("       %-9s %-8s range %.3f A   %8.3f -> %8.3f"
                  % (key, entry["pair"], entry["range"], entry["first"], entry["last"]))

    matched = [m for m in metrics if m["sign_match"] is not None]
    hits = sum(1 for m in matched if m["sign_match"])
    print("\nHEADLINE: the sign of the ranking score predicts the direction of "
          "bottleneck change in %d of %d modes." % (hits, len(matched)))

    # --- outputs ---------------------------------------------------------
    csv_path = os.path.join(args.out, "benchmark_metrics.csv")
    with open(csv_path, "w", newline="") as fh:
        writer = csv.DictWriter(fh, fieldnames=CSV_COLUMNS)
        writer.writeheader()
        for m in metrics:
            writer.writerow(csv_row(m))

    json_path = os.path.join(args.out, "benchmark_metrics.json")
    with open(json_path, "w") as fh:
        json.dump({
            "schema_version": SCHEMA_VERSION,
            "log": os.path.abspath(args.log),
            "ranking_header": header,
            "baseline_excluded": True,
            "catalytic_offset": offset,
            "catalytic_pairs": ["%d-%d" % p for p in pairs],
            "sign_match_hits": hits, "sign_match_total": len(matched),
            "modes": metrics,
        }, fh, indent=2)

    p1 = plot_bottleneck(metrics, args.out)
    p2 = plot_directional_fraction(metrics, args.out)
    print("\nwrote %s\n      %s\n      %s\n      %s"
          % (csv_path, json_path, p1, p2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
