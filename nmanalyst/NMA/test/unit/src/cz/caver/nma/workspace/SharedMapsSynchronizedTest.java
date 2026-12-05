package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.CorrelationLoader;
import cz.caver.nma.CorrelationsExport;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * (card R242) The maps the NMA controller and the correlation loader share between threads, apply 228's inventory
 * less residueMassMap (no field) and byKey (a batch window's own map): each is a synchronized map, or a concurrent one,
 * never a plain map whose get can miss a present key while another thread's put makes it grow. Checked once the
 * controller is built, after each place that makes one of them again (each setter or method that puts a new map in
 * the field, run with a plain map where it takes one), after a workspace save and load, and on the correlation load's
 * result. The fluctuation window's and panel's maps are FluctuationMapsSynchronizedTest's. Then apply 226's
 * read-while-growing test on two of them: a reader reads one present key through the controller's getter without a
 * pause while the test puts 8,192 other keys into a fresh map of the kind the controller holds, 30 rounds: no read may
 * find nothing. Every map the class puts in a field is taken out again and the controller's own put back.
 */
public class SharedMapsSynchronizedTest {

    /** The NMA controller's 42 fields of the inventory (ATOMIC_MASSES is static). */
    static final String[] CONTROLLER = {
        "ATOMIC_MASSES", "modeSliderValuesByStruct", "activeModeFileStructMap", "selectedStructuresForAlignmentMapByIndex",
        "files", "precomputedDatasets", "nmaCombinationMapByStruct", "combinationPrecomputedDatasets",
        "precomputedTunnelLiningResidues", "activeModeStructMap", "activeCombinationStructMap", "activeTrajectoryModes",
        "activeModeTrajectoryStructSetMap", "selTunnelChartMapByStruct", "listMissingMap",
        "returnSortedMapSingleModeByStruct", "selPropChartMapByStruct", "selPropChartCombinedMapByStruct",
        "activeChainCompSelListByStruct", "activeSelectedChainCompSelListIndicesByStruct", "isFluctuationEnabledStructMap",
        "correlationStickBooleanStructMap", "fluctuationBooleanStructMap", "vectorFieldBooleanStructMap",
        "testListSelIndexMapByStruct", "isCorrelationFilteredMapByStruct", "isCorrelationResetMapByStruct",
        "filteredResiduesCorrMatrixByStructMap", "guiStateMapByStruct", "previousGuiStateMapByStruct", "snapMap",
        "corrListPosMapByStruct", "corrListNegMapByStruct", "posInitTunnelMapByTunnel", "computedForChainFileListMap",
        "returnAlignment", "structureIndicesFromWorkspace", "originalColoringBeforeFluctuations",
        "shouldPreserveOriginalColoring", "structureShouldUseFluctuationColoring", "preservedColoringStrategies",
        "deferredColoringDecisions"};

    private static final int ROUNDS = 30, PUTS = 8_192;
    /** A structure of this id hashes to 65,535 (469 + id); a correlation key of structure 684 with no chains, too. */
    private static final int PRESENT_ID = 65_066, PRESENT_KEY_ID = 684;
    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        NetworkFixture.uninstall();
    }

    /** Not plain: a synchronized map (Collections.synchronizedMap or its sorted form) or a concurrent map. */
    static boolean shared(Object map) {
        return map instanceof ConcurrentMap
                || map != null && map.getClass().getName().startsWith("java.util.Collections$Synchronized");
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /** The names of the fields whose map is plain (or absent), with the map's class. */
    static List<String> plain(Class<?> type, Object owner, String... names) throws Exception {
        List<String> found = new ArrayList<>();
        for (String name : names) {
            Field f = field(type, name);
            Object map = f.get(Modifier.isStatic(f.getModifiers()) ? null : owner);
            if (!shared(map)) {
                found.add(name + ": " + (map == null ? "null" : map.getClass().getName()));
            }
        }
        return found;
    }

    private static Structure structure(int id) {
        Structure s = new Structure();
        s.setId(id);
        return s;
    }

    @Test
    public void aOnceBuiltNoneIsPlain() throws Exception {
        assertEquals("the controller's maps once it is built", new ArrayList<String>(), plain(NMAController.class, nma, CONTROLLER));
        assertEquals("a correlation loader's map once it is built", new ArrayList<String>(),
                plain(CorrelationLoader.class, new CorrelationLoader(), "structureResidueItemsMap"));
    }

    /** Puts the value in the field, runs the place, checks the field, and puts the field's own map back. */
    private static String afterThePlace(String name, Object start, Runnable place) throws Exception {
        Field f = field(NMAController.class, name);
        Object own = f.get(nma);
        try {
            f.set(nma, start);
            place.run();
            Object made = f.get(nma);
            return shared(made) ? null : name + ": " + (made == null ? "null" : made.getClass().getName());
        } finally {
            f.set(nma, own);
        }
    }

    private static Runnable reflective(String method, Class<?>[] types, Object... args) {
        return () -> {
            try {
                Method m = NMAController.class.getDeclaredMethod(method, types);
                m.setAccessible(true);
                m.invoke(nma, args);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(method, ex);
            }
        };
    }

    @Test
    public void bAfterEachPlaceThatMakesOneAgainNoneIsPlain() throws Exception {
        Structure s = structure(23_900);
        List<String> found = new ArrayList<>();
        Map<Map.Entry<Integer, File>, Structure> modeFiles = new HashMap<>();
        found.add(afterThePlace("activeModeFileStructMap", null, () -> nma.setActiveModeFileStructMap(modeFiles)));
        Map<Structure, com.caversoft.tunnel.model.Tunnel> tunnels = new HashMap<>();
        found.add(afterThePlace("selTunnelChartMapByStruct", null, () -> nma.setSelTunnelChartMapByStruct(tunnels)));
        found.add(afterThePlace("selectedStructuresForAlignmentMapByIndex", null,
                () -> nma.storeSelectedStructuresForAlignment(Arrays.asList(0), Arrays.asList(s))));
        found.add(afterThePlace("correlationStickBooleanStructMap", null, reflective(
                "setCorrelationStickBooleanStructMapSilently", new Class<?>[]{Structure.class, boolean.class}, s, true)));
        // the alignment's end: a gap map holding one structure, then ended (its own gap map made again, empty)
        Map<Structure, List<String>> gaps = new HashMap<>();
        gaps.put(s, new ArrayList<String>());
        found.add(afterThePlace("returnAlignment", gaps, reflective(
                "endAppliedAlignment", new Class<?>[]{String.class, Structure.class}, "a test's end", s)));
        found.removeAll(Collections.singleton(null));
        assertEquals("the fields left plain after the places that make them again", new ArrayList<String>(), found);
    }

    @Test
    public void cAfterASaveAndALoadNoneIsPlainAndTheLoadedCorrelationsAreShared() throws Exception {
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "maps_saved", "A");
        NMAResult result = NetworkFixture.modes(small);
        File saved = new File(RoundTrip.folder("shared_maps"), "saved.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(saved, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
        }
        // the correlation load's result, from a file the export writes
        List<String> chains = NetworkFixture.chosenChains(small);
        CorrelationDataset dataset = NetworkFixture.correlations(result, chains);
        File corr = new File(RoundTrip.folder("shared_maps"), "maps_saved_corr.dat");
        CorrelationsExport.saveCorrelationData(small, corr.getPath(), dataset, nma);
        CorrelationLoader.Loaded loaded = new CorrelationLoader().load(small, corr, () -> true).get(600, TimeUnit.SECONDS);
        assertTrue("the loaded correlations' map is not plain: " + loaded.correlationMap.getClass().getName(),
                shared(loaded.correlationMap));
        NetworkFixture.close(small);

        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(nma);
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        boolean done;
        ExecutorService loader = Executors.newSingleThreadExecutor();
        try {
            done = loader.submit(() -> RoundTrip.workspace.load(saved)).get(300, TimeUnit.SECONDS);
        } finally {
            loader.shutdown();
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
        }
        long end = System.currentTimeMillis() + 120_000;
        while (RoundTrip.structure("maps_saved") != null
                && !nma.getLatestCompletedNMAResultByStructure(RoundTrip.structure("maps_saved")).isPresent()
                && System.currentTimeMillis() < end) {
            Thread.sleep(50);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        assertTrue("the workspace loaded", done);
        assertEquals("the controller's maps after a load", new ArrayList<String>(), plain(NMAController.class, nma, CONTROLLER));
    }

    /** A fresh map of the kind the controller's own is: synchronized when it is, else a new instance of its class. */
    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> fresh(Object own) throws Exception {
        if (own.getClass().getName().equals("java.util.Collections$SynchronizedSortedMap")) {
            return Collections.synchronizedSortedMap((SortedMap<K, V>) new TreeMap<K, V>());
        }
        if (own.getClass().getName().startsWith("java.util.Collections$Synchronized")) {
            return Collections.synchronizedMap(new HashMap<K, V>());
        }
        return (Map<K, V>) own.getClass().newInstance();
    }

    @Test
    public void dAReadDuringPutsThatGrowTheFluctuationFlagMapFindsThePresentFlag() throws Exception {
        assertEquals("the present structure hashes to 65535", 65_535, structure(PRESENT_ID).hashCode());
        readsWhileGrowing("fluctuationBooleanStructMap", structure(PRESENT_ID), Boolean.TRUE,
                i -> structure(915_000 + i), Boolean.FALSE,
                present -> nma.getFluctuationBooleanStructMap().getOrDefault((Structure) present, false) ? present : null);
    }

    @Test
    public void eAReadDuringPutsThatGrowThePositiveCorrelationListMapFindsThePresentList() throws Exception {
        NMAsCorrelationChartResult present = new NMAsCorrelationChartResult(null, structure(PRESENT_KEY_ID),
                Collections.<String>emptyList());
        assertEquals("the present key hashes to 65535", 65_535, present.hashCode());
        readsWhileGrowing("corrListPosMapByStruct", present, new ArrayList<Float>(),
                i -> new NMAsCorrelationChartResult(null, structure(925_000 + i), Collections.<String>emptyList()),
                new ArrayList<Float>(), key -> nma.getCorrListPosMap().get(key));
    }

    /**
     * Each round: a fresh map of the controller's kind in the field, the present key put, a reader reading it through
     * the getter without a pause while the test puts PUTS other keys; the reads that found nothing are counted.
     */
    @SuppressWarnings("unchecked")
    private static <K> void readsWhileGrowing(String name, K present, Object presentValue, Function<Integer, K> other,
            Object otherValue, Function<Object, Object> read) throws Exception {
        Field f = field(NMAController.class, name);
        Object own = f.get(nma);
        assertTrue("the controller holds its map", own != null);
        List<K> others = new ArrayList<>();
        for (int i = 0; i < PUTS; i++) {
            others.add(other.apply(i));
        }
        AtomicLong reads = new AtomicLong(), misses = new AtomicLong(), readsDuringPuts = new AtomicLong();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                Map<Object, Object> map = fresh(own);
                f.set(nma, map);
                map.put(present, presentValue);
                AtomicBoolean putting = new AtomicBoolean(), done = new AtomicBoolean();
                CountDownLatch reading = new CountDownLatch(1);
                Thread reader = new Thread(() -> {
                    reading.countDown();
                    while (!done.get()) {
                        boolean during = putting.get();
                        reads.incrementAndGet();
                        if (during) {
                            readsDuringPuts.incrementAndGet();
                        }
                        if (read.apply(present) == null) {
                            misses.incrementAndGet();
                        }
                    }
                }, "shared-map-reader");
                reader.setDaemon(true);
                reader.start();
                try {
                    assertTrue("the reader started", reading.await(10, TimeUnit.SECONDS));
                    putting.set(true);
                    for (K k : others) {
                        map.put(k, otherValue);
                    }
                    putting.set(false);
                } finally {
                    done.set(true); // a round that fails stops its reader too
                    reader.join(10_000);
                }
                assertTrue("the reader ended", !reader.isAlive());
            }
        } finally {
            f.set(nma, own);
        }
        System.out.println("SHAREDREAD|" + name + "|reads " + reads + "|during the puts " + readsDuringPuts
                + "|found nothing " + misses);
        assertTrue("the reader read while the map grew (" + readsDuringPuts + " reads)", readsDuringPuts.get() > ROUNDS);
        assertEquals("reads of a present key that found nothing, of " + reads + " reads", 0, misses.get());
    }
}
