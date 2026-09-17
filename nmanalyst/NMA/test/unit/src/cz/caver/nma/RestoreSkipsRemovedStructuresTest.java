package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for the filter that keeps a workspace restore off structures the user has removed.
 * <p>
 * WHY THIS EXISTS. {@code updateUIAndActiveModes} hands its work to the EDT and then walks the
 * set of structures captured when the background load finished. A structure removed in between is
 * still in that set, and restoring its active combination put the combination back into a map the
 * removal had just cleared — which is what reached {@code updateSliderRange} with no GUI state and
 * threw. The surrounding code already filters for liveness one step earlier, when activating
 * structures, but the set passed to the restore was not filtered.
 * <p>
 * IT MUST COVER BOTH LOOPS. The same runnable walks that set twice: once to restore modes and
 * combinations, and again to apply coloring, which calls {@code setColoringStrategy} and writes
 * {@code fluctuationBooleanStructMap} for every entry. Filtering only the first loop would stop
 * the crash and leave the second one still writing state for a structure that no longer exists.
 * <p>
 * ORDER IS PRESERVED, NOT IMPOSED. The real input is a {@code HashSet} whose iteration order
 * varies between runs, and which structure "wins" a restore decides the propagation source in
 * comparative mode. Fixing that ordering is a separate concern being handled elsewhere, so this
 * filter only ever makes the collection smaller — it never reorders it.
 */
public class RestoreSkipsRemovedStructuresTest {

    /**
     * Touching a static on {@code NMAController} runs its initialiser, which builds {@code LOG_NMA}
     * through a {@code Lookup}. Same recipe and reasoning as {@code SphereRadiusClearanceTest}; no
     * controller instance is needed because the filter is static.
     */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-restore-filter-test").toString());
    }

    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    private static Map.Entry<String, Structure> entry(String key, Structure structure) {
        return new AbstractMap.SimpleEntry<>(key, structure);
    }

    /** Live unless explicitly listed as removed. */
    private static Predicate<Structure> liveExcept(Structure... removed) {
        List<Structure> gone = Arrays.asList(removed);
        return structure -> !gone.contains(structure);
    }

    @Test
    public void removedStructuresAreDropped() {
        Structure kept = structureWithId(6101);
        Structure removed = structureWithId(6102);

        List<Map.Entry<String, Structure>> live = NMAController.retainLiveStructures(
                Arrays.asList(entry("a", kept), entry("b", removed)), liveExcept(removed));

        assertEquals(1, live.size());
        assertEquals(kept, live.get(0).getValue());
        assertEquals("the storable key must travel with its structure", "a", live.get(0).getKey());
    }

    @Test
    public void theInputOrderIsPreservedRatherThanImposed() {
        Structure first = structureWithId(6201);
        Structure middle = structureWithId(6202);
        Structure last = structureWithId(6203);

        List<Map.Entry<String, Structure>> live = NMAController.retainLiveStructures(
                Arrays.asList(entry("1", first), entry("2", middle), entry("3", last)),
                liveExcept(middle));

        assertEquals(Arrays.asList("1", "3"),
                Arrays.asList(live.get(0).getKey(), live.get(1).getKey()));
    }

    @Test
    public void everythingSurvivesWhenNothingWasRemoved() {
        List<Map.Entry<String, Structure>> input = Arrays.asList(
                entry("a", structureWithId(6301)),
                entry("b", structureWithId(6302)));

        List<Map.Entry<String, Structure>> live = NMAController.retainLiveStructures(input, liveExcept());

        assertEquals(input.size(), live.size());
    }

    @Test
    public void nullEntriesAndNullStructuresAreDropped() {
        Structure kept = structureWithId(6401);
        List<Map.Entry<String, Structure>> input = new ArrayList<>();
        input.add(entry("a", kept));
        input.add(null);
        input.add(entry("b", null));

        List<Map.Entry<String, Structure>> live = NMAController.retainLiveStructures(input, liveExcept());

        assertEquals(1, live.size());
        assertEquals(kept, live.get(0).getValue());
    }

    @Test
    public void anEmptyOrNullInputYieldsAnEmptyResult() {
        assertTrue(NMAController.retainLiveStructures(
                Collections.<Map.Entry<String, Structure>>emptyList(), liveExcept()).isEmpty());
        assertTrue(NMAController.retainLiveStructures(null, liveExcept()).isEmpty());
    }
}
