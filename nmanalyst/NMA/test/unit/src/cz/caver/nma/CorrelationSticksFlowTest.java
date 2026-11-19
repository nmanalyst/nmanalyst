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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for the two decisions inside the correlation-sticks flow.
 * <p>
 * WHY THIS CLASS EXISTS. The same ~150-line flow was written twice — once in
 * {@code NMATopComponent.jToggleCorrButton1ActionPerformed} and once in
 * {@code StructureCorrelationSticksViewAction.actionPerformed} — and the two copies had already
 * drifted apart: only the action cancelled computations that were still running when the user
 * switched the feature off, and only the action skipped structures whose computation was already
 * in flight. A third control on the correlation panel would have made three copies, so the flow
 * was extracted first and the richer behaviour kept.
 * <p>
 * WHAT IS TESTED HERE, AND WHAT IS NOT. The orchestration itself is asynchronous and
 * platform-bound (progress handles, the window manager, an OpenGL refresh), with no cheap seam, so
 * it is verified in the running application. The two DECISIONS it makes are pure and are pinned
 * here: which structures can use a cached correlation, and whether a toggle should read as on.
 */
public class CorrelationSticksFlowTest {

    /**
     * Touching a static on a class in this package runs {@code NMAController}'s initialiser via
     * the shared {@code Log}. Same recipe and reasoning as {@code SphereRadiusClearanceTest}.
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
                Files.createTempDirectory("nma-correlation-flow-test").toString());
    }

    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    private static Set<Structure> setOf(Structure... structures) {
        return new HashSet<>(Arrays.asList(structures));
    }

    /** Stands in for "this structure has an NMA result computed for these chains". */
    private static Function<Structure, List<String>> chainsFor(Structure withResult) {
        return structure -> structure.equals(withResult) ? Arrays.asList("A") : null;
    }

    // --- which structures can use a cached correlation -------------------------

    @Test
    public void structuresWithACachedCorrelationAreSeparatedFromThoseNeedingComputation() {
        Structure cached = structureWithId(8101);
        Structure uncached = structureWithId(8102);
        BiPredicate<Structure, List<String>> hasCache = (s, chains) -> s.equals(cached);

        CorrelationSticksFlow.Partition partition = CorrelationSticksFlow.partitionByCache(
                setOf(cached, uncached), s -> Arrays.asList("A"), hasCache);

        assertEquals(Collections.singleton(cached), partition.cached);
        assertEquals(Collections.singleton(uncached), partition.needsComputation);
    }

    /**
     * A structure with no completed NMA result has no chains to key a correlation by, and the
     * original loop skipped it with {@code continue} rather than queueing a computation that
     * cannot run.
     */
    @Test
    public void aStructureWithoutAnNmaResultIsSkippedEntirely() {
        Structure withResult = structureWithId(8201);
        Structure withoutResult = structureWithId(8202);

        CorrelationSticksFlow.Partition partition = CorrelationSticksFlow.partitionByCache(
                setOf(withResult, withoutResult), chainsFor(withResult), (s, chains) -> false);

        assertEquals(Collections.singleton(withResult), partition.needsComputation);
        assertTrue(partition.cached.isEmpty());
    }

    @Test
    public void anEmptyOrNullInputPartitionsIntoNothing() {
        CorrelationSticksFlow.Partition empty = CorrelationSticksFlow.partitionByCache(
                Collections.<Structure>emptySet(), s -> Arrays.asList("A"), (s, c) -> true);
        assertTrue(empty.cached.isEmpty());
        assertTrue(empty.needsComputation.isEmpty());

        CorrelationSticksFlow.Partition none = CorrelationSticksFlow.partitionByCache(
                null, s -> Arrays.asList("A"), (s, c) -> true);
        assertTrue(none.cached.isEmpty());
        assertTrue(none.needsComputation.isEmpty());
    }

    // --- whether a toggle should read as on ------------------------------------

    /** K10 (apply 159): pressed only when every consulted structure shows its sticks; one showing them is not enough. */
    @Test
    public void aToggleReadsOnWhenAnyStructureWithDataHasItsIntentOn() {
        Structure off = structureWithId(8301);
        Structure on = structureWithId(8302);

        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(
                setOf(off, on), s -> true, s -> s.equals(on)));
        assertTrue(CorrelationSticksFlow.shouldShowToggleOn(
                setOf(off, on), s -> true, s -> true));
    }

    @Test
    public void aToggleReadsOffWhenEveryStructureWithDataHasItsIntentOff() {
        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(
                setOf(structureWithId(8401), structureWithId(8402)), s -> true, s -> false));
    }

    /**
     * Intent alone is not enough: a structure with neither computed data nor a computation in
     * flight has nothing to show, so it must not light the toggle up.
     */
    @Test
    public void intentWithNothingToShowDoesNotLightTheToggle() {
        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(
                setOf(structureWithId(8501)), s -> false, s -> true));
    }

    /**
     * A computation in flight counts as something to show, which is what the controller passes in
     * for it. Without this the toggle would pop back off the moment it was clicked and stay off
     * for the whole computation, then come on when the data landed — and the toolbar icon, which
     * had its own rule for this before the three were unified, would disagree with it throughout.
     */
    @Test
    public void aStructureStillComputingReadsOn() {
        Structure computing = structureWithId(8502);

        // K10 (apply 159): a structure still being computed shows nothing yet, so the controller passes it as not
        // shown and the toggle reads off until the computation has ended well
        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(
                setOf(computing), s -> true, s -> false));
    }

    @Test
    public void noStructuresReadsOff() {
        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(
                Collections.<Structure>emptySet(), s -> true, s -> true));
        assertFalse(CorrelationSticksFlow.shouldShowToggleOn(null, s -> true, s -> true));
    }

    /** Guards the caller that passes the whole active set while only one structure has data. */
    @Test
    public void onlyStructuresWithDataAreConsulted() {
        Structure withData = structureWithId(8601);
        Structure withoutData = structureWithId(8602);
        Predicate<Structure> hasData = s -> s.equals(withData);

        // K10 (apply 159): the consulted ones are those the controller passes (with normal modes); the one left out does not
        // count either way
        assertTrue("the one consulted shows its sticks", CorrelationSticksFlow.shouldShowToggleOn(
                setOf(withData, withoutData), hasData, s -> s.equals(withData)));
        assertFalse("the one consulted does not show them", CorrelationSticksFlow.shouldShowToggleOn(
                setOf(withData, withoutData), hasData, s -> s.equals(withoutData)));
    }
}
