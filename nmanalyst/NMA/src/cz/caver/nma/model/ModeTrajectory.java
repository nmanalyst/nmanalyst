package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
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
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import javax.swing.JOptionPane;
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
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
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
    protected static Boolean isTrajAlreadyComputed = false;

    protected ModeTrajectory(Builder<?> builder) {
        this.internalId = builder.internalId;
        this.structure = builder.structure;
        this.chains = new ArrayList<>(builder.chains);
        this.amplitude = builder.amplitude;
        this.tunnel = builder.tunnel;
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
    public EDTStructureModifier.TrajectoryModificationResult compTrajectoryUnified(
            Set<NMA> nmaList, Consumer<Integer> progressCallback) throws Exception {

        // ============ Context validation at entry point ============
        if (!isContextValidForNMAList(nmaList)) {
            throw new IllegalStateException(
                    "ModeTrajectory context is stale. The workspace has changed since this trajectory was created.");
        }

        // Generate coefficient ranges for trajectory
        // Negative values: from -amplitude to 0 in increments of amplitude/(trajRangeNegPos/2)
        DoubleStream coeffListNeg = DoubleStream.iterate(-this.amplitude,
                i -> i + (this.amplitude / (this.trajRangeNegPos / 2.)))
                .limit(this.trajRangeNegPos / 2);

        // Positive values: from smallest increment to amplitude in increments of amplitude/(trajRangeNegPos/2)
        DoubleStream coeffListPos = DoubleStream.iterate(this.amplitude / (this.trajRangeNegPos / 2),
                i -> i + (this.amplitude / (this.trajRangeNegPos / 2)))
                .limit(this.trajRangeNegPos / 2);

        // Include zero point for the middle
        DoubleStream stream1 = DoubleStream.of(0);

        // Combine all coefficient streams: negative → zero → positive
        DoubleStream coeffList = DoubleStream.concat(
                DoubleStream.concat(coeffListNeg, stream1), coeffListPos);

        // Get atom positions for the structure
        AtomPositions ap = this.structure.getAtomPositions();

        // The main index is half of the trajectory range (where amplitude = 0)
        int mainindex = this.trajRangeNegPos / 2;

        // Ensure the proper main index is tracked in the NMAController
        nmaController.setActiveInitialStructureSnapshotIdFromModeTraj(this.structure);

        // Store the original positions if not already stored - this is critical
        // for preventing compounding deformations on repeated trajectory computations
        if (nmaController.getInitialPositionMapByStruct(this.structure,
                nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure))
                .get(this.structure) == null) {

            log.info("Storing original positions for structure " + this.structure.getName());

            // Store positions using the main index
            nmaController.getInitialPositionMapByStruct(
                    this.structure,
                    nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure));
        }

        // Collections to store computed data (instead of directly modifying structure)
        List<List<Vector3f>> snapshotsToAdd = new ArrayList<>();
        List<Double> coeffListDouble = new ArrayList<>();
        List<File> filesToSet = new ArrayList<>(this.structure.getSources());

        // For progress tracking
        final int totalSteps = this.trajRangeNegPos + 1;
        AtomicInteger currentStep = new AtomicInteger(0);

        // Get all atoms and filter to relevant CA atoms
        List<Atom> allAtoms = nmaController.getStructureAllAtoms(this.structure);
        List<Atom> calphaAtomsByChain = nmaController.getStructureCAlphaAtomsByChain(
                this.structure, this.chains, allAtoms);

        // Process each coefficient to generate the corresponding snapshot
        coeffList.forEach((double coeff) -> {
            // Support for interruption
            if (Thread.currentThread().isInterrupted()) {
                return;
            }

            // Add source file with coefficient appended to name
            if (!filesToSet.isEmpty()) {
                filesToSet.add(new File(filesToSet.get(0).getAbsolutePath() + coeff));
            }
            coeffListDouble.add(coeff);

            // Variables for snapshot computation
            Map<Atom, Vector3f> currSnapMap = null;
            List<Vector3f> currSnapTransList = null;
            Map<Atom, Vector3f> currSnapTransMap = null;

            // Generate coefficient list for each mode
            List<Float> coeffFloatList = new ArrayList<>();
            double divCpt = 0;

            // Handle combinations vs single modes differently
            if (nmaController.getActiveCombinationByStruct(this.structure) != null) {
                // For combinations without phases
                if (nmaController.getActiveCombinationByStruct(this.structure).getPhases().isEmpty()) {
                    for (NMA nm : nmaList) {
                        divCpt = divCpt + (coeff / nmaList.size());
                        coeffFloatList.add((float) divCpt);
                    }
                } // For combinations with phases
                else {
                    for (Float phase : nmaController.getActiveCombinationByStruct(this.structure).getPhases()) {
                        divCpt = divCpt + (coeff / nmaList.size());
                        if (Math.signum(phase) == -1) {
                            coeffFloatList.add(-1f * (float) divCpt);
                        } else {
                            coeffFloatList.add((float) divCpt);
                        }
                    }
                }
            } // For single mode
            else {
                coeffFloatList.add((float) coeff);
            }

            try {
                // Compute snapshot based on normal modes and coefficients
                // This uses our modified method that prevents compounding deformations
                currSnapMap = this.computeSnapshot(calphaAtomsByChain, new ArrayList<>(nmaList), coeffFloatList);
            } catch (IOException | IncompleteDataException ex) {
                // Log exception but continue
                Logger.getLogger(ModeTrajectory.class.getName()).log(
                        Level.SEVERE, "Error computing snapshot", ex);
            }

            // Rebuild side chains based on CA atom positions
            try {
                if (nmaController.isScRebuildRMS()) {
                    currSnapTransMap = this.rebuildSCReloadedRMSReworked(
                            currSnapMap, calphaAtomsByChain, 1, 1);
                } else {
                    currSnapTransMap = this.rebuildSCReloaded(
                            currSnapMap, calphaAtomsByChain, 2, 4);
                }
            } catch (IOException | NullPointerException ex) {
                Logger.getLogger(ModeTrajectory.class.getName()).log(
                        Level.SEVERE, "Error rebuilding side chains", ex);
            }

            // Process computed snapshot if available
            if (currSnapTransMap != null) {
                // Convert map to ordered list of vectors
                currSnapTransList = currSnapTransMap.entrySet().stream()
                        .sorted(Comparator.comparing(Map.Entry::getKey))
                        .map(Map.Entry::getValue)
                        .collect(Collectors.toList());

                // Add to our collection instead of directly modifying structure
                snapshotsToAdd.add(currSnapTransList);
                this.currSnapMapBySnapId.put(snapshotsToAdd.size(), currSnapTransMap);
            }

            // Report progress
            if (progressCallback != null) {
                int progress = (int) (100 * currentStep.incrementAndGet() / totalSteps);
                progressCallback.accept(progress);
            }
        });

        // =========================================================================
        // Create oscillation by mirroring snapshots
        // =========================================================================
        // First, keep track of the forward trajectory
        List<List<Vector3f>> forwardSnapshots = new ArrayList<>(snapshotsToAdd);

        // Collections for the reversed part
        List<List<Vector3f>> reversedSnapshots = new ArrayList<>();
        List<Double> reversedCoeffs = new ArrayList<>();

        // Process mirroring only if we have snapshots
        if (!forwardSnapshots.isEmpty()) {
            // This is the snapshot at the maximum amplitude (e.g., 10)
            // We don't need to use it, but keeping reference for clarity
            List<Vector3f> peakSnapshot = forwardSnapshots.get(forwardSnapshots.size() - 1);

            // Copy snapshots list for mirroring
            List<List<Vector3f>> toMirror = new ArrayList<>(forwardSnapshots);

            // CRITICAL: Start from second-to-last snapshot (index size-2) to avoid 
            // duplicating the peak amplitude, creating proper oscillation
            for (int i = toMirror.size() - 2; i >= 0; i--) {
                reversedSnapshots.add(toMirror.get(i));
            }

            // Handle coefficient list for reverse part
            if (!coeffListDouble.isEmpty()) {
                // Skip the peak value (index size-1) for the reverse coefficients
                for (int i = coeffListDouble.size() - 2; i >= 0; i--) {
                    reversedCoeffs.add(coeffListDouble.get(i));
                }

                // Add files for oscillation part
                for (Double coeff : reversedCoeffs) {
                    if (!filesToSet.isEmpty()) {
                        filesToSet.add(new File(
                                filesToSet.get(0).getAbsolutePath() + "_2_" + coeff));
                    }
                }
            }
        }

        // Combine forward and reverse trajectories for complete oscillation
        List<List<Vector3f>> allSnapshots = new ArrayList<>();
        allSnapshots.addAll(forwardSnapshots);     // Forward trajectory (includes peak)
        allSnapshots.addAll(reversedSnapshots);    // Reversed trajectory (excludes peak)

        // Should always remove initial PDB snapshot for proper oscillation
        boolean shouldRemoveInitialSnapshot = true;

        // If this is a first-time computation, add additional logging
        if (ap.getSnapshotCount() <= 1) {
            log.debug("First time trajectory computation for " + this.structure.getName());
        }

        // Create and return result object
        return new EDTStructureModifier.TrajectoryModificationResult(
                allSnapshots, filesToSet, mainindex, shouldRemoveInitialSnapshot);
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
            Vector3f p1 = atom.getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure));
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
//        System.err.println(rmsd);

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
            Vector3f tempVec = new Vector3f(at.getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure)));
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

        // ============ NEW: Early validation ============
        if (this.structure == null) {
            log.warn("computeSnapshot: Structure is null - aborting");
            return new HashMap<>();
        }

        if (this.chains == null || this.chains.isEmpty()) {
            log.warn("computeSnapshot: No chains defined - aborting");
            return new HashMap<>();
        }

        // Filter atoms to those relevant to the chains
        List<Atom> relevantAtoms = nmaController.getStructureCAlphaAtomsByChain(
                this.structure, this.chains, atomList);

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

            int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);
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

        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);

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
            resultMap.put(atom, newPos);
        }

        return resultMap;
    }

    public List<Vector3f> compSnapshot(NMA mode, double coeff, Map<Atom, Vector3f> posAtomMap) throws IOException, NullPointerException, IncompleteDataException {
        boolean isCATrace = true;
        List<Vector3f> currSnap = new ArrayList<>();
        List<Vector3f> currSnapCA = new ArrayList<>();
        List<Vector3f> currSnapTrans;
        List<Atom> atoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            atoms = this.structure.getAllAtoms();
        } else {
            atoms = this.structure.getAtoms();
        }

        if (Objects.equals(mode.getIsVibrational(), Boolean.FALSE) || !mode.isModeVibrationalMapCompForChain()) {
            mode.rawModeToVibrational();
        }

        for (Atom atom : posAtomMap.keySet()) {
            Vector3f p = posAtomMap.get(atom);

            float x = 0;
            float y = 0;
            float z = 0;
            if (!atom.getResidue().isSolvent() && atom.getResidue().isAminoAcid()
                    && nmaController.getAtomIsAlternateLocationMatching(atom)) {
                if (isCATrace) {
                    if (!this.chains.isEmpty()) {
                        if (atom.isAlphaCarbon()
                                && this.chains.contains(atom.getChain()) /*&& atom.getResidue().getId() < this.mode.getModeArraySize()*/) {
                            x = (float) (mode.getVibrationalAtomX(atom) * coeff);
                            y = (float) (mode.getVibrationalAtomY(atom) * coeff);
                            z = (float) (mode.getVibrationalAtomZ(atom) * coeff);
                            currSnapCA.add(new Vector3f((p.x * 0.1f + x) / 0.1f, (p.y * 0.1f + y) / 0.1f, (p.z * 0.1f + z) / 0.1f));
                            // currSnapCA.add(new Vector3f((p.x + x) / 0.1f, (p.y + y) / 0.1f, (p.z + z) / 0.1f));
                        }
                    } else {
                        if (atom.isAlphaCarbon()) {
                            x = (float) (mode.getVibrationalAtomX(atom) * coeff);
                            y = (float) (mode.getVibrationalAtomY(atom) * coeff);
                            z = (float) (mode.getVibrationalAtomZ(atom) * coeff);
                            currSnapCA.add(new Vector3f((p.x * 0.1f + x) / 0.1f, (p.y * 0.1f + y) / 0.1f, (p.z * 0.1f + z) / 0.1f));
                            //  currSnapCA.add(new Vector3f((p.x + x) / 0.1f, (p.y + y) / 0.1f, (p.z + z) / 0.1f));
                        }
                    }
                } else {
                    if (this.chains.contains(atom.getChain()) /*&& atom.getResidue().getId() < this.mode.getModeArraySize()*/) {
//                                x = (float) (this.mode.getX(atom.getResidue().getId()) * coeff);
//                                y = (float) (this.mode.getY(atom.getResidue().getId()) * coeff);
//                                z = (float) (this.mode.getZ(atom.getResidue().getId()) * coeff);
                    }
                }
            }
            currSnap.add(new Vector3f((p.x * 0.1f + x) / 0.1f, (p.y * 0.1f + y) / 0.1f, (p.z * 0.1f + z) / 0.1f));
//                currSnap.add(new Vector3f(p.x + 10, p.y + 10, p.z + 10));
        }
        if (this.structure.getSnapshotCount() > 1 && this.structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRangeNegPos / 2) + 1 && coeff == 0.0) {
            currSnapTrans = currSnap;
        } else {
            List<Atom> calphaAtoms = nmaController.getStructureCAlphaAtomsByChain(this.structure, this.chains, atoms);

            List<Vector3f> minmizedCurrSnapCA = new ArrayList<>();
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(this.structure);
            if (nmaResult.isPresent()) {
                Map<Integer, String> filenames = nmaResult.get().getFilenames();
                if (nmaController.isTrajMinimized() && filenames.isEmpty()) {
                    minmizedCurrSnapCA = nmaController.miniNormalModeCurrSnap(this.structure, currSnapCA, true);
                } else {
                    minmizedCurrSnapCA = currSnapCA;
                }
            }

            Map<Atom, Vector3f> currSnapMap = zipToMap(calphaAtoms, minmizedCurrSnapCA);

            Map<Atom, Vector3f> testMap;
            try {
                testMap = this.rebuildSCReloadedRMSReworked(currSnapMap, calphaAtoms, 1, 1);
            } catch (NullPointerException npe) {
                Exceptions.printStackTrace(npe);
                log.error("NMA Trajectory Computation error");
                throw new NullPointerException(npe.getMessage());
            }

            currSnapTrans = testMap.entrySet().stream()
                    .sorted(Comparator.comparing(Map.Entry::getKey))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
        }
        return currSnapTrans;
    }

    public HashMap<Atom, Vector3f> localCompSnapshotRebuildSC(List<Atom> selCalphaTunnelList, List<NMA> nma1, List<Float> floatList) throws IOException, IncompleteDataException {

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
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);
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

    public HashMap<Atom, Vector3f> rebuildSCReloaded(Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomList, int atomSpanFromMiddle, int atomRepeat) {
        // Local variables
        Atom[] refs;
        Atom[] refs2;

        int totalNumberAtomsInSpan = 1 + (2 * atomSpanFromMiddle);
        List<Integer> listOfIdNbAtoms = IntStream.range(0, totalNumberAtomsInSpan).boxed().collect(Collectors.toList());

        Vector3f[] ref = new Vector3f[totalNumberAtomsInSpan * atomRepeat];
        Vector3f[] ref2 = new Vector3f[totalNumberAtomsInSpan * atomRepeat];

        Residue res;
        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();
        // Iiterate over all Atoms and then filter Calpha atoms
        int id = 0;
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            allAtoms = new ArrayList<>(this.structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(this.structure.getAtoms());
        }
        Residue resPrev = Residue.newInstance(allAtoms.get(allAtoms.size() - 1)
                .getResidue(), allAtoms.get(allAtoms.size() - 1).getChain());
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);
        for (Atom atom : allAtoms) {
            res = atom.getResidue();
            if (atom.isAlphaCarbon()) {
                // Corresponding calpha residue
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain())
                        && res.getId() != resPrev.getId()
                        && nmaController.getAtomIsAlternateLocationMatching(atom)) {
                    id = cAlphaAtomList.indexOf(atom);

                    List<Integer> spanListEdgeStart = IntStream.rangeClosed(0, atomSpanFromMiddle - 1).boxed().collect(Collectors.toList());
                    int end = cAlphaAtomList.size() /*- 1*/;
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
                            refs[i] = cAlphaAtomList.get(i);
                            refs2[i] = cAlphaAtomList.get(i);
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

                            refs[value2] = cAlphaAtomList.get(value1);
                            refs2[value2] = cAlphaAtomList.get(value1);
                        }

                        // Common case inside the protein sequence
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

                            refs[value2] = cAlphaAtomList.get(value1);
                            refs2[value2] = cAlphaAtomList.get(value1);
                        }
                    }

                    Iterator itRefs = Arrays.asList(refs).iterator();
                    Iterator itListOfIdNbAtoms = listOfIdNbAtoms.iterator();
                    while (itRefs.hasNext() && itListOfIdNbAtoms.hasNext()) {
                        Atom value1 = (Atom) itRefs.next();
                        int value2 = (int) itListOfIdNbAtoms.next();

                        ref[value2] = new Vector3f(value1.getPosition(initialSnapId));
                        ref2[value2] = new Vector3f(calphaModePosMap.get(value1));
                    }

                    // repeat array 4* to upsample to 20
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
                        // If atoms are selected correctly, it shouldn't happen
                        // For some edge cases
                        log.error("NMA Trajectory Computation error");
                        throw new NullPointerException(ex.getMessage());
                    }
                    Vector3f translationA = sa.getTranslationA();
                    Vector3f translationB = sa.getTranslationB();
                    Matrix4f rotationB = sa.getRotationMatrix();

                    List<Atom> allResidueAtoms = null;
                    if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                        allResidueAtoms = new ArrayList<>(res.getAllAtoms());
                    } else {
                        allResidueAtoms = new ArrayList<>(res.getAtoms());
                    }
                    for (Atom atRes : allResidueAtoms) {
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
                            returnVecMap.put(atRes, tempVec);
                        } else if (nmaController.getAtomIsAlternateLocationMatching(atRes)) {
                            returnVecMap.put(atRes, new Vector3f(calphaModePosMap.get(atRes).x,
                                    calphaModePosMap.get(atRes).y,
                                    calphaModePosMap.get(atRes).z));
                        }
                    }
                } else if (atom.getAlternateLocation() != atom.getResidue().getPreferredAlternateLocation()) {
                    List<Atom> allResAtoms = null;
                    if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                        allResAtoms = new ArrayList<>(res.getAllAtoms());
                    } else {
                        allResAtoms = new ArrayList<>(res.getAtoms());
                    }
                    for (Atom atResN : allResAtoms) {
                        returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                                atResN.getPosition(initialSnapId).y,
                                atResN.getPosition(initialSnapId).z));
                    }
                }
                resPrev = res;
            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain())) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atResN : allResAtoms) {
                    returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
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
                    returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            }
        }
        return returnVecMap;
    }

    public RotationTransformationMatrix computeLocalizedATraceTransformation(Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList, int id,
            int initialSnapId, int atomSpanFromMiddle, int atomRepeat) throws IOException {
        /**
         * LOCAL VARIABLES
         */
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
        int end = cAlphaAtomsByChainList.size() /*- 1*/;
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
                refs[i] = cAlphaAtomsByChainList.get(i);
                refs2[i] = cAlphaAtomsByChainList.get(i);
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

                refs[value2] = cAlphaAtomsByChainList.get(value1);
                refs2[value2] = cAlphaAtomsByChainList.get(value1);
            }

            // Common case inside the protein sequence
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

                refs[value2] = cAlphaAtomsByChainList.get(value1);
                refs2[value2] = cAlphaAtomsByChainList.get(value1);
            }
        }

        Iterator itRefs = Arrays.asList(refs).iterator();
        Iterator itListOfIdNbAtoms = listOfIdNbAtoms.iterator();
        while (itRefs.hasNext() && itListOfIdNbAtoms.hasNext()) {
            Atom value1 = (Atom) itRefs.next();
            int value2 = (int) itListOfIdNbAtoms.next();

            ref[value2] = new Vector3f(value1.getPosition(initialSnapId));
            ref2[value2] = new Vector3f(calphaModePosMap.get(value1));
        }

        RotationTransformationMatrix rotationTransMtrx = calculateTransformationSC(atomRepeat, totalNumberAtomsInSpan, refs2, refs, ref2, ref, quatRot);
        return rotationTransMtrx;
    }

    private void applyTransformationToResidue(Map<Atom, Vector3f> calphaModePosMap, Residue residue, int initialSnapId,
            RotationTransformationMatrix rotationTransMtrx,
            HashMap<Atom, Vector3f> returnVecMap, Atom referenceAlphaCarbon, char preferredAltLoc) {
        List<Atom> allResidueAtoms = getAllResidueAtoms(residue);
        //log.debug("Number of atoms in residue: " + allResidueAtoms.size());

        // Get the transformed position of the preferred alpha carbon
        Vector3f preferredAlphaCarbonPos = calphaModePosMap.get(referenceAlphaCarbon);

        for (Atom atom : allResidueAtoms) {
            Vector3f originalPos = atom.getPosition(initialSnapId);
            Vector3f transformedPos;

            if (atom.isAlphaCarbon()) {
                // For alpha carbons, use the position from calphaModePosMap
                transformedPos = preferredAlphaCarbonPos;
            } else {
                // For non-alpha atoms, apply the transformation
                // If the atom has an alternate location different from the preferred one,
                // use the position of the corresponding atom with the preferred location
                if (atom.getAlternateLocation() != '\0' && atom.getAlternateLocation() != preferredAltLoc) {
                    Atom preferredAtom = allResidueAtoms.stream()
                            .filter(a -> a.getName().equals(atom.getName())
                            && (a.getAlternateLocation() == preferredAltLoc || a.getAlternateLocation() == '\0'))
                            .findFirst()
                            .orElse(atom);
                    originalPos = preferredAtom.getPosition(initialSnapId);
                }
                Vector3f[] tempVector = new Vector3f[]{originalPos};
                double[][] returnedTransfo = applyTransformationSC(rotationTransMtrx.getCompRotVRotV(), rotationTransMtrx.getTranslationV(), tempVector);
                transformedPos = new Vector3f((float) returnedTransfo[0][0], (float) returnedTransfo[0][1], (float) returnedTransfo[0][2]);
            }

            returnVecMap.put(atom, transformedPos);
            //log.debug("Added atom: " + atom.getName() + " (alt: " + atom.getAlternateLocation() + ") to returnVecMap");
        }

        //log.debug("Total atoms added to returnVecMap for this residue: " + allResidueAtoms.size());
    }

    private void addAlternateLocationAlphaCarbon(Atom alphaCarbon, int initialSnapId, HashMap<Atom, Vector3f> returnVecMap) {
        // Logic to add alternate location alpha carbon
        Vector3f position = new Vector3f(alphaCarbon.getPosition(initialSnapId).x,
                alphaCarbon.getPosition(initialSnapId).y,
                alphaCarbon.getPosition(initialSnapId).z);
        returnVecMap.put(alphaCarbon, position);
    }

    private boolean shouldAddResidueAtoms(Residue residue, Atom atom) {
        return residue.isSolvent() || !residue.isAminoAcid() || !this.chains.contains(atom.getChain());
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

    @Deprecated
    private Vector3f[] createTempVectorsToTransform(List<Atom> atoms, int initialSnapId) {
        Vector3f[] vectors = new Vector3f[atoms.size()];
        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            vectors[i] = new Vector3f(atom.getPosition(initialSnapId).x,
                    atom.getPosition(initialSnapId).y,
                    atom.getPosition(initialSnapId).z);
        }
        return vectors;
    }

    @Deprecated
    private void updateReturnVecMap(HashMap<Atom, Vector3f> returnVecMap, List<Atom> atoms, double[][] transformedVectors) {
        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            Vector3f transformedVector = new Vector3f((float) transformedVectors[i][0],
                    (float) transformedVectors[i][1],
                    (float) transformedVectors[i][2]);
            returnVecMap.put(atom, transformedVector);
        }
    }

    @Deprecated
    private void addTransformedAlphaCarbon(HashMap<Atom, Vector3f> returnVecMap, Atom alphaCarbon, Map<Atom, Vector3f> calphaModePosMap) {
        Vector3f transformedPosition = calphaModePosMap.get(alphaCarbon);
        returnVecMap.put(alphaCarbon, new Vector3f(transformedPosition.x, transformedPosition.y, transformedPosition.z));
    }

    private Residue getPreviousResidue(List<Atom> allAtoms) {
        // Assuming allAtoms is not empty and has at least one atom.
        Atom lastAtom = allAtoms.get(allAtoms.size() - 1);
        return Residue.newInstance(lastAtom.getResidue(), lastAtom.getChain());
    }

    private void processAlphaCarbon(Atom alphaCarbon, Residue residue, Residue previousResidue, int initialSnapId,
            Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList,
            int atomSpanFromMiddle, int atomRepeat, HashMap<Atom, Vector3f> returnVecMap) throws IOException {
        //log.debug("Processing alpha carbon for residue: " + residue.getIdentifier() + " " + residue.getId() + " " + residue.getChain().getIdentifier());

        if (isEligibleAlphaCarbon(alphaCarbon, residue, previousResidue)) {
            char preferredAltLoc = residue.getPreferredAlternateLocation();
            Atom preferredAlphaCarbon = (alphaCarbon.getAlternateLocation() == preferredAltLoc || alphaCarbon.getAlternateLocation() == '\0')
                    ? alphaCarbon
                    : residue.getAtoms().stream()
                            .filter(a -> a.isAlphaCarbon() && (a.getAlternateLocation() == preferredAltLoc || a.getAlternateLocation() == '\0'))
                            .findFirst()
                            .orElse(alphaCarbon);

            int id = cAlphaAtomsByChainList.indexOf(preferredAlphaCarbon);
            RotationTransformationMatrix rotationTransMtrx = computeLocalizedATraceTransformation(calphaModePosMap,
                    cAlphaAtomsByChainList, id, initialSnapId,
                    atomSpanFromMiddle, atomRepeat);

            applyTransformationToResidue(calphaModePosMap, residue, initialSnapId, rotationTransMtrx, returnVecMap, preferredAlphaCarbon, preferredAltLoc);
        } else {
            //log.debug("Alpha carbon not eligible for processing: " + residue.getIdentifier() + " " + residue.getId() + " " + residue.getChain().getIdentifier());
            //log.debug("Previous residue: " + previousResidue.getIdentifier() + " " + previousResidue.getId() + " " + previousResidue.getChain().getIdentifier());
            addAlternateLocationAlphaCarbon(alphaCarbon, initialSnapId, returnVecMap);
        }
    }

    private boolean isEligibleAlphaCarbon(Atom alphaCarbon, Residue residue, Residue previousResidue) {
        boolean notSolvent = !residue.isSolvent();
        boolean isAminoAcid = residue.isAminoAcid();
        boolean inSelectedChain = this.chains.contains(alphaCarbon.getChain());
        boolean notPreviousResidue = residue.getId() != previousResidue.getId();
        boolean alternateLocationMatches = nmaController.getAtomIsAlternateLocationMatching(alphaCarbon);

        // If this is an alternate location, we should process it even if it's the same residue ID as the previous one
        if (alphaCarbon.getAlternateLocation() != '\0') {
            notPreviousResidue = true;
        }

        /*log.debug("Eligibility for " + residue.getIdentifier() + " " + residue.getId() + " " + residue.getChain().getIdentifier()
        + ": notSolvent=" + notSolvent
        + ", isAminoAcid=" + isAminoAcid
        + ", inSelectedChain=" + inSelectedChain
        + ", notPreviousResidue=" + notPreviousResidue
        + ", alternateLocationMatches=" + alternateLocationMatches);*/
        return notSolvent && isAminoAcid && inSelectedChain && notPreviousResidue && alternateLocationMatches;
    }

    public HashMap<Atom, Vector3f> rebuildSCReloadedRMSReworked(Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomsByChainList, int atomSpanFromMiddle, int atomRepeat) throws IOException {
        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();
        List<Atom> structureAllAtoms = nmaController.getStructureAllAtoms(this.structure);
        Residue previousResidue = getPreviousResidue(structureAllAtoms);
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);

        Map<Residue, Integer> residueAtomCounts = new HashMap<>();

        for (Atom atom : structureAllAtoms) {
            Residue currentResidue = atom.getResidue();
            residueAtomCounts.put(currentResidue, residueAtomCounts.getOrDefault(currentResidue, 0) + 1);

            if (atom.isAlphaCarbon() && (atom.getAlternateLocation() == currentResidue.getPreferredAlternateLocation() || atom.getAlternateLocation() == '\0')) {
                processAlphaCarbon(atom, currentResidue, previousResidue, initialSnapId, calphaModePosMap, cAlphaAtomsByChainList,
                        atomSpanFromMiddle, atomRepeat, returnVecMap);
                previousResidue = currentResidue;
            } else if (shouldAddResidueAtoms(currentResidue, atom)) {
                addResidueAtoms(currentResidue, initialSnapId, returnVecMap);
            }
        }

        /*        // Check for residues with missing atoms
        for (Map.Entry<Residue, Integer> entry : residueAtomCounts.entrySet()) {
        Residue residue = entry.getKey();
        int expectedAtomCount = entry.getValue();
        int actualAtomCount = (int) returnVecMap.keySet().stream()
        .filter(atom -> atom.getResidue().equals(residue))
        .count();
        
        if (actualAtomCount < expectedAtomCount) {
        log.error("Residue " + residue.getIdentifier() + " " + residue.getId() + " " + residue.getChain().getIdentifier()
        + " is missing atoms. Expected: " + expectedAtomCount + ", Actual: " + actualAtomCount);
        }
        }
        
        // Compare allAtoms with returnVecMap keys
        Set<Atom> missingAtoms = new HashSet<>(structureAllAtoms);
        missingAtoms.removeAll(returnVecMap.keySet());
        
        log.debug("Total atoms in structure: " + structureAllAtoms.size());
        log.debug("Total atoms in returnVecMap: " + returnVecMap.size());
        log.debug("Number of missing atoms: " + missingAtoms.size());
        
        if (!missingAtoms.isEmpty()) {
        log.error("The following atoms are missing from returnVecMap:");
        for (Atom missingAtom : missingAtoms) {
        Residue residue = missingAtom.getResidue();
        log.error("Atom: " + missingAtom.getName()
        + ", Alt Location: '" + (missingAtom.getAlternateLocation() == '\0' ? "none" : missingAtom.getAlternateLocation()) + "'"
        + ", Residue preferred location: '" + (residue.getPreferredAlternateLocation() == '\0' ? "none" : residue.getPreferredAlternateLocation()) + "'"
        + ", Residue: " + residue.getIdentifier()
        + ", ResID: " + residue.getId()
        + ", Chain: " + residue.getChain().getIdentifier());
        }
        }
        
        // Add a check for any extra atoms in returnVecMap that are not in structureAllAtoms
        Set<Atom> extraAtoms = new HashSet<>(returnVecMap.keySet());
        extraAtoms.removeAll(structureAllAtoms);
        
        if (!extraAtoms.isEmpty()) {
        log.warn("The following atoms are in returnVecMap but not in structureAllAtoms:");
        for (Atom extraAtom : extraAtoms) {
        Residue residue = extraAtom.getResidue();
        log.warn("Atom: " + extraAtom.getName()
        + ", Alt Location: '" + (extraAtom.getAlternateLocation() == '\0' ? "none" : extraAtom.getAlternateLocation()) + "'"
        + ", Residue: " + residue.getIdentifier()
        + ", ResID: " + residue.getId()
        + ", Chain: " + residue.getChain().getIdentifier());
        }
        }*/
        return returnVecMap;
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

        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);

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

    public double[][] applyTransformationSC(double[][] rotation, double[] translation, Vector3f[] coordsA) {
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
        Map<Residue, Double> massesOfAtomsToTransformMap = null;
        Map<Residue, Double> myMassValuesMap = nmaController.getMassesDataByStruct(this.structure);
        if (myMassValuesMap != null) {
            massesOfAtomsToTransformMap = myMassValuesMap;
        }
        double[] massesOfAtomsToTransform = new double[nbOfAtoms];
        double[] massesWeightedOfAtomsToTransform = new double[nbOfAtoms];
        int cpt = 0;
        double massesSum = 0d;
        for (Atom atom : refsA) {
            double mass = massesOfAtomsToTransformMap.get(atom.getResidue());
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

    @Deprecated
    public Map<Atom, Vector3f> testRebuildSC(Map<Atom, Vector3f> calphaModePos, List<Atom> cAlphaAtomList) {
        // Local variables
        Atom[] refs;
        Atom[] refs2;
        Vector3f[] ref = new Vector3f[20];
        Vector3f[] ref2 = new Vector3f[20];
        int cptAtom;
        Residue res;
        HashMap<Atom, Vector3f> returnVecMap = new HashMap<>();
        // Iiterate over all Atoms and then filter Calpha atoms
        int id = 0;
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            allAtoms = new ArrayList<>(this.structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(this.structure.getAtoms());
        }
        // Change 14062020: The first residue for residue previous test
        Residue resPrev = Residue.newInstance(allAtoms.get(allAtoms.size() - 1)
                .getResidue(), allAtoms.get(allAtoms.size() - 1).getChain());
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure);
        for (Atom atom : allAtoms) {
            res = atom.getResidue();

            if (atom.isAlphaCarbon()) {
                // Corresponding calpha residue
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain())
                        && res.getId() != resPrev.getId()
                        && nmaController.getAtomIsAlternateLocationMatching(atom)) {
                    id = cAlphaAtomList.indexOf(atom);
                    if (id == 0 || id == 1 || id == 2) {
                        refs = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(1), cAlphaAtomList.get(2), cAlphaAtomList.get(3), cAlphaAtomList.get(4)};
                        refs2 = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(1), cAlphaAtomList.get(2), cAlphaAtomList.get(3), cAlphaAtomList.get(4)};
                    } else if ((id == cAlphaAtomList.size() - 1) || (id == cAlphaAtomList.size() - 2) || (id == cAlphaAtomList.size() - 3)) {
                        refs = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(cAlphaAtomList.size() - 4),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 3),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 2),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 1)};
                        refs2 = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(cAlphaAtomList.size() - 4),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 3),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 2),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 1)};
                    } else {
                        refs = new Atom[]{cAlphaAtomList.get(id - 2), cAlphaAtomList.get(id - 1), atom, cAlphaAtomList.get(id + 1), cAlphaAtomList.get(id + 2)};
                        refs2 = new Atom[]{cAlphaAtomList.get(id - 2), cAlphaAtomList.get(id - 1), atom, cAlphaAtomList.get(id + 1), cAlphaAtomList.get(id + 2)};
                    }
                    CombinatorialExtensions ce = new CombinatorialExtensions();
                    cptAtom = 0;
                    for (Atom a : refs) {
                        ref[cptAtom] = a.getPosition(initialSnapId);
                        ref[cptAtom + 1] = a.getPosition(initialSnapId);
                        ref[cptAtom + 2] = a.getPosition(initialSnapId);
                        ref[cptAtom + 3] = a.getPosition(initialSnapId);
                        cptAtom += 4;
                    }
                    cptAtom = 0;
                    for (Atom a : refs2) {
                        ref2[cptAtom] = calphaModePos.get(a);
                        ref2[cptAtom + 1] = calphaModePos.get(a);
                        ref2[cptAtom + 2] = calphaModePos.get(a);
                        ref2[cptAtom + 3] = calphaModePos.get(a);
                        cptAtom += 4;
                    }
                    StructureAlignment sa = null;
                    try {
                        sa = ce.align(ref2, ref);
                    } catch (NullPointerException ex) {
                        // If atoms are selected correctly, it shouldn't happen
                        // For some edge cases
                        System.err.println("o");
                    }
                    Vector3f translationA = sa.getTranslationA();
                    Vector3f translationB = sa.getTranslationB();
                    Matrix4f rotationB = sa.getRotationMatrix();

                    for (Atom atRes : res.getAllAtoms()) {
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
                            returnVecMap.put(atRes, tempVec);
                        } else {
                            returnVecMap.put(atRes, new Vector3f(calphaModePos.get(atRes).x,
                                    calphaModePos.get(atRes).y,
                                    calphaModePos.get(atRes).z));
                        }
                    }
                }
                resPrev = res;
            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain()) || res.getId() == resPrev.getId()) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom atResN : allResAtoms) {
                    returnVecMap.put(atResN, new Vector3f(atResN.getPosition(initialSnapId).x,
                            atResN.getPosition(initialSnapId).y,
                            atResN.getPosition(initialSnapId).z));
                }
            }
        }
        return returnVecMap;
    }

    @Deprecated
    private List<Vector3f> rebuildSC(List<Vector3f> atomModePos) {
        int[] refs;
        int[] refs2;
        List<Atom> ref = new ArrayList<>();
        List<Vector3f> ref2 = new ArrayList<>();
        List<Vector3f> resultVecList = new ArrayList<>();
        int chainOffset = 0;
        Chain chain;
        Residue res;
        String tempChainStr = this.structure.getChains().get(0).toString();
        Chain previousChain = null;
        int tempResNb = Integer.MAX_VALUE;
        int id = 0;
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(this.structure)) {
            allAtoms = new ArrayList<>(this.structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(this.structure.getAtoms());
        }
        for (Atom atom : allAtoms) {
            res = atom.getResidue();
            chain = atom.getChain();
            List<Atom> cAlphaAtoms = chain.getAlphaCarbons();
            if (!chain.getIdentifier().equals(tempChainStr)) {
                chainOffset += previousChain.getAlphaCarbons().size();
            }
            // Chack that we ar ein the 1st atom of the residue
            if (tempResNb != res.getId()) {
                if (!res.isSolvent() && res.isAminoAcid() && this.chains.contains(chain)) {
                    ref.clear();
                    ref2.clear();
                    id = res.getId() - chainOffset >= 0 ? res.getId() - chainOffset : res.getId();
                    if (id == 0 || id == 1 || id == 2) {
//                        refs = new int[]{0, 1, 2};
//                        refs2 = new int[]{cAlphaAtoms.get(0).getId(), cAlphaAtoms.get(1).getId(), cAlphaAtoms.get(2).getId()};
                        refs = new int[]{0, 1, 2, 3, 4};
                        refs2 = new int[]{cAlphaAtoms.get(0).getId(), cAlphaAtoms.get(1).getId(), cAlphaAtoms.get(2).getId(),
                            cAlphaAtoms.get(3).getId(), cAlphaAtoms.get(4).getId()};
//                    } else if (id == cAlphaAtoms.size() - 1) {
//                        refs = new int[]{id - 2, id - 1, id};
//                        refs2 = new int[]{cAlphaAtoms.get(id - 2).getId(), cAlphaAtoms.get(id - 1).getId(), cAlphaAtoms.get(id).getId()};
                    } else if ((id == cAlphaAtoms.size() - 1) || (id == cAlphaAtoms.size() - 2) || (id == cAlphaAtoms.size() - 3)) {
                        refs = new int[]{id - 4, id - 3, id - 2, id - 1, id};
                        refs2 = new int[]{cAlphaAtoms.get(id - 4).getId(), cAlphaAtoms.get(id - 3).getId(),
                            cAlphaAtoms.get(id - 2).getId(), cAlphaAtoms.get(id - 1).getId(), cAlphaAtoms.get(id).getId()};
                    } else {
//                        refs = new int[]{id - 1, id, id + 1};
//                        refs2 = new int[]{cAlphaAtoms.get(id - 1).getId(), cAlphaAtoms.get(id).getId(), cAlphaAtoms.get(id + 1).getId()};
                        refs = new int[]{id - 2, id - 1, id, id + 1, id + 2};
                        refs2 = new int[]{cAlphaAtoms.get(id - 2).getId(), cAlphaAtoms.get(id - 1).getId(), cAlphaAtoms.get(id).getId(),
                            cAlphaAtoms.get(id + 1).getId(), cAlphaAtoms.get(id + 2).getId()};
                    }
                    CombinatorialExtensions ce = new CombinatorialExtensions();

                    for (int i : refs) {
                        ref.add(cAlphaAtoms.get(i));
                        ref.add(cAlphaAtoms.get(i));
                        ref.add(cAlphaAtoms.get(i));
                        ref.add(cAlphaAtoms.get(i));
//                        ref.add(cAlphaAtoms.get(i));
//                        ref.add(cAlphaAtoms.get(i));
                    }
                    for (int i : refs2) {
                        ref2.add(atomModePos.get(i));
                        ref2.add(atomModePos.get(i));
                        ref2.add(atomModePos.get(i));
                        ref2.add(atomModePos.get(i));
//                        ref2.add(atomModePos.get(i));
//                        ref2.add(atomModePos.get(i));
                    }

                    Vector3f[] refCaPos = new Vector3f[ref.size()];
                    Vector3f[] modeCaPos = new Vector3f[ref.size()];
                    for (int i = 0; i < ref.size(); i++) {
                        // Change 02022020: Get first after removing them all
                        refCaPos[i] = new Vector3f(ref.get(i).getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure)));
                        modeCaPos[i] = new Vector3f(ref2.get(i));
                    }
                    StructureAlignment sa = ce.align(modeCaPos, refCaPos);
                    Vector3f translationA = sa.getTranslationA();
                    Vector3f translationB = sa.getTranslationB();
                    Matrix4f rotationB = sa.getRotationMatrix();

//                    double det = rotationB.determinant();
//                    if (det < 0) {
//                        float f02 = rotationB.getM02() * -1.0f;
//                        float f12 = rotationB.getM12() * -1.0f;
//                        float f22 = rotationB.getM22() * -1.0f;
//                        float f32 = rotationB.getM32() * -1.0f;
//                        rotationB.setM02(f02);
//                        rotationB.setM12(f12);
//                        rotationB.setM22(f22);
//                        rotationB.setM32(f32);
//                    }
                    // Transform the whole residue of the 1st atom
                    List<Atom> allResAtoms = null;
                    if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                        allResAtoms = new ArrayList<>(res.getAllAtoms());
                    } else {
                        allResAtoms = new ArrayList<>(res.getAtoms());
                    }
                    for (Atom atRes : allResAtoms) {
                        // The Calpha atoms already got modified by the compTrajectory function
                        // Here, the ordering of the atoms have to be the same in List<Vector3f> and this.structure.getAtoms()
                        if (!atRes.isAlphaCarbon()) {
                            //  Translating the vector by translationB
                            Vector3f tempVec = new Vector3f(atomModePos.get(atRes.getId()).x + translationB.x,
                                    atomModePos.get(atRes.getId()).y + translationB.y,
                                    atomModePos.get(atRes.getId()).z + translationB.z);

                            // Rotating the vector by rotationB
                            rotationB.transform(tempVec);

                            // Translating the vector by inverse translationA
                            tempVec.x -= translationA.x;
                            tempVec.y -= translationA.y;
                            tempVec.z -= translationA.z;
                            resultVecList.add(tempVec);
                        } else {
                            resultVecList.add(new Vector3f(atomModePos.get(atRes.getId()).x,
                                    atomModePos.get(atRes.getId()).y,
                                    atomModePos.get(atRes.getId()).z));
                        }
                    }
                } else {
                    // If its solvent or wrong chain id, add all atom of the scanned residue   
                    List<Atom> allResAtoms = null;
                    if (nmaController.getIsStructAlternateMap().get(this.structure)) {
                        allResAtoms = new ArrayList<>(res.getAllAtoms());
                    } else {
                        allResAtoms = new ArrayList<>(res.getAtoms());
                    }
                    for (Atom atResN : allResAtoms) {
                        if (atResN.getId() < atomModePos.size()) {
                            resultVecList.add(new Vector3f(atomModePos.get(atResN.getId()).x,
                                    atomModePos.get(atResN.getId()).y,
                                    atomModePos.get(atResN.getId()).z));
                        }
                    }
                }
            }
            tempChainStr = chain.getIdentifier();
            previousChain = chain;
            tempResNb = res.getId();
        }
        return resultVecList;
    }

    /**
     * Modified version of displaceAtomByVec that ensures original positions are
     * used This prevents compounding deformations during repeated trajectory
     * computations
     */
    private Map<Atom, Vector3f> displaceAtomByVecFromOriginal(List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList) {
        Map<Atom, Vector3f> vecAtomMap = new HashMap<>();

        // Get stored original positions if available
        Map<Atom, Vector3f> originalPositions = null;
        Map<Structure, Map<Atom, Vector3f>> posMap = nmaController.getInitialPositionMapByStruct(
                this.structure, nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure));

        if (posMap != null) {
            originalPositions = posMap.get(this.structure);
        }

        // Fallback to standard method if no original positions stored
        if (originalPositions == null || originalPositions.isEmpty()) {
            return displaceAtomByVec(atomList, nmaList, coeffList);
        }

        // Process each atom using original positions
        for (Atom at : atomList) {
            // Get the mode vectors for this atom
            List<Vector3f> listModeVec = getAtomModeVecList(at, nmaList);

            // Compute the linear combination of mode vectors with coefficients
            Vector3f modeDispl = compLinearCombVec(listModeVec, coeffList);

            // Get original position from stored map
            Vector3f originalPos = originalPositions.get(at);

            // Use original position if available, otherwise fall back to current position
            if (originalPos != null) {
                Vector3f displTempVec = new Vector3f(
                        (originalPos.x * 0.1f + modeDispl.x) / 0.1f,
                        (originalPos.y * 0.1f + modeDispl.y) / 0.1f,
                        (originalPos.z * 0.1f + modeDispl.z) / 0.1f);
                vecAtomMap.put(at, displTempVec);
            } else {
                // Fallback to current position (which might be deformed)
                Vector3f tempVec = new Vector3f(at.getPosition(
                        nmaController.getActiveInitialStructureSnapshotIdByStruct(this.structure)));
                Vector3f displTempVec = new Vector3f(
                        (tempVec.x * 0.1f + modeDispl.x) / 0.1f,
                        (tempVec.y * 0.1f + modeDispl.y) / 0.1f,
                        (tempVec.z * 0.1f + modeDispl.z) / 0.1f);
                vecAtomMap.put(at, displTempVec);
            }
        }

        return vecAtomMap;
    }

    /**
     * repeats an array on ints times times
     */
    public static int[] repeat(int[] arr, int times) {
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
//        chain = chain.replaceAll("[^A-Za-z]+", "");
//        List<String> chainList = new ArrayList <> (Arrays.asList(chain.split("[^\\w']+")));      
        if (this.structure != null) {
            this.chains = new ArrayList<>();
//            chains.stream().filter((ch) -> (structure.chainExists(ch))).forEachOrdered((ch) -> {
//                this.chains.add(ch);
//            });
            chains.stream().filter((ch) -> (structure.chainExists(ch.getIdentifier()))).forEachOrdered((ch) -> {
                this.chains.add(ch);
            });
            if (this.chains.isEmpty()) {
                log.error("Creation of this.structure from selection failed");
            }
        }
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
