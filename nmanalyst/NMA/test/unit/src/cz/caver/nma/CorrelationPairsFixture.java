package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertNotNull;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Structures, normal modes and correlation files for the tests of the correlation sticks' threshold lists.
 * <p>
 * A structure is one chain A of alanines whose C-alpha atoms sit where the test puts them; a residue listed as without
 * a C-alpha holds one nitrogen at its place instead. Its normal modes are eight modes over the residues, the first six
 * rigid (the computation skips them), all vibrational, so the real {@code compCorrs} computes correlations of every
 * sign. The computation, the writer ({@code CorrelationsExport}) and the loader ({@code CorrelationLoader}) are the
 * application's; after each of the two the controller processes the result as the application does.
 */
final class CorrelationPairsFixture {

    static final List<String> CHAINS = Collections.singletonList("A");

    static NMAController controller;

    private static File home;
    private static int nextStructureId = 9750;

    private CorrelationPairsFixture() {
    }

    /** The controllers, with the given further services (a dialog displayer, for one). */
    static void install(Class<?>... more) throws Exception {
        List<Class<?>> services = new ArrayList<>(Arrays.asList(Configuration.class, LogController.class,
                StructureController.class, DynamicsController.class, TunnelController.class,
                WorkspaceControllerImpl.class, NMAController.class));
        services.addAll(Arrays.asList(more));
        MockServices.setServices(services.toArray(new Class<?>[0]));
        home = Files.createTempDirectory("correlation-pairs").toFile();
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                home.toString());
        controller = Lookup.getDefault().lookup(NMAController.class);
        assertNotNull(controller);
        installQuietRenderManager();
    }

    static void uninstall() {
        delete(home);
    }

    /** A structure of its own id: the controller's maps keep structures by id. */
    static Structure structure(Vector3f[] places, Collection<Integer> withoutAlphaCarbon) {
        return structure(places, withoutAlphaCarbon, nextStructureId++);
    }

    static Structure structure(Vector3f[] places, Collection<Integer> withoutAlphaCarbon, int id) {
        Structure structure = new Structure();
        structure.setId(id);
        structure.setName("pairs" + structure.getId());
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        List<Vector3f> frame = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            Residue residue = new Residue();
            residue.setSequenceNumber(i + 1);
            residue.setIdentifier("ALA");
            residue.setChain(chain);
            chain.addResidue(residue);      // assigns the id and adds the residue to the structure
            Atom atom = new Atom();
            if (withoutAlphaCarbon.contains(i)) {
                atom.setName("N");
                atom.setElement((byte) 7);
            } else {
                atom.setName("CA");
                atom.setElement((byte) 6);
            }
            residue.addAtom(atom);
            if (!withoutAlphaCarbon.contains(i)) {
                atom.setAlphaCarbon(true);
            }
            frame.add(atom.getId(), new Vector3f(places[i]));
        }
        FastAtomPositions positions = new FastAtomPositions();
        positions.addSnapshot(frame);
        structure.setAtomPositions(positions);
        structure.refreshAllAtoms();
        return structure;
    }

    /** Places along a helix of 3.8 A steps: residues more than four apart are more than 8 A apart. */
    static Vector3f[] helix(int residues) {
        Vector3f[] places = new Vector3f[residues];
        for (int i = 0; i < residues; i++) {
            double turn = Math.toRadians(100 * i);
            places[i] = new Vector3f((float) (2.3 * Math.cos(turn)), (float) (2.3 * Math.sin(turn)), 1.5f * i);
        }
        return places;
    }

    /**
     * Eight modes over the structure's residues, made the structure's latest completed normal modes, computed for chain
     * A. The same structure size always gets the same modes.
     */
    static NMAResult modes(Structure structure) throws Exception {
        // over the residues with a C-alpha, as the application's modes are over its C-alpha atoms
        int residues = (int) structure.getResidues().stream().filter(r -> r.getAlphaCarbon() != null).count();
        NMAResult result = new NMAResult(structure.getId(), structure);
        NMAs nmas = new NMAs(structure.getId(), result, ModeType.COMPUTED);
        result.setNMAs(nmas);
        ArrayList<Double> eigenvalues = new ArrayList<>();
        for (int m = 0; m < 8; m++) {
            NMA mode = new NMA(m, m, nmas);
            double[] vectors = new double[3 * residues];
            for (int r = 0; r < residues; r++) {
                for (int k = 0; k < 3; k++) {
                    vectors[3 * r + k] = Math.sin(0.7 * (r + 1) * (m + 1) + 1.3 * k + 0.2 * m);
                }
            }
            mode.initModeArrayFromVectors(vectors);
            mode.setIsVibrational(Boolean.TRUE);
            nmas.add(mode);
            eigenvalues.add(m < 6 ? 1e-8 : 0.8 + 1.5 * (m - 6));
        }
        nmas.setEigenvalues(eigenvalues);
        nmas.setComputedForChainList(CHAINS);
        latestResults().put(structure, result);
        controller.setTempComputedForChainListByStruct(structure, CHAINS);
        return result;
    }

    /** The real correlation computation of the structure's modes, then the controller's processing of its result. */
    static CorrelationDataset compute(NMAResult result) throws Exception {
        Class<?> reporterClass = Class.forName(NMAController.class.getName() + "$CorrelationProgressReporter");
        Constructor<?> newReporter = reporterClass.getDeclaredConstructor(
                Structure.class, ProgressHandle.class, CorrelationComputationManager.class);
        newReporter.setAccessible(true);
        ProgressHandle handle = ProgressHandleFactory.createHandle("correlations of " + result.getStructure().getName());
        handle.start(100);
        Object reporter = newReporter.newInstance(result.getStructure(), handle, new CorrelationComputationManager());
        Method compCorrs = NMAController.class.getMethod("compCorrs", NMAResult.class, List.class, reporterClass);
        CorrelationDataset dataset = (CorrelationDataset) compCorrs.invoke(controller, result, CHAINS, reporter);
        handle.finish();
        controller.processComputationResult(dataset, result.getStructure(), CHAINS);
        return dataset;
    }

    static void write(Structure structure, CorrelationDataset dataset, File file) throws Exception {
        CorrelationsExport.saveCorrelationData(structure, file.getPath(), dataset, controller);
    }

    /**
     * The real loader on the file and, when {@code published}, the controller's publish of what it loaded, as a
     * workspace load does: the correlation map and the threshold lists reach the controller only with the publish.
     */
    static CorrelationDataset load(Structure structure, File file, boolean published) throws Exception {
        long generation = controller.nextCorrelationGeneration(structure);
        CorrelationLoader.Loaded loaded = new CorrelationLoader()
                .load(structure, file, () -> controller.isCurrentCorrelationGeneration(structure, generation))
                .get(1800, TimeUnit.SECONDS); // it guards against a hang, not speed
        assertNotNull("the loader loaded nothing from " + file, loaded);
        if (published) {
            controller.publishLoadedCorrelations(loaded, generation);
        }
        return loaded.dataset;
    }

    /**
     * A correlation file as the writer lays it out for a structure of the given size: the given lines "id1 id2 value
     * flag", each also the other way round (the writer's matrix is symmetric), and every other pair at 0.0, as in the
     * full matrix the writer writes.
     */
    static File file(File folder, String name, int residues, String... lines) throws Exception {
        File file = new File(folder, name);
        List<String> text = new ArrayList<>(Arrays.asList(
                "# Cross-correlation matrix of normal modes from NMAnalyst",
                "# Matrix size: " + residues,
                "# Format: Residue1 Residue2 CorrelationValue within8Angstroms"));
        Set<String> given = new HashSet<>();
        for (String line : lines) {
            String[] tokens = line.split(" ");
            given.add(tokens[0] + " " + tokens[1]);
            text.add(line);
        }
        for (String line : lines) {
            String[] tokens = line.split(" ");
            if (!given.contains(tokens[1] + " " + tokens[0])) {
                given.add(tokens[1] + " " + tokens[0]);
                text.add(tokens[1] + " " + tokens[0] + " " + tokens[2] + " " + tokens[3]);
            }
        }
        for (int i = 0; i < residues; i++) {
            for (int j = 0; j < residues; j++) {
                if (!given.contains(i + " " + j)) {
                    text.add(i + " " + j + " 0.0 true");
                }
            }
        }
        Files.write(file.toPath(), text);
        return file;
    }

    /** A correlation file of the writer's header and exactly the given lines "id1 id2 value flag", in their order. */
    static File rawFile(File folder, String name, int residues, List<String> lines) throws Exception {
        File file = new File(folder, name);
        List<String> text = new ArrayList<>(Arrays.asList(
                "# Cross-correlation matrix of normal modes from NMAnalyst",
                "# Matrix size: " + residues,
                "# Format: Residue1 Residue2 CorrelationValue within8Angstroms"));
        text.addAll(lines);
        Files.write(file.toPath(), text);
        return file;
    }

    /** The positive threshold list the sticks read for the structure; empty when there is none. */
    static List<Float> positiveList(NMAResult result) {
        return list(controller.getCorrListPosMap(), result);
    }

    static List<Float> negativeList(NMAResult result) {
        return list(controller.getCorrListNegMap(), result);
    }

    private static List<Float> list(Map<?, List<Float>> lists, NMAResult result) {
        List<Float> list = lists.get(controller.getNMAsCorrelationChartResult(result.getNMAs(), result.getStructure()));
        return list == null ? Collections.<Float>emptyList() : list;
    }

    /** The positive threshold list under the structure's chart result for chain A; empty when there is none. */
    static List<Float> positiveListOfChainA(NMAResult result) {
        return listOfChainA(controller.getCorrListPosMap(), result);
    }

    static List<Float> negativeListOfChainA(NMAResult result) {
        return listOfChainA(controller.getCorrListNegMap(), result);
    }

    private static List<Float> listOfChainA(Map<?, List<Float>> lists, NMAResult result) {
        List<Float> list = lists.get(
                controller.getNMAsCorrelationChartResult(result.getNMAs(), result.getStructure(), CHAINS));
        return list == null ? Collections.<Float>emptyList() : list;
    }

    /**
     * The values of the dataset's pairs that count for the sticks' thresholds by the rule of a small structure's
     * computation: both residues have a C-alpha, more than 8 A apart; positive ones, or negative ones, sorted by
     * absolute value.
     */
    static List<Float> listByTheRule(CorrelationDataset dataset, boolean positive) {
        List<Float> values = new ArrayList<>();
        for (CorrelationDataItem item : dataset.getDataItems()) {
            Atom a = item.getRowResidue().getResidue().getAlphaCarbon();
            Atom b = item.getColumnResidue().getResidue().getAlphaCarbon();
            if (a == null || b == null || VecmathUtils.distance(a.getPosition(0), b.getPosition(0)) <= 8) {
                continue;
            }
            float value = item.getCorrelation();
            if (positive ? value > 0 : value < 0) {
                values.add(value);
            }
        }
        values.sort(Comparator.comparingDouble(Math::abs));
        return values;
    }

    /** The threshold the sticks take from a sorted list at the given percentile (NMAController). */
    static float percentile(List<Float> sorted, float percent) {
        return sorted.isEmpty() ? 0f : sorted.get((int) Math.ceil(((double) percent) * (double) sorted.size()) - 1);
    }

    /** A list's values in value order, for comparing two lists sorted by absolute value. */
    static List<Float> byValue(List<Float> list) {
        List<Float> copy = new ArrayList<>(list);
        Collections.sort(copy);
        return copy;
    }

    /** The correlation value the dataset's heat map holds for the pair, or null. */
    static Float heatMapValue(CorrelationDataset dataset, Residue row, Residue column) {
        for (CorrelationDataItem item : dataset.getDataItems()) {
            if (item.getRowResidue().getResidue() == row && item.getColumnResidue().getResidue() == column) {
                return item.getCorrelation();
            }
        }
        return null;
    }

    /** The value the loader put into the correlation map for the pair, or null. */
    static Double corrMapValue(NMAResult result, Residue row, Residue column) {
        Map<Residue, Map<Residue, Double>> corrMap = controller.getCorrMap()
                .get(controller.getNMAsCorrelationChartResult(result.getNMAs(), result.getStructure()));
        Map<Residue, Double> rowMap = corrMap == null ? null : corrMap.get(row);
        return rowMap == null ? null : rowMap.get(column);
    }

    /** The structure's correlation chart results across the controller's cache, correlation maps and lists. */
    static Set<NMAsCorrelationChartResult> chartResults(Structure structure) {
        Set<NMAsCorrelationChartResult> keys = new HashSet<>();
        keys.addAll(controller.getPrecomputedCorrelationDatasetMap().keySet());
        keys.addAll(controller.getCorrMap().keySet());
        keys.addAll(controller.getCorrListPosMap().keySet());
        keys.addAll(controller.getCorrListNegMap().keySet());
        keys.removeIf(key -> !key.getStructure().equals(structure));
        return keys;
    }

    /**
     * Closes a structure of a test as the application removes one: the controller's structureRemoved clears what its
     * maps hold for it, and the published correlation dataset, which holds the last test's residues, is cleared.
     */
    static void forget(Structure structure) {
        if (structure != null) {
            latestResults().remove(structure);
            OnScreen.run(() -> controller.structureRemoved(new StructureEvent(Lookup.getDefault().lookup(StructureController.class), structure)));
        }
        controller.setDataset(NMADataType.CORRELATION, null);
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, NMAResult> latestResults() {
        try {
            Field field = NMAController.class.getDeclaredField("latestCompletedNMAResultMap");
            field.setAccessible(true);
            return (Map<Structure, NMAResult>) field.get(controller);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A render manager with nothing to draw, which also accepts the rendering type the processing of a correlation
     * result activates (the shared NoRenderManager answers only the question changedRenderManager asks).
     */
    static final class QuietRenderManager extends RenderManager {

        @Override
        public boolean isStructureRenderingTypePresent(RenderingType type) {
            return false;
        }

        @Override
        public void activateStructureRenderingType(Structure structure, RenderingType renderingType) {
        }

        @Override
        public void deactivateStructureRenderingType(Structure structure, RenderingType renderingType) {
        }
    }

    private static void installQuietRenderManager() throws ReflectiveOperationException {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object standIn = ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(QuietRenderManager.class);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        renderManager.set(controller, standIn);
    }

    private static void delete(File file) {
        if (file == null) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        file.delete();
    }
}
