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
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.apache.commons.collections4.iterators.ReverseListIterator;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.TransformerUtils;
import org.apache.commons.collections4.iterators.IteratorIterable;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class ModeTrajectory implements Comparable<ModeTrajectory> {

    protected Structure structure;
    protected List<Chain> chains = new ArrayList<>();
    private String outfileName = "";
    protected float amplitude = 0;
    private int trajRange = 16;
    private final int trajRangeNegPos = 8;
    private static final Log log = new Log(Functions.class);
    private static final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private static final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private static NMACombination tunnelsComputedForModeComp;
    private static final NMA tunnelsComputedForMode = Lookup.getDefault().lookup(NMAController.class)
            .getActiveModeByStruct(nmaController.getSelectedStructure());
    private static boolean tunnelsHaveBeenComputed = false;
    private Map<Integer, Map<Atom, Vector3f>> currSnapMapBySnapId = new HashMap<>();
    private HashMap<Integer, Integer> structureAtomsPosMap = new HashMap<>();
    protected Tunnel tunnel;
    /**
     * Unique ID.
     */
    final private int internalId;
    /**
     * Counter for generating of unique ID's.
     */
    private static int idCounter = 0;

    public ModeTrajectory() {
        this.internalId = ++idCounter;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ModeTrajectory)) {
            return false;
        }
        ModeTrajectory other = (ModeTrajectory) obj;
//        if (internalId != other.getInternalId()) {
//            return false;
//        }
        if (!chains.equals(other.getChains())
                || structure != other.getStructure()
                || amplitude != other.getAmplitude()
                || tunnel != other.getTunnel()) {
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
                append(structure).
                append(chains).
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

    public void compCombineTrajectoryFromChart() {
        DoubleStream coeffListNeg = DoubleStream.iterate(-this.amplitude, i -> i + (this.amplitude / (this.trajRangeNegPos / 2.))).limit(this.trajRangeNegPos / 2);
        DoubleStream coeffListPos = DoubleStream.iterate(this.amplitude / (this.trajRangeNegPos / 2), i -> i + (this.amplitude / (this.trajRangeNegPos / 2))).limit(this.trajRangeNegPos / 2);
        DoubleStream stream1 = DoubleStream.of(0);
        DoubleStream coeffList = DoubleStream.concat(DoubleStream.concat(coeffListNeg, stream1), coeffListPos);
        AtomPositions ap = structure.getAtomPositions();
        int mainindex = this.trajRangeNegPos / 2;
        int shift = 0;
        while (ap.getSnapshotCount() > 1) {
            if (ap.getSnapshotCount() == mainindex + 1) {
                shift++;
            }
            ap.removeSnapshot(ap.getSnapshotCount() - 1 - shift);
        }
        nmaController.setActiveInitialStructureSnapshotId(structure);
        List<List<Vector3f>> currSnapList = new ArrayList<>();
        // Change 02022020: Get first after removing them all
        List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = new ArrayList<>(structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(structure.getAtoms());
        }
        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> chains.contains(atom.getChain().getIdentifier())
                && atom.isAlphaCarbon()
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()).collect(Collectors.toList());
        coeffList.forEach((double coeff) -> {
            Map<Atom, Vector3f> currSnapMap = null;
            Map<Atom, Vector3f> currSnapTransMap = null;
            List<Float> returnList = new ArrayList<>();
            for (Float phase : nmaController.getActiveCombinationByStruct(nmaController.getSelectedStructure()).getPhases()) {
                if (Math.signum(phase) == -1) {
                    returnList.add(-1f * (float) coeff);
                } else {
                    returnList.add((float) coeff);
                }
            }
            try {
                currSnapMap = this.computeSnapshot(calphaAtoms, new ArrayList(nmaController.getActiveCombinationByStruct(nmaController.getSelectedStructure()).getNmalist()), returnList);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            } catch (IncompleteDataException ex) {
                Exceptions.printStackTrace(ex);
            }
//            if (structure.getSnapshotCount() > 1 && structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRange / 2) + 1 && coeff == 0.0) {
//                currSnapTransList = currSnapList;
//            } else {

            try {
                currSnapTransMap = this.rebuildSCReloaded(currSnapMap, calphaAtoms);
            } catch (NullPointerException npe) {
                Exceptions.printStackTrace(npe);
                return;
            }
//            }
            List<Vector3f> currSnapTransList = currSnapTransMap
                    .entrySet().stream()
                    .sorted(Comparator.comparing(Map.Entry::getKey))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
            ap.addSnapshot(currSnapTransList);
            currSnapList.add(currSnapTransList);
            currSnapMapBySnapId.put(ap.getSnapshotCount() - 1, currSnapTransMap);
            // compute RMSD between snapshots
            List<Vector3f> posi = new ArrayList<>(ap.getSnapshot(ap.getSnapshotCount() - 1));
            this.computeRMSD(posi, positions);
        });
        if (nmaController.getActiveTunnel() != null) {
            int currentMidTrajId = (this.trajRangeNegPos / 2);
            for (Tunnel tun : nmaController.getActiveTunnel().getTunnelResult().getTunnels()) {
                Iterator snapIt = tun.getTunnelSnapshots().iterator();
                while (snapIt.hasNext()) {
                    TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                    if (tun.getTunnelSnapshotCount() == 1) {
                        ts.setSnapshotId(currentMidTrajId + 1, currentMidTrajId);
                    } else if (ts.getSnapshotId() != currentMidTrajId && !tun.equals(nmaController.getActiveTunnel())) {
                        snapIt.remove();
                    }
                }
            }
        }
        // When 1st loop, remove the 0 initialStruct structure 
        if (ap.getSnapshotCount() == trajRange + 2) {
            ap.removeSnapshot(0);
        }
        // Add the snapshots for trajectory oscillation
        //currSnapList.remove(0);
        currSnapList.remove(currSnapList.size() - 1);
        Iterable<List<Vector3f>> reverse = new IteratorIterable(new ReverseListIterator(currSnapList));

        for (List<Vector3f> currentSnap : reverse) {
            currSnapMapBySnapId.put(ap.getSnapshotCount() + 1, zipToMap(allAtoms, currentSnap));
            ap.addSnapshot(currentSnap);
        }
        nmaController.setActiveInitialTunnelSnapshotId(nmaController.getActiveTunnel());
        nmaController.setActiveInitialStructureSnapshotId(structure);
    }

    public void compTrajectoryUnified(HashSet<NMA> nmaList) {
        DoubleStream coeffListNeg = DoubleStream.iterate(-this.amplitude, i -> i + (this.amplitude / (this.trajRangeNegPos / 2.))).limit(this.trajRangeNegPos / 2);
        DoubleStream coeffListPos = DoubleStream.iterate(this.amplitude / (this.trajRangeNegPos / 2), i -> i + (this.amplitude / (this.trajRangeNegPos / 2))).limit(this.trajRangeNegPos / 2);
        DoubleStream stream1 = DoubleStream.of(0);
        DoubleStream coeffList = DoubleStream.concat(DoubleStream.concat(coeffListNeg, stream1), coeffListPos);
        tunnelsComputedForModeComp = Lookup.getDefault().lookup(NMAController.class)
                .getActiveCombinationByStruct(nmaController.getSelectedStructure());
        AtomPositions ap = structure.getAtomPositions();
        int mainindex = this.trajRangeNegPos / 2;
        int shift = 0;
        while (ap.getSnapshotCount() > 1) {
            if (ap.getSnapshotCount() == mainindex + 1) {
                shift++;
            }
            ap.removeSnapshot(ap.getSnapshotCount() - 1 - shift);
        }
        nmaController.setActiveInitialStructureSnapshotId(structure);

        List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
        List<File> files = new ArrayList<>(structure.getSources());
        List<List<Vector3f>> currSnapList = new ArrayList<>();
        final List<Atom> allAtoms;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = structure.getAllAtoms();
        } else {
            allAtoms = structure.getAtoms();
        }

        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> chains.contains(atom.getChain().getIdentifier())
                && atom.isAlphaCarbon()
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()).collect(Collectors.toList());

        coeffList.forEach((double coeff) -> {
            if (!files.isEmpty()) {
                files.add(new File(files.get(0).getAbsolutePath() + coeff));
            }

            // Perform the snapshot computation
            Map<Atom, Vector3f> currSnapMap = null;
            List<Vector3f> currSnapTransList = null;
            Map<Atom, Vector3f> currSnapTransMap = null;
            // Get the coeffs from the amplitude
            List<Float> coeffFloatList = new ArrayList<>();
            double divCpt = 0;

            for (NMA nm : nmaList) {
                divCpt = divCpt + (coeff / nmaList.size());
                coeffFloatList.add((float) divCpt);
            }
            try {
                currSnapMap = this.computeSnapshot(calphaAtoms, new ArrayList(nmaList), coeffFloatList);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            } catch (Exception e) {
                try {
                    throw new IncompleteDataException(e.getMessage());
                } catch (IncompleteDataException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
//            if (structure.getSnapshotCount() > 1 && structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRange / 2) + 1 && coeff == 0.0) {
//                currSnapTransList = currSnapList;
//            } else {
//            }
            try {
                currSnapTransMap = this.rebuildSCReloaded(currSnapMap, calphaAtoms);
            } catch (NullPointerException npe) {
                Exceptions.printStackTrace(npe);
                return;
            }
            currSnapTransList = currSnapTransMap.entrySet().stream()
                    .sorted(Comparator.comparing(Map.Entry::getKey))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
            // or to specify the list implementation:
            //.collect(ArrayList::new, ArrayList::add, ArrayList::addAll);

            ap.addSnapshot(currSnapTransList);
            currSnapList.add(currSnapTransList);
            currSnapMapBySnapId.put(ap.getSnapshotCount() - 1, currSnapTransMap);

            // compute RMSD between snapshots
            List<Vector3f> posi = new ArrayList<>(ap.getSnapshot(ap.getSnapshotCount() - 1));
            this.computeRMSD(posi, positions);
        });
        if (nmaController.getActiveTunnel() != null || (nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if (!tunnelsHaveBeenComputed //&& (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) /*|| !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))*/)
                    ) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                Iterator tunnelResultsIterator = tunnelController.getTunnelResults().iterator();
                if (tunnelResultsIterator.hasNext()) {
                    TunnelResult myTunnelResult = (TunnelResult) tunnelResultsIterator.next();
                    for (Tunnel tun : myTunnelResult.getTunnels()) {
                        Iterator snapIt = tun.getTunnelSnapshots().iterator();
                        while (snapIt.hasNext()) {
                            TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                            if (tun.getTunnelSnapshotCount() == 1) {
                                ts.setSnapshotId(currentMidTrajId + 1, currentMidTrajId);
                            } else if (ts.getSnapshotId() != currentMidTrajId
                                    && (!tun.equals(nmaController.getActiveTunnel())
                                    || nmaController.isTrajToAllTunnels())) {
                                snapIt.remove();
                            }
                        }
                    }
                }
            } else if (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) /*|| !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))*/) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                for (Tunnel tun : tunnelController.getTunnelResults().iterator().next().getTunnels()) {
                    Iterator snapIt = tun.getTunnelSnapshots().iterator();
                    while (snapIt.hasNext()) {
                        TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                        if (ts.getSnapshotId() != currentMidTrajId /*&& !tun.equals(nmaController.getActiveTunnel())*/) {
                            snapIt.remove();
                        }
                    }
                }
            }
        } else {
            tunnelsHaveBeenComputed = true;
        }
        // When 1st loop, remove the 0 initialStruct structure 
        if (ap.getSnapshotCount() == trajRangeNegPos + 2) {
            ap.removeSnapshot(0);
        }
        // Add the snapshots for trajectory oscillation
        //currSnapList.remove(0);
        currSnapList.remove(currSnapList.size() - 1);
        Iterable<List<Vector3f>> reverse = new IteratorIterable(new ReverseListIterator(currSnapList));

        for (List<Vector3f> currentSnap : reverse) {
            currSnapMapBySnapId.put(ap.getSnapshotCount() + 1, zipToMap(allAtoms, currentSnap));
            ap.addSnapshot(currentSnap);
        }
        if (nmaController.isTrajToAllTunnels()) {
            for (Tunnel tunnel : tunnelController.getTunnelResults().iterator().next().getTunnels()) {
                nmaController.setActiveInitialTunnelSnapshotId(tunnel);
            }
        }
        structure.setSources(files);
        nmaController.setActiveInitialStructureSnapshotId(structure);
    }

    @Deprecated
    public void compCombineTrajectory() {
        DoubleStream coeffListNeg = DoubleStream.iterate(-this.amplitude, i -> i + (this.amplitude / (this.trajRangeNegPos / 2.))).limit(this.trajRangeNegPos / 2);
        DoubleStream coeffListPos = DoubleStream.iterate(this.amplitude / (this.trajRangeNegPos / 2), i -> i + (this.amplitude / (this.trajRangeNegPos / 2))).limit(this.trajRangeNegPos / 2);
        DoubleStream stream1 = DoubleStream.of(0);
        DoubleStream coeffList = DoubleStream.concat(DoubleStream.concat(coeffListNeg, stream1), coeffListPos);
        tunnelsComputedForModeComp = Lookup.getDefault().lookup(NMAController.class)
                .getActiveCombinationByStruct(nmaController.getSelectedStructure());
        AtomPositions ap = structure.getAtomPositions();
        int mainindex = this.trajRangeNegPos / 2;
        int shift = 0;
        while (ap.getSnapshotCount() > 1) {
            if (ap.getSnapshotCount() == mainindex + 1) {
                shift++;
            }
            ap.removeSnapshot(ap.getSnapshotCount() - 1 - shift);
        }
        nmaController.setActiveInitialStructureSnapshotId(structure);
        // Change 02022020: Get first after removing them all
        List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
        List<File> files = new ArrayList<>(structure.getSources());
        List<List<Vector3f>> currSnapList = new ArrayList<>();
        final List<Atom> allAtoms;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = structure.getAllAtoms();
        } else {
            allAtoms = structure.getAtoms();
        }

        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> chains.contains(atom.getChain().getIdentifier())
                && atom.isAlphaCarbon()
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()).collect(Collectors.toList());

        coeffList.forEach((double coeff) -> {
            if (!files.isEmpty()) {
                files.add(new File(files.get(0).getAbsolutePath() + coeff));
            }

            // Perform the snapshot computation
            Map<Atom, Vector3f> currSnapMap = null;
            List<Vector3f> currSnapTransList = null;
            Map<Atom, Vector3f> currSnapTransMap = null;
            // Get the coeffs from the amplitude
            List<Float> coeffFloatList = new ArrayList<>();
            double divCpt = 0;
            HashSet<NMA> nmaList = nmaController.getActiveCombinationByStruct(nmaController.getSelectedStructure()).getNmalist();
            for (NMA nm : nmaList) {
                divCpt = divCpt + (coeff / nmaList.size());
                coeffFloatList.add((float) divCpt);
            }
            try {
                currSnapMap = this.computeSnapshot(calphaAtoms, new ArrayList(nmaList), coeffFloatList);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            } catch (IncompleteDataException ex) {
                Exceptions.printStackTrace(ex);
            }
//            if (structure.getSnapshotCount() > 1 && structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRange / 2) + 1 && coeff == 0.0) {
//                currSnapTransList = currSnapList;
//            } else {
//            }
            try {
                currSnapTransMap = this.rebuildSCReloaded(currSnapMap, calphaAtoms);
            } catch (NullPointerException npe) {
                Exceptions.printStackTrace(npe);
                return;
            }
            currSnapTransList = currSnapTransMap.entrySet().stream()
                    .sorted(Comparator.comparing(Map.Entry::getKey))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
            // or to specify the list implementation:
            //.collect(ArrayList::new, ArrayList::add, ArrayList::addAll);

            ap.addSnapshot(currSnapTransList);
            currSnapList.add(currSnapTransList);
            currSnapMapBySnapId.put(ap.getSnapshotCount() - 1, currSnapTransMap);
            // compute RMSD between snapshots
            List<Vector3f> posi = new ArrayList<>(ap.getSnapshot(ap.getSnapshotCount() - 1));
            this.computeRMSD(posi, positions);
        });
        if (nmaController.getActiveTunnel() != null) {
            if (!tunnelsHaveBeenComputed //&& (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) /*|| !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))*/)
                    ) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                for (Tunnel tun : nmaController.getActiveTunnel().getTunnelResult().getTunnels()) {
                    Iterator snapIt = tun.getTunnelSnapshots().iterator();
                    while (snapIt.hasNext()) {
                        TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                        if (tun.getTunnelSnapshotCount() == 1) {
                            ts.setSnapshotId(currentMidTrajId + 1, currentMidTrajId);
                        } else if (ts.getSnapshotId() != currentMidTrajId && !tun.equals(nmaController.getActiveTunnel())) {
                            snapIt.remove();
                        }
                    }
                }
            } else if (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) /*|| !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))*/) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                for (Tunnel tun : nmaController.getActiveTunnel().getTunnelResult().getTunnels()) {
                    Iterator snapIt = tun.getTunnelSnapshots().iterator();
                    while (snapIt.hasNext()) {
                        TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                        if (ts.getSnapshotId() != currentMidTrajId /*&& !tun.equals(nmaController.getActiveTunnel())*/) {
                            snapIt.remove();
                        }
                    }
                }
            }
        } else {
            tunnelsHaveBeenComputed = true;
        }
        // When 1st loop, remove the 0 initialStruct structure 
        if (ap.getSnapshotCount() == trajRangeNegPos + 2) {
            ap.removeSnapshot(0);
        }
        // Add the snapshots for trajectory oscillation
        //currSnapList.remove(0);
        currSnapList.remove(currSnapList.size() - 1);
        Iterable<List<Vector3f>> reverse = new IteratorIterable(new ReverseListIterator(currSnapList));

        for (List<Vector3f> currentSnap : reverse) {
            currSnapMapBySnapId.put(ap.getSnapshotCount() + 1, zipToMap(allAtoms, currentSnap));
            ap.addSnapshot(currentSnap);
        }
        if (nmaController.getActiveTunnel() != null) {
            for (Tunnel tunnel : nmaController.getActiveTunnel().getTunnelResult().getTunnels()) {
                nmaController.setActiveInitialTunnelSnapshotId(tunnel);
            }
        }
        structure.setSources(files);
        nmaController.setActiveInitialStructureSnapshotId(structure);
    }

    @Deprecated
    public void compTrajectory(NMA nma) throws IncompleteDataException, IOException {
        DoubleStream coeffListNeg = DoubleStream.iterate(-this.amplitude, i -> i + (this.amplitude / (this.trajRangeNegPos / 2.))).limit(this.trajRangeNegPos / 2);
        DoubleStream coeffListPos = DoubleStream.iterate(this.amplitude / (this.trajRangeNegPos / 2), i -> i + (this.amplitude / (this.trajRangeNegPos / 2))).limit(this.trajRangeNegPos / 2);
        DoubleStream stream1 = DoubleStream.of(0);
        DoubleStream coeffList = DoubleStream.concat(DoubleStream.concat(coeffListNeg, stream1), coeffListPos);
        tunnelsComputedForModeComp = Lookup.getDefault().lookup(NMAController.class)
                .getActiveCombinationByStruct(nmaController.getSelectedStructure());
        AtomPositions ap = structure.getAtomPositions();
        int mainindex = this.trajRangeNegPos / 2;
        int shift = 0;
        while (ap.getSnapshotCount() > 1) {
            if (ap.getSnapshotCount() == mainindex + 1) {
                shift++;
            }
            ap.removeSnapshot(ap.getSnapshotCount() - 1 - shift);
        }
        nmaController.setActiveInitialStructureSnapshotId(structure);

        List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
        // Change 31082018: Empty snapshots from previous computations
//        if (ap.getSnapshotCount() > 1){
//            int currSnapCount = ap.getSnapshotCount();
//            for (int ind=currSnapCount-1; ind > 0 ; ind--) {
//                ap.removeSnapshot(ind);
//            } 
//        }
        List<File> files = new ArrayList<>(structure.getSources());
        List<List<Vector3f>> currSnapList = new ArrayList<>();
        final List<Atom> allAtoms;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = structure.getAllAtoms();
        } else {
            allAtoms = structure.getAtoms();
        }
        Map<Atom, Vector3f> positionRefAtomMap = zipToMap(allAtoms, positions);

        coeffList.forEach((double coeff) -> {
            if (!files.isEmpty()) {
                files.add(new File(files.get(0).getAbsolutePath() + coeff));
            }

//            int pdbOffset = structure.getAtom(0).getResidue().getSequenceNumber();
//            boolean isCATrace = false;
            // perform the snapshot computation
            List<Vector3f> currSnapSC = null;
            try {
                currSnapSC = compSnapshot(nma, coeff, positionRefAtomMap);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            } catch (Exception e) {
                try {
                    throw new IncompleteDataException(e.getMessage());
                } catch (IncompleteDataException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }

//            ap.addSnapshot(currSnap);
////            this.mode.getUniverse().getAtomPositions().addSnapshot(currSnap);
//            if (structure.getSnapshotCount() > 1 && structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRange / 2) + 1 && coeff == 0.0) {
//                currSnapTrans = currSnap;
//            } else {
//                currSnapTrans = this.rebuildSC(currSnap);
//            }
//            ap.addSnapshot(currSnap);
            ap.addSnapshot(currSnapSC);
            currSnapList.add(currSnapSC);
            currSnapMapBySnapId.put(ap.getSnapshotCount() - 1, zipToMap(allAtoms, currSnapSC));

            // compute RMSD between snapshots
            List<Vector3f> posi = new ArrayList<>(ap.getSnapshot(ap.getSnapshotCount() - 1));
            this.computeRMSD(posi, positions);
        });
        if (nmaController.getActiveTunnel() != null || (nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if (!tunnelsHaveBeenComputed) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                Iterator tunnelResultsIterator = tunnelController.getTunnelResults().iterator();
                if (tunnelResultsIterator.hasNext()) {
                    TunnelResult myTunnelResult = (TunnelResult) tunnelResultsIterator.next();
                    for (Tunnel tun : myTunnelResult.getTunnels()) {
                        Iterator snapIt = tun.getTunnelSnapshots().iterator();
                        while (snapIt.hasNext()) {
                            TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                            if (tun.getTunnelSnapshotCount() == 1) {
                                ts.setSnapshotId(currentMidTrajId + 1, currentMidTrajId);
                            } else if (ts.getSnapshotId() != currentMidTrajId
                                    && (!tun.equals(nmaController.getActiveTunnel())
                                    || nmaController.isTrajToAllTunnels())) {
                                snapIt.remove();
                            }
                        }
                    }
                }
            } else if (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) /*|| !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))*/) {
                int currentMidTrajId = (this.trajRangeNegPos / 2);
                for (Tunnel tun : tunnelController.getTunnelResults().iterator().next().getTunnels()) {
                    Iterator snapIt = tun.getTunnelSnapshots().iterator();
                    while (snapIt.hasNext()) {
                        TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                        if (ts.getSnapshotId() != currentMidTrajId /*&& !tun.equals(nmaController.getActiveTunnel())*/) {
                            snapIt.remove();
                        }
                    }
                }
            }
        } else {
            tunnelsHaveBeenComputed = true;
        }
        // When 1st loop, remove the 0 initialStruct structure 
        if (ap.getSnapshotCount() == trajRangeNegPos + 2) {
            ap.removeSnapshot(0);
            //currSnapMapBySnapId.remove(0);
        }
        // Add the snapshots for trajectory oscillation
        //currSnapList.remove(0);
        currSnapList.remove(currSnapList.size() - 1);
        Iterable<List<Vector3f>> reverse = new IteratorIterable(new ReverseListIterator(currSnapList));

        for (List<Vector3f> currentSnap : reverse) {
            currSnapMapBySnapId.put(ap.getSnapshotCount() + 1, zipToMap(allAtoms, currentSnap));
            ap.addSnapshot(currentSnap);
        }
        if (nmaController.isTrajToAllTunnels()) {
            for (Tunnel tunnel : tunnelController.getTunnelResults().iterator().next().getTunnels()) {
                nmaController.setActiveInitialTunnelSnapshotId(tunnel);
            }
        }
        structure.setSources(files);
        nmaController.setActiveInitialStructureSnapshotId(structure);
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
                    //.filter(predicate -> !nmaController.getListMissingMap()
                    //.get(this.structure).contains(predicate))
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
            Vector3f p1 = atom.getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure));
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
     *
     * @param atom Tunnel atom
     * @param nmaList List of selected modes (can be only atomRefs single Mode)
     *
     * @return List of Mode Vector per selected atom
     */
    public List<Vector3f> getAtomModeVecList(Atom atom, List<NMA> nmaList) {
        List<Vector3f> nmaVecList = new ArrayList<>();
        nmaList.forEach(nma -> {
            float x = nma.getVibrationalAtomX(atom);
            float y = nma.getVibrationalAtomY(atom);
            float z = nma.getVibrationalAtomZ(atom);
            nmaVecList.add(new Vector3f(x, y, z));
        });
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
            Vector3f tempVec = new Vector3f(at.getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
            Vector3f displTempVec = new Vector3f((tempVec.x * 0.1f + modeDispl.x) / 0.1f,
                    (tempVec.y * 0.1f + modeDispl.y) / 0.1f,
                    (tempVec.z * 0.1f + modeDispl.z) / 0.1f);
            vecAtomMap.put(at, displTempVec);
        }
        return vecAtomMap;
    }

    /**
     *
     * @param combMap
     * @param atomList
     */
    public Map<Atom, Vector3f> computeSnapshot(List<Atom> atomList, List<NMA> nmaList, List<Float> coeffList) throws IOException, IncompleteDataException {
//        for (Atom atom : atomList) {
//            if (this.chains.contains(atom.getChain().getIdentifier())) {
//                if (atom.isAlphaCarbon() && !atom.getResidue().isSolvent()) {
        List<Atom> result2 = atomList.stream().filter(atom
                -> this.chains.contains(atom.getChain().getIdentifier())
                && atom.isAlphaCarbon()
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()).collect(Collectors.toList());
        for (NMA nma : nmaList) {
            if (Objects.equals(nma.getIsVibrational(), Boolean.FALSE)) {
                nma.rawModeToVibrational();
            }
        }
        Map<Atom, Vector3f> AtomVecMap = displaceAtomByVec(result2, nmaList, coeffList);
        // Handle case when some atoms in atomList are part of another chain?
        if (atomList.size() != result2.size()) {
            List<Atom> list = new ArrayList<>(CollectionUtils.disjunction(atomList, result2));
            for (Atom at : list) {
                AtomVecMap.put(at, at.getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
            }
        }

        // Handle normal mode space minimization
        Map<Atom, Vector3f> minmizedCurrSnapCAMap = new HashMap<>();
        Map<Integer, String> filenames = nmaController.getActiveNMAResultStructSetMap().get(structure).iterator().next().getFilenames();
        // Force minimization only on COMPUTED modes
        if (nmaController.isTrajMinimized() && filenames.isEmpty()
                && (coeffList.size() == 1 ? !coeffList.contains(0.0f) : true)) {
            minmizedCurrSnapCAMap = nmaController.miniNormalModeAtomMap(structure, AtomVecMap);
        } else {
            minmizedCurrSnapCAMap = AtomVecMap;
        }

        return minmizedCurrSnapCAMap;
    }

    @Deprecated
    public List<Vector3f> compSnapshot(HashMap<NMA, Float> combMap, List<Vector3f> pos) throws IOException {
        boolean isCATrace = true;
        List<Vector3f> currSnap = new ArrayList<>();
        List<Vector3f> currSnapTrans = null;
        for (int i = 0; i < pos.size(); i++) {
            Vector3f p = pos.get(i);
            Atom atom = structure.getAtom(i);
            float x = 0;
            float y = 0;
            float z = 0;
            if (!atom.getResidue().isSolvent()) {
                if (isCATrace && !this.chains.isEmpty()) {
                    if (atom.isAlphaCarbon()
                            && this.chains.contains(atom.getChain().getIdentifier()) /*&& atom.getResidue().getId() < this.mode.getModeArraySize()*/) {
                        // Perform mode list linear combination
                        for (Entry<NMA, Float> entry : combMap.entrySet()) {
                            if (Objects.equals(entry.getKey().getIsVibrational(), Boolean.FALSE)) {
                                entry.getKey().rawModeToVibrational();
                            }
                            x += (float) (entry.getKey().getVibrationalX(atom.getResidue().getId()) * entry.getValue());
                            y += (float) (entry.getKey().getVibrationalY(atom.getResidue().getId()) * entry.getValue());
                            z += (float) (entry.getKey().getVibrationalZ(atom.getResidue().getId()) * entry.getValue());
                        }
                    }
                }
                // Else deal with no chains selected
            }
            currSnap.add(new Vector3f((p.x * 0.1f + x) / 0.1f, (p.y * 0.1f + y) / 0.1f, (p.z * 0.1f + z) / 0.1f));
        }
        List<Float> list = new ArrayList<>(combMap.values());
        if (list.stream().allMatch(val -> val == 0f)) {
            currSnapTrans = currSnap;
        } else {
            //currSnapTrans = this.rebuildSC(currSnap);
        }
        return currSnapTrans;
    }

    public List<Vector3f> compSnapshot(NMA mode, double coeff, Map<Atom, Vector3f> posAtomMap) throws IOException, NullPointerException, IncompleteDataException {
        boolean isCATrace = true;
        List<Vector3f> currSnap = new ArrayList<>();
        List<Vector3f> currSnapCA = new ArrayList<>();
        List<Vector3f> currSnapTrans;
        List<Atom> atoms = null;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            atoms = structure.getAllAtoms();
        } else {
            atoms = structure.getAtoms();
        }

        if (Objects.equals(mode.getIsVibrational(), Boolean.FALSE)) {
            mode.rawModeToVibrational();
        }

        for (Atom atom : posAtomMap.keySet()) {
            Vector3f p = posAtomMap.get(atom);

            float x = 0;
            float y = 0;
            float z = 0;
            if (!atom.getResidue().isSolvent() && atom.getResidue().isAminoAcid()
                    && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()) {
                if (isCATrace) {
                    if (!this.chains.isEmpty()) {
                        if (atom.isAlphaCarbon()
                                && this.chains.contains(atom.getChain().getIdentifier()) /*&& atom.getResidue().getId() < this.mode.getModeArraySize()*/) {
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
                    if (this.chains.contains(atom.getChain().getIdentifier()) /*&& atom.getResidue().getId() < this.mode.getModeArraySize()*/) {
//                                x = (float) (this.mode.getX(atom.getResidue().getId()) * coeff);
//                                y = (float) (this.mode.getY(atom.getResidue().getId()) * coeff);
//                                z = (float) (this.mode.getZ(atom.getResidue().getId()) * coeff);
                    }
                }
            }
            currSnap.add(new Vector3f((p.x * 0.1f + x) / 0.1f, (p.y * 0.1f + y) / 0.1f, (p.z * 0.1f + z) / 0.1f));
//                currSnap.add(new Vector3f(p.x + 10, p.y + 10, p.z + 10));
        }
        if (structure.getSnapshotCount() > 1 && structure.getSnapshotCount() == (int) Math.ceil((double) this.trajRangeNegPos / 2) + 1 && coeff == 0.0) {
            currSnapTrans = currSnap;
        } else {
            List<Atom> calphaAtoms = atoms.stream().filter(atom -> {
                return chains.contains(atom.getChain().getIdentifier())
                        && atom.isAlphaCarbon()
                        && !atom.getResidue().isSolvent()
                        && atom.getResidue().isAminoAcid()
                        && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation();
            }).collect(Collectors.toList());

            List<Vector3f> minmizedCurrSnapCA = new ArrayList<>();
            Map<Integer, String> filenames = nmaController.getActiveNMAResultStructSetMap().get(structure).iterator().next().getFilenames();
            if (nmaController.isTrajMinimized() && filenames.isEmpty()) {
                minmizedCurrSnapCA = nmaController.miniNormalModeCurrSnap(structure, currSnapCA, true);
            } else {
                minmizedCurrSnapCA = currSnapCA;
            }

            Map<Atom, Vector3f> currSnapMap = zipToMap(calphaAtoms, minmizedCurrSnapCA);

            Map<Atom, Vector3f> testMap;
            try {
                testMap = this.rebuildSCReloaded(currSnapMap, calphaAtoms);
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
        Atom[] refs;
        int id = 0;
        Residue res;
        Vector3f[] ref = new Vector3f[20];
        Vector3f[] ref2 = new Vector3f[20];
        HashMap<Atom, Vector3f> resultVecMap = new HashMap<>();

        // Change 02022020: Get first after removing them all
        List<Atom> cAlphaAtomList = structure.getCAlphaAtoms();
        Residue resPrev = selCalphaTunnelList.get(selCalphaTunnelList.size() - 1).getResidue();
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(structure);
        for (Atom atom : selCalphaTunnelList) {
            res = atom.getResidue();
            if (!res.isSolvent() && res.isAminoAcid()
                    && this.chains.contains(atom.getChain().getIdentifier())
                    && res.getId() != resPrev.getId()
                    && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()) {
                id = cAlphaAtomList.indexOf(atom);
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
                // Map<Atom, Vector3f> selCalphaTunnelMap = zipToMap(selCalphaTunnelList, selCalphaTunnelList.stream()
                //        .map(x -> x.getPosition(nmaController.getActiveInitialSnapshotId())).collect(Collectors.toList()));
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
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
                    } else if (atRes.getAlternateLocation() == res.getPreferredAlternateLocation()) {
                        resultVecMap.put(atRes, new Vector3f(caSnapPosMap.get(atRes).x,
                                caSnapPosMap.get(atRes).y,
                                caSnapPosMap.get(atRes).z));
                    }
                }
            } else /*if (atom.getAlternateLocation() != atom.getResidue().getPreferredAlternateLocation())*/ {
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
        /*else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain().getIdentifier())) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
     * Notes: The ap.snapshots aremoved in calling method, using reference
     * snapshot as 0 is mandatory here:
     *
     * @param calphaModePosMap
     *
     * @return HashMap[Atom, VectorNormalMode>
     */
    public HashMap<Atom, Vector3f> rebuildSCReloaded(Map<Atom, Vector3f> calphaModePosMap, List<Atom> cAlphaAtomList) {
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
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = new ArrayList<>(structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(structure.getAtoms());
        }
        Residue resPrev = Residue.newInstance(allAtoms.get(allAtoms.size() - 1)
                .getResidue(), allAtoms.get(allAtoms.size() - 1).getChain());
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(structure);
        for (Atom atom : allAtoms) {
            res = atom.getResidue();
            if (atom.isAlphaCarbon()) {
                // Corresponding calpha residue
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain().getIdentifier())
                        && res.getId() != resPrev.getId()
                        && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()) {
                    id = cAlphaAtomList.indexOf(atom);
                    if (id == 0 || id == 1 /*|| id == 2*/) {
                        refs = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(1), cAlphaAtomList.get(2), cAlphaAtomList.get(3), cAlphaAtomList.get(4)};
                        refs2 = new Atom[]{cAlphaAtomList.get(0), cAlphaAtomList.get(1), cAlphaAtomList.get(2), cAlphaAtomList.get(3), cAlphaAtomList.get(4)};
                    } else if ((id == cAlphaAtomList.size() - 1) || (id == cAlphaAtomList.size() - 2) /*|| (id == cAlphaAtomList.size() - 3)*/) {
                        refs = new Atom[]{cAlphaAtomList.get(cAlphaAtomList.size() - 5),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 4),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 3),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 2),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 1)};
                        refs2 = new Atom[]{cAlphaAtomList.get(cAlphaAtomList.size() - 5),
                            cAlphaAtomList.get(cAlphaAtomList.size() - 4),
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
                        ref2[cptAtom] = calphaModePosMap.get(a);
                        ref2[cptAtom + 1] = calphaModePosMap.get(a);
                        ref2[cptAtom + 2] = calphaModePosMap.get(a);
                        ref2[cptAtom + 3] = calphaModePosMap.get(a);
                        cptAtom += 4;
                    }
                    StructureAlignment sa = null;
                    try {
                        sa = ce.align(ref2, ref);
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
                    if (nmaController.getIsStructAlternateMap().get(structure)) {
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
                        } else if (atRes.getAlternateLocation() == res.getPreferredAlternateLocation()) {
                            returnVecMap.put(atRes, new Vector3f(calphaModePosMap.get(atRes).x,
                                    calphaModePosMap.get(atRes).y,
                                    calphaModePosMap.get(atRes).z));
                        }
                    }
                } else if (atom.getAlternateLocation() != atom.getResidue().getPreferredAlternateLocation()) {
                    List<Atom> allResAtoms = null;
                    if (nmaController.getIsStructAlternateMap().get(structure)) {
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
            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain().getIdentifier())) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = new ArrayList<>(structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(structure.getAtoms());
        }
        // Change 14062020: The first residue for residue previous test
        Residue resPrev = Residue.newInstance(allAtoms.get(allAtoms.size() - 1)
                .getResidue(), allAtoms.get(allAtoms.size() - 1).getChain());
        int initialSnapId = nmaController.getActiveInitialStructureSnapshotIdByStruct(structure);
        for (Atom atom : allAtoms) {
            res = atom.getResidue();

            if (atom.isAlphaCarbon()) {
                // Corresponding calpha residue
                if (!res.isSolvent() && res.isAminoAcid()
                        && this.chains.contains(atom.getChain().getIdentifier())
                        && res.getId() != resPrev.getId()
                        && atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation()) {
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
            } else if (res.isSolvent() || !res.isAminoAcid() || !this.chains.contains(atom.getChain().getIdentifier()) || res.getId() == resPrev.getId()) {
                // If its solvent or wrong chain id, add all atom of the scanned residue   
                List<Atom> allResAtoms = null;
                if (nmaController.getIsStructAlternateMap().get(structure)) {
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

    private List<Vector3f> rebuildSC(List<Vector3f> atomModePos) {
        int[] refs;
        int[] refs2;
        List<Atom> ref = new ArrayList<>();
        List<Vector3f> ref2 = new ArrayList<>();
        List<Vector3f> resultVecList = new ArrayList<>();
        int chainOffset = 0;
        Chain chain;
        Residue res;
        String tempChainStr = structure.getChains().get(0).toString();
        Chain previousChain = null;
        int tempResNb = Integer.MAX_VALUE;
        int id = 0;
        List<Atom> allAtoms = null;
        if (nmaController.getIsStructAlternateMap().get(structure)) {
            allAtoms = new ArrayList<>(structure.getAllAtoms());
        } else {
            allAtoms = new ArrayList<>(structure.getAtoms());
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
                if (!res.isSolvent() && res.isAminoAcid() && this.chains.contains(chain.getIdentifier())) {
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
                        refCaPos[i] = new Vector3f(ref.get(i).getPosition(nmaController.getActiveInitialStructureSnapshotIdByStruct(structure)));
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
                    if (nmaController.getIsStructAlternateMap().get(structure)) {
                        allResAtoms = new ArrayList<>(res.getAllAtoms());
                    } else {
                        allResAtoms = new ArrayList<>(res.getAtoms());
                    }
                    for (Atom atRes : allResAtoms) {
                        // The Calpha atoms already got modified by the compTrajectory function
                        // Here, the ordering of the atoms have to be the same in List<Vector3f> and structure.getAtoms()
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
                    if (nmaController.getIsStructAlternateMap().get(structure)) {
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

    public int getInternalId() {
        return internalId;
    }

    public List<Chain> getChains() {
        return this.chains;
    }

    public void setChains(List<Chain> chains) {
//        chain = chain.replaceAll("[^A-Za-z]+", "");
//        List<String> chainList = new ArrayList <> (Arrays.asList(chain.split("[^\\w']+")));      
        if (structure != null) {
            this.chains = new ArrayList<>();
//            chains.stream().filter((ch) -> (structure.chainExists(ch))).forEachOrdered((ch) -> {
//                this.chains.add(ch);
//            });
            chains.stream().filter((ch) -> (structure.chainExists(ch.getIdentifier()))).forEachOrdered((ch) -> {
                this.chains.add(ch);
            });
            if (this.chains.isEmpty()) {
                log.error("Creation of structure from selection failed");
            }
        }
    }

    public void setAmplitude(float ampli) {
        this.amplitude = ampli;
    }

    public float getAmplitude() {
        return this.amplitude;
    }

    public void setStructure(Structure struct) {
        this.structure = struct;
    }

    public void setTrajRange(int trajR) {
        this.trajRange = trajR;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public int getTrajRange() {
        return trajRange;
    }

    public int getTrajRangeNegPos() {
        return trajRangeNegPos;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    public Map<Integer, Map<Atom, Vector3f>> getCurrSnapMapBySnapId() {
        return currSnapMapBySnapId;
    }
}
