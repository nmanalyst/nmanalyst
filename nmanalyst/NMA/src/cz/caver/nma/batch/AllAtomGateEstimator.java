package cz.caver.nma.batch;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NetworkNodes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * The all-atom gate estimator, in-app.
 *
 * <p>Computes, for one sign combination's frames, the gate radius against EVERY
 * non-solvent amino-acid atom rather than against the tunnel's lining selection,
 * and picks the peak among frames that are gate-clean and inside the harmonic
 * window. This is the quantity {@code NMA/test/validation/rederive.py} computes
 * offline and that the seven-run re-derivation and the 32-combination scan were
 * published from; it is now computed in the application.</p>
 *
 * <h2>WHY ALL-ATOM AND NOT THE LINING POOL</h2>
 *
 * The application's own pool is the tunnel's LINING selection, a visibility
 * search frozen on the reference conformation. Radius is a MINIMUM over the
 * pool, so a larger pool can only lower it:
 *
 * <pre>    all-atom &lt;= lining, always.</pre>
 *
 * The gap is exactly the atoms the reference visibility search never admitted,
 * even though deformation carried them into the channel. GLN186:CB on the
 * negative branch of Runs 2 and A is the documented case, worth up to 2.58 A
 * there. The all-atom value is the physically correct one; the lining value
 * over-reports at those frames. The direction relation is a superset consequence
 * and holds unconditionally, which makes it a usable regression assertion.
 *
 * <h2>compSphereVecLocal IS NOT MODIFIED, AND CANNOT BE</h2>
 *
 * The geometry is entirely {@code NMAController.compSphereVecLocal}. That method
 * is called here in PARALLEL with an all-atom pool; not one line of it changes.
 * It can be reused unchanged because its pool is a pure input: {@code displMap}
 * is built only from the two argument maps, and nothing inside it references
 * LiningResidues, a visibility search, or any tunnel-membership test. Feeding it
 * all non-solvent atoms therefore makes it an all-atom estimator with no
 * algorithm change at all.
 *
 * <p>The {@code recordSphereMaps = false} overload is used, so none of
 * {@code sphereDispMap}, {@code sphereAtomMap},
 * {@code sphereSignedClearanceMap} or {@code sphereResidueMapByStruct} is
 * written and this call cannot disturb the lining path running around it. The
 * golden CNMV {@code .dat} is computed through that same method, so a change
 * inside it would move every published chart value.</p>
 *
 * <h2>THE CONSEQUENCE OF recordSphereMaps = false, AND WHY THE ARGMIN IS REDONE HERE</h2>
 *
 * {@code compSphereVecLocal} DOES identify the constraining atom internally --
 * {@code atomSel.get(0)} -- but it publishes it only through
 * {@code sphereAtomMap}, which the {@code false} overload deliberately does not
 * write. Its return type is {@code ArrayList<Vector4f>}: centres and radii, no
 * atoms. So the atom is not obtainable without either turning the shared-map
 * writes back on or changing the method, and both are forbidden.
 *
 * <p>Instead {@link #constrainingAtom} redoes the one-line argmin here, over the
 * same pool, against the centre {@code compSphereVecLocal} just returned. That
 * is the same quantity by the same definition, computed from that method's own
 * output, and it costs one extra pass over the pool for ONE sphere per frame.
 * The RADIUS is always taken from {@code compSphereVecLocal}'s return value and
 * never from this pass, so the number the application reports stays the
 * application's; this pass only names the atom responsible for it.</p>
 *
 * @author pierreb
 */
public final class AllAtomGateEstimator {

    /**
     * The range of Calpha displacement RMSD the gate scan reads, Angstrom: a
     * frame can be selected as a peak only when its RMSD from the reference is
     * at most this. Matches {@code rederive.RMSD_WINDOW}. It is a fixed reading
     * range, not a limit of the harmonic approximation: nothing here measures
     * where the linear normal-mode model stops describing the motion. Frames
     * beyond it are computed but never selected as a peak.
     */
    public static final double RMSD_WINDOW = 1.5;

    private AllAtomGateEstimator() {
    }

    // ------------------------------------------------------------- the result

    /**
     * One combination's outcome. Every value field is a reference type: when no
     * frame is both gate-clean and in-window, ALL SIX are null together, which is
     * a real state (two of 4TPO's thirty-two combinations) and not a failure.
     */
    public static final class Result {

        public final Double peakCoeff;
        public final Double gateRadius;
        public final Double openingPct;
        public final String constraintAtom;
        public final Boolean inLining;
        public final Boolean windowEdge;
        public final boolean cleanInWindow;

        private Result(Double peakCoeff, Double gateRadius, Double openingPct,
                String constraintAtom, Boolean inLining, Boolean windowEdge) {
            this.peakCoeff = peakCoeff;
            this.gateRadius = gateRadius;
            this.openingPct = openingPct;
            this.constraintAtom = constraintAtom;
            this.inLining = inLining;
            this.windowEdge = windowEdge;
            this.cleanInWindow = peakCoeff != null;
        }

        static Result none() {
            return new Result(null, null, null, null, null, null);
        }

        static Result peak(double coeff, double radius, double openingPct,
                String atom, boolean inLining, boolean windowEdge) {
            return new Result(coeff, radius, openingPct, atom, inLining, windowEdge);
        }
    }

    /** One frame's measurement, kept so the regression harness can see every frame. */
    public static final class FrameValue {

        public final int frameIndex;
        public final double coeff;
        public final double rmsdCA;
        public final boolean inWindow;
        /** The radius {@code compSphereVecLocal} returned at the gate. Zero means closed. */
        public final double gateRadius;
        /** The argmin atom, formatted as {@code HIS176:CB}, or null when none. */
        public final String constraintAtom;
        /** The argmin atom itself, for the lining-membership test. */
        public final Atom constraintAtomObject;

        FrameValue(int frameIndex, double coeff, double rmsdCA, boolean inWindow,
                double gateRadius, String constraintAtom, Atom constraintAtomObject) {
            this.frameIndex = frameIndex;
            this.coeff = coeff;
            this.rmsdCA = rmsdCA;
            this.inWindow = inWindow;
            this.gateRadius = gateRadius;
            this.constraintAtom = constraintAtom;
            this.constraintAtomObject = constraintAtomObject;
        }
    }

    // ------------------------------------------------------------ the pool

    /**
     * Reference positions for EVERY non-solvent amino-acid atom at the matching
     * alternate location.
     *
     * <p>The three filters are exactly {@code tunnelInitialSelection}'s, with the
     * {@code LiningResidues} source replaced by {@code getAminoAcidResidues()}.
     * That method already contains this identical loop in its margin-expansion
     * branch, which is where the shape is taken from -- so the two pools differ
     * in their residue source and in nothing else.</p>
     *
     * <p>MEASURED on 4TPO: 407 residues, 3173 atoms, against 38 residues and 318
     * atoms for the lining selection.</p>
     *
     * @param structure the structure
     * @param referenceSnapshotId the reference structure snapshot to read positions at
     * @param controller for the alt-loc preference test, which is its rule
     * @return atom to reference position; never null, possibly empty
     */
    public static Map<Atom, Vector3f> buildAllAtomReference(Structure structure,
            int referenceSnapshotId, NMAController controller) {
        Map<Atom, Vector3f> out = new HashMap<>();
        if (structure == null || controller == null) {
            return out;
        }
        for (Residue r : structure.getAminoAcidResidues()) {
            // a wall is a polymer residue with a CA, of any chain (NetworkNodes): a substrate or a residue without its
            // CA is none
            if (r.isSolvent() || !NetworkNodes.isPolymerResidueWithCa(r)) {
                continue;
            }
            for (Atom a : r.getAtoms()) {
                if (controller.getAtomIsAlternateLocationMatching(a)) {
                    Vector3f pos = a.getPosition(referenceSnapshotId);
                    if (pos != null) {
                        out.put(a, pos);
                    }
                }
            }
        }
        return out;
    }

    // -------------------------------------------------------- the estimator

    /**
     * Measures one combination and picks its peak.
     *
     * @param controller the controller, for {@code compSphereVecLocal} only
     * @param tunnel the tunnel whose spheres are re-fitted
     * @param referenceAllAtom reference positions, from {@link #buildAllAtomReference}
     * @param framesByIndex deformed positions per FORWARD frame, keys 1..N, as
     * {@code ModeTrajectory.getCurrSnapMapBySnapId()} produces them
     * @param coeffByFrameIndex the applied coefficient per frame, keys 1..N,
     * aligned with {@code framesByIndex} by construction
     * @param gateSphereIndex index of the gate within the reference sphere list
     * @param refBaseR the zero-displacement gate radius; the opening denominator
     * @param liningResidues the tunnel's lining residue set, for the in-lining flag
     * @param perFrameOut if non-null, every frame's measurement is appended here
     * @return the combination's peak, or {@link Result#none()} when no frame is
     * both gate-clean and in-window
     */
    public static Result estimate(NMAController controller, Tunnel tunnel,
            Map<Atom, Vector3f> referenceAllAtom,
            Map<Integer, Map<Atom, Vector3f>> framesByIndex,
            Map<Integer, Double> coeffByFrameIndex,
            int gateSphereIndex, double refBaseR,
            Set<Residue> liningResidues,
            List<FrameValue> perFrameOut) {

        Map<Atom, Vector3f> mid = midFrame(framesByIndex, coeffByFrameIndex);
        // the RMSD counts the node C-alphas of the chains the modes were computed for: a frame holds every atom
        List<String> chains = controller == null || tunnel == null || tunnel.getStructure() == null ? null : controller
                .getLatestCompletedNMAResultByStructure(tunnel.getStructure()).map(r -> r.getNMAs().getComputedForChainList()).orElse(null);

        List<FrameValue> values = new ArrayList<>();
        for (Map.Entry<Integer, Map<Atom, Vector3f>> e : framesByIndex.entrySet()) {
            int index = e.getKey();
            Map<Atom, Vector3f> frame = e.getValue();
            Double coeff = coeffByFrameIndex.get(index);
            if (coeff == null || frame == null || frame.isEmpty()) {
                continue;
            }

            double rmsd = rmsdCA(mid, frame, chains);
            boolean inWindow = isInWindow(coeff, rmsd, RMSD_WINDOW);

            // THE PARALLEL CALL. recordSphereMaps = false: no shared-state write.
            ArrayList<Vector4f> spheres = controller.compSphereVecLocal(
                    tunnel, referenceAllAtom, frame, true, false);
            if (spheres == null || gateSphereIndex < 0 || gateSphereIndex >= spheres.size()) {
                continue;
            }
            Vector4f gate = spheres.get(gateSphereIndex);

            // The atom is re-derived from the centre this call just returned; the
            // RADIUS is that call's own number and is never recomputed here.
            Atom who = constrainingAtom(gate, referenceAllAtom, frame);
            values.add(new FrameValue(index, coeff, rmsd, inWindow,
                    gate.getW(), formatAtom(who), who));
        }
        if (perFrameOut != null) {
            perFrameOut.addAll(values);
        }

        PeakSelection selection = selectPeak(values, RMSD_WINDOW, refBaseR);
        if (selection.peak == null) {
            return Result.none();
        }

        FrameValue best = selection.peak;
        boolean inLining = best.constraintAtomObject != null
                && liningResidues != null
                && liningResidues.contains(best.constraintAtomObject.getResidue());

        return Result.peak(best.coeff, best.gateRadius, selection.openingPct,
                best.constraintAtom, inLining, selection.windowEdge);
    }

    // ------------------------------------------------------- the window gate

    /**
     * The window test, in one place so the production path and any re-read at
     * another cutoff cannot drift apart.
     *
     * <p>The zero-coefficient frame is excluded regardless of its RMSD: it is the
     * reference, not a measurement of displacement.</p>
     */
    static boolean isInWindow(double coeff, double rmsdCA, double window) {
        return coeff != 0.0 && !Double.isNaN(rmsdCA) && rmsdCA <= window;
    }

    /** What a window cutoff selects out of one combination's frame series. */
    static final class PeakSelection {

        /** The winning frame, or null when no frame is both gate-clean and in-window. */
        final FrameValue peak;
        /** True when the peak sits at the largest in-window |coefficient|. */
        final boolean windowEdge;
        /** {@code 100 * (gateRadius - refBaseR) / refBaseR}, or NaN when there is no peak. */
        final double openingPct;
        final boolean cleanInWindow;

        private PeakSelection(FrameValue peak, boolean windowEdge, double openingPct) {
            this.peak = peak;
            this.windowEdge = windowEdge;
            this.openingPct = openingPct;
            this.cleanInWindow = peak != null;
        }
    }

    /**
     * Selects one combination's peak at a given harmonic window.
     *
     * <p>EXTRACTED SO THE TWO READERS CANNOT DIVERGE. {@link #estimate} calls this
     * with {@link #RMSD_WINDOW}, and it is the only peak-selection code there is;
     * a sensitivity re-read at another cutoff calls the same method with a
     * different window over the same {@link FrameValue} list. Two implementations
     * of "which frame is the peak" would be two chances for the published number
     * and the sensitivity number to disagree for a reason no reader could see.</p>
     *
     * <p>RECOMPUTES THE WINDOW TEST rather than reading {@code FrameValue.inWindow},
     * because that field was fixed at {@code RMSD_WINDOW} when the frame was
     * measured. At {@code window == RMSD_WINDOW} the recomputation is the same
     * expression over the same doubles, so it is bit-identical to the stored flag.</p>
     *
     * @param values one combination's per-frame measurements; may be empty
     * @param window the Cα-RMSD cutoff in Angstrom
     * @param refBaseR the zero-displacement gate radius; the opening denominator
     */
    static PeakSelection selectPeak(List<FrameValue> values, double window, double refBaseR) {
        if (values == null || values.isEmpty()) {
            return new PeakSelection(null, false, Double.NaN);
        }

        // The window edge is the largest |coeff| that passes the window test, not
        // a literal. The offline script hardcoded 12.50 because that is 4TPO's
        // edge at K = 0.116; deriving it makes the flag mean the same thing on a
        // structure with a different K, and reproduces 12.50 here.
        double maxInWindowAbsCoeff = 0.0;
        for (FrameValue v : values) {
            if (isInWindow(v.coeff, v.rmsdCA, window)) {
                maxInWindowAbsCoeff = Math.max(maxInWindowAbsCoeff, Math.abs(v.coeff));
            }
        }

        // Peak: gate-clean (radius strictly above zero, i.e. an aperture exists)
        // and inside the harmonic window. A closed gate is a real measurement but
        // never a peak.
        FrameValue best = null;
        for (FrameValue v : values) {
            if (!isInWindow(v.coeff, v.rmsdCA, window) || v.gateRadius <= 0.0) {
                continue;
            }
            if (best == null || v.gateRadius > best.gateRadius) {
                best = v;
            }
        }
        if (best == null) {
            return new PeakSelection(null, false, Double.NaN);
        }

        boolean edge = Math.abs(Math.abs(best.coeff) - maxInWindowAbsCoeff) < 1e-9;
        double opening = 100.0 * (best.gateRadius - refBaseR) / refBaseR;
        return new PeakSelection(best, edge, opening);
    }

    // ---------------------------------------------------------------- pieces

    /**
     * The argmin of the signed clearance {@code dist(centre, atom) - vdw} over the
     * pool, which is the atom that sets the radius.
     *
     * <p>Same definition and same pool as the loop inside
     * {@code compSphereVecLocal}: iterate the reference map, skip atoms with no
     * deformed position, subtract the van der Waals radius, keep the smallest.
     * The centre is that method's returned centre, so this is its own geometry
     * being re-read rather than a second opinion.</p>
     */
    static Atom constrainingAtom(Vector4f gateSphere,
            Map<Atom, Vector3f> referenceAllAtom, Map<Atom, Vector3f> frame) {
        Atom who = null;
        double bestClear = Double.POSITIVE_INFINITY;
        for (Atom atom : referenceAllAtom.keySet()) {
            Vector3f pos = frame.get(atom);
            if (pos == null) {
                continue;                       // no displacement; the app skips it too
            }
            double dx = gateSphere.x - pos.x;
            double dy = gateSphere.y - pos.y;
            double dz = gateSphere.z - pos.z;
            double clear = Math.sqrt(dx * dx + dy * dy + dz * dz)
                    - atom.getType().getVDWRadius();
            if (clear < bestClear) {
                bestClear = clear;
                who = atom;
            }
        }
        return who;
    }

    /**
     * {@code HIS176:CB} -- three-letter residue name, sequence number, colon,
     * atom name. NO CHAIN LETTER.
     *
     * <p>{@code Residue.getIdentifier()} is columns 18-20 of the PDB line
     * verbatim (PDBReader assigns it from {@code substring(17, 20).trim()}), so
     * it is the same three-letter code the offline instrument reads. The offline
     * label carries a leading chain letter and is stripped downstream with
     * {@code lstrip("A")}; that idiom is a character-class strip rather than a
     * prefix removal and is deliberately NOT reproduced -- the chain letter is
     * simply never added here.</p>
     */
    static String formatAtom(Atom atom) {
        if (atom == null) {
            return null;
        }
        Residue r = atom.getResidue();
        if (r == null) {
            return atom.getName();
        }
        return r.getIdentifier() + r.getSequenceNumber() + ":" + atom.getName();
    }

    /**
     * Displacement RMSD over the Calpha atoms the two frames share, NO
     * superposition.
     *
     * <p>Identical to {@code NMAController.trajFrameRmsdPart} and to
     * {@code signscan_allatom.rmsd_ca}: every frame is built by displacing one
     * common reference, so they already share a coordinate frame and a Kabsch fit
     * here would remove part of the motion being measured. MEASURED agreement on
     * 4TPO: 407 Calpha both sides, and the app's logged value is exactly twice
     * the offline value at twice the coefficient, as a linear mode requires.</p>
     *
     * @return the RMSD, or NaN when there is nothing to compare
     */
    static double rmsdCA(Map<Atom, Vector3f> mid, Map<Atom, Vector3f> frame) {
        return rmsdCA(mid, frame, null);
    }

    /** As above, over the node C-alphas of the chains given; of every chain when none is given. */
    static double rmsdCA(Map<Atom, Vector3f> mid, Map<Atom, Vector3f> frame, List<String> chains) {
        if (mid == null || frame == null) {
            return Double.NaN;
        }
        double sum = 0.0;
        int n = 0;
        for (Map.Entry<Atom, Vector3f> e : frame.entrySet()) {
            Atom atom = e.getKey();
            if (atom == null || !(chains == null || chains.isEmpty() ? NetworkNodes.isPolymerCa(atom) : NetworkNodes.isNodeCa(atom, chains))) {
                continue;
            }
            Vector3f there = mid.get(atom);
            Vector3f here = e.getValue();
            if (here == null || there == null) {
                continue;
            }
            double dx = here.x - there.x;
            double dy = here.y - there.y;
            double dz = here.z - there.z;
            sum += dx * dx + dy * dy + dz * dz;
            n++;
        }
        return n == 0 ? Double.NaN : Math.sqrt(sum / n);
    }

    /** The zero-coefficient frame, which every displacement RMSD is measured against. */
    static Map<Atom, Vector3f> midFrame(Map<Integer, Map<Atom, Vector3f>> framesByIndex,
            Map<Integer, Double> coeffByFrameIndex) {
        for (Map.Entry<Integer, Double> e : coeffByFrameIndex.entrySet()) {
            if (e.getValue() != null && Math.abs(e.getValue()) < 1e-12) {
                return framesByIndex.get(e.getKey());
            }
        }
        return null;
    }

    /**
     * The applied coefficient per FORWARD frame, keys 1-based, reproducing the
     * grid {@code ModeTrajectory.compTrajectoryUnified} sweeps.
     *
     * <p>That grid is {@code -A, -A+A/(N/2), ..., 0, ..., A}, built from the
     * trajectory amplitude and {@code trajRangeNegPos}. It is rebuilt here rather
     * than read back because the trajectory keeps its {@code successfulCoeffs}
     * list local. The pairing is exact whenever every coefficient produced a
     * frame, which the batch's frame-count guard already enforces -- and
     * {@code currSnapMapBySnapId} holds ONLY the forward frames, the mirrored leg
     * being assembled separately from them, so the two align 1:1.</p>
     *
     * @param amplitude the trajectory amplitude the sweep ran at
     * @param trajRangeNegPos the sweep's range parameter; half of it per side
     * @return frame index (1-based) to applied coefficient
     */
    public static Map<Integer, Double> coefficientsByFrameIndex(double amplitude, int trajRangeNegPos) {
        Map<Integer, Double> out = new java.util.LinkedHashMap<>();
        int half = trajRangeNegPos / 2;
        if (half <= 0) {
            out.put(1, 0.0);
            return out;
        }
        double step = amplitude / half;
        int index = 1;
        for (int k = 0; k < half; k++) {
            out.put(index++, -amplitude + k * step);
        }
        out.put(index++, 0.0);
        for (int k = 1; k <= half; k++) {
            out.put(index++, step * k);
        }
        return out;
    }
}
