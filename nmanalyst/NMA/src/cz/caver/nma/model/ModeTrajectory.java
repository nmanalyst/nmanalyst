package cz.caver.nma.model;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.algorithm.alignment.CombinatorialExtensions;
import cz.caver.controller.algorithm.alignment.StructureAlignment;
import cz.caver.nma.NMAController;
import cz.caver.nma.ReasonLog;
import cz.caver.nma.computation.KabschAlignment;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.util.EDTStructureModifier;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import javax.swing.JOptionPane;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.TransformerUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.ojalgo.function.UnaryFunction;
import org.ojalgo.function.constant.PrimitiveMath;
import org.ojalgo.matrix.decomposition.Eigenvalue;
import org.ojalgo.matrix.store.MatrixStore;
import org.ojalgo.matrix.store.Primitive64Store;
import org.openide.util.Lookup;
import cz.caver.nma.computation.CancellationToken;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import org.openide.windows.WindowManager;

/**
 *
 * @author Guest
 */
public class ModeTrajectory implements Comparable<ModeTrajectory> {

    private static final Log log = new Log(ModeTrajectory.class);

    private String outfileName = "";
    private int trajRange = 16;
    private final int trajRangeNegPos = 8;

    private final int internalId;
    private final Structure structure;
    private List<Chain> chains;
    private float amplitude = 0f;
    private final Tunnel tunnel;

    private static final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private static final StructureFilterManager filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
    private static final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private final Map<Integer, Map<Atom, Vector3f>> currSnapMapBySnapId = new HashMap<>();
    /** The token of the sweep running for a trajectory request, read at its safe points; null when none stops it. */
    private volatile CancellationToken sweepToken;
    /** A sweep's frame maps, complete, waiting for its frames to be shown (publishSweepFrames). */
    private volatile Map<Integer, Map<Atom, Vector3f>> pendingSweepMaps;
    /** A request sweep's record (each frame's coefficient, its amplitude and side-chain span), waiting with its maps. */
    private volatile SweepRecord pendingSweepRecord;
    /** The record of the sweep whose frames were shown last (publishSweepFrames). */
    private volatile SweepRecord shownSweepRecord;
    /**
     * The request's own inputs while its sweep runs (a trajectory request's copy, taken at request time): the phases
     * its signs come from and its initial snapshot id. Null outside such a sweep: the shared values are read, as
     * the sweeps no request owns (the gate ranking, the batches) have always read them.
     */
    private volatile RequestInputs sweepInputs;
    protected static Boolean isTrajAlreadyComputed = false;

    List<String> skippedCoeffDetails = new ArrayList<>();

    private static volatile boolean diag7Logged = false;

    protected ModeTrajectory(Builder<?> builder) {
        this.internalId = builder.internalId;
        this.structure = builder.structure;
        this.chains = new ArrayList<>(builder.chains);
        this.amplitude = builder.amplitude;
        this.tunnel = builder.tunnel;
        // Chain.getAlphaCarbons fills its list on first use, without a lock: filled here, on the caller's thread,
        // before any worker of this trajectory reads it
        this.structure.getCAlphaAtoms();
    }

    public static class Builder<T extends Builder<T>> {

        private static int idCounter = 0;
        private int internalId;
        private Structure structure;
        private List<Chain> chains = new ArrayList<>();
        private float amplitude;
        private Tunnel tunnel;

        public Builder(Structure structure, Tunnel tunnel) {
            this.internalId = ++idCounter;
            this.structure = Objects.requireNonNull(structure, "Structure cannot be null");
            //this.tunnel = Objects.requireNonNull(tunnel, "Tunnel cannot be null");
            this.tunnel = tunnel;
        }

        public T chains(List<Chain> chains) {
            this.chains = new ArrayList<>(chains);
            return self();
        }

        public T amplitude(float amplitude) {
            this.amplitude = amplitude;
            return self();
        }

        public ModeTrajectory build() {
            return new ModeTrajectory(this);
        }

        @SuppressWarnings("unchecked")
        protected T self() {
            return (T) this;
        }
    }

    public int getInternalId() {
        return internalId;
    }

    public Structure getStructure() {
        return structure;
    }

    public List<Chain> getChains() {
        return new ArrayList<>(chains);
    }

    public float getAmplitude() {
        return amplitude;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ModeTrajectory)) {
            return false;
        }
        ModeTrajectory other = (ModeTrajectory) obj;
        /**
         * =====================================================================
         * 05022024 BE CAREFUL added again for Set duplicates removal
         * =====================================================================
         */
        if (this.internalId != other.getInternalId()) {
            return false;
        }
        /**
         * =====================================================================
         */
        if (!this.chains.equals(other.getChains())
                || this.structure != other.getStructure()
                || this.amplitude != other.getAmplitude()
                || this.tunnel != other.getTunnel()) {
            return false;
        }

        return true;
    }

    @Override
    public int hashCode() {
//        int hash = 7;
//        hash = 79 * hash + internalId;
//        return hash;
        return new HashCodeBuilder(). // two randomly chosen prime numbers
                // if deriving: appendSuper(super.hashCode()).
                append(this.structure).
                append(this.chains).
                append(amplitude).
                append(tunnel).
                toHashCode();
    }

    @Override
    public int compareTo(ModeTrajectory o) {
        Comparator<List<Chain>> listComparator = (l1, l2) -> {
            if (l1.size() != l2.size()) {
                return l1.size() - l2.size();
            }
            for (int i = 0; i < l1.size(); i++) {
                int strCmp = l1.get(i).compareTo(l2.get(i));
                if (strCmp != 0) {
                    return strCmp;
                }
            }
            return 0; // Two list equals
        };

//        return Comparator.comparing(ModeTrajectory::getSomeStringsJoined, listComparator).compare(this, o);
        return Comparator.comparing(ModeTrajectory::getInternalId)
                .thenComparing(ModeTrajectory::getAmplitude)
                .thenComparing(ModeTrajectory::getTunnel)
                .thenComparing(Comparator.comparing(ModeTrajectory::getSomeStringsJoined, listComparator))
                .compare(this, o);

    }

    /**
     * Number of neighboring Cα atoms to use for local alignment. Total atoms =
     * 1 + 2 * neighborSpan (e.g., span=2 → 5 atoms, span=1 → 3 atoms) Default:
     * 2 (5 atoms total, matching original implementation)
     */
    private static volatile int kabschNeighborSpan = 2;

    /**
     * Minimum allowed neighbor span
     */
    public static final int MIN_NEIGHBOR_SPAN = 1;  // 3 atoms

    /**
     * Maximum allowed neighbor span
     */
    public static final int MAX_NEIGHBOR_SPAN = 4;  // 9 atoms

    /**
     * Default neighbor span
     */
    public static final int DEFAULT_NEIGHBOR_SPAN = 2;  // 5 atoms

    /**
     * Cα alignment window for the VISUAL trajectory rebuild only. Independent
     * of kabschNeighborSpan (which serves tunnel-analysis: SNMV/CNMV/Suggest).
     */
    private static volatile int trajectoryNeighborSpan = DEFAULT_NEIGHBOR_SPAN;

    public static void setTrajectoryNeighborSpan(int span) {
        if (span < MIN_NEIGHBOR_SPAN || span > MAX_NEIGHBOR_SPAN) {
            throw new IllegalArgumentException(
                    "Trajectory neighbor span must be between " + MIN_NEIGHBOR_SPAN + " and " + MAX_NEIGHBOR_SPAN);
        }
        trajectoryNeighborSpan = span;
        Logger.getLogger(ModeTrajectory.class.getName()).info(
                "Trajectory neighbor span set to: " + span + " (" + (1 + 2 * span) + " atoms total)");
    }

    public static int getTrajectoryNeighborSpan() {
        return trajectoryNeighborSpan;
    }

    /**
     * Sets the neighbor span for Kabsch alignment.
     *
     * @param span Number of atoms on each side of center (1-4)
     */
    public static void setKabschNeighborSpan(int span) {
        if (span < MIN_NEIGHBOR_SPAN || span > MAX_NEIGHBOR_SPAN) {
            throw new IllegalArgumentException(
                    "Neighbor span must be between " + MIN_NEIGHBOR_SPAN + " and " + MAX_NEIGHBOR_SPAN);
        }
        kabschNeighborSpan = span;
        Logger.getLogger(ModeTrajectory.class.getName()).info(
                "Kabsch neighbor span set to: " + span + " (" + (1 + 2 * span) + " atoms total)");
    }

    /**
     * Gets the current neighbor span for Kabsch alignment.
     */
    public static int getKabschNeighborSpan() {
        return kabschNeighborSpan;
    }

    /**
     * Gets the total number of atoms used for alignment.
     */
    public static int getKabschNeighborCount() {
        return 1 + 2 * kabschNeighborSpan;
    }

    // ========== Diagnostic flags and counters ================================
    private static volatile boolean diagnosticsEnabled = false;

    private static volatile int diagnosticResidueCount = 0;
    private static final int MAX_DIAGNOSTIC_RESIDUES = 5;  // Log first 5 residues per call

    /**
     * Detailed diagnostic logging for Kabsch transformation. Compares original,
     * displaced, and transformation results.
     */
    private void logKabschDiagnostics(
            int residueId,
            double[][] originalPoints,
            double[][] displacedPoints,
            KabschAlignment alignment,
            Atom scAtom,
            Vector3f scOriginal,
            Vector3f scTransformed) {

        if (!diagnosticsEnabled || diagnosticResidueCount >= MAX_DIAGNOSTIC_RESIDUES) {
            return;
        }
        diagnosticResidueCount++;

        StringBuilder sb = new StringBuilder();
        sb.append("\n╔══════════════════════════════════════════════════════════════╗\n");
        sb.append("║  KABSCH DIAGNOSTIC - Residue ").append(residueId).append("\n");
        sb.append("╠══════════════════════════════════════════════════════════════╣\n");

        // 1. Input points analysis
        final int numPoints = originalPoints.length;
        sb.append("║ INPUT POINTS (").append(numPoints).append(" neighboring Cα atoms, span=").append(kabschNeighborSpan).append("):\n");
        double[] origCentroid = new double[3];
        double[] dispCentroid = new double[3];
        for (int i = 0; i < numPoints; i++) {
            origCentroid[0] += originalPoints[i][0] / (double) numPoints;
            origCentroid[1] += originalPoints[i][1] / (double) numPoints;
            origCentroid[2] += originalPoints[i][2] / (double) numPoints;
            dispCentroid[0] += displacedPoints[i][0] / (double) numPoints;
            dispCentroid[1] += displacedPoints[i][1] / (double) numPoints;
            dispCentroid[2] += displacedPoints[i][2] / (double) numPoints;
        }

        for (int i = 0; i < numPoints; i++) {
            double dx = displacedPoints[i][0] - originalPoints[i][0];
            double dy = displacedPoints[i][1] - originalPoints[i][1];
            double dz = displacedPoints[i][2] - originalPoints[i][2];
            double disp = Math.sqrt(dx * dx + dy * dy + dz * dz);
            sb.append(String.format("║   Cα[%d]: orig=(%.2f,%.2f,%.2f) → disp=(%.2f,%.2f,%.2f)  Δ=%.4f Å\n",
                    i, originalPoints[i][0], originalPoints[i][1], originalPoints[i][2],
                    displacedPoints[i][0], displacedPoints[i][1], displacedPoints[i][2], disp));
        }

        // 2. Centroid analysis
        double centroidDx = dispCentroid[0] - origCentroid[0];
        double centroidDy = dispCentroid[1] - origCentroid[1];
        double centroidDz = dispCentroid[2] - origCentroid[2];
        double centroidDisp = Math.sqrt(centroidDx * centroidDx + centroidDy * centroidDy + centroidDz * centroidDz);

        sb.append("╠──────────────────────────────────────────────────────────────╣\n");
        sb.append(String.format("║ CENTROIDS:\n"));
        sb.append(String.format("║   Original:  (%.3f, %.3f, %.3f)\n", origCentroid[0], origCentroid[1], origCentroid[2]));
        sb.append(String.format("║   Displaced: (%.3f, %.3f, %.3f)\n", dispCentroid[0], dispCentroid[1], dispCentroid[2]));
        sb.append(String.format("║   Centroid displacement: %.4f Å\n", centroidDisp));

        // 3. Kabsch results
        sb.append("╠──────────────────────────────────────────────────────────────╣\n");
        sb.append(String.format("║ KABSCH ALIGNMENT:\n"));
        sb.append(String.format("║   RMSD after alignment: %.4f Å\n", alignment.getRMSD()));

        // Extract rotation angle from rotation matrix
        Matrix3f R = alignment.getRotation();
        double trace = R.m00 + R.m11 + R.m22;
        double cosAngle = (trace - 1.0) / 2.0;
        cosAngle = Math.max(-1.0, Math.min(1.0, cosAngle));  // Clamp to [-1, 1]
        double rotationAngle = Math.toDegrees(Math.acos(cosAngle));
        sb.append(String.format("║   Rotation angle: %.2f°\n", rotationAngle));

        // 4. Side-chain transformation
        sb.append("╠──────────────────────────────────────────────────────────────╣\n");
        sb.append(String.format("║ SIDE-CHAIN ATOM: %s\n", scAtom.getName()));

        double scDistFromCentroid = Math.sqrt(
                Math.pow(scOriginal.x - origCentroid[0], 2)
                + Math.pow(scOriginal.y - origCentroid[1], 2)
                + Math.pow(scOriginal.z - origCentroid[2], 2));

        double scDx = scTransformed.x - scOriginal.x;
        double scDy = scTransformed.y - scOriginal.y;
        double scDz = scTransformed.z - scOriginal.z;
        double scDisp = Math.sqrt(scDx * scDx + scDy * scDy + scDz * scDz);

        sb.append(String.format("║   Original pos:    (%.3f, %.3f, %.3f)\n", scOriginal.x, scOriginal.y, scOriginal.z));
        sb.append(String.format("║   Transformed pos: (%.3f, %.3f, %.3f)\n", scTransformed.x, scTransformed.y, scTransformed.z));
        sb.append(String.format("║   Distance from Cα centroid: %.3f Å\n", scDistFromCentroid));
        sb.append(String.format("║   SC displacement: %.4f Å\n", scDisp));
        sb.append(String.format("║   SC/Centroid ratio: %.2f\n", centroidDisp > 0.001 ? scDisp / centroidDisp : 0));

        // 5. Expected arc length from rotation
        double expectedArc = scDistFromCentroid * Math.toRadians(rotationAngle);
        sb.append(String.format("║   Expected arc (r×θ): %.4f Å\n", expectedArc));
        sb.append(String.format("║   Actual/Expected ratio: %.2f\n", expectedArc > 0.001 ? scDisp / expectedArc : 0));

        sb.append("╚══════════════════════════════════════════════════════════════╝\n");

        log.info(sb.toString());
    }

    /**
     * Reset diagnostic counter (call at start of each
     * localCompSnapshotRebuildSC invocation).
     */
    private void resetDiagnostics() {
        diagnosticResidueCount = 0;
    }

    public List<Chain> getSomeStringsJoined() {
//        return getChains().stream().sorted(Comparator.naturalOrder()).collect(Collectors.joining());
        return getChains().stream().sorted(Comparator.naturalOrder()).collect(Collectors.toList());
    }

    public class Pair<T1, T2> {

        private final T1 v1;
        private final T2 v2;

        Pair(T1 v1, T2 v2) {
            this.v1 = v1;
            this.v2 = v2;
        }

        public T1 first() {
            return v1;
        }

        public T2 second() {
            return v2;
        }
    }

    public class ParallelIterator<T1, T2> implements Iterator<Pair<T1, T2>> {

        private final Iterator<T1> it1;
        private final Iterator<T2> it2;

        public ParallelIterator(Iterator<T1> it1, Iterator<T2> it2) {
            this.it1 = it1;
            this.it2 = it2;
        }

        @Override
        public boolean hasNext() {
            return it1.hasNext() && it2.hasNext();
        }

        @Override
        public Pair<T1, T2> next() {
            return new Pair<T1, T2>(it1.next(), it2.next());
        }

        @Override
        public void remove() {
            it1.remove();
            it2.remove();
        }
    }

    public class IterablePair<T1, T2> implements Iterable<Pair<T1, T2>> {

        private final List<T1> first;
        private final List<T2> second;

        public IterablePair(List<T1> first, List<T2> second) {
            this.first = first;
            this.second = second;
        }

        @Override
        public Iterator<Pair<T1, T2>> iterator() {
            return new ParallelIterator<T1, T2>(first.iterator(), second.iterator());
        }
    }

    public class RotationTransformationMatrix {

        private final double[][] compRotVRotV;
        private final double[] translationV;
        private final double rms;

        public RotationTransformationMatrix(double[][] compRotVRotV, double[] translationV, double rms) {
            this.compRotVRotV = compRotVRotV;
            this.translationV = translationV;
            this.rms = rms;
        }

        public double[][] getCompRotVRotV() {
            return compRotVRotV;
        }

        public double[] getTranslationV() {
            return translationV;
        }

        public double getRms() {
            return rms;
        }
    }

    public void resolveCaver3ComputedTunnelsBeforeTrajectory(int mainIndex) {
        // TODO for Caver3 computed tunnels, the base snapshot is placed on snapshotId 5?
        List<File> sourcePdbFileList = this.structure.getSources().stream().filter(s -> !s.getName().matches("^.*\\d$"))
                .collect(Collectors.toList());
        String sourcePdbFileName = "";
        if (!sourcePdbFileList.isEmpty()) {
            sourcePdbFileName = sourcePdbFileList.get(0).getName();
        } else if (this.structure.getSources().get(mainIndex - 1) != null) {
            sourcePdbFileName = this.structure.getSources().get(mainIndex - 1).getName();
        } else {
            Optional<File> sourcePdbFile = this.structure.getSources().stream().findFirst();
            if (sourcePdbFile.isPresent()) {
                sourcePdbFileName = sourcePdbFile.get().getName();
            }
        }
        final String sourcePdbFileNameFinal = sourcePdbFileName;
        List<Tunnel> returnDisconnectedTunnels = new ArrayList<>();
        for (Tunnel activeTunnel : nmaController.getLatestActiveTunnelResultByStruct(this.structure).getTunnels()) {
            // BE CAREFUL: Tunnels imported from Caver3 have their snapshot names to null!
            Boolean isAnySnapshotNameNull = activeTunnel.getTunnelSnapshots().stream().anyMatch(t -> t.getName() == null);
            if (isAnySnapshotNameNull) {
                // We are here in the Tunnel import mode
                List<TunnelSnapshot> tunSnapSourceList = activeTunnel.getTunnelSnapshots().stream()
                        .filter(t -> {
                            return t.getSnapshotId() == mainIndex;
                        })
                        .collect(Collectors.toList());
                if (tunSnapSourceList.size() == 1) {
                    activeTunnel.getTunnelSnapshots().removeIf(t -> t.getSnapshotId() != mainIndex);
                } else {
                    log.error("Removing tunnel");

                    returnDisconnectedTunnels.add(activeTunnel);
                }
            } else {
                List<TunnelSnapshot> tunSnapZeroList = activeTunnel.getTunnelSnapshots().stream()
                        .filter(t -> {
                            return t.getName().matches(".*(\\D|^)0\\.0$") && !t.getName().contains("_2_")
                                    && t.getSnapshotId() <= this.trajRangeNegPos;
                        })
                        .collect(Collectors.toList());

                if (!tunSnapZeroList.isEmpty()) {
                    activeTunnel.getTunnelSnapshots().removeIf(t -> {
                        boolean zeroBool = !t.getName().matches(".*(\\D|^)0\\.0$") || t.getName().contains("_2_");
                        return zeroBool;
                    });
                } else {
                    /*List<TunnelSnapshot> tunSnapSourceList = activeTunnel.getTunnelSnapshots().stream()
                    .filter(t -> t.getName().equals(sourcePdbFileNameFinal))
                    .collect(Collectors.toList());
                    if (tunSnapSourceList.size() == 1) {
                    activeTunnel.getTunnelSnapshots().removeIf(t -> !t.getName().equals(sourcePdbFileNameFinal));
                    } else {*/
                    /**
                     * there is neither the base this.structure, nor the 0.0 one
                     * which has a tunnel corresponding to the active one. in
                     * that case, should it be ignored or should we select a
                     * specific snapshot?
                     *
                     */

                    List<TunnelSnapshot> tunSnapInitialList = activeTunnel.getTunnelSnapshots().stream()
                            .filter(t -> {
                                return t.getSnapshotId() == mainIndex;
                            })
                            .collect(Collectors.toList());
                    /**
                     * Helper functions from the tunnleController
                     */
                    //tunnelController.removeActiveDataItem(tunnel);
                    //tunnelController.removeActiveTunnel(tunnel);
                    //tunnelController.hasActiveTunnels() // Checks whether there are some tunnels activeDataItems.
                    //tunnelController.hasTunnels(this.structure) //Determines, whether this.structure has any channels.
                    //tunnelController.refreshTunnelResult(this.structure, result, params);
                    // Fucntions for asynchronous task handling
                    //tunnelController.cancelAsyncTask();
                    //tunnelController.isAsyncTaskPending()
                    // consider disabling broadcasting on charts associated with current tunnel?
                    //tunnelController.disableBroadcast()
                    //tunnelController.removeTunnelEventListener(nmaController); 
                    if (tunSnapInitialList.size() == 1) {
                        activeTunnel.getTunnelSnapshots().removeIf(t -> t.getSnapshotId() != mainIndex);
                    } else {

                        returnDisconnectedTunnels.add(activeTunnel);
                    }
                    //}
                }
            }
        }

        if (!returnDisconnectedTunnels.isEmpty()) {
            String htmlMessage = String.format("<html><body>Your tunnel trajectory imported from Caver3 computation:<br />"
                    + "<br />Your tunnel(s) %s will be removed,<br />"
                    + "<br />as they are not present in the intial this.structure key-frame.<br />"
                    //+ "<br />Would you like to continue?<br />"
                    + "</body></html>", returnDisconnectedTunnels.stream().map(t -> t.getName()).collect(Collectors.toList()).toString());

            JOptionPane.showMessageDialog(null, htmlMessage, "NMA Trajectory Computation", JOptionPane.OK_OPTION);
            /*if (reply == JOptionPane.NO_OPTION) {
        return;
        }*/
            Tunnel activeTunnelByStruct = nmaController.getActiveTunnelByStruct(this.structure);
            TunnelResult activeTunnelResult = nmaController.getLatestActiveTunnelResultByStruct(this.structure);
            Collection<TunnelResultPanel> tunnelResultPanels = null;
            TunnelResultPanel tunnelResultPanel = null;
            StructureTopComponent ntc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (ntc != null) {
                tunnelResultPanels = ntc.getStructurePanel(this.structure).getTunnelResultPanels();
                tunnelResultPanel = ntc.getStructurePanel(this.structure).getTunnelResultPanel(activeTunnelResult);
            }

            if (tunnelResultPanels != null && tunnelResultPanels.contains(tunnelResultPanel)) {
                returnDisconnectedTunnels.stream().forEach(t -> tunnelController.removeTunnel(t));
            } else {
                throw new NullPointerException("TEST");
            }

            if (activeTunnelByStruct != null
                    && returnDisconnectedTunnels.stream().anyMatch(t -> t.getInternalId() == activeTunnelByStruct.getInternalId())) {
                nmaController.setActiveTunnel(activeTunnelResult.getTunnel(0), true);
            }
        }
    }

    /**
     * Computes trajectory for the structure based on active normal modes. This
     * method collects computation results without directly modifying the
     * structure, ensuring thread safety by returning a result object to be
     * applied on the EDT.
     *
     * @param nmaList List of active normal modes for trajectory computation
     * @param progressCallback Optional callback for progress reporting
     * @return Computation result containing snapshots and metadata
     * @throws Exception If computation fails
     */
    /**
     * The sweep of a trajectory request that may no longer be wanted: it stops at its safe points (each coefficient,
     * the side-chain rebuild's atoms) once the token is cancelled, with a CancellationException, not as skipped frames.
     * Its frame map is kept apart until the frames are shown (publishSweepFrames), so a stopped sweep leaves the
     * trajectory's map as it was.
     */
    public EDTStructureModifier.TrajectoryModificationResult compTrajectoryUnified(
            Set<NMA> nmaList, Consumer<Integer> progressCallback, CancellationToken token) throws Exception {
        return compTrajectoryUnified(nmaList, progressCallback, token, null);
    }

    /**
     * The sweep of a trajectory request, with the request's own copy of its inputs (null: the shared values): its
     * signs and its initial snapshot id come from that copy, so the shared ones are written only when its frames are
     * shown, and a stopped request leaves them as they were.
     */
    public EDTStructureModifier.TrajectoryModificationResult compTrajectoryUnified(
            Set<NMA> nmaList, Consumer<Integer> progressCallback, CancellationToken token, RequestInputs inputs)
            throws Exception {
        // one sweep of the structure at a time: a sweep keeps its inputs, token and frames in this trajectory's
        // fields, and a second sweep beside it overwrote them (B2e-2)
        boolean entered = enterSweep(token);
        sweepToken = token;
        sweepInputs = inputs;
        try {
            return compTrajectoryUnified(nmaList, progressCallback);
        } finally {
            sweepToken = null;
            sweepInputs = null;
            if (entered) {
                exitSweep();
            }
        }
    }

    /** The thread sweeping each structure's trajectories now (B2e-2): two sweeps of one structure never run at once. */
    private static final ConcurrentHashMap<Structure, Thread> SWEEPING = new ConcurrentHashMap<>();

    /** A finished sweep's frames and record, kept for its own caller until it shows or takes them (B2e-2). */
    private static final class SweptFrames {

        final Map<Integer, Map<Atom, Vector3f>> maps;
        final SweepRecord record;

        SweptFrames(Map<Integer, Map<Atom, Vector3f>> maps, SweepRecord record) {
            this.maps = maps;
            this.record = record;
        }
    }

    /** Each finished sweep's frames, by its own result (weakly: a result no caller keeps takes its frames with it). */
    private final Map<EDTStructureModifier.TrajectoryModificationResult, SweptFrames> sweptFrames
            = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Takes the structure's sweep for this thread; false when the thread holds it already (a nested call). Another
     * thread's sweep of the structure refuses this one (B2e-2): its token is cancelled with the reason, so its request
     * ends by its own stop line, or, with no token, the reason is logged; either way a CancellationException.
     */
    private boolean enterSweep(CancellationToken token) {
        Thread me = Thread.currentThread();
        Thread holder = SWEEPING.putIfAbsent(this.structure, me);
        if (holder == null) {
            return true;
        }
        if (holder == me) {
            return false;
        }
        String reason = "another computation is sweeping the trajectory of " + structure.getName()
                + " (a gate ranking, a conformer, a trajectory or its rebuild); run this one again once it has ended";
        if (token != null) {
            token.cancel(reason);
        } else {
            ReasonLog.info("Stopped a trajectory sweep of " + structure.getName() + ": " + reason);
        }
        throw new CancellationException(reason);
    }

    /** Lets the structure's sweep go; nothing of the sweep stays in the trajectory's fields but in its result's holder. */
    private void exitSweep() {
        pendingSweepMaps = null;
        pendingSweepRecord = null;
        SWEEPING.remove(this.structure, Thread.currentThread());
    }

    /**
     * What a request's sweep used, frame by frame: each frame's coefficient, the amplitude, the side-chain span, and
     * the frame of its zero coefficient (the positions the modes were computed on).
     */
    public static final class SweepRecord {

        public final List<Float> coefficients;
        public final float amplitude;
        public final int sideChainSpan;
        public final int zeroCoefficientFrame;

        SweepRecord(List<Float> coefficients, float amplitude, int sideChainSpan, int zeroCoefficientFrame) {
            this.coefficients = java.util.Collections.unmodifiableList(new ArrayList<>(coefficients));
            this.amplitude = amplitude;
            this.sideChainSpan = sideChainSpan;
            this.zeroCoefficientFrame = zeroCoefficientFrame;
        }
    }

    /** The record of the request sweep whose frames were shown last, or null. */
    public SweepRecord getShownSweepRecord() {
        return shownSweepRecord;
    }

    /**
     * A trajectory request's own inputs: the phases of its signs (null: unsigned) and its initial snapshot id; for a
     * rebuild from a saved record, also its amplitude and side-chain span (null: the trajectory's own, as a request
     * from the screen takes them).
     */
    public static final class RequestInputs {

        public final List<Float> phases;
        public final int initialSnapshotId;
        public final Float amplitude;
        public final Integer sideChainSpan;

        public RequestInputs(List<Float> phases, int initialSnapshotId) {
            this(phases, initialSnapshotId, null, null);
        }

        public RequestInputs(List<Float> phases, int initialSnapshotId, Float amplitude, Integer sideChainSpan) {
            this.phases = phases == null ? null : java.util.Collections.unmodifiableList(new ArrayList<>(phases));
            this.initialSnapshotId = initialSnapshotId;
            this.amplitude = amplitude;
            this.sideChainSpan = sideChainSpan;
        }
    }

    /** The initial snapshot id of the running request's sweep, or the shared one outside such a sweep. */
    private int initialSnapshotId() {
        RequestInputs inputs = sweepInputs;
        return inputs != null ? inputs.initialSnapshotId : nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);
    }

    /** The running request's own amplitude (a rebuild's), or the trajectory's sweep amplitude. */
    private float requestAmplitude() {
        RequestInputs inputs = sweepInputs;
        return inputs != null && inputs.amplitude != null ? inputs.amplitude : effectiveSweepAmplitude();
    }

    /** The running request's own side-chain span (a rebuild's), or the trajectory span set from the screen. */
    private int requestSideChainSpan() {
        RequestInputs inputs = sweepInputs;
        return inputs != null && inputs.sideChainSpan != null ? inputs.sideChainSpan : getTrajectoryNeighborSpan();
    }

    /**
     * The frame maps of the last sweep made with its own inputs, taken by a caller that measures them without showing
     * them (the gate ranking, B2e): the trajectory's own maps and its shown sweep record stay as they were.
     */
    public Map<Integer, Map<Atom, Vector3f>> takeSweepFrames(EDTStructureModifier.TrajectoryModificationResult result) {
        SweptFrames frames = result == null ? null : sweptFrames.remove(result);
        return frames == null ? null : frames.maps;
    }

    /**
     * The frames and record of the sweep that gave this result become the trajectory's, when its frames are shown: its
     * own, never another sweep's (B2e-2).
     */
    public void publishSweepFrames(EDTStructureModifier.TrajectoryModificationResult result) {
        SweptFrames frames = result == null ? null : sweptFrames.remove(result);
        if (frames == null) {
            return;
        }
        if (frames.record != null) {
            shownSweepRecord = frames.record;
        }
        if (frames.maps != null) {
            synchronized (currSnapMapBySnapId) {
                currSnapMapBySnapId.clear();
                currSnapMapBySnapId.putAll(frames.maps);
            }
        }
    }

    /** The frame maps and sweep record the trajectory shows now (T47, B2-2): kept while a batch shows others. */
    public static final class ShownSweep {

        private final SweepRecord record;
        private final Map<Integer, Map<Atom, Vector3f>> maps;

        private ShownSweep(SweepRecord record, Map<Integer, Map<Atom, Vector3f>> maps) {
            this.record = record;
            this.maps = maps;
        }
    }

    /** What the trajectory shows now: its sweep record and a copy of its frame maps (T47, B2-2). */
    public ShownSweep shownSweep() {
        Map<Integer, Map<Atom, Vector3f>> maps = new HashMap<>();
        synchronized (currSnapMapBySnapId) {
            for (Map.Entry<Integer, Map<Atom, Vector3f>> e : currSnapMapBySnapId.entrySet()) {
                maps.put(e.getKey(), new HashMap<>(e.getValue()));
            }
        }
        return new ShownSweep(shownSweepRecord, maps);
    }

    /** The trajectory shows no sweep: its sweep record and frame maps go with the frames they described (apply 122). */
    public void clearShownSweep() {
        shownSweepRecord = null;
        synchronized (currSnapMapBySnapId) {
            currSnapMapBySnapId.clear();
        }
    }

    /** The trajectory shows again what shownSweep() kept (T47, B2-2). */
    public void restoreShownSweep(ShownSweep shown) {
        shownSweepRecord = shown.record;
        synchronized (currSnapMapBySnapId) {
            currSnapMapBySnapId.clear();
            currSnapMapBySnapId.putAll(shown.maps);
        }
    }

    /** The complete sweep's frame maps become the trajectory's, when its frames are shown. */
    public void publishSweepFrames() {
        Map<Integer, Map<Atom, Vector3f>> maps = pendingSweepMaps;
        pendingSweepMaps = null;
        SweepRecord record = pendingSweepRecord;
        pendingSweepRecord = null;
        if (record != null) {
            shownSweepRecord = record;
        }
        if (maps != null) {
            synchronized (currSnapMapBySnapId) {
                currSnapMapBySnapId.clear();
                currSnapMapBySnapId.putAll(maps);
            }
        }
    }

    /**
     * Ends the sweep at the named safe point once its trajectory is no longer wanted (no token: nothing stops it). A
     * test may hold the sweep there (SafePoints); a stop records the point where it took effect.
     */
    private void stopIfCancelled(String point) {
        CancellationToken token = sweepToken;
        if (token == null) {
            return;
        }
        SafePoints.pass(point, structure.getName());
        if (token.isCancelled()) {
            SafePoints.stopped(point, structure.getName());
            throw new CancellationException(token.getCancellationReason());
        }
    }

    public EDTStructureModifier.TrajectoryModificationResult compTrajectoryUnified(
            Set<NMA> nmaList, Consumer<Integer> progressCallback) throws Exception {
        boolean entered = enterSweep(sweepToken);
        try {
            EDTStructureModifier.TrajectoryModificationResult result = sweepUnified(nmaList, progressCallback);
            // the sweep's frames and record go with its own result, before another sweep of the structure can start
            if (result != null && (pendingSweepMaps != null || pendingSweepRecord != null)) {
                sweptFrames.put(result, new SweptFrames(pendingSweepMaps, pendingSweepRecord));
            }
            pendingSweepMaps = null;
            pendingSweepRecord = null;
            return result;
        } finally {
            if (entered) {
                exitSweep();
            }
        }
    }

    /** The sweep itself, one structure's at a time (compTrajectoryUnified takes the structure's sweep around it). */
    private EDTStructureModifier.TrajectoryModificationResult sweepUnified(
            Set<NMA> nmaList, Consumer<Integer> progressCallback) throws Exception {

        diag7Logged = false;  // Reset for this run

        log.info("[JUMP_DIAG4] compTrajectoryUnified ENTRY: structure=" + structure.getName()
                + " snapshotCount=" + structure.getSnapshotCount());
        // And dump the first atom's current position to see if it's at reference or deformed
        Atom firstAtom = structure.getAtoms().iterator().next();  // adjust to your API
        log.info("[JUMP_DIAG4] First atom current position: " + firstAtom.getPosition());

        // ============ DEBUG: Log what combination and phases we're computing with ============
        NMACombination activeComb = nmaController.getActiveCombinationByStruct(this.structure);
        if (activeComb != null) {
            log.info("compTrajectoryUnified: activeComb ID=" + activeComb.getInternalId()
                    + ", modes=" + activeComb.getNmaSet().size()
                    + ", phases=" + activeComb.getPhases()
                    + ", phases empty=" + activeComb.getPhases().isEmpty());
        } else {
            log.info("compTrajectoryUnified: activeComb is NULL");
        }

        // ============ Context validation at entry point ============
        if (!isContextValidForNMAList(nmaList)) {
            throw new IllegalStateException(
                    "ModeTrajectory context is stale. The workspace has changed since this trajectory was created.");
        }

        // Generate coefficient ranges for trajectory.
        //
        // THIS SWEEP USES THE TRAJECTORY AMPLITUDE, NOT THE SCREENING ONE. The
        // screening amplitude (this.amplitude) stays untouched here: it is what the
        // SNMV chart and the CNMV cells were computed at, and it is part of the
        // chart cache identity via TunnelChartResult. Conformer generation must not
        // be able to invalidate the chart the column was chosen from.
        final float sweepAmplitude = requestAmplitude();

        DoubleStream coeffListNeg = DoubleStream.iterate(-sweepAmplitude,
                i -> i + (sweepAmplitude / (this.trajRangeNegPos / 2.)))
                .limit(this.trajRangeNegPos / 2);

        DoubleStream coeffListPos = DoubleStream.iterate(sweepAmplitude / (this.trajRangeNegPos / 2),
                i -> i + (sweepAmplitude / (this.trajRangeNegPos / 2)))
                .limit(this.trajRangeNegPos / 2);

        DoubleStream stream1 = DoubleStream.of(0);

        DoubleStream coeffList = DoubleStream.concat(
                DoubleStream.concat(coeffListNeg, stream1), coeffListPos);

        AtomPositions ap = this.structure.getAtomPositions();

        // Ensure the proper main index is tracked in the NMAController
        if (sweepInputs == null) {
            nmaController.setActiveInitialStructureSnapshotIdFromModeTraj(this.structure);
        }

        // === JUMP_DIAG4: What does the controller think the reference snapshot is? ===
        int activeInitId = initialSnapshotId();
        log.info("[JUMP_DIAG4] After setActiveInitialStructureSnapshotIdFromModeTraj: "
                + "activeInitialStructureSnapshotId = " + activeInitId
                + " (expected 4 for 17-frame trajectory)"
                + " | structure has " + this.structure.getAtomPositions().getSnapshotCount() + " snapshots");

        // Store the original positions if not already stored
        if (nmaController.getInitialPositionMapByStruct(this.structure,
                initialSnapshotId())
                .get(this.structure) == null) {

            log.info("Storing original positions for structure " + this.structure.getName());

            nmaController.getInitialPositionMapByStruct(
                    this.structure,
                    initialSnapshotId());
        }

        // === JUMP_DIAG5: What positions are actually in the initial position map? ===
        Map<Atom, Vector3f> initPosMap = nmaController.getInitialPositionMapByStruct(
                this.structure,
                initialSnapshotId())
                .get(this.structure);
        if (initPosMap != null && !initPosMap.isEmpty()) {
            Object firstKey = initPosMap.keySet().iterator().next();
            Object firstVal = initPosMap.get(firstKey);
            log.info("[JUMP_DIAG5] Initial position map size=" + initPosMap.size()
                    + ", first entry: key=" + firstKey + " pos=" + firstVal);
        } else {
            log.info("[JUMP_DIAG5] Initial position map is null or empty");
        }

        // === JUMP_DIAG6: Compare atom's current position to its stored reference ===
        if (initPosMap != null && !initPosMap.isEmpty()) {
            // Pick the same key whose entry was logged in DIAG5
            Object referenceKey = initPosMap.keySet().iterator().next();
            Object referencePos = initPosMap.get(referenceKey);

            // Now find that same atom in allAtoms and read its CURRENT position
            // The map keys appear to be Atom objects themselves (based on "269 OE1" formatting)
            if (referenceKey instanceof Atom) {
                Atom refAtom = (Atom) referenceKey;
                log.info("[JUMP_DIAG6] Atom " + refAtom
                        + " | current=" + refAtom.getPosition() // adjust API if needed
                        + " | stored reference=" + referencePos);
            } else {
                log.info("[JUMP_DIAG6] Map key is not an Atom: type=" + referenceKey.getClass());
            }
        }

        // FIX: Collections are populated ONLY for successful snapshots
        List<List<Vector3f>> snapshotsToAdd = new ArrayList<>();
        List<Double> successfulCoeffs = new ArrayList<>();
        List<File> baseSources = new ArrayList<>(this.structure.getSources());

        // For progress tracking
        final int totalSteps = this.trajRangeNegPos + 1;
        AtomicInteger currentStep = new AtomicInteger(0);
        AtomicInteger skippedSnapshots = new AtomicInteger(0);

        // Track the index of the zero-coefficient snapshot within successful snapshots
        int zeroCoeffIndex = -1;

        List<Atom> allAtoms = nmaController.getStructureAllAtoms(this.structure);
        List<Atom> calphaAtomsByChain = nmaController.getStructureCAlphaAtomsByChain(
                this.structure, this.chains, allAtoms);

        double[] coeffArray = coeffList.toArray();

        // ===== Per-mode amplitude weighting + sign, built ONCE for this trajectory =====
        // Freeze a single mode ordering so coeffFloatList and the mode-vector list built
        // inside computeSnapshot are paired by the same index.
        final List<NMA> orderedModes = new ArrayList<>(nmaList);
        final boolean thermalWeighting = nmaController.isThermalAmplitudeWeighting();
        final Map<NMA, Float> modeWeight = thermalWeighting
                ? computeThermalWeights(orderedModes)
                : uniformWeights(orderedModes);
        final RequestInputs inputs = sweepInputs;
        final Map<NMA, Float> modeSign = buildSignMap(orderedModes,
                inputs != null ? inputs.phases : (activeComb == null ? null : activeComb.getPhases()));

        // One-time verification line (doubles as the Part-4 phase check, see below):
        StringBuilder verify = new StringBuilder("[");
        boolean firstVerify = true;
        for (NMA m : orderedModes) {
            if (!firstVerify) {
                verify.append(", ");
            }
            verify.append(modeSign.getOrDefault(m, 1f) < 0f ? "-" : "").append(m.getNumber() + 1);
            firstVerify = false;
        }
        verify.append("]");
        log.info("compTrajectoryUnified: trajectory mode/sign order = " + verify
                + "  (must match the CNMV column tooltip)"
        //+ weighting="
        //+ (thermalWeighting ? "thermal 1/f" : "uniform")
        );

        // ===== Conformer provenance record =====
        // States what was GENERATED. K and the rmsd figure are PREDICTIONS from the
        // linear model; nothing here reads generated coordinates, so neither is a
        // measurement. Any RMSD cited must be measured externally from the exported
        // PDB files.
        //
        // No 1/sqrt(M) on K. That factor belongs to the CNMV chart's overlap metric
        // (NMAController, "CNMV amplitude scaling"), not to this path, whose per-mode
        // coefficient is coeff * sign -- see the loop immediately below.
        // vibrationalAtomMap is in nanometres, hence the factor 10.
        try {
            int modesConverted = 0;
            for (NMA nm : orderedModes) {
                if (Boolean.TRUE.equals(nm.getIsVibrational())) {
                    modesConverted++;
                }
            }

            // K via the SHARED helper on NMAController, the same one the CNMV
            // column-header tooltip uses. Two implementations of the same formula
            // would drift, and a drifted tooltip would send the user to the wrong
            // trajectory amplitude and therefore the wrong RMSD.
            List<Float> signsInOrder = new ArrayList<>(orderedModes.size());
            for (NMA nm : orderedModes) {
                signsInOrder.add(modeSign.getOrDefault(nm, 1f));
            }
            double[] kResult = NMAController.predictedKFromCalphas(
                    orderedModes, signsInOrder, calphaAtomsByChain);
            double k = kResult != null ? kResult[0] : Double.NaN;
            int usedCalphas = kResult != null ? (int) kResult[1] : 0;

            // The applied sweep, printed from coeffArray itself. Never reconstructed
            // from trajRangeNegPos and amplitude: a reconstruction can drift from what
            // was actually applied, and logTrajFrame already carries that defect.
            StringBuilder coeffs = new StringBuilder();
            for (int f = 0; f < coeffArray.length; f++) {
                if (f > 0) {
                    coeffs.append(' ');
                }
                coeffs.append(f).append(':').append(String.format(java.util.Locale.ROOT, "%.4f", coeffArray[f]));
            }

            log.info("[CONFORMER_PROVENANCE]"
                    + " structure=" + this.structure.getName()
                    + " tunnel=" + (this.tunnel == null ? "none" : this.tunnel.getName())
                    + " tunnelId=" + (this.tunnel == null ? -1 : this.tunnel.getId())
                    + " modes=" + verify
                    + " M=" + orderedModes.size()
                    + " modesVibrational=" + modesConverted + "/" + orderedModes.size()
                    + " calphas=" + usedCalphas + "/" + calphaAtomsByChain.size()
                    // TWO amplitudes, named so neither can be read as the other.
                    // screeningAmplitude built the SNMV chart and the CNMV cells;
                    // trajectoryAmplitude drives THIS sweep. chartEffective is derived
                    // from the SCREENING one only, because that is the value the cells
                    // were actually computed at. Deriving it from the trajectory
                    // amplitude would be a false statement about the chart.
                    + " screeningAmplitude=" + this.amplitude
                    + String.format(java.util.Locale.ROOT, " screeningAmplitudeChartEffective=%.6f",
                            this.amplitude / Math.sqrt(orderedModes.size()))
                    + " trajectoryAmplitude=" + sweepAmplitude
                    + " trajectoryAmplitudeSource="
                    + (inputs != null && inputs.amplitude != null ? "the reopened record"
                            : this.conformerAmplitude != null ? "CNMV conformer control" : "screening (fallback)")
                    + String.format(java.util.Locale.ROOT, " K_PREDICTED=%.6f", k)
                    + String.format(java.util.Locale.ROOT, " rmsdAtFullAmplitude_PREDICTED=%.4f", sweepAmplitude * k)
                    + " forwardFrames=" + coeffArray.length
                    + " forwardCoeffs=[" + coeffs + "]"
                    + " exportedFrames=" + (2 * coeffArray.length - 1)
                    + " exportMap=1based_i<=N?fwd[i-1]:fwd[2N-1-i]"
                    // Both Kabsch windows. They are INDEPENDENT static fields with
                    // independent setters reached from two different panels
                    // (NMATopComponent sets the trajectory span, the Suggest settings
                    // dialog in SingleNMATopComponent sets the chart one), so they can
                    // diverge within a session. trajectorySpan governs THIS conformer's
                    // side-chain reconstruction; kabschSpan governs the chart's. A
                    // conformer is not reproducible without both.
                    + " trajectorySpan=" + requestSideChainSpan()
                    + " kabschSpan=" + getKabschNeighborSpan());
        } catch (RuntimeException ex) {
            log.warn("[CONFORMER_PROVENANCE] not computed: " + ex);
        }
        // ===== end provenance record =====

        // this sweep's frame maps, kept apart until the sweep is complete
        Map<Integer, Map<Atom, Vector3f>> sweepMaps = new HashMap<>();
        for (double coeff : coeffArray) {
            stopIfCancelled("sweep.coefficient");
            if (Thread.currentThread().isInterrupted()) {
                log.info("Trajectory computation interrupted at coefficient " + coeff);
                break;
            }

            // Variables for snapshot computation
            Map<Atom, Vector3f> currSnapMap = null;
            Map<Atom, Vector3f> currSnapTransMap = null;

            // Per-mode coefficient = global sweep value × thermal weight × phase sign.
            // No accumulation: every mode is weighted independently (uniform or 1/f).
            // THERMAL OWNERSHIP: see NMAController CNMV note. The vibrational vectors used by
            // computeSnapshot already carry 1/omega; the previous modeWeight (~ 1/omega) double-
            // counted it (-> 1/omega^2), over-driving soft modes in the animation. Uniform coeff.
            //
            // ============ AMPLITUDE SCALING SITE 2 of 2: THE TRAJECTORY ============
            // THE TWO PATHS SCALE DIFFERENTLY. THIS IS DELIBERATE. DO NOT "FIX" ONE
            // TO MATCH THE OTHER.
            //
            // Here (conformer trajectory): per-mode coefficient = coeff * sign, with
            // NO division by sqrt(M).
            // There (CNMV chart): per-mode coefficient = +/- amplitude / sqrt(M). See
            // NMAController, the "CNMV amplitude scaling" site where
            // scaledAmplitude = amplitude / Math.sqrt(combinedModeCount), which
            // carries the mirror of this comment.
            //
            // So a CNMV cell and the conformer generated by clicking that same cell
            // sit at DIFFERENT TOTAL DISPLACEMENT for the same amplitude slider
            // value: this path is sqrt(M) times larger. For a four-mode combination
            // that is a factor of two.
            //
            // HISTORY, because the asymmetry is emergent rather than designed:
            //   - 1c97f4547 (2026-06-09) replaced an UNRESET ACCUMULATOR here. The
            //     old code did divCpt = divCpt + (coeff / nmaList.size()) inside the
            //     per-mode loop without resetting divCpt, giving the k-th mode a
            //     coefficient of k*coeff/M rather than coeff.
            //   - 476a03c3a (2026-02-22) added the CHART's sqrt(M) division; its
            //     parent used Float[]{amplitude, -amplitude}, i.e. no scaling.
            // Neither commit touched the other path. Conformers from before
            // 2026-06-09 are NOT comparable to current output and must be
            // REGENERATED, not rescaled: the old per-mode ramp means they are not
            // even rescalings of what this code now produces.
            //
            // Making these two agree would silently change the generated physics for
            // every conformer the project has produced since.
            List<Float> coeffFloatList = new ArrayList<>(orderedModes.size());
            for (NMA nm : orderedModes) {
                float s = modeSign.getOrDefault(nm, 1f);
                coeffFloatList.add((float) (coeff * s));
            }

            try {
                currSnapMap = this.computeSnapshot(calphaAtomsByChain, orderedModes, coeffFloatList);
            } catch (IOException | IncompleteDataException ex) {
                // a stopped sweep's failure (of what the stop cleared) is its stop, not a skipped frame
                stopIfCancelled("sweep.failed-frame");
                log.error("Error computing CA snapshot at coeff=" + coeff + " for " + this.structure.getName(), ex);
                skippedSnapshots.incrementAndGet();
                skippedCoeffDetails.add("coeff=" + coeff + " (CA displacement failed)");
                if (progressCallback != null) {
                    progressCallback.accept((int) (100 * currentStep.incrementAndGet() / totalSteps));
                }
                continue;
            }

            try {
                currSnapTransMap = this.rebuildSCKabsch(
                        currSnapMap, calphaAtomsByChain, requestSideChainSpan());
                /*if (nmaController.isScRebuildReworkedKonradQuaternion()) {
                    currSnapTransMap = this.rebuildSCReloadedRMSReworked(
                            currSnapMap, calphaAtomsByChain, 1, 1);
                }
                else {
                currSnapTransMap = this.rebuildSCReloaded(
                currSnapMap, calphaAtomsByChain, 2, 4);
                }*/
            } catch (IOException ex) {
                stopIfCancelled("sweep.failed-frame");
                log.error("Error rebuilding side chains at coeff=" + coeff + " for " + this.structure.getName(), ex);
                skippedSnapshots.incrementAndGet();
                skippedCoeffDetails.add("coeff=" + coeff + " (side-chain alignment failed: " + ex.getMessage() + ")");
                if (progressCallback != null) {
                    progressCallback.accept((int) (100 * currentStep.incrementAndGet() / totalSteps));
                }
                continue;
            }

            // FIX: Only add to ALL tracking collections AFTER both computations succeed
            if (currSnapTransMap != null) {
                List<Vector3f> currSnapTransList = currSnapTransMap.entrySet().stream()
                        .sorted(Comparator.comparing(Map.Entry::getKey))
                        .map(Map.Entry::getValue)
                        .collect(Collectors.toList());

                // Track zero-coefficient index for mainindex calculation
                if (Math.abs(coeff) < 1e-12) {
                    zeroCoeffIndex = snapshotsToAdd.size();
                }

                snapshotsToAdd.add(currSnapTransList);
                successfulCoeffs.add(coeff);
                sweepMaps.put(snapshotsToAdd.size(), currSnapTransMap);
            }

            if (progressCallback != null) {
                progressCallback.accept((int) (100 * currentStep.incrementAndGet() / totalSteps));
            }
        }

        // ============ Post-loop validation ============
        stopIfCancelled("sweep.after-loop");
        if (sweepToken == null && sweepInputs == null) {
            // a sweep no request stops and with no inputs of its own (the batches): its frame maps are the
            // trajectory's at once; one with its own inputs (the gate ranking, B2e) keeps them to its caller
            pendingSweepMaps = sweepMaps;
            publishSweepFrames();
        } else {
            pendingSweepMaps = sweepMaps;
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Trajectory computation was interrupted during snapshot generation");
        }

        if (snapshotsToAdd.isEmpty()) {
            throw new IllegalStateException("No valid snapshots were computed — trajectory cannot be formed. "
                    + skippedSnapshots.get() + " snapshots were skipped due to errors.");
        }

        if (skippedSnapshots.get() > 0) {
            log.error("Trajectory for " + this.structure.getName() + " completed with "
                    + skippedSnapshots.get() + " SKIPPED snapshots out of " + totalSteps
                    + " total. " + snapshotsToAdd.size() + " snapshots succeeded. "
                    + "The trajectory will have reduced amplitude range.");
        }

        // FIX: Compute mainindex from actual successful snapshots, not assumed full range
        int mainindex;
        if (zeroCoeffIndex >= 0) {
            mainindex = zeroCoeffIndex;
            log.debug("Zero-coefficient snapshot at index " + mainindex + " of " + snapshotsToAdd.size());
        } else {
            // Zero coefficient was skipped (shouldn't happen, but handle it)
            mainindex = snapshotsToAdd.size() / 2;
            log.warn("Zero-coefficient snapshot was not computed. Using midpoint index " + mainindex
                    + " as fallback. This may cause reference position mismatch.");
        }

        // FIX: Build filesToSet from successful coefficients only
        List<File> filesToSet = new ArrayList<>(baseSources);
        for (Double coeff : successfulCoeffs) {
            if (!baseSources.isEmpty()) {
                filesToSet.add(new File(baseSources.get(0).getAbsolutePath() + coeff));
            }
        }

        // =========================================================================
        // Create oscillation by mirroring snapshots
        // =========================================================================
        List<List<Vector3f>> forwardSnapshots = new ArrayList<>(snapshotsToAdd);

        List<List<Vector3f>> reversedSnapshots = new ArrayList<>();

        if (forwardSnapshots.size() > 1) {
            // Mirror from second-to-last back to first (excludes peak to avoid duplication)
            for (int i = forwardSnapshots.size() - 2; i >= 0; i--) {
                reversedSnapshots.add(forwardSnapshots.get(i));
            }

            // Add files for the mirrored part
            // The mirrored coefficients go from second-to-last back to first
            for (int i = successfulCoeffs.size() - 2; i >= 0; i--) {
                if (!baseSources.isEmpty()) {
                    filesToSet.add(new File(
                            baseSources.get(0).getAbsolutePath() + "_2_" + successfulCoeffs.get(i)));
                }
            }
        } else {
            log.warn("Only " + forwardSnapshots.size() + " forward snapshot(s) — "
                    + "cannot create oscillation. Trajectory will be static.");
        }

        // Combine forward and reverse for complete oscillation
        List<List<Vector3f>> allSnapshots = new ArrayList<>();
        allSnapshots.addAll(forwardSnapshots);
        allSnapshots.addAll(reversedSnapshots);

        boolean shouldRemoveInitialSnapshot = true;

        if (ap.getSnapshotCount() <= 1) {
            log.debug("First time trajectory computation for " + this.structure.getName());
        }

        log.info("Trajectory for " + this.structure.getName() + ": "
                + forwardSnapshots.size() + " forward + " + reversedSnapshots.size() + " mirrored = "
                + allSnapshots.size() + " total snapshots. Main index: " + mainindex
                + (skippedSnapshots.get() > 0 ? " (" + skippedSnapshots.get() + " skipped)" : ""));

        // ===== Conformer provenance: the ACHIEVED sweep =====
        // [CONFORMER_PROVENANCE] above is emitted BEFORE the loop and therefore
        // reports what was INTENDED. If any coefficient failed to produce a
        // snapshot, the achieved frame count and the whole exported-frame mapping
        // shift, and that earlier line would be silently wrong.
        //
        // THIS LINE IS THE AUTHORITATIVE RECORD. The pair is the record: intended
        // above, achieved here. Read this one when annotating exported files.
        try {
            StringBuilder appliedCoeffs = new StringBuilder();
            for (int f = 0; f < successfulCoeffs.size(); f++) {
                if (f > 0) {
                    appliedCoeffs.append(' ');
                }
                appliedCoeffs.append(f).append(':')
                        .append(String.format(java.util.Locale.ROOT, "%.4f", successfulCoeffs.get(f)));
            }
            boolean mismatch = successfulCoeffs.size() != coeffArray.length;

            log.info("[CONFORMER_PROVENANCE_DONE]"
                    + " structure=" + this.structure.getName()
                    + " tunnel=" + (this.tunnel == null ? "none" : this.tunnel.getName())
                    // Named to match [CONFORMER_PROVENANCE]. This is the amplitude the
                    // sweep ran at, never the screening amplitude.
                    + " trajectoryAmplitude=" + sweepAmplitude
                    + " intendedFrames=" + coeffArray.length
                    + " achievedFrames=" + successfulCoeffs.size()
                    + " skipped=" + skippedSnapshots.get()
                    + " MISMATCH=" + mismatch
                    + " appliedCoeffs=[" + appliedCoeffs + "]"
                    + " forwardSnapshots=" + forwardSnapshots.size()
                    + " mirroredSnapshots=" + reversedSnapshots.size()
                    + " exportedFrames=" + allSnapshots.size()
                    + " zeroCoeffFrame=" + mainindex
                    + (mismatch
                            ? " WARNING: the exported-frame mapping in [CONFORMER_PROVENANCE]"
                            + " is INVALID for this run; use appliedCoeffs above"
                            : ""));
            if (mismatch && !skippedCoeffDetails.isEmpty()) {
                log.warn("[CONFORMER_PROVENANCE_DONE] skipped coefficients: " + skippedCoeffDetails);
            }
        } catch (RuntimeException ex) {
            log.warn("[CONFORMER_PROVENANCE_DONE] not computed: " + ex);
        }
        // ===== end achieved-sweep record =====

        // The APPLIED sign vector, resolved through this trajectory's own sign
        // map, in orderedModes order. Read here rather than re-derived by the
        // caller: a defect inside buildSignMap is invisible to any caller that
        // only inspects what it requested, and this is the one place the two can
        // be compared in process instead of by diffing logs afterwards.
        List<Float> appliedSigns = new ArrayList<>(orderedModes.size());
        for (NMA m : orderedModes) {
            appliedSigns.add(modeSign.getOrDefault(m, 1f));
        }

        if (sweepToken != null) {
            // each frame's coefficient, in the frames' order (forward, then mirrored as the snapshots are)
            List<Float> frameCoefficients = new ArrayList<>(allSnapshots.size());
            for (Double coeff : successfulCoeffs) {
                frameCoefficients.add(coeff.floatValue());
            }
            if (forwardSnapshots.size() > 1) {
                for (int i = successfulCoeffs.size() - 2; i >= 0; i--) {
                    frameCoefficients.add(successfulCoeffs.get(i).floatValue());
                }
            }
            pendingSweepRecord = new SweepRecord(frameCoefficients, sweepAmplitude, requestSideChainSpan(), mainindex);
        }
        return new EDTStructureModifier.TrajectoryModificationResult(
                allSnapshots, filesToSet, mainindex, shouldRemoveInitialSnapshot,
                skippedSnapshots.get(), totalSteps, skippedCoeffDetails,
                appliedSigns);
    }

    private Map<NMA, Float> uniformWeights(List<NMA> modes) {
        Map<NMA, Float> w = new HashMap<>(modes.size() * 2);
        for (NMA m : modes) {
            w.put(m, 1f);
        }
        return w;
    }

    /**
     * Thermal-equilibrium amplitude weights. By Gō's theorem the per-mode
     * mean-square displacement scales as 1/ω², so the RMS amplitude scales as
     * 1/ω ∝ 1/√λ. Weights are normalized so the softest active mode = 1.0,
     * matching the amplitude-ratio convention in the manuscript.
     */
    private Map<NMA, Float> computeThermalWeights(List<NMA> modes) {
        double refEig = Double.POSITIVE_INFINITY;
        for (NMA m : modes) {
            double lambda = modeEigenvalue(m);
            if (lambda > 0 && lambda < refEig) {
                refEig = lambda;
            }
        }
        Map<NMA, Float> w = new HashMap<>(modes.size() * 2);
        if (!Double.isFinite(refEig)) {            // no usable eigenvalues → fall back to uniform
            log.warn("computeThermalWeights: no positive eigenvalues found — using uniform weights");
            for (NMA m : modes) {
                w.put(m, 1f);
            }
            return w;
        }
        for (NMA m : modes) {
            double lambda = modeEigenvalue(m);
            double weight = (lambda > 0) ? Math.sqrt(refEig / lambda) : 1.0;
            w.put(m, (float) weight);
        }
        return w;
    }

    /**
     * Adapter to your NMA's eigenvalue (= ω² in mass-weighted reduced units).
     */
    private double modeEigenvalue(NMA m) {
        return m.getNmas().getEigenvalues().get(m.getNumber());
    }

    /**
     * Sign per mode from the active combination's phases. Preserves the
     * EXISTING positional contract (phases[i] ↔ orderedModes[i]); it does not
     * change phase semantics, only isolates the amplitude fix.
     */
    /**
     * Builds the per-mode sign map from a combination's phase list.
     * <p>
     * DISCARDING THE PHASE MAGNITUDES IS DELIBERATE, and it predates the
     * 1c97f4547 refactor that extracted this method (hence the "exact old
     * semantics" note below). The magnitudes carry no per-mode information:
     * the CNMV chart builds every phase list as +/- amplitude / sqrt(M), so
     * every entry has the SAME magnitude and only the sign differs between
     * modes. Taking Math.signum is not a loss.
     * <p>
     * It is also not a scale the trajectory could use even if it wanted to: the
     * trajectory's own per-mode coefficient is coeff * sign with no sqrt(M)
     * division, so reusing the stored magnitude here would silently import the
     * chart's scaling into the conformer path. See the two AMPLITUDE SCALING
     * SITE comments, in compTrajectoryUnified and in NMAController.
     */
    private Map<NMA, Float> buildSignMap(List<NMA> orderedModes, List<Float> phases) {
        Map<NMA, Float> sign = new HashMap<>(orderedModes.size() * 2);
        if (phases == null || phases.isEmpty()) {
            for (NMA m : orderedModes) {
                sign.put(m, 1f);                    // all in-phase
            }
            return sign;
        }
        if (phases.size() != orderedModes.size()) {
            log.warn("buildSignMap: phase/mode count mismatch (phases=" + phases.size()
                    + ", modes=" + orderedModes.size() + ") — falling back to all-positive. "
                    + "This means the phase list and the trajectory's mode set are out of sync.");
            for (NMA m : orderedModes) {
                sign.put(m, 1f);
            }
            return sign;
        }
        for (int i = 0; i < orderedModes.size(); i++) {
            Float phase = phases.get(i);
            float s = (phase != null && Math.signum(phase) == -1f) ? -1f : 1f;  // exact old semantics
            sign.put(orderedModes.get(i), s);
        }
        return sign;
    }

    public <K, V> Map<K, V> zipToMap(List<K> keys, List<V> values) {
        Iterator<K> keyIter = keys.iterator();
        Iterator<V> valIter = values.iterator();
        ArrayList<Integer> statistics
                = new ArrayList<>(CollectionUtils.collect(keys, TransformerUtils.invokerTransformer("getSerialNumber")));

        /*long max = Long.MIN_VALUE;
        for (int i = 0; i < statistics.size(); i++) {
            if (statistics.get(i) > max) {
                max = statistics.get(i);
            }
        }
        long min = Long.MAX_VALUE;
        for (int i = 0; i < statistics.size(); i++) {
            Long f = (long) statistics.get(i);
            if (Long.compare(f, min) < 0) {
                min = f;
            }
        }*/

 /*HashSet<Integer> set = new HashSet<>();
        for (int i = statistics.get(0); i < statistics.get(statistics.size() - 1); i++) {
            set.add(i);
        }
        for (int i = 0; i < statistics.size(); i++) {
            set.remove(statistics.get(i));
        }*/
        if (keys.size() != values.size()) {
            return IntStream.range(0, keys.size())
                    .filter(predicate -> {
                        return !nmaController.getListMissingMap().get(this.structure).contains(predicate);
                    })
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        } else {
            return IntStream.range(0, keys.size())
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        }
    }

    public double computeRMSD2(HashMap<Atom, Vector3f> atoms, HashMap<Atom, Vector3f> reconstructed) {
        List<Float> dist = new ArrayList<>();
        for (Atom atom : atoms.keySet()) {
            Vector3f p1 = atom.getPosition(initialSnapshotId());
            Vector3f p2 = reconstructed.get(atom);
            dist.add(VecmathUtils.distance(p1, p2));
        }
        dist = dist.stream().map(x -> x * x).collect(Collectors.toList());
        double rmsd = Math.sqrt((dist.stream().reduce((a, b) -> a + b).get()) / reconstructed.size());
        return rmsd;
    }

    public double computeRMSD(List<Vector3f> posi, List<Vector3f> positions) {
        List<Float> dist = new ArrayList<>();
        Iterator<Vector3f> it1 = positions.iterator();
        Iterator<Vector3f> it2 = posi.iterator();
        while (it1.hasNext() && it2.hasNext()) {
            Vector3f value1 = it1.next();
            Vector3f value2 = it2.next();

            dist.add(VecmathUtils.distance(value1, value2));
        }
        dist = dist.stream().map(x -> x * x).collect(Collectors.toList());
        double rmsd = Math.sqrt((dist.stream().reduce((a, b) -> a + b).get()) / positions.size());

        return rmsd;
    }

    /**
     * @param atom Tunnel atom
     * @param nmaList List of selected modes
     * @return List of Mode Vector per selected atom
     */
    public List<Vector3f> getAtomModeVecList(Atom atom, List<NMA> nmaList) {
        List<Vector3f> nmaVecList = new ArrayList<>();

        // Minimal null guard - context already validated upstream
        if (atom == null || nmaList == null) {
            return nmaVecList;
        }

        try {
            nmaList.forEach(nma -> {
                float x = nma.getVibrationalAtomX(atom);
                float y = nma.getVibrationalAtomY(atom);
                float z = nma.getVibrationalAtomZ(atom);
                nmaVecList.add(new Vector3f(x, y, z));
            });
        } catch (NullPointerException e) {
            // Safety net for stale context that slipped through
            log.error("Stale context detected in getAtomModeVecList - atom/NMA mismatch");
            throw new IllegalStateException("Context mismatch: atom does not belong to NMA structure", e);
        }

        return nmaVecList;
    }

    /**
     *
     * @param nmaVecList List of Normal Mode vectors
     * @param coeffList List of the associated amplitudes for each Normal Mode
     * for actual linear combination
     *
     * @return Vector3f Linear combination
     */
    public Vector3f compLinearCombVec(List<Vector3f> nmaVecList, List<Float> coeffList) {
        float x = 0;
        float y = 0;
        float z = 0;
        // nmaVecList and coeffList must have the same size
        assert (nmaVecList.size() == coeffList.size()) : String.format("sizes: nmaVecList %d / coeffList %d", nmaVecList.size(), coeffList.size());
        IterablePair<Vector3f, Float> listPair = new IterablePair<>(nmaVecList, coeffList);
        for (Pair<Vector3f, Float> pair : listPair) {
            x += (float) pair.first().x * pair.second();
            y += (float) pair.first().y * pair.second();
            z += (float) pair.first().z * pair.second();
        }
        return new Vector3f(x, y, z);
    }

    /**
     *
     * @param atomList
     * @param nmaList
     * @param coeffList
     *
     * @return
     */
    public Map<Atom, Vector3f> displaceAtomByVec(List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList) {
        Map<Atom, Vector3f> vecAtomMap = new HashMap<>();
        for (Atom at : atomList) {
            List<Vector3f> listModeVec = getAtomModeVecList(at, nmaList);
            Vector3f modeDispl = compLinearCombVec(listModeVec, coeffList);
            //TODO : at.getPosition(X) per atom is slow? Fix for performance
            Vector3f tempVec = new Vector3f(at.getPosition(initialSnapshotId()));
            Vector3f displTempVec = new Vector3f((tempVec.x * 0.1f + modeDispl.x) / 0.1f,
                    (tempVec.y * 0.1f + modeDispl.y) / 0.1f,
                    (tempVec.z * 0.1f + modeDispl.z) / 0.1f);
            vecAtomMap.put(at, displTempVec);
        }
        return vecAtomMap;
    }

    /**
     * Modified version of computeSnapshot that ensures proper position handling
     */
    public Map<Atom, Vector3f> computeSnapshot(List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList)
            throws IOException, IncompleteDataException {
        return computeSnapshot(atomList, nmaList, coeffList, null);
    }

    /** As above, for the chains a chart's request took (null: this exploration's own chains, as before). */
    public Map<Atom, Vector3f> computeSnapshot(List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList,
            List<Chain> requestChains) throws IOException, IncompleteDataException {
        final List<Chain> snapshotChains = requestChains != null ? requestChains : this.chains;

        // ============ NEW: Early validation ============
        if (this.structure == null) {
            log.warn("computeSnapshot: Structure is null - aborting");
            return new HashMap<>();
        }

        if (snapshotChains == null || snapshotChains.isEmpty()) {
            log.warn("computeSnapshot: No chains defined - aborting");
            return new HashMap<>();
        }

        // Filter atoms to those relevant to the chains
        List<Atom> relevantAtoms = nmaController.getStructureCAlphaAtomsByChain(
                this.structure, snapshotChains, atomList);

        // ============ NEW: Check if we got valid atoms ============
        if (relevantAtoms == null) {
            log.warn("computeSnapshot: getStructureCAlphaAtomsByChain returned null");
            relevantAtoms = new ArrayList<>();
        }

        // Ensure modes are in vibrational format - with null safety
        for (NMA nma : nmaList) {
            if (nma == null) {
                continue;
            }

            try {
                if (Objects.equals(nma.getIsVibrational(), Boolean.FALSE)
                        || !nma.isModeVibrationalMapCompForChain()) {
                    nma.rawModeToVibrational();
                }
            } catch (Exception ex) {
                log.warn("Error converting mode " + nma.getNumber() + " to vibrational: " + ex.getMessage());
                // Continue with other modes
            }
        }

        // CRITICAL: Use original position handling - careful not to introduce extra copies
        Map<Atom, Vector3f> atomVectors = displaceAtomByVecWithOriginalPositions(
                relevantAtoms, nmaList, coeffList);

        // Handle atoms from other chains
        if (atomList.size() != relevantAtoms.size()) {
            List<Atom> otherChainAtoms = new ArrayList<>(
                    CollectionUtils.disjunction(atomList, relevantAtoms));

            int initialSnapId = initialSnapshotId();
            for (Atom atom : otherChainAtoms) {
                atomVectors.put(atom, atom.getPosition(initialSnapId));
            }
        }

        // Handle normal mode space minimization
        Map<Atom, Vector3f> minimizedMap = atomVectors;
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(this.structure);

        if (nmaResult.isPresent()) {
            Map<Integer, String> filenames = nmaResult.get().getFilenames();
            boolean shouldMinimize = nmaController.isTrajMinimized()
                    && filenames.isEmpty()
                    && (coeffList.size() == 1 ? !coeffList.contains(0.0f) : true);

            if (shouldMinimize) {
                minimizedMap = nmaController.miniNormalModeAtomMap(this.structure, atomVectors);
            }
        }

        return minimizedMap;
    }

    /**
     * Displaces atoms using normal mode vectors while carefully preserving
     * original positions
     */
    private Map<Atom, Vector3f> displaceAtomByVecWithOriginalPositions(
            List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList) {

        Map<Atom, Vector3f> resultMap = new HashMap<>();

        // Minimal null guard
        if (atomList == null || atomList.isEmpty() || nmaList == null || nmaList.isEmpty()) {
            return resultMap;
        }

        int initialSnapId = initialSnapshotId();

        Map<Structure, Map<Atom, Vector3f>> posMap = nmaController.getInitialPositionMapByStruct(
                this.structure, initialSnapId);

        Map<Atom, Vector3f> originalPositions = null;
        if (posMap != null) {
            originalPositions = posMap.get(this.structure);
        }

        // Process each atom - context already validated at compTrajectoryUnified entry
        for (Atom atom : atomList) {
            if (atom == null) {
                continue;
            }

            List<Vector3f> modeVectors = getAtomModeVecList(atom, nmaList);
            Vector3f displacement = compLinearCombVec(modeVectors, coeffList);

            Vector3f originalPos = (originalPositions != null) ? originalPositions.get(atom) : null;
            Vector3f basePos = (originalPos != null) ? originalPos : atom.getPosition(initialSnapId);

            Vector3f newPos = new Vector3f(
                    (basePos.x * 0.1f + displacement.x) / 0.1f,
                    (basePos.y * 0.1f + displacement.y) / 0.1f,
                    (basePos.z * 0.1f + displacement.z) / 0.1f
            );

            // === JUMP_DIAG7: log first atom of first coefficient call ===
            if (!diag7Logged) {
                diag7Logged = true;
                StringBuilder modeVectorsStr = new StringBuilder("[");
                for (int i = 0; i < modeVectors.size(); i++) {
                    if (i > 0) {
                        modeVectorsStr.append(", ");
                    }
                    NMA nma = nmaList.get(i);
                    modeVectorsStr.append("mode#").append(nma.getNumber() + 1) // 1-indexed for readability
                            .append("=").append(modeVectors.get(i));
                }
                modeVectorsStr.append("]");
                log.info("[JUMP_DIAG7] coeffList=" + coeffList
                        + " atom=" + atom
                        + " originalPosFromMap=" + originalPos
                        + " basePos=" + basePos
                        + " modeVectors.size=" + modeVectors.size()
                        + " modeVectors=" + modeVectorsStr
                        + " displacement=" + displacement
                        + " newPos=" + newPos);
            }

            resultMap.put(atom, newPos);
        }

        return resultMap;
    }

    @Deprecated
    public HashMap<Atom, Vector3f> localCompSnapshotRebuildSCOld(List<Atom> selCalphaTunnelList, List<NMA> nma1, List<Float> floatList) throws IOException, IncompleteDataException {

        // ============ NEW: Early validation ============
        if (this.structure == null) {
            log.warn("localCompSnapshotRebuildSC: Structure is null - aborting");
            return new HashMap<>();
        }

        if (selCalphaTunnelList == null || selCalphaTunnelList.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: Empty atom list - aborting");
            return new HashMap<>();
        }

        if (this.chains == null || this.chains.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: No chains defined - aborting");
            return new HashMap<>();
        }

        Atom[] refs;
        int id = 0;
        Residue res;
        Vector3f[] ref = new Vector3f[20];
        Vector3f[] ref2 = new Vector3f[20];
        HashMap<Atom, Vector3f> resultVecMap = new HashMap<>();

        List<Atom> cAlphaAtomList = this.structure.getCAlphaAtoms();
        if (cAlphaAtomList == null || cAlphaAtomList.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: No C-alpha atoms in structure");
            return new HashMap<>();
        }

        // Pre-build index map for O(1) lookup — replaces O(N) indexOf calls
        final int cAlphaCount = cAlphaAtomList.size();
        Map<Atom, Integer> cAlphaIndexMap = new HashMap<>(cAlphaCount * 2);
        for (int i = 0; i < cAlphaCount; i++) {
            cAlphaIndexMap.put(cAlphaAtomList.get(i), i);
        }

        Residue resPrev = selCalphaTunnelList.get(selCalphaTunnelList.size() - 1).getResidue();
        int initialSnapId = initialSnapshotId();
        for (Atom atom : selCalphaTunnelList) {
            // ============ NEW: Null check for atom ============
            if (atom == null) {
                continue;
            }

            res = atom.getResidue();
            if (res == null) {
                continue;
            }

            // ============ NEW: Null check for chain ============
            Chain atomChain = atom.getChain();
            if (atomChain == null) {
                continue;
            }

            if (!res.isSolvent() && res.isAminoAcid()
                    && this.chains.contains(atom.getChain())
                    && res.getId() != resPrev.getId()
                    && nmaController.getAtomIsAlternateLocationMatching(atom)) {
                Integer idLookup = cAlphaIndexMap.get(atom);
                if (idLookup == null) {
                    log.warn("localCompSnapshotRebuildSC: Atom " + atom
                            + " (residue " + atom.getResidue() + ") not found in Cα index map — skipping");
                    resPrev = res;
                    continue;
                }
                id = idLookup;
                if (id == 0 || id == 1 /*|| id == 2*/) {
                    refs = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(1), cAlphaAtomList.get(2), cAlphaAtomList.get(3), cAlphaAtomList.get(4)};
                } else if ((id == cAlphaAtomList.size() - 1) || (id == cAlphaAtomList.size() - 2) /*|| (id == cAlphaAtomList.size() - 3)*/) {
                    refs = new Atom[]{cAlphaAtomList.get(cAlphaAtomList.size() - 5), cAlphaAtomList.get(cAlphaAtomList.size() - 4),
                        cAlphaAtomList.get(cAlphaAtomList.size() - 3),
                        cAlphaAtomList.get(cAlphaAtomList.size() - 2),
                        cAlphaAtomList.get(cAlphaAtomList.size() - 1)};
                } else {
                    refs = new Atom[]{cAlphaAtomList.get(id - 2), cAlphaAtomList.get(id - 1), atom, cAlphaAtomList.get(id + 1), cAlphaAtomList.get(id + 2)};
                }
                int cptAtom = 0;
                for (Atom atomRefs : refs) {
                    ref[cptAtom] = atomRefs.getPosition();
                    ref[cptAtom + 1] = atomRefs.getPosition(initialSnapId);
                    ref[cptAtom + 2] = atomRefs.getPosition(initialSnapId);
                    ref[cptAtom + 3] = atomRefs.getPosition(initialSnapId);
                    cptAtom += 4;
                }
                int cpt = 0;

                Map<Atom, Vector3f> caSnapPosMap = this.computeSnapshot(Arrays.asList(refs), nma1, floatList);
                for (Atom atomRefs : refs) {
                    ref2[cpt] = caSnapPosMap.get(atomRefs);
                    ref2[cpt + 1] = caSnapPosMap.get(atomRefs);
                    ref2[cpt + 2] = caSnapPosMap.get(atomRefs);
                    ref2[cpt + 3] = caSnapPosMap.get(atomRefs);
                    cpt += 4;
                }
                CombinatorialExtensions ce = new CombinatorialExtensions();

                StructureAlignment sa = ce.align(ref2, ref);
                Vector3f translationA = sa.getTranslationA();
                Vector3f translationB = sa.getTranslationB();
                Matrix4f rotationB = sa.getRotationMatrix();

                // Transform the whole residue of the 1st atom;
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure) != null && nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atRes : allResAtoms) {
                    if (!atRes.isAlphaCarbon()) {
                        //  Translating the position by translationB
                        Vector3f tempVec = new Vector3f(atRes.getPosition(initialSnapId).x + translationB.x,
                                atRes.getPosition(initialSnapId).y + translationB.y,
                                atRes.getPosition(initialSnapId).z + translationB.z);

                        // Rotating the vector by rotationB
                        rotationB.transform(tempVec);

                        // Translating the vector by inverse translationA
                        tempVec.x -= translationA.x;
                        tempVec.y -= translationA.y;
                        tempVec.z -= translationA.z;
                        resultVecMap.put(atRes, tempVec);
                    } else if (nmaController.getAtomIsAlternateLocationMatching(atRes)) {
                        resultVecMap.put(atRes, new Vector3f(caSnapPosMap.get(atRes).x,
                                caSnapPosMap.get(atRes).y,
                                caSnapPosMap.get(atRes).z));
                    }
                }
            } else /*if (atom.getAlternateLocation() != atom.getResidue().getPreferredAlternateLocation())*/ {
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure) != null && nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atResN : allResAtoms) {
                    resultVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            }
            resPrev = res;
        }
        /*else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain())) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atResN : allResAtoms) {
                    resultVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            } else if (res.getAlphaCarbon() == null) {
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atResN : allResAtoms) {
                    resultVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            } */
        return resultVecMap;
    }

    /**
     * Full-structure side-chain reconstruction via local mass-weighted Kabsch
     * superposition. Mirrors rebuildSCReloadedRMSReworked's all-atom iteration
     * (solvent / non-AA / other-chain atoms copied unchanged; preferred
     * alternate location honoured) but replaces the Kearsley quaternion fit
     * with KabschAlignment. Window width = 1 + 2*span Cα atoms.
     */
    public HashMap<Atom, Vector3f> rebuildSCKabsch(
            Map<Atom, Vector3f> calphaModePosMap,
            List<Atom> cAlphaAtomsByChainList,
            int span) throws IOException, IncompleteDataException {

        resetDiagnostics();

        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();
        List<Atom> structureAllAtoms = nmaController.getStructureAllAtoms(this.structure);
        Residue previousResidue = getPreviousResidue(structureAllAtoms);
        int initialSnapId = initialSnapshotId();
        List<String> chainIds = this.chains.stream().map(Chain::getIdentifier).collect(Collectors.toList());

        // Mass data once for the whole structure, of this sweep's chains; null-safe downstream.
        Map<Residue, Double> massDataMap = nmaController.getMassesDataByStruct(this.structure, chainIds);

        // Every atom enters the frame: a node's CA (NetworkNodes) runs the Kabsch window and places every atom of its
        // residue; every atom of a residue that is no node is copied at its initial place.
        int rebuilt = 0;
        for (Atom atom : structureAllAtoms) {
            if ((++rebuilt & 255) == 0) {
                stopIfCancelled("sweep.rebuild");
            }
            Residue currentResidue = atom.getResidue();

            if (NetworkNodes.isNodeCa(atom, chainIds)) {
                processAlphaCarbonKabsch(atom, currentResidue, previousResidue, initialSnapId,
                        calphaModePosMap, cAlphaAtomsByChainList, span, massDataMap, returnVecMap);
                previousResidue = currentResidue;
            } else if (shouldAddResidueAtoms(currentResidue, atom)) {
                addResidueAtoms(currentResidue, initialSnapId, returnVecMap);
            }
        }
        return returnVecMap;
    }

    private void processAlphaCarbonKabsch(Atom alphaCarbon, Residue residue, Residue previousResidue,
            int initialSnapId, Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList,
            int span, Map<Residue, Double> massDataMap, HashMap<Atom, Vector3f> returnVecMap)
            throws IncompleteDataException {

        if (isEligibleAlphaCarbon(alphaCarbon, residue, previousResidue)) {
            char preferredAltLoc = residue.getPreferredAlternateLocation();
            Atom preferredAlphaCarbon = (alphaCarbon.getAlternateLocation() == preferredAltLoc
                    || alphaCarbon.getAlternateLocation() == '\0')
                    ? alphaCarbon
                    : residue.getAtoms().stream()
                            .filter(a -> a.isAlphaCarbon()
                            && (a.getAlternateLocation() == preferredAltLoc || a.getAlternateLocation() == '\0'))
                            .findFirst()
                            .orElse(alphaCarbon);
            // A residue merged from two insertion codes has a second CA, no node: it moves with the residue
            List<Atom> otherAlphaCarbons = residue.getAtoms().stream()
                    .filter(a -> a.isAlphaCarbon() && a != preferredAlphaCarbon)
                    .collect(Collectors.toList());

            int id = cAlphaAtomsByChainList.indexOf(preferredAlphaCarbon);
            if (id < 0) {
                throw new IncompleteDataException("processAlphaCarbonKabsch: preferredAlphaCarbon "
                        + preferredAlphaCarbon + " not found in cAlphaAtomsByChainList for residue "
                        + residue.getId() + " in structure " + this.structure.getName()
                        + ". Stale atom list or chain mismatch.");
            }
            if (!calphaModePosMap.containsKey(preferredAlphaCarbon)) {
                throw new IncompleteDataException("processAlphaCarbonKabsch: preferredAlphaCarbon "
                        + preferredAlphaCarbon + " not found in calphaModePosMap for residue "
                        + residue.getId() + " in structure " + this.structure.getName()
                        + ". Displacement computation produced no position for this Cα.");
            }

            KabschAlignment alignment = buildKabschForWindow(
                    id, cAlphaAtomsByChainList, calphaModePosMap, initialSnapId, span, massDataMap);

            if (alignment == null) {
                // Degenerate / missing-position window — copy originals rather than abort the snapshot.
                Vector3f caDisp = calphaModePosMap.get(preferredAlphaCarbon);
                Vector3f caUndef = preferredAlphaCarbon.getPosition(initialSnapId);
                Vector3f delta = (caDisp != null && caUndef != null)
                        ? new Vector3f(caDisp.x - caUndef.x, caDisp.y - caUndef.y, caDisp.z - caUndef.z)
                        : new Vector3f(0f, 0f, 0f);
                for (Atom atRes : getAllResidueAtoms(residue)) {
                    Vector3f origPos = atRes.getPosition(initialSnapId);
                    if (origPos != null) {
                        if (atRes == preferredAlphaCarbon && caDisp != null) {
                            returnVecMap.put(atRes, new Vector3f(caDisp));
                        } else {
                            returnVecMap.put(atRes, new Vector3f(origPos.x + delta.x, origPos.y + delta.y, origPos.z + delta.z));
                        }
                    }
                }
                return;
            }

            applyTransformationToResidueKabsch(calphaModePosMap, residue, initialSnapId,
                    alignment, returnVecMap, preferredAlphaCarbon, preferredAltLoc);
            for (Atom otherAlphaCarbon : otherAlphaCarbons) {
                returnVecMap.put(otherAlphaCarbon, alignment.transform(otherAlphaCarbon.getPosition(initialSnapId)));
            }
        } else {
            addAlternateLocationAlphaCarbon(alphaCarbon, initialSnapId, returnVecMap);
        }
    }

    private KabschAlignment buildKabschForWindow(int id, List<Atom> cAlphaAtomsByChainList,
            Map<Atom, Vector3f> calphaModePosMap, int initialSnapId, int span,
            Map<Residue, Double> massDataMap) {

        final int cAlphaCount = cAlphaAtomsByChainList.size();
        if (cAlphaCount < 3) {
            return null;  // KabschAlignment requires >= 3 points
        }

        // the one rule of every path: five C-alpha atoms of the residue's own chain, shifted inward at its ends
        int[] neighborIndices = windowInChain(cAlphaAtomsByChainList, id, span);
        final int neighborCount = neighborIndices.length;
        if (neighborCount < 3) {
            return null;  // a chain of one or two C-alpha atoms: the residue moves with its own C-alpha
        }

        double[][] originalPoints = new double[neighborCount][3];
        double[][] displacedPoints = new double[neighborCount][3];
        double[] masses = new double[neighborCount];
        final double defaultMass = 110.0;

        for (int i = 0; i < neighborCount; i++) {
            Atom refAtom = cAlphaAtomsByChainList.get(neighborIndices[i]);

            Vector3f origPos = refAtom.getPosition(initialSnapId);
            if (origPos == null) {
                return null;
            }
            originalPoints[i][0] = origPos.x;
            originalPoints[i][1] = origPos.y;
            originalPoints[i][2] = origPos.z;

            Vector3f dispPos = calphaModePosMap.get(refAtom);
            if (dispPos == null) {
                displacedPoints[i][0] = origPos.x;
                displacedPoints[i][1] = origPos.y;
                displacedPoints[i][2] = origPos.z;
            } else {
                displacedPoints[i][0] = dispPos.x;
                displacedPoints[i][1] = dispPos.y;
                displacedPoints[i][2] = dispPos.z;
            }

            if (massDataMap != null) {
                Double m = massDataMap.get(refAtom.getResidue());
                masses[i] = (m != null) ? m : defaultMass;
            } else {
                masses[i] = defaultMass;
            }
        }

        // original -> displaced; transform() then carries original side-chain atoms into the displaced frame
        KabschAlignment alignment = KabschAlignment.alignWeighted(originalPoints, displacedPoints, masses);

        // ===== Conditioning diagnostics (gated; off in production) =====
        if (diagnosticsEnabled && diagnosticResidueCount < MAX_DIAGNOSTIC_RESIDUES) {
            diagnosticResidueCount++;
            double rmsd = alignment.getRMSD();
            double gap = KabschAlignment.eigenGapRatio(originalPoints, displacedPoints, masses);
            log.info(String.format(
                    "[KABSCH_DIAG] Cα id=%d span=%d  RMSD=%.4f A  eigenGapRatio=%.4f%s",
                    id, span, rmsd, gap,
                    (gap < 1e-2 ? "  <-- near-degenerate window: rotation axis ill-determined" : "")));
        }

        return alignment;
    }

    /**
     * Computes side-chain positions by local superposition using Kabsch SVD.
     *
     * <p>
     * For each tunnel-lining residue, finds the optimal rotation/translation
     * that superimposes the displaced Cα atoms onto their original positions,
     * then applies that transformation to the side-chain atoms.</p>
     *
     * <p>
     * <b>Optimizations:</b></p>
     * <ul>
     * <li>Kabsch SVD instead of CombinatorialExtensions (10-20× faster per
     * alignment)</li>
     * <li>Pre-computed Cα displacements (avoids redundant computeSnapshot
     * calls)</li>
     * <li>Pre-built index map for O(1) Cα lookup</li>
     * <li>Reused arrays for Kabsch input (avoids per-residue allocation)</li>
     * </ul>
     *
     * @param selCalphaTunnelList List of Cα atoms lining the tunnel
     * @param nma1 List of normal modes to apply
     * @param floatList Amplitude coefficients for each mode
     * @return Map of atom to displaced position
     */
    public HashMap<Atom, Vector3f> localCompSnapshotRebuildSC(
            List<Atom> selCalphaTunnelList,
            List<NMA> nma1,
            List<Float> floatList) throws IOException, IncompleteDataException {
        return localCompSnapshotRebuildSC(selCalphaTunnelList, nma1, floatList, null);
    }

    /**
     * As {@link #localCompSnapshotRebuildSC(List, List, List)}, with the chains a chart's request took when it was made
     * (a shared exploration's chains change with the next chart, Suggest or chain set taken back); null: this
     * exploration's own chains, as before.
     */
    public HashMap<Atom, Vector3f> localCompSnapshotRebuildSC(
            List<Atom> selCalphaTunnelList,
            List<NMA> nma1,
            List<Float> floatList,
            List<Chain> requestChains) throws IOException, IncompleteDataException {
        final List<Chain> rebuildChains = requestChains != null ? requestChains : this.chains;

        // Reset diagnostics at start of each call
        resetDiagnostics();

        // ========== Early validation ==========
        if (this.structure == null) {
            log.warn("localCompSnapshotRebuildSC: Structure is null - aborting");
            return new HashMap<>();
        }

        if (selCalphaTunnelList == null || selCalphaTunnelList.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: Empty atom list - aborting");
            return new HashMap<>();
        }

        if (rebuildChains == null || rebuildChains.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: No chains defined - aborting");
            return new HashMap<>();
        }

        List<Atom> cAlphaAtomList = this.structure.getCAlphaAtoms().stream().filter(NetworkNodes::isChainCa).collect(Collectors.toList());
        if (cAlphaAtomList == null || cAlphaAtomList.isEmpty()) {
            log.warn("localCompSnapshotRebuildSC: No C-alpha atoms in structure");
            return new HashMap<>();
        }

        final int cAlphaCount = cAlphaAtomList.size();
        if (cAlphaCount < 5) {
            log.warn("localCompSnapshotRebuildSC: Need at least 5 Cα atoms for alignment, found " + cAlphaCount);
            return new HashMap<>();
        }

        HashMap<Atom, Vector3f> resultVecMap = new HashMap<>();
        int initialSnapId = initialSnapshotId();

        // ========== IMPROVEMENT 1: Pre-build Cα index map for O(1) lookup ==========
        Map<Atom, Integer> cAlphaIndexMap = new HashMap<>(cAlphaCount * 2);
        for (int i = 0; i < cAlphaCount; i++) {
            cAlphaIndexMap.put(cAlphaAtomList.get(i), i);
        }

        // ========== IMPROVEMENT 2: Pre-compute ALL Cα displaced positions ONCE ==========
        // This avoids calling computeSnapshot repeatedly for overlapping neighbor sets
        Map<Atom, Vector3f> allCalphaDisplacedPositions = this.computeSnapshot(cAlphaAtomList, nma1, floatList, rebuildChains);

        // Get configurable neighbor count (span = Cα alignment window half-width).
        // The window is now CHAIN-AWARE and therefore VARIABLE length (truncated at
        // chain boundaries / termini), so the Kabsch input arrays are sized per
        // residue below rather than once with the fixed 1 + 2*span.
        final int neighborSpan = kabschNeighborSpan;

        // Get mass data for weighted alignment, of the rebuild's own chains (the request's)
        List<String> chainIds = rebuildChains.stream().map(Chain::getIdentifier).collect(Collectors.toList());
        Map<Residue, Double> massDataMap = nmaController.getMassesDataByStruct(this.structure, chainIds);
        final double defaultMass = 110.0;  // Average amino acid mass as fallback

        // Track processed residues to avoid duplicates
        Residue resPrev = selCalphaTunnelList.get(selCalphaTunnelList.size() - 1).getResidue();

        for (Atom atom : selCalphaTunnelList) {
            if (atom == null) {
                continue;
            }

            Residue res = atom.getResidue();
            if (res == null) {
                continue;
            }

            Chain atomChain = atom.getChain();
            if (atomChain == null) {
                continue;
            }

            // Check if this residue should be processed with SC rebuild: a node's CA (NetworkNodes)
            if (NetworkNodes.isNodeCa(atom, chainIds)
                    && res.getId() != resPrev.getId()) {

                Integer idLookup = cAlphaIndexMap.get(atom);
                if (idLookup == null) {
                    log.warn("localCompSnapshotRebuildSC: Atom " + atom
                            + " (residue " + res + ") not found in Cα index map — skipping");
                    resPrev = res;
                    continue;
                }

                int id = idLookup;

                // ========== Get neighbor Cα atoms (CHAIN-AWARE, variable length) ==========
                // Restricts the alignment window to the central residue's own chain so
                // the local rigid frame is never contaminated by a different chain's Cα
                // (which may be unmoved, if the NMA did not cover it, or moving as a
                // different rigid body). Near a chain terminus the window is shorter.
                int[] neighborIndices = windowInChain(cAlphaAtomList, id, neighborSpan);
                int win = neighborIndices.length;

                // Kabsch needs >= 3 non-collinear points to determine a rotation.
                // A window this short only happens for a chain fragment of 1-2 Cα;
                // fall back to freezing the residue (copy original positions), which
                // matches the non-processed branch's conservative behaviour.
                if (win < 3) {
                    // Chain fragment too short for a Kabsch rotation (needs >= 3 non-collinear points).
                    // Do NOT freeze the residue at its original position: that asserts zero motion for a
                    // backbone we DID displace, biasing the sphere toward closed and (in the signed
                    // ranking) diluting the per-sphere mean. Instead translate the whole residue rigidly
                    // by its OWN Calpha displacement -- the honest degraded estimate: the residue moves
                    // with its backbone, only the side-chain rotation is dropped (we lack the points to
                    // determine it).  d_atom = orig_atom + (d_Calpha - orig_Calpha), so the Calpha itself
                    // lands on its computed displaced position. This matches the equivalent branch in
                    // NMAController.computeKabschSCRebuild, keeping Tier 2 and Tier 3 consistent.
                    Vector3f caDisp = allCalphaDisplacedPositions.get(atom); // 'atom' is this residue's Calpha
                    Vector3f caOrig = atom.getPosition(initialSnapId);
                    List<Atom> shortResAtoms = getResidueAtoms(res);
                    if (caDisp != null && caOrig != null) {
                        log.warn("localCompSnapshotRebuildSC: chain-aware window has only " + win
                                + " Cα for residue " + res + " (near a chain terminus) — rigid Cα translation");
                        float tx = caDisp.x - caOrig.x;
                        float ty = caDisp.y - caOrig.y;
                        float tz = caDisp.z - caOrig.z;
                        for (Atom atShort : shortResAtoms) {
                            Vector3f origPos = atShort.getPosition(initialSnapId);
                            if (origPos != null) {
                                resultVecMap.put(atShort,
                                        new Vector3f(origPos.x + tx, origPos.y + ty, origPos.z + tz));
                            }
                        }
                    } else {
                        // Calpha displacement unavailable (should not happen for a computed-chain residue):
                        // fall back to the previous conservative freeze at original positions.
                        log.warn("localCompSnapshotRebuildSC: chain-aware window has only " + win
                                + " Cα for residue " + res + " and no Cα displacement — freezing residue");
                        for (Atom atShort : shortResAtoms) {
                            Vector3f origPos = atShort.getPosition(initialSnapId);
                            if (origPos != null) {
                                resultVecMap.put(atShort, new Vector3f(origPos.x, origPos.y, origPos.z));
                            }
                        }
                    }
                    resPrev = res;
                    continue;
                }

                // Per-residue Kabsch input arrays (window length varies near boundaries)
                double[][] originalPoints = new double[win][3];
                double[][] displacedPoints = new double[win][3];
                double[] masses = new double[win];

                // ========== Build point arrays for Kabsch alignment ==========
                boolean validAlignment = true;
                for (int i = 0; i < win; i++) {
                    Atom refAtom = cAlphaAtomList.get(neighborIndices[i]);

                    // Original position
                    Vector3f origPos = refAtom.getPosition(initialSnapId);
                    if (origPos == null) {
                        validAlignment = false;
                        break;
                    }
                    originalPoints[i][0] = origPos.x;
                    originalPoints[i][1] = origPos.y;
                    originalPoints[i][2] = origPos.z;

                    // Displaced position (from pre-computed map)
                    Vector3f dispPos = allCalphaDisplacedPositions.get(refAtom);
                    if (dispPos == null) {
                        // Fallback to original if not in displaced map
                        displacedPoints[i][0] = origPos.x;
                        displacedPoints[i][1] = origPos.y;
                        displacedPoints[i][2] = origPos.z;
                    } else {
                        displacedPoints[i][0] = dispPos.x;
                        displacedPoints[i][1] = dispPos.y;
                        displacedPoints[i][2] = dispPos.z;
                    }

                    // Get mass for this residue
                    if (massDataMap != null) {
                        Double mass = massDataMap.get(refAtom.getResidue());
                        masses[i] = (mass != null) ? mass : defaultMass;
                    } else {
                        masses[i] = defaultMass;
                    }
                }

                if (!validAlignment) {
                    // B3: a reference Cα lacked coordinates at the initial snapshot, so no reliable
                    // rotation can be built. This is the SAME situation as a short window (B2): the
                    // central residue's backbone WAS computed, only the rotation is unavailable. Translate
                    // the residue rigidly by its own Cα displacement instead of dropping it, matching B2
                    // and the equivalent branch in NMAController.computeKabschSCRebuild (Tier 2).
                    Vector3f caDispInv = allCalphaDisplacedPositions.get(atom); // central residue's Cα
                    Vector3f caOrigInv = atom.getPosition(initialSnapId);
                    List<Atom> invalidResAtoms = getResidueAtoms(res);
                    if (caDispInv != null && caOrigInv != null) {
                        log.warn("localCompSnapshotRebuildSC: invalid alignment for residue " + res
                                + " (missing reference position) — rigid Cα translation");
                        float txInv = caDispInv.x - caOrigInv.x;
                        float tyInv = caDispInv.y - caOrigInv.y;
                        float tzInv = caDispInv.z - caOrigInv.z;
                        for (Atom atInv : invalidResAtoms) {
                            Vector3f origPos = atInv.getPosition(initialSnapId);
                            if (origPos != null) {
                                resultVecMap.put(atInv,
                                        new Vector3f(origPos.x + txInv, origPos.y + tyInv, origPos.z + tzInv));
                            }
                        }
                    } else {
                        // Central Cα also lacks coordinates — nothing reliable to emit; omit (as before).
                        log.warn("localCompSnapshotRebuildSC: invalid alignment for residue " + res
                                + " and no Cα displacement — skipping");
                    }
                    resPrev = res;
                    continue;
                }

                // ========== IMPROVEMENT 3: Use mass-weighted Kabsch ==========
                // Kabsch finds optimal rotation R and translation t such that:
                // original → displaced (transforms source points to target positions)
                // Mass weighting ensures physically correct alignment consistent with NMA
                KabschAlignment alignment = KabschAlignment.alignWeighted(originalPoints, displacedPoints, masses);

                // ========== Transform all atoms of this residue ==========
                List<Atom> allResAtoms = getResidueAtoms(res);

                boolean firstSCAtom = true;  // For diagnostic logging

                for (Atom atRes : allResAtoms) {
                    if (!atRes.isAlphaCarbon()) {
                        Vector3f origAtomPos = atRes.getPosition(initialSnapId);
                        if (origAtomPos != null) {
                            Vector3f transformed = alignment.transform(
                                    origAtomPos.x, origAtomPos.y, origAtomPos.z);
                            resultVecMap.put(atRes, transformed);

                            // ========== DIAGNOSTIC LOGGING ==========
                            if (firstSCAtom && diagnosticsEnabled) {
                                logKabschDiagnostics(
                                        res.getId(),
                                        originalPoints,
                                        displacedPoints,
                                        alignment,
                                        atRes,
                                        origAtomPos,
                                        transformed);
                                firstSCAtom = false;
                            }
                        }
                    } else if (atRes != atom) {
                        // a Cα of the residue that is not its node (a merged residue's second Cα, or a non-preferred
                        // alternate location's): it moves with its residue, as the trajectory's rebuild moves it
                        Vector3f origPos = atRes.getPosition(initialSnapId);
                        if (origPos != null) {
                            resultVecMap.put(atRes, alignment.transform(origPos.x, origPos.y, origPos.z));
                        }
                    } else if (nmaController.getAtomIsAlternateLocationMatching(atRes)) {
                        // Cα atom: use directly from pre-computed displaced positions
                        Vector3f dispPos = allCalphaDisplacedPositions.get(atRes);
                        if (dispPos != null) {
                            resultVecMap.put(atRes, new Vector3f(dispPos.x, dispPos.y, dispPos.z));
                        } else {
                            Vector3f origPos = atRes.getPosition(initialSnapId);
                            if (origPos != null) {
                                resultVecMap.put(atRes, new Vector3f(origPos.x, origPos.y, origPos.z));
                            }
                        }
                    }
                }

            }
            // Not-processed residues are now OMITTED rather than copied at their original positions.
            // This single change closes two residuals and makes the emitted atom set match
            // NMAController.computeKabschSCRebuild (Tier 2), which already drops these via early continues:
            //
            //   (1) WRONG CHAIN / SOLVENT / NON-AMINO-ACID — the NMA did not compute this residue's
            //       motion, so emitting it at d = 0 falsely asserts "this wall atom does not move",
            //       biasing the sphere toward closed and diluting the signed per-sphere mean. The
            //       multi-chain case is already gated by warnIfLiningSpansUncomputedChains (needs NMA
            //       on the complex); excluding the atom is the honest posture, not zero-filling it.
            //
            //   (2) DUPLICATE Cα — a residue whose Cα appears twice (alt-locs) fails the main filter's
            //       res.getId() != resPrev.getId() check on its second occurrence and used to fall here,
            //       OVERWRITING the real displacement emitted on the first occurrence with a zero.
            //       Omitting leaves the first occurrence's genuine displacement intact.
            //
            // Downstream, both the overlap loops and compSphereVecLocal skip any atom absent from this
            // map, so omission is handled gracefully; for a single-chain interior tunnel (e.g. 4TPO) this
            // branch is never entered and the result is byte-identical.

            resPrev = res;
        }

        return resultVecMap;
    }

    /**
     * Returns true iff two Cα atoms belong to the same chain (null-safe, by
     * chain identifier, with reference-identity fallback). Single-chain
     * structures trivially satisfy this for every pair.
     */
    private boolean sameChain(Atom a, Atom b) {
        if (a == null || b == null) {
            return false;
        }
        Chain ca = a.getChain();
        Chain cb = b.getChain();
        if (ca == null || cb == null) {
            return false;
        }
        String ia = ca.getIdentifier();
        String ib = cb.getIdentifier();
        if (ia == null || ib == null) {
            return ca == cb; // fall back to reference identity if identifiers missing
        }
        return ia.equals(ib);
    }

    /**
     * The window of C-alpha atoms whose fit places a residue's other atoms, one rule for every path (the trajectory and
     * the export, the SNMV and the CNMV, Suggest): 2 * span + 1 consecutive C-alpha atoms of the residue's own chain in
     * the list, centred on it, shifted inward at the chain's two ends so that it keeps its size, never an atom of another
     * chain. A chain with fewer C-alpha atoms in the list gives all of them (three or four; under three the residue moves
     * with its own C-alpha). A break inside a chain is not looked for: the list's neighbours are taken across it.
     *
     * @param cAlphaList the C-alpha atoms, chain-grouped and residue-ordered
     * @param centerIndex the residue's C-alpha in the list
     * @param span neighbours on each side
     * @return ascending indices into the list, the window
     */
    public static int[] windowInChain(List<Atom> cAlphaList, int centerIndex, int span) {
        if (cAlphaList == null || centerIndex < 0 || centerIndex >= cAlphaList.size()) {
            return new int[0];
        }
        final int size = 2 * span + 1;
        Atom center = cAlphaList.get(centerIndex);
        // the chain's bounds, looked for no further than one window from the centre
        int lo = centerIndex;
        while (lo > 0 && centerIndex - lo < size - 1 && sameChainOf(center, cAlphaList.get(lo - 1))) {
            lo--;
        }
        int hi = centerIndex;
        while (hi < cAlphaList.size() - 1 && hi - centerIndex < size - 1 && sameChainOf(center, cAlphaList.get(hi + 1))) {
            hi++;
        }
        int start;
        int count;
        if (hi - lo + 1 <= size) {
            start = lo;
            count = hi - lo + 1;
        } else {
            start = Math.max(lo, Math.min(centerIndex - span, hi - size + 1));
            count = size;
        }
        int[] indices = new int[count];
        for (int i = 0; i < count; i++) {
            indices[i] = start + i;
        }
        return indices;
    }

    /** Two atoms of one chain: by the chain's identifier, or the chain itself when one has none. */
    private static boolean sameChainOf(Atom a, Atom b) {
        if (a == null || b == null || a.getChain() == null || b.getChain() == null) {
            return false;
        }
        String ia = a.getChain().getIdentifier();
        String ib = b.getChain().getIdentifier();
        if (ia == null || ib == null) {
            return a.getChain() == b.getChain();
        }
        return ia.equals(ib);
    }

    /**
     * Chain-aware replacement for getNeighborIndices: collects up to
     * {@code span} sequence-consecutive Cα on each side of {@code centerIndex},
     * but STOPS at the first chain boundary in each direction so the alignment
     * window never crosses chains. Assumes cAlphaAtomList is residue-ordered
     * and chain-grouped (as produced by Structure.getCAlphaAtoms()). The
     * returned indices are ascending and always include {@code centerIndex}.
     * Near a terminus or boundary the window is simply shorter; the caller must
     * handle a variable-length result (and guard windows shorter than 3 before
     * calling Kabsch).
     *
     * @param centerIndex index into cAlphaAtomList of the central residue's Cα
     * @param cAlphaAtomList the full (chain-grouped) Cα list
     * @param span neighbours requested on each side (1 + 2*span max total)
     * @return ascending indices of the same-chain window, including centerIndex
     */
    private int[] getNeighborIndicesChainAware(
            int centerIndex, List<Atom> cAlphaAtomList, int span) {

        if (cAlphaAtomList == null || cAlphaAtomList.isEmpty()
                || centerIndex < 0 || centerIndex >= cAlphaAtomList.size()) {
            return new int[0];
        }

        Atom center = cAlphaAtomList.get(centerIndex);

        // Walk left while same chain and within span.
        int left = centerIndex;
        for (int k = 0; k < span; k++) {
            int cand = left - 1;
            if (cand < 0 || !sameChain(center, cAlphaAtomList.get(cand))) {
                break;
            }
            left = cand;
        }

        // Walk right while same chain and within span.
        int right = centerIndex;
        for (int k = 0; k < span; k++) {
            int cand = right + 1;
            if (cand >= cAlphaAtomList.size() || !sameChain(center, cAlphaAtomList.get(cand))) {
                break;
            }
            right = cand;
        }

        int n = right - left + 1;
        int[] indices = new int[n];
        for (int i = 0; i < n; i++) {
            indices[i] = left + i;
        }
        return indices;
    }

    /**
     * Gets the indices of neighboring Cα atoms for local alignment. Handles
     * edge cases at the start and end of the protein chain.
     *
     * @param centerIndex Index of the central Cα atom
     * @param totalCount Total number of Cα atoms in the structure
     * @param span Number of neighbors on each side (1-4)
     * @return Array of neighbor indices
     */
    private int[] getNeighborIndices(int centerIndex, int totalCount, int span) {
        int neighborCount = 1 + 2 * span;
        int[] indices = new int[neighborCount];

        // Calculate the ideal range
        int idealStart = centerIndex - span;
        int idealEnd = centerIndex + span;

        // Handle edge cases
        int actualStart, actualEnd;

        if (idealStart < 0) {
            // Near the start of the chain - shift window right
            actualStart = 0;
            actualEnd = Math.min(neighborCount - 1, totalCount - 1);
        } else if (idealEnd >= totalCount) {
            // Near the end of the chain - shift window left
            actualEnd = totalCount - 1;
            actualStart = Math.max(0, totalCount - neighborCount);
        } else {
            // Normal case - window fits
            actualStart = idealStart;
            actualEnd = idealEnd;
        }

        // Fill the indices array
        for (int i = 0; i < neighborCount; i++) {
            indices[i] = Math.min(actualStart + i, totalCount - 1);
        }

        return indices;
    }

    /**
     * Overload for backward compatibility - uses default span of 2.
     */
    private int[] getNeighborIndices(int centerIndex, int totalCount) {
        return getNeighborIndices(centerIndex, totalCount, 2);
    }

    /**
     * Gets all atoms for a residue, handling alternate locations.
     */
    private List<Atom> getResidueAtoms(Residue res) {
        if (nmaController.getIsStructAlternateMap().get(this.structure) != null
                && nmaController.getIsStructAlternateMap().get(this.structure)) {
            return new ArrayList<>(res.getAllAtoms());
        } else {
            return new ArrayList<>(res.getAtoms());
        }
    }

    /**
     * Feature flag to use Kabsch alignment instead of CombinatorialExtensions.
     * Set to true to test Kabsch algorithm for trajectory visualization.
     */
    private static volatile boolean useKabschForTrajectory = false;

    /**
     * Enable/disable Kabsch algorithm for trajectory computation.
     *
     * @param enable true to use Kabsch, false to use CE (default)
     */
    public static void setUseKabschForTrajectory(boolean enable) {
        useKabschForTrajectory = enable;
        Logger.getLogger(ModeTrajectory.class.getName()).info(
                "Kabsch for trajectory: " + (enable ? "ENABLED" : "DISABLED"));
    }

    /**
     * Check if Kabsch is enabled for trajectory computation.
     */
    public static boolean isUseKabschForTrajectory() {
        return useKabschForTrajectory;
    }

    @Deprecated  // Legacy SC rebuild behind useKabschForTrajectory; caller was the commented-out else branch
    public HashMap<Atom, Vector3f> rebuildSCReloaded(
            Map<Atom, Vector3f> calphaModePosMap,
            List<Atom> cAlphaAtomList,
            int atomSpanFromMiddle,
            int atomRepeat) throws IOException {

        // Use configurable neighbor span when Kabsch is enabled
        final int effectiveSpan = useKabschForTrajectory ? kabschNeighborSpan : atomSpanFromMiddle;
        final int totalNumberAtomsInSpan = 1 + (2 * effectiveSpan);

        // Local variables
        Atom[] refs;
        Atom[] refs2;

        List<Integer> listOfIdNbAtoms = IntStream.range(0, totalNumberAtomsInSpan)
                .boxed().collect(Collectors.toList());

        Vector3f[] ref = new Vector3f[totalNumberAtomsInSpan];
        Vector3f[] ref2 = new Vector3f[totalNumberAtomsInSpan];

        // Mass data for weighted alignment
        Map<Residue, Double> massDataMap = null;
        double[] masses = null;
        if (useKabschForTrajectory) {
            massDataMap = nmaController.getMassesDataByStruct(this.structure, this.chains == null ? null
                    : this.chains.stream().map(Chain::getIdentifier).collect(Collectors.toList()));
            masses = new double[totalNumberAtomsInSpan];
        }
        final double defaultMass = 110.0;  // Average amino acid mass

        Residue res;
        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();

        int id = 0;
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            allAtoms = new ArrayList<>(this.structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(this.structure.getAtoms());
        }

        Residue resPrev = Residue.newInstance(
                allAtoms.get(allAtoms.size() - 1).getResidue(),
                allAtoms.get(allAtoms.size() - 1).getChain());
        int initialSnapId = initialSnapshotId();

        for (Atom atom : allAtoms) {
            res = atom.getResidue();
            if (atom.isAlphaCarbon()) {
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain())
                        && res.getId() != resPrev.getId()
                        && nmaController.getAtomIsAlternateLocationMatching(atom)) {

                    id = cAlphaAtomList.indexOf(atom);

                    // ============ FIX: Use effectiveSpan consistently for ALL edge cases ============
                    List<Integer> spanListEdgeStart = IntStream.rangeClosed(0, effectiveSpan - 1)
                            .boxed().collect(Collectors.toList());
                    // FIX: was using atomSpanFromMiddle for end edge — now uses effectiveSpan
                    int end = cAlphaAtomList.size();
                    int start = end - effectiveSpan;
                    List<Integer> spanListEdgeEnd = IntStream.range(start, end)
                            .map(i -> start + (end - 1 - i)).boxed().collect(Collectors.toList());

                    refs = new Atom[totalNumberAtomsInSpan];
                    refs2 = new Atom[totalNumberAtomsInSpan];

                    // Start edge case
                    if (spanListEdgeStart.contains(id)) {
                        List<Integer> listFirstEdge = new ArrayList<>();
                        listFirstEdge.addAll(spanListEdgeStart);
                        listFirstEdge.add(effectiveSpan);
                        listFirstEdge.addAll(IntStream.rangeClosed(effectiveSpan + 1, 2 * effectiveSpan)
                                .boxed().collect(Collectors.toList()));
                        for (int i : listFirstEdge) {
                            if (i >= 0 && i < cAlphaAtomList.size()) {
                                refs[i] = cAlphaAtomList.get(i);
                                refs2[i] = cAlphaAtomList.get(i);
                            }
                        }
                        // End edge case
                    } else if (spanListEdgeEnd.contains(id)) {
                        List<Integer> listLastEdge = new ArrayList<>();
                        // FIX: Use effectiveSpan consistently here too
                        int idMiddleSpanFromEnd = spanListEdgeEnd.get(spanListEdgeEnd.size() - 1) - 1;
                        int startEdgeEnd = idMiddleSpanFromEnd - effectiveSpan;
                        int endEdgeEnd = idMiddleSpanFromEnd - 1;
                        listLastEdge.addAll(IntStream.rangeClosed(startEdgeEnd, endEdgeEnd)
                                .map(i -> startEdgeEnd + (endEdgeEnd - i)).boxed().collect(Collectors.toList()));
                        listLastEdge.add(idMiddleSpanFromEnd);
                        listLastEdge.addAll(spanListEdgeEnd);

                        Iterator it1 = listLastEdge.iterator();
                        Iterator it2 = listOfIdNbAtoms.iterator();
                        while (it1.hasNext() && it2.hasNext()) {
                            int value1 = (int) it1.next();
                            int value2 = (int) it2.next();
                            if (value1 >= 0 && value1 < cAlphaAtomList.size()) {
                                refs[value2] = cAlphaAtomList.get(value1);
                                refs2[value2] = cAlphaAtomList.get(value1);
                            }
                        }
                        // Common case
                    } else {
                        List<Integer> listCommonCasePos = IntStream.rangeClosed(id + 1, id + effectiveSpan)
                                .boxed().collect(Collectors.toList());
                        int startNeg = id - effectiveSpan;
                        int endNeg = id - 1;
                        List<Integer> listCommonCaseNeg = IntStream.rangeClosed(startNeg, endNeg)
                                .map(i -> startNeg + (endNeg - i)).boxed().collect(Collectors.toList());
                        List<Integer> listCommonEdge = new ArrayList<>();
                        listCommonEdge.addAll(listCommonCaseNeg);
                        listCommonEdge.add(id);
                        listCommonEdge.addAll(listCommonCasePos);

                        Iterator it1 = listCommonEdge.iterator();
                        Iterator it2 = listOfIdNbAtoms.iterator();
                        while (it1.hasNext() && it2.hasNext()) {
                            int value1 = (int) it1.next();
                            int value2 = (int) it2.next();
                            if (value1 >= 0 && value1 < cAlphaAtomList.size()) {
                                refs[value2] = cAlphaAtomList.get(value1);
                                refs2[value2] = cAlphaAtomList.get(value1);
                            }
                        }
                    }

                    // ============ FIX: Build ref/ref2 arrays with null safety ============
                    Iterator itRefs = Arrays.asList(refs).iterator();
                    Iterator itListOfIdNbAtoms = listOfIdNbAtoms.iterator();
                    while (itRefs.hasNext() && itListOfIdNbAtoms.hasNext()) {
                        Atom value1 = (Atom) itRefs.next();
                        int value2 = (int) itListOfIdNbAtoms.next();

                        if (value1 == null) {
                            throw new IOException("rebuildSCReloaded: null ref atom at span index " + value2
                                    + " for CA atom id=" + id + " in " + this.structure.getName()
                                    + ". Cannot compute side-chain reconstruction for this snapshot.");
                        }

                        // FIX: Guard against missing original position (stale snapshot index)
                        Vector3f originalPos = value1.getPosition(initialSnapId);
                        if (originalPos == null) {
                            throw new IOException("rebuildSCReloaded: atom " + value1
                                    + " has no position at snapshot index " + initialSnapId
                                    + " for CA atom id=" + id + " in " + this.structure.getName()
                                    + ". The initial snapshot may not be loaded yet or has been cleared.");
                        }

                        Vector3f displacedPos = calphaModePosMap.get(value1);
                        if (displacedPos == null) {
                            throw new IOException("rebuildSCReloaded: atom " + value1
                                    + " not found in calphaModePosMap at span index " + value2
                                    + " for CA atom id=" + id + " in " + this.structure.getName()
                                    + ". Displacement data is incomplete.");
                        }

                        ref[value2] = new Vector3f(originalPos);
                        ref2[value2] = new Vector3f(displacedPos);

                        // Collect masses for weighted alignment (Kabsch path)
                        if (useKabschForTrajectory && masses != null && massDataMap != null) {
                            Double mass = massDataMap.get(value1.getResidue());
                            masses[value2] = (mass != null) ? mass : defaultMass;
                        }
                    }

                    // ========== TRANSFORMATION: CE or Kabsch ==========
                    Vector3f translationA = null;
                    Vector3f translationB = null;
                    Matrix4f rotationB = null;
                    KabschAlignment kabschAlignment = null;

                    // ========== KABSCH-HORN PATH (Mass-Weighted) ==========
                    // Use mass-weighted alignment for physical accuracy
                    if (useKabschForTrajectory) {
                        kabschAlignment = KabschAlignment.alignWeighted(ref, ref2, masses);
                    } else {
                        // ========== CE PATH (Original) ==========
                        // Repeat array 4× to upsample to 20 points
                        int o = 0;
                        Vector3f[] refUpsampled = new Vector3f[totalNumberAtomsInSpan * atomRepeat];
                        Vector3f[] ref2Upsampled = new Vector3f[totalNumberAtomsInSpan * atomRepeat];
                        for (int i = 0; i < totalNumberAtomsInSpan; i++) {
                            for (int j = 0; j < atomRepeat; j++) {
                                refUpsampled[o] = ref[i];
                                ref2Upsampled[o] = ref2[i];
                                o += 1;
                            }
                        }

                        CombinatorialExtensions ce = new CombinatorialExtensions();
                        StructureAlignment sa = null;
                        try {
                            sa = ce.align(ref2Upsampled, refUpsampled);
                        } catch (NullPointerException ex) {
                            throw new IOException("rebuildSCReloaded: CE alignment threw NPE at CA id=" + id
                                    + " in " + this.structure.getName()
                                    + ". Input coordinates may be degenerate.", ex);
                        }

                        // FIX: Handle CE alignment failure (returns null on bad RMSD)
                        if (sa == null || sa.getTranslationA() == null || sa.getTranslationB() == null || sa.getRotationMatrix() == null) {
                            throw new IOException("rebuildSCReloaded: CE alignment failed at CA id=" + id
                                    + " in " + this.structure.getName()
                                    + ". The local atomic environment may be too degenerate for alignment "
                                    + "(e.g., near chain terminus or deformation too large at this amplitude).");
                        }

                        translationA = sa.getTranslationA();
                        translationB = sa.getTranslationB();
                        rotationB = sa.getRotationMatrix();
                    }

                    // ========== APPLY TRANSFORMATION TO SIDE-CHAIN ATOMS ==========
                    List<Atom> allResidueAtoms = nmaController.getIsStructAlternateMap().get(this.structure)
                            ? new ArrayList<>(res.getAllAtoms())
                            : new ArrayList<>(res.getAtoms());

                    for (Atom atRes : allResidueAtoms) {
                        if (!atRes.isAlphaCarbon()) {
                            Vector3f origPos = atRes.getPosition(initialSnapId);
                            Vector3f transformedPos;

                            if (useKabschForTrajectory && kabschAlignment != null) {
                                // ========== KABSCH TRANSFORMATION ==========
                                transformedPos = kabschAlignment.transform(origPos);
                            } else {
                                // ========== CE TRANSFORMATION (Original) ==========
                                // Translating the position by translationB
                                Vector3f tempVec = new Vector3f(
                                        origPos.x + translationB.x,
                                        origPos.y + translationB.y,
                                        origPos.z + translationB.z);
                                rotationB.transform(tempVec);
                                tempVec.x -= translationA.x;
                                tempVec.y -= translationA.y;
                                tempVec.z -= translationA.z;
                                transformedPos = tempVec;
                            }

                            returnVecMap.put(atRes, transformedPos);

                        } else if (nmaController.getAtomIsAlternateLocationMatching(atRes)) {
                            // FIX: null-safe access to displaced positions
                            Vector3f displaced = calphaModePosMap.get(atRes);
                            if (displaced != null) {
                                returnVecMap.put(atRes, new Vector3f(displaced.x, displaced.y, displaced.z));
                            } else {
                                log.warn("rebuildSCReloaded: CA atom " + atRes + " missing from displaced map, using original");
                                returnVecMap.put(atRes, new Vector3f(atRes.getPosition(initialSnapId)));
                            }
                        }
                    }

                } else if (atom.getAlternateLocation() != atom.getResidue().getPreferredAlternateLocation()) {
                    List<Atom> allResAtoms = nmaController.getIsStructAlternateMap().get(this.structure)
                            ? new ArrayList<>(res.getAllAtoms())
                            : new ArrayList<>(res.getAtoms());
                    for (Atom atResN : allResAtoms) {
                        returnVecMap.put(atResN, new Vector3f(
                                atResN.getPosition(initialSnapId).x,
                                atResN.getPosition(initialSnapId).y,
                                atResN.getPosition(initialSnapId).z));
                    }
                }
                resPrev = res;

            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain())) {
                List<Atom> allResAtoms = nmaController.getIsStructAlternateMap().get(this.structure)
                        ? new ArrayList<>(res.getAllAtoms())
                        : new ArrayList<>(res.getAtoms());
                for (Atom atResN : allResAtoms) {
                    returnVecMap.put(atResN, new Vector3f(
                            atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            } else if (res.getAlphaCarbon() == null) {
                List<Atom> allResAtoms = nmaController.getIsStructAlternateMap().get(this.structure)
                        ? new ArrayList<>(res.getAllAtoms())
                        : new ArrayList<>(res.getAtoms());
                for (Atom atResN : allResAtoms) {
                    returnVecMap.put(atResN, new Vector3f(
                            atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            }
        }
        return returnVecMap;
    }

    @Deprecated  // Builds the Kearsley local Cα window; only called by processAlphaCarbon (now @Deprecated).
    public RotationTransformationMatrix computeLocalizedATraceTransformation(
            Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList, int id,
            int initialSnapId, int atomSpanFromMiddle, int atomRepeat) throws IOException {

        // LOCAL VARIABLES
        Atom[] refs;
        Atom[] refs2;

        int totalNumberAtomsInSpan = 1 + (2 * atomSpanFromMiddle);
        List<Integer> listOfIdNbAtoms = IntStream.range(0, totalNumberAtomsInSpan).boxed().collect(Collectors.toList());

        Vector3f[] ref = new Vector3f[totalNumberAtomsInSpan * atomRepeat];
        Vector3f[] ref2 = new Vector3f[totalNumberAtomsInSpan * atomRepeat];

        // Quaternion tensor from K. Hinsen
        double[][][][] quatRot = new double[3][3][4][4];
        quatRot[0][0][0][0] = 1;
        quatRot[0][0][1][1] = 1;
        quatRot[0][0][2][2] = -1;
        quatRot[0][0][3][3] = -1;
        quatRot[1][1][0][0] = 1;
        quatRot[1][1][1][1] = -1;
        quatRot[1][1][2][2] = 1;
        quatRot[1][1][3][3] = -1;
        quatRot[2][2][0][0] = 1;
        quatRot[2][2][1][1] = -1;
        quatRot[2][2][2][2] = -1;
        quatRot[2][2][3][3] = 1;
        quatRot[0][1][1][2] = 2;
        quatRot[0][1][0][3] = -2;
        quatRot[0][2][0][2] = 2;
        quatRot[0][2][1][3] = 2;
        quatRot[1][0][0][3] = 2;
        quatRot[1][0][1][2] = 2;
        quatRot[1][2][0][1] = -2;
        quatRot[1][2][2][3] = 2;
        quatRot[2][0][0][2] = -2;
        quatRot[2][0][1][3] = 2;
        quatRot[2][1][0][1] = 2;
        quatRot[2][1][2][3] = 2;

        List<Integer> spanListEdgeStart = IntStream.rangeClosed(0, atomSpanFromMiddle - 1).boxed().collect(Collectors.toList());
        int end = cAlphaAtomsByChainList.size();
        int start = end - atomSpanFromMiddle;
        List<Integer> spanListEdgeEnd = IntStream.range(start, end).map(i -> start + (end - 1 - i)).boxed().collect(Collectors.toList());

        refs = new Atom[totalNumberAtomsInSpan];
        refs2 = new Atom[totalNumberAtomsInSpan];

        // Start edge case
        if (spanListEdgeStart.contains(id)) {
            List<Integer> listFirstEdge = new ArrayList<>();
            listFirstEdge.addAll(spanListEdgeStart);
            listFirstEdge.add(atomSpanFromMiddle);
            listFirstEdge.addAll(IntStream.rangeClosed(atomSpanFromMiddle + 1, 2 * atomSpanFromMiddle).boxed().collect(Collectors.toList()));
            for (int i : listFirstEdge) {
                // FIX: Bounds check
                if (i >= 0 && i < cAlphaAtomsByChainList.size()) {
                    refs[i] = cAlphaAtomsByChainList.get(i);
                    refs2[i] = cAlphaAtomsByChainList.get(i);
                }
            }

            // End edge case
        } else if (spanListEdgeEnd.contains(id)) {
            List<Integer> listLastEdge = new ArrayList<>();
            int idMiddleSpanFromEnd = spanListEdgeEnd.get(spanListEdgeEnd.size() - 1) - 1;
            int startEdgeEnd = idMiddleSpanFromEnd - atomSpanFromMiddle;
            int endEdgeEnd = idMiddleSpanFromEnd - 1;
            listLastEdge.addAll(IntStream.rangeClosed(startEdgeEnd, endEdgeEnd).map(i -> startEdgeEnd + (endEdgeEnd - i)).boxed().collect(Collectors.toList()));
            listLastEdge.add(idMiddleSpanFromEnd);
            listLastEdge.addAll(spanListEdgeEnd);

            Iterator it1 = listLastEdge.iterator();
            Iterator it2 = listOfIdNbAtoms.iterator();
            while (it1.hasNext() && it2.hasNext()) {
                int value1 = (int) it1.next();
                int value2 = (int) it2.next();
                // FIX: Bounds check
                if (value1 >= 0 && value1 < cAlphaAtomsByChainList.size()) {
                    refs[value2] = cAlphaAtomsByChainList.get(value1);
                    refs2[value2] = cAlphaAtomsByChainList.get(value1);
                }
            }

            // Common case
        } else {
            List<Integer> listCommonCasePos = IntStream.rangeClosed(id + 1, id + atomSpanFromMiddle).boxed().collect(Collectors.toList());
            int startNeg = id - atomSpanFromMiddle;
            int endNeg = id - 1;
            List<Integer> listCommonCaseNeg = IntStream.rangeClosed(startNeg, endNeg).map(i -> startNeg + (endNeg - i)).boxed().collect(Collectors.toList());
            List<Integer> listCommonEdge = new ArrayList<>();
            listCommonEdge.addAll(listCommonCaseNeg);
            listCommonEdge.add(id);
            listCommonEdge.addAll(listCommonCasePos);

            Iterator it1 = listCommonEdge.iterator();
            Iterator it2 = listOfIdNbAtoms.iterator();
            while (it1.hasNext() && it2.hasNext()) {
                int value1 = (int) it1.next();
                int value2 = (int) it2.next();
                // FIX: Bounds check
                if (value1 >= 0 && value1 < cAlphaAtomsByChainList.size()) {
                    refs[value2] = cAlphaAtomsByChainList.get(value1);
                    refs2[value2] = cAlphaAtomsByChainList.get(value1);
                }
            }
        }

        // ============ FIX: Build ref/ref2 with null safety ============
        Iterator itRefs = Arrays.asList(refs).iterator();
        Iterator itListOfIdNbAtoms = listOfIdNbAtoms.iterator();
        while (itRefs.hasNext() && itListOfIdNbAtoms.hasNext()) {
            Atom value1 = (Atom) itRefs.next();
            int value2 = (int) itListOfIdNbAtoms.next();

            if (value1 == null) {
                throw new IOException("computeLocalizedATraceTransformation: null ref atom at span index "
                        + value2 + " for CA id=" + id + " in " + this.structure.getName());
            }

            // FIX: Guard against missing original position
            Vector3f originalPos = value1.getPosition(initialSnapId);
            if (originalPos == null) {
                throw new IOException("computeLocalizedATraceTransformation: atom " + value1
                        + " has no position at snapshot index " + initialSnapId
                        + " for CA id=" + id + " in " + this.structure.getName()
                        + ". Initial snapshot may not be loaded.");
            }

            Vector3f displacedPos = calphaModePosMap.get(value1);
            if (displacedPos == null) {
                throw new IOException("computeLocalizedATraceTransformation: atom " + value1
                        + " not found in calphaModePosMap at span index " + value2
                        + " for CA id=" + id + " in " + this.structure.getName());
            }

            ref[value2] = new Vector3f(originalPos);
            ref2[value2] = new Vector3f(displacedPos);
        }

        RotationTransformationMatrix rotationTransMtrx = calculateTransformationSC(atomRepeat, totalNumberAtomsInSpan, refs2, refs, ref2, ref, quatRot);
        return rotationTransMtrx;
    }

    private void applyTransformationToResidueKabsch(Map<Atom, Vector3f> calphaModePosMap, Residue residue,
            int initialSnapId, KabschAlignment alignment, HashMap<Atom, Vector3f> returnVecMap,
            Atom referenceAlphaCarbon, char preferredAltLoc) {

        List<Atom> allResidueAtoms = getAllResidueAtoms(residue);

        Vector3f preferredAlphaCarbonPos = calphaModePosMap.get(referenceAlphaCarbon);
        if (preferredAlphaCarbonPos == null) {
            throw new IllegalStateException("applyTransformationToResidueKabsch: referenceAlphaCarbon "
                    + referenceAlphaCarbon + " disappeared from calphaModePosMap for residue "
                    + residue.getId() + ". Possible concurrent modification of displacement data.");
        }

        for (Atom atom : allResidueAtoms) {
            Vector3f originalPos = atom.getPosition(initialSnapId);
            Vector3f transformedPos;

            if (atom == referenceAlphaCarbon) {
                // The preferred Cα follows the displaced backbone position directly.
                transformedPos = new Vector3f(preferredAlphaCarbonPos);
            } else {
                // Every other atom, of whichever alternate location (a non-preferred Cα included), moves with the
                // residue's one fit from its own place, as in localCompSnapshotRebuildSC and computeKabschSCRebuild.
                transformedPos = alignment.transform(originalPos);
            }

            returnVecMap.put(atom, transformedPos);
        }
    }

    private void addAlternateLocationAlphaCarbon(Atom alphaCarbon, int initialSnapId, HashMap<Atom, Vector3f> returnVecMap) {
        // Logic to add alternate location alpha carbon
        Vector3f position = new Vector3f(alphaCarbon.getPosition(initialSnapId).x,
                alphaCarbon.getPosition(initialSnapId).y,
                alphaCarbon.getPosition(initialSnapId).z);
        returnVecMap.put(alphaCarbon, position);
    }

    private boolean shouldAddResidueAtoms(Residue residue, Atom atom) {
        // every residue that is no node (NetworkNodes) is copied at its initial place
        return !NetworkNodes.isNode(residue, this.chains.stream().map(Chain::getIdentifier).collect(Collectors.toList()));
    }

    private void addResidueAtoms(Residue residue, int initialSnapId, HashMap<Atom, Vector3f> returnVecMap) {
        for (Atom atRes : getAllResidueAtoms(residue)) {
            Vector3f position = new Vector3f(atRes.getPosition(initialSnapId).x,
                    atRes.getPosition(initialSnapId).y,
                    atRes.getPosition(initialSnapId).z);
            returnVecMap.put(atRes, position);
        }
    }

    private List<Atom> getAllResidueAtoms(Residue residue) {
        if (nmaController.getIsStructAlternateMap().get(residue.getStructure())) {
            return new ArrayList<>(residue.getAllAtoms());
        } else {
            return new ArrayList<>(residue.getAtoms());
        }
    }

    private Residue getPreviousResidue(List<Atom> allAtoms) {
        // Assuming allAtoms is not empty and has at least one atom.
        Atom lastAtom = allAtoms.get(allAtoms.size() - 1);
        return Residue.newInstance(lastAtom.getResidue(), lastAtom.getChain());
    }

    private boolean isEligibleAlphaCarbon(Atom alphaCarbon, Residue residue, Residue previousResidue) {
        // the node's CA (NetworkNodes): one per node, in its preferred alternate location
        return NetworkNodes.isNodeCa(alphaCarbon, this.chains.stream().map(Chain::getIdentifier).collect(Collectors.toList()));
    }

    /**
     * Notes: The ap.snapshots aremoved in calling method, using reference
     * snapshot as 0 is mandatory here:
     *
     * @param calphaModePosMap
     *
     * @return HashMap[Atom, VectorNormalMode>
     */
    @Deprecated
    public HashMap<Atom, Vector3f> rebuildSCReloadedRMS(Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList, int atomSpanFromMiddle, int atomRepeat) throws IOException {
        /**
         * LOCAL VARIABLES
         */

        Residue res;
        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();
        // Index of Atom
        int id = 0;

        // Iiterate over all Atoms and then filter Calpha atoms
        List<Atom> structureAllAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            structureAllAtoms = new ArrayList<>(this.structure.getAllAtoms());
        } else {
            structureAllAtoms = new ArrayList<>(this.structure.getAtoms());
        }

        // Initialize previous residue
        Residue resPrev = Residue.newInstance(structureAllAtoms.get(structureAllAtoms.size() - 1)
                .getResidue(), structureAllAtoms.get(structureAllAtoms.size() - 1).getChain());

        int initialSnapId = initialSnapshotId();

        for (Atom atom : structureAllAtoms) {
            res = atom.getResidue();
            List<Atom> allResidueAtoms = null;
            if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                allResidueAtoms = new ArrayList<>(res.getAllAtoms());
            } else {
                allResidueAtoms = new ArrayList<>(res.getAtoms());
            }
            /**
             * =============== CALPHA CASE =====================================
             * =================================================================
             */
            if (atom.isAlphaCarbon()) {
                /**
                 * Only CAplha ATOM, from an AA RESIDUE, from the studied
                 * CHAIN(S), and which MATCH the residue alternate location
                 */
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain())
                        && res.getId() != resPrev.getId()
                        && nmaController.getAtomIsAlternateLocationMatching(atom)) {
                    id = cAlphaAtomsByChainList.indexOf(atom);

                    RotationTransformationMatrix rotationTransMtrx = computeLocalizedATraceTransformation(
                            calphaModePosMap, cAlphaAtomsByChainList, id, initialSnapId, atomSpanFromMiddle, atomRepeat);

                    int atomCpt = 0;
                    List<Atom> allResidueAtomsNotCalphas = allResidueAtoms.stream().filter(a -> !a.isAlphaCarbon()).collect(Collectors.toList());
                    Vector3f[] tempVectorsToTransform = new Vector3f[allResidueAtomsNotCalphas.size()];
                    for (Atom atRes : allResidueAtoms) {
                        if (!atRes.isAlphaCarbon()) {
                            Vector3f tempVec = new Vector3f(atRes.getPosition(initialSnapId).x,
                                    atRes.getPosition(initialSnapId).y,
                                    atRes.getPosition(initialSnapId).z);

                            tempVectorsToTransform[atomCpt] = tempVec;

                            atomCpt++;
                        } else if (atRes.getAlternateLocation() == res.getPreferredAlternateLocation()) {
                            returnVecMap.put(atRes, new Vector3f(calphaModePosMap.get(atRes).x,
                                    calphaModePosMap.get(atRes).y,
                                    calphaModePosMap.get(atRes).z));
                        }
                    }

                    // perform the transformation on all coordinates                    
                    double[][] returnedTransfo = applyTransformationSC(rotationTransMtrx.getCompRotVRotV(), rotationTransMtrx.getTranslationV(),
                            tempVectorsToTransform);

                    Iterator itReturnedTransfo = Arrays.asList(NMAController.Transform2DArrayToArrayVector3f(returnedTransfo)).iterator();
                    Iterator itAllResidueCalphas = allResidueAtomsNotCalphas.iterator();
                    while (itReturnedTransfo.hasNext() && itAllResidueCalphas.hasNext()) {
                        Vector3f tempVec = (Vector3f) itReturnedTransfo.next();
                        Atom atRes = (Atom) itAllResidueCalphas.next();

                        returnVecMap.put(atRes, tempVec);
                    }

                } else if (!nmaController.getAtomIsAlternateLocationMatching(atom)) {
                    /**
                     * Only CAlpha ATOM from Residues with NOT MATCHING
                     * Alternate Location
                     */
                    returnVecMap.put(atom, new Vector3f(atom.getPosition(initialSnapId).x,
                            atom.getPosition(initialSnapId).y,
                            atom.getPosition(initialSnapId).z));
                }
                resPrev = res;
            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain())) {
                /**
                 * Only atoms from Residues which are SOLVENT; NOT AA; NOT IN
                 * CHAIN(S)
                 */
                for (Atom atResN : allResidueAtoms) {
                    returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            } else if (res.getAlphaCarbon() == null) {
                /**
                 * CAlpha ATOM from RES is null
                 */
                for (Atom atResN : allResidueAtoms) {
                    returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            }
        }
        return returnVecMap;
    }

    @Deprecated
    private double[][] applyTransformationSC(double[][] rotation, double[] translation, Vector3f[] coordsA) {
        // scale atom coords for nanometers
        Vector3f[] coordsAMod = new Vector3f[coordsA.length];
        for (int i = 0; i < coordsA.length; i++) {
            Vector3f tempAvec = new Vector3f(coordsA[i]);
            tempAvec.scale(1 / 10f);
            coordsAMod[i] = tempAvec;
        }

        Primitive64Store mtrxRot = Primitive64Store.FACTORY.rows(rotation);

        double[][] pos2DArray = NMAController.TransformArrayVector3fTo2DArray(coordsAMod);
        Primitive64Store mtrxCoordsA = Primitive64Store.FACTORY.rows(pos2DArray);

        MatrixStore<Double> mtrxCoordsARot = mtrxCoordsA.multiply(mtrxRot.transpose());
        double[][] coordsARot2dArray = mtrxCoordsARot.toRawCopy2D();

        double[][] resultAppliedTransfo = new double[coordsARot2dArray.length][coordsARot2dArray[0].length];

        // adding translation vector
        for (int i = 0; i < coordsARot2dArray.length; i++) {
            for (int j = 0; j < coordsARot2dArray[i].length; j++) {
                resultAppliedTransfo[i][j] = (coordsARot2dArray[i][j] + translation[j]) * 10;
            }
        }

        return resultAppliedTransfo;
    }

    /**
     * Transformation matrix to apply to coordinates to get the mass weighted
     * min RMS
     */
    @Deprecated  // The ojAlgo 4×4 quaternion fit itself — the actual Kearsley solver. Superseded by KabschAlignment.
    public RotationTransformationMatrix calculateTransformationSC(int atomRepeat, int totalNumberAtomsInSpan, Atom[] refsA, Atom[] refsB, Vector3f[] coordsA, Vector3f[] coordsB, double[][][][] quatRot) throws IOException {
        int nbOfAtoms = coordsA.length;

        // scale atom coords for nanometers
        Vector3f[] coordsAMod = new Vector3f[coordsA.length];
        Vector3f[] coordsBMod = new Vector3f[coordsB.length];
        for (int i = 0; i < coordsA.length; i++) {
            Vector3f tempAvec = new Vector3f(coordsA[i]);
            tempAvec.scale(1 / 10f);
            coordsAMod[i] = tempAvec;
        }
        for (int j = 0; j < coordsB.length; j++) {
            Vector3f tempBvec = new Vector3f(coordsB[j]);
            tempBvec.scale(1 / 10f);
            coordsBMod[j] = tempBvec;
        }

        // Calculate mass weighting for the atoms to transform
        Map<Residue, Double> myMassValuesMap = nmaController.getMassesDataByStruct(this.structure);
        if (myMassValuesMap == null) {
            log.warn("calculateTransformationSC: No mass data available for structure "
                    + this.structure.getName() + ". Will use default masses.");
        }
        // Use directly — the per-atom loop below handles null map gracefully
        Map<Residue, Double> massesOfAtomsToTransformMap = myMassValuesMap;

        double[] massesOfAtomsToTransform = new double[nbOfAtoms];
        double[] massesWeightedOfAtomsToTransform = new double[nbOfAtoms];

        int cpt = 0;
        double massesSum = 0d;
        final double defaultMass = 110.0; // Average amino acid mass
        for (Atom atom : refsA) {
            // FIX: Guard against null atom (shouldn't happen after upstream fixes, but defensive)
            if (atom == null) {
                throw new IOException("calculateTransformationSC: null atom in refsA at index " + cpt);
            }
            // FIX: Guard against missing mass data
            Double mass = (massesOfAtomsToTransformMap != null)
                    ? massesOfAtomsToTransformMap.get(atom.getResidue())
                    : null;
            if (mass == null) {
                log.warn("calculateTransformationSC: No mass data for residue "
                        + atom.getResidue().getId() + ", using default " + defaultMass);
                mass = defaultMass;
            }
            massesOfAtomsToTransform[cpt] = mass;
            cpt++;
        }
        // repeat mass array 4* to upsample to 20
        int o = 0;
        double[] myMassValuesArray = new double[massesOfAtomsToTransform.length];
        for (int i = 0; i < totalNumberAtomsInSpan; i++) {
            for (int j = 0; j < atomRepeat; j++) {
                myMassValuesArray[o++] = massesOfAtomsToTransform[i];
                massesSum += massesOfAtomsToTransform[i];
            }
        }
        cpt = 0;
        for (double mass : myMassValuesArray) {
            massesWeightedOfAtomsToTransform[cpt] = myMassValuesArray[cpt] / massesSum;
            cpt++;
        }

        // Calculate the center of mass for the mass wighted atoms for B
        Vector3f[] tempResult = new Vector3f[nbOfAtoms];
        Vector3f tempVecSumResult = new Vector3f();
        for (int i = 0; i < nbOfAtoms; i++) {
            Vector3f tempVec = new Vector3f(coordsBMod[i]);
            tempVec.scale((float) myMassValuesArray[i]);
            tempResult[i] = tempVec;
        }
        for (Vector3f vec : tempResult) {
            tempVecSumResult.add(vec);
        }
        Vector3f centerOfMass = new Vector3f(tempVecSumResult);
        centerOfMass.scale(1f / (float) massesSum);

        // B reference points
        Vector3f[] refB = new Vector3f[nbOfAtoms];
        for (int i = 0; i < nbOfAtoms; i++) {
            Vector3f tempRefB = new Vector3f(coordsBMod[i]);
            tempRefB.sub(centerOfMass);
            refB[i] = tempRefB;
        }

        // Tranforming array of Vectors to 2D arrays
        double[][] coordsA2d = NMAController.TransformArrayVector3fTo2DArray(coordsAMod);
        double[][] refB2d = NMAController.TransformArrayVector3fTo2DArray(refB);

        // coordinates A 
        Vector3f coordsAPosition = NMAController.SumOfVectorProductMass(coordsAMod, nbOfAtoms, massesWeightedOfAtomsToTransform);

        Primitive64Store mtrxA = Primitive64Store.FACTORY.rows(coordsA2d);
        Primitive64Store mtrxRefB = Primitive64Store.FACTORY.rows(refB2d);

        UnaryFunction<Double> modifier = PrimitiveMath.POW.by(2);
        MatrixStore<Double> mtrxA2 = mtrxA.operateOnAll(modifier).get();
        MatrixStore<Double> mtrxRefB2 = mtrxRefB.operateOnAll(modifier).get();
        MatrixStore<Double> mtrxA2refB2 = mtrxA2.add(mtrxRefB2);
        double[][] arrayA2refB2Data = mtrxA2refB2.toRawCopy2D();

        Vector3f sumArrayMassWA2refB2 = NMAController.SumOf2DArrayProductMass(arrayA2refB2Data, nbOfAtoms, massesWeightedOfAtomsToTransform);
        double distArrayMassWA2refB2 = sumArrayMassWA2refB2.x
                + sumArrayMassWA2refB2.y + sumArrayMassWA2refB2.z;

        double[][] massWarray2DA = NMAController.Multiply1D2Darrays(massesWeightedOfAtomsToTransform, coordsA2d);
        Primitive64Store mtrxMassWarray2DA = Primitive64Store.FACTORY.rows(massWarray2DA);
        MatrixStore<Double> mtrxRowMassWMtrxATranspose = mtrxMassWarray2DA.transpose();
        MatrixStore<Double> crossProductRowMassW_AT_refB = mtrxRowMassWMtrxATranspose.multiply(mtrxRefB);
        double[][] cross = crossProductRowMassW_AT_refB.toRawCopy2D();

        // k matrix
        double[][] k = new double[4][4];
        k[0][0] = -cross[0][0] - cross[1][1] - cross[2][2];
        k[0][1] = cross[1][2] - cross[2][1];
        k[0][2] = cross[2][0] - cross[0][2];
        k[0][3] = cross[0][1] - cross[1][0];
        k[1][1] = -cross[0][0] + cross[1][1] + cross[2][2];
        k[1][2] = -cross[0][1] - cross[1][0];
        k[1][3] = -cross[0][2] - cross[2][0];
        k[2][2] = cross[0][0] - cross[1][1] + cross[2][2];
        k[2][3] = -cross[1][2] - cross[2][1];
        k[3][3] = cross[0][0] + cross[1][1] - cross[2][2];

        for (int l = 1; l < 4; l++) {
            for (int m = 0; m < l; m++) {
                k[l][m] = k[m][l];
            }
        }

        k = NMAController.Multiply2DArrayByScalar(k, 2d);

        double test = coordsAPosition.x * coordsAPosition.x
                + coordsAPosition.y * coordsAPosition.y
                + coordsAPosition.z * coordsAPosition.z;
        for (int n = 0; n < 4; n++) {
            k[n][n] = k[n][n] + distArrayMassWA2refB2 - test;
        }

        Primitive64Store mtrxK = Primitive64Store.FACTORY.columns(k);
        Eigenvalue.Generalised<Double> generalisedEvD = Eigenvalue.PRIMITIVE.makeGeneralised(mtrxK);
        // Generalisation: [A][V] = [B][V][D]

        generalisedEvD.decompose(mtrxK);
        MatrixStore<Double> mtrxV = generalisedEvD.getV();
        // Eigenvectors in the columns
        double[][] myEigenVectors = mtrxV.toRawCopy2D();
        // Revert rows of eigenvector 2d array
        for (int i = 0; i < myEigenVectors.length; i++) {
            ArrayUtils.reverse(myEigenVectors[i]);
        }

        MatrixStore<Double> mtrxD = generalisedEvD.getD();
        // Eigenvalues on the diagonal
        double[] myEigenValues = mtrxD.sliceDiagonal().toRawCopy1D();
        ArrayUtils.reverse(myEigenValues);

        // (ascending now: [0] = residual SSD eigenvalue → optimal quaternion; [1] = next)
        double gap = myEigenValues[1] - myEigenValues[0];
        double relGap = (myEigenValues[1] > 1e-12) ? gap / myEigenValues[1] : 0.0;
        if (relGap < 1e-3) {
            log.error("calculateTransformationSC: near-degenerate local fit (relGap=" + relGap
                    + ", eig0=" + myEigenValues[0] + ", eig1=" + myEigenValues[1]
                    + ") — rotation about the local axis is ill-determined; flip likely here.");
        }

        double[] v = NMAController.GetColumn(myEigenVectors, 0);
        if (v[0] < 0) {
            v = NMAController.MultiplyArrayByScalar(v, -1d);
        }

        double rms;
        if (myEigenValues[0] <= 0d) {
            rms = 0d;
        } else {
            rms = Math.sqrt(myEigenValues[0]);
        }

        // compute tensor dot procuct between quatRot (3,3,4,4) and v (4)
        double[][][] compRotV = new double[3][3][4];
        for (int s0 = 0; s0 < quatRot.length; s0++) {
            for (int s1 = 0; s1 < quatRot[0].length; s1++) {
                for (int s2 = 0; s2 < quatRot[0][0].length; s2++) {
                    for (int s3 = 0; s3 < quatRot[0][0][0].length; s3++) {
                        compRotV[s0][s1][s2] += quatRot[s0][s1][s2][s3] * v[s3];
                    }
                }
            }
        }
        double[][] compRotVRotV = new double[3][3];
        for (int s0 = 0; s0 < compRotV.length; s0++) {
            for (int s1 = 0; s1 < compRotV[0].length; s1++) {
                for (int s2 = 0; s2 < compRotV[0][0].length; s2++) {
                    compRotVRotV[s0][s1] += compRotV[s0][s1][s2] * v[s2];
                }
            }
        }

        // After computing v and before building compRotV:
        double detR
                = compRotVRotV[0][0] * (compRotVRotV[1][1] * compRotVRotV[2][2] - compRotVRotV[1][2] * compRotVRotV[2][1])
                - compRotVRotV[0][1] * (compRotVRotV[1][0] * compRotVRotV[2][2] - compRotVRotV[1][2] * compRotVRotV[2][0])
                + compRotVRotV[0][2] * (compRotVRotV[1][0] * compRotVRotV[2][1] - compRotVRotV[1][1] * compRotVRotV[2][0]);

        if (Math.abs(detR - 1.0) > 1e-3) {
            log.error("calculateTransformationSC: R is not a proper rotation, det=" + detR
                    + " (residual eigenvalue chosen=" + myEigenValues[0] + "). Eigenvalue ordering may be wrong.");
        }

        double[] centerOfMassArray = new double[3];
        centerOfMassArray[0] = centerOfMass.x;
        centerOfMassArray[1] = centerOfMass.y;
        centerOfMassArray[2] = centerOfMass.z;
        double[] centerOfMassNeg = NMAController.MultiplyArrayByScalar(centerOfMassArray, -1d);

        double[] coordsAPositionArray = new double[3];
        coordsAPositionArray[0] = coordsAPosition.x;
        coordsAPositionArray[1] = coordsAPosition.y;
        coordsAPositionArray[2] = coordsAPosition.z;

        Primitive64Store mtrxCompRotVRotV = Primitive64Store.FACTORY.rows(compRotVRotV);
        Primitive64Store mtrxCenterOfMassNeg = Primitive64Store.FACTORY.row(centerOfMassNeg);
        MatrixStore<Double> mtrxCompRotVRotV_centerOfMassNeg = mtrxCompRotVRotV.multiply(mtrxCenterOfMassNeg);
        double[] compRotVRotV_centerOfMassNeg = mtrxCompRotVRotV_centerOfMassNeg.toRawCopy1D();

        double[] result = new double[compRotVRotV_centerOfMassNeg.length];
        Arrays.setAll(result, i -> compRotVRotV_centerOfMassNeg[i] + coordsAPositionArray[i]);

        return new RotationTransformationMatrix(compRotVRotV, result, rms);
    }

    /**
     * repeats an array on ints times times
     */
    public static int[] repeatIntArray(int[] arr, int times) {
        int newLength = arr.length * times;
        int[] dup = new int[newLength];
        for (int item : arr) {
            int index = java.util.Arrays.binarySearch(arr, item);
            for (int i = 0; i < times; i++) {
                dup[index * times + i] = item;
            }
        }
        return dup;
    }

    public void setChains(List<Chain> chains) {
        if (this.structure != null) {
            this.chains = new ArrayList<>();
            chains.stream().filter((ch) -> (structure.chainExists(ch.getIdentifier()))).forEachOrdered((ch) -> {
                this.chains.add(ch);
            });
            if (this.chains.isEmpty()) {
                log.error("Creation of this.structure from selection failed");
            }
        }
    }

    /**
     * TRAJECTORY amplitude: drives conformer generation only.
     * <p>
     * Deliberately SEPARATE from {@link #amplitude}, which is the SCREENING
     * amplitude driving the SNMV chart and the CNMV cell computation. They must
     * never be conflated, for two reasons:
     * <ul>
     * <li>{@code TunnelChartResult} takes {@code modeExpl.getAmplitude()} as part
     * of the chart cache identity (see its constructor and
     * {@code isModeExplorationEqual}). Writing a conformer amplitude into
     * {@link #amplitude} would change that identity and silently invalidate the
     * very chart the user picked their column from.</li>
     * <li>The two paths scale differently anyway: cells are computed at
     * screening/sqrt(M), frames at trajectory*sign with no division.</li>
     * </ul>
     * {@code null} means "not set", in which case the sweep falls back to
     * {@link #amplitude} so the pre-existing NMATopComponent trajectory button
     * keeps its current behaviour unchanged.
     * <p>
     * NOT part of equals/compareTo, for the cache-identity reason above.
     */
    private volatile Float conformerAmplitude = null;

    public Float getConformerAmplitude() {
        return conformerAmplitude;
    }

    public void setConformerAmplitude(Float conformerAmplitude) {
        this.conformerAmplitude = conformerAmplitude;
    }

    /**
     * The amplitude the coefficient sweep actually uses: the trajectory amplitude
     * when one has been set, otherwise the screening amplitude.
     */
    public float effectiveSweepAmplitude() {
        Float ca = this.conformerAmplitude;
        return ca != null ? ca : this.amplitude;
    }

    public void setAmplitude(float ampli) {
        this.amplitude = ampli;
    }

    public void setTrajRange(int trajR) {
        this.trajRange = trajR;
    }

    public int getTrajRange() {
        return trajRange;
    }

    public int getTrajRangeNegPos() {
        return trajRangeNegPos;
    }

    public static Boolean getIsTrajAlreadyComputed() {
        return isTrajAlreadyComputed;
    }

    public static void setIsTrajAlreadyComputed(Boolean isTrajAlreadyComputed) {
        ModeTrajectory.isTrajAlreadyComputed = isTrajAlreadyComputed;
    }

    public Map<Integer, Map<Atom, Vector3f>> getCurrSnapMapBySnapId() {
        return this.currSnapMapBySnapId;
    }

    /**
     * Validates that this ModeTrajectory's context is compatible with the given
     * NMA objects. This is a fast validation that samples only the first NMA
     * object.
     *
     * @param nmaList The NMA objects to validate against
     * @return true if context is valid, false if stale/incompatible
     */
    public boolean isContextValidForNMAList(Collection<NMA> nmaList) {
        // Basic null checks
        if (this.structure == null || this.chains == null || this.chains.isEmpty()) {
            log.warn("Context validation failed: trajectory has null structure or empty chains");
            return false;
        }

        if (nmaList == null || nmaList.isEmpty()) {
            log.warn("Context validation failed: NMA list is null or empty");
            return false;
        }

        // Sample only the first NMA - all NMAs in a set come from the same computation
        NMA sampleNMA = nmaList.iterator().next();
        if (sampleNMA == null) {
            log.warn("Context validation failed: first NMA is null");
            return false;
        }

        Structure nmaStructure = sampleNMA.getStructure();
        if (nmaStructure == null) {
            log.warn("Context validation failed: NMA has null structure");
            return false;
        }

        // Identity check - different object means different structure
        if (nmaStructure != this.structure) {
            log.warn("Context validation failed: structure mismatch. "
                    + "Trajectory structure: " + this.structure.getName()
                    + ", NMA structure: " + nmaStructure.getName());
            return false;
        }

        // Get chain list directly from NMAs - O(1) access
        List<String> nmaChainIds = sampleNMA.getNmas().getComputedForChainList();
        if (nmaChainIds == null || nmaChainIds.isEmpty()) {
            log.warn("Context validation failed: NMA has no computed chain information");
            return false;
        }

        // Extract trajectory chain identifiers
        Set<String> trajectoryChainIds = this.chains.stream()
                .map(Chain::getIdentifier)
                .collect(Collectors.toSet());

        // Exact match required
        Set<String> nmaChainIdSet = new HashSet<>(nmaChainIds);
        if (!trajectoryChainIds.equals(nmaChainIdSet)) {
            log.warn("Context validation failed: chain set mismatch. "
                    + "Trajectory chains: " + trajectoryChainIds
                    + ", NMA computed for chains: " + nmaChainIdSet);
            return false;
        }

        return true;
    }
}
