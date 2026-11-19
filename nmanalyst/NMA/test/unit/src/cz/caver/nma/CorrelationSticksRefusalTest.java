package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.renderer.NMACorrelationListener;
import java.awt.Dialog;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

/**
 * A correlation computation request that ends without correlations for a structure, or turns it away (a click within
 * the 300 ms the computation manager debounces), leaves its sticks off, so the controller's toggle agrees with the
 * buttons, which read off with nothing to draw. Before, the toggle stayed on: a save stored the sticks on, and new
 * normal modes for the structure started a computation of their own.
 * <p>
 * The switch-off runs once every computation of the request has ended, on the event thread, through the path the
 * Correlations button takes to turn the sticks off, so every listener hears of it. A request that computes keeps its
 * sticks on. With two structures, the switch-off of the refused one leaves the other's toggle, correlations and sticks
 * as they were, and every listener hears of the refused one only.
 * <p>
 * The application's controller and the sticks' flow a click runs, on structures of the threshold tests' fixture, made
 * active as a user selects them; the heap's figures are the estimate's hooks; dialogs recorded, none shown.
 */
public class CorrelationSticksRefusalTest {

    /** Records the messages the application shows, and shows none. */
    public static final class RecordingDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    /** Hears every change of the sticks, with whether it came on the event thread. */
    static final class SticksListener implements NMACorrelationListener {

        final List<String> changes = new CopyOnWriteArrayList<>();

        @Override
        public void onCorrelationThresholdChanged() {
        }

        @Override
        public void onCorrelationsComputed(Structure structure) {
        }

        @Override
        public void onCorrelationSticksChanged(Structure structure) {
            changes.add(structure.getName() + " "
                    + (CorrelationPairsFixture.controller.isCorrelationToggleOn(structure) ? "on" : "off")
                    + (SwingUtilities.isEventDispatchThread() ? " on the event thread" : " off the event thread"));
        }
    }

    private static final long MB = 1024L * 1024L;

    private final List<Structure> made = new ArrayList<>();
    private final SticksListener listener = new SticksListener();
    private LongSupplier availableHeap;
    private LongSupplier maximumHeap;
    private Runnable collectGarbage;
    private CorrelationComputationManager.ProgressListener progressListener;

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install(RecordingDialogs.class, StubWindowManager.class);
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    @Before
    public void keepTheHeapHooks() {
        availableHeap = CorrelationMemoryEstimate.availableHeap;
        maximumHeap = CorrelationMemoryEstimate.maximumHeap;
        collectGarbage = CorrelationMemoryEstimate.collectGarbage;
        CorrelationMemoryEstimate.collectGarbage = () -> {
        };
        CorrelationMemoryEstimate.maximumHeap = () -> 4096 * MB;
        RecordingDialogs.MESSAGES.clear();
        CorrelationPairsFixture.controller.registerListener(listener);
    }

    @After
    public void putThemBack() {
        CorrelationPairsFixture.controller.removeListener(listener);
        if (progressListener != null) {
            CorrelationPairsFixture.controller.getCorrelationManager().removeProgressListener(progressListener);
        }
        CorrelationMemoryEstimate.availableHeap = availableHeap;
        CorrelationMemoryEstimate.maximumHeap = maximumHeap;
        CorrelationMemoryEstimate.collectGarbage = collectGarbage;
        structures().getActiveStructures().removeAll(made);
        for (Structure each : made) {
            CorrelationPairsFixture.controller.getCorrelationStickBooleanStructMap().remove(each);
            CorrelationPairsFixture.forget(each);
        }
    }

    private static StructureController structures() {
        return Lookup.getDefault().lookup(StructureController.class);
    }

    /** A helix of five alanines in chain A, with its normal modes, made active. */
    private Structure activeHelix() throws Exception {
        return activeHelix(5);
    }

    /** A helix of the given number of alanines in chain A, with its normal modes, made active. */
    private Structure activeHelix(int residues) throws Exception {
        Structure structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(residues),
                Collections.<Integer>emptySet());
        made.add(structure);
        CorrelationPairsFixture.modes(structure);
        structures().getActiveStructures().add(structure);
        return structure;
    }

    /** A click on a Correlations button that reads off: the sticks' flow switched on, on the event thread. */
    private static void click(Structure structure) throws Exception {
        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(CorrelationPairsFixture.controller)
                .apply(Collections.singleton(structure), true, () -> {
                }));
    }

    /** A click on a Correlations button that reads off with both structures selected. */
    private static void click(Structure first, Structure second) throws Exception {
        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(CorrelationPairsFixture.controller)
                .apply(new HashSet<>(Arrays.asList(first, second)), true, () -> {
                }));
    }

    private static Object call(String name, Structure structure) throws Exception {
        Method m = NMAController.class.getDeclaredMethod(name, Structure.class);
        m.setAccessible(true);
        return m.invoke(CorrelationPairsFixture.controller, structure);
    }

    /**
     * A structure's sticks as the renderer, the buttons and the automatic recomputation on new normal modes read them:
     * the toggle, the buttons' rule, the shown correlations (by identity), the cache for its chains, the chains shown,
     * a computation in progress, the chart results.
     */
    private static List<Object> sticksOf(Structure structure) throws Exception {
        NMAController c = CorrelationPairsFixture.controller;
        return Arrays.asList(c.isCorrelationToggleOn(structure),
                c.shouldCorrelationToggleShowOn(Collections.singleton(structure)),
                System.identityHashCode(c.getActiveCorrelationChartResult(structure)),
                System.identityHashCode(c.getCorrMapByStruct(structure)),
                c.getCorrMapByStruct(structure) == null ? 0 : c.getCorrMapByStruct(structure).size(),
                c.hasCorrelationCacheForChains(structure, CorrelationPairsFixture.CHAINS),
                call("getDisplayedCorrelationChains", structure),
                call("isCorrelationComputationInProgress", structure),
                new HashSet<>(CorrelationPairsFixture.chartResults(structure)));
    }

    private List<String> changesOf(Structure structure, int from) {
        List<String> l = new ArrayList<>();
        for (String c : listener.changes.subList(from, listener.changes.size())) {
            if (c.startsWith(structure.getName() + " ")) {
                l.add(c);
            }
        }
        return l;
    }

    private static boolean toggleOn(Structure structure) {
        return CorrelationPairsFixture.controller.isCorrelationToggleOn(structure);
    }

    private static boolean buttonsOn(Structure structure) {
        return CorrelationPairsFixture.controller.shouldCorrelationToggleShowOn(Collections.singleton(structure));
    }

    /** Lets the event thread run what was posted to it, twice over. */
    private static void flushEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static boolean waitUntil(BooleanSupplier condition) throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end) {
            flushEventThread();
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }

    /**
     * Everything a finished computation leaves for the structure's sticks: the chart result published and active, the
     * correlations in the map, the cache for its chains, the buttons on and the computation's lock released.
     */
    private static boolean sticksDrawn(Structure structure) throws Exception {
        NMAController c = CorrelationPairsFixture.controller;
        return !CorrelationPairsFixture.chartResults(structure).isEmpty()
                && c.getActiveCorrelationChartResult(structure) != null
                && c.getCorrMapByStruct(structure) != null
                && c.hasCorrelationCacheForChains(structure, CorrelationPairsFixture.CHAINS)
                && buttonsOn(structure)
                && !Boolean.TRUE.equals(call("isCorrelationComputationInProgress", structure));
    }

    private static boolean settled(Structure structure) {
        try {
            return sticksDrawn(structure);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** A request the memory check refuses: one dialog, then the toggle off as the buttons read, heard on the event thread. */
    @Test
    public void aRefusedRequestLeavesTheSticksOff() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 0L;

        click(structure);

        assertTrue(RecordingDialogs.MESSAGES.toString(), waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        assertTrue("the toggle stayed on after the refusal", waitUntil(() -> !toggleOn(structure)));
        assertFalse(buttonsOn(structure));
        assertTrue(CorrelationPairsFixture.chartResults(structure).isEmpty());
        String off = structure.getName() + " off on the event thread";
        assertTrue(listener.changes.toString(), waitUntil(() -> listener.changes.contains(off)));
        assertTrue(listener.changes.toString(), listener.changes.stream().allMatch(c -> c.endsWith(" on the event thread")));
        assertEquals(RecordingDialogs.MESSAGES.toString(), 1, RecordingDialogs.MESSAGES.size());
    }

    /** The next click asks for the computation again: refused again, with one more dialog, and the sticks off again. */
    @Test
    public void theNextRequestIsRefusedAgainWithOneDialog() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 0L;
        click(structure);
        assertTrue(waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1 && !toggleOn(structure)));
        // a user's next click comes later than the 300 ms in which the computation manager turns a request away
        Thread.sleep(400);

        click(structure);

        assertTrue(RecordingDialogs.MESSAGES.toString(), waitUntil(() -> RecordingDialogs.MESSAGES.size() == 2));
        assertTrue("the toggle stayed on after the second refusal", waitUntil(() -> !toggleOn(structure)));
        assertFalse(buttonsOn(structure));
        Thread.sleep(200);
        flushEventThread();
        assertEquals(RecordingDialogs.MESSAGES.toString(), 2, RecordingDialogs.MESSAGES.size());
    }

    /**
     * A second click within the 300 ms the computation manager turns a request away in: nothing is computed and no
     * second dialog shows, and the toggle the click set goes off.
     */
    @Test
    public void aClickTurnedAwayLeavesTheSticksOff() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 0L;

        click(structure);
        click(structure);

        assertTrue(RecordingDialogs.MESSAGES.toString(), waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        assertTrue("the toggle stayed on after the click turned away", waitUntil(() -> !toggleOn(structure)));
        assertFalse(buttonsOn(structure));
        Thread.sleep(200);
        flushEventThread();
        assertFalse(toggleOn(structure));
        assertEquals(RecordingDialogs.MESSAGES.toString(), 1, RecordingDialogs.MESSAGES.size());
    }

    /** A press of a Correlation sticks control over these structures, as the three controls press: by the one rule. */
    private static void press(Set<Structure> structures) throws Exception {
        NMAController c = CorrelationPairsFixture.controller;
        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(c).apply(structures, c.correlationSticksPressTurnsOn(structures), () -> {
        }));
    }

    /**
     * K10: the controls over A and B read pressed exactly when both show their sticks, a computation in flight counting
     * as not shown, and a press does the opposite of the reading. A shown, B without correlations: not pressed; B
     * computed with its sticks off: not pressed, a press shows B's: pressed; a press then switches both off; a third
     * structure in flight: not pressed, pressed at its end; a fourth cancelled in flight: not pressed.
     */
    @Test
    public void theControlsReadPressedOnlyWhenEveryStructureShowsItsSticks() throws Exception {
        NMAController c = CorrelationPairsFixture.controller;
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;
        Structure a = activeHelix(5);
        click(a);
        assertTrue("A's sticks", waitUntil(() -> settled(a)));
        Structure b = activeHelix(6);
        Set<Structure> ab = new HashSet<>(Arrays.asList(a, b));
        flushEventThread();
        assertFalse("A shown, B without correlations: not pressed", c.shouldCorrelationToggleShowOn(ab));
        click(b);
        assertTrue("B's sticks", waitUntil(() -> settled(b)));
        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(c).apply(Collections.singleton(b), false, () -> {
        }));
        assertTrue(waitUntil(() -> !toggleOn(b)));
        flushEventThread();
        assertFalse("A shown, B computed with its sticks off: not pressed", c.shouldCorrelationToggleShowOn(ab));
        press(ab);
        assertTrue("a press shows B's: pressed", waitUntil(() -> toggleOn(b) && c.shouldCorrelationToggleShowOn(ab)));
        press(ab);
        assertTrue("a press with both shown switches both off", waitUntil(() -> !toggleOn(a) && !toggleOn(b)));
        assertFalse(c.shouldCorrelationToggleShowOn(ab));
        press(ab);
        assertTrue(waitUntil(() -> c.shouldCorrelationToggleShowOn(ab)));
        for (boolean cancel : new boolean[]{false, true}) {
            Structure d = activeHelix(cancel ? 8 : 7);
            Set<Structure> ad = new HashSet<>(Arrays.asList(a, d));
            CountDownLatch started = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            if (progressListener != null) {
                c.getCorrelationManager().removeProgressListener(progressListener);
            }
            progressListener = (s, percentage, message) -> {
                if (s == d && started.getCount() > 0) {
                    started.countDown();
                    try {
                        release.await(30, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
            };
            c.getCorrelationManager().addProgressListener(progressListener);
            press(ad);
            assertTrue("the computation did not start", started.await(30, TimeUnit.SECONDS));
            flushEventThread();
            assertFalse("a structure in flight: not pressed", c.shouldCorrelationToggleShowOn(ad));
            if (cancel) {
                c.cancelCorrelationComputationForStructure(d);
            }
            release.countDown();
            if (cancel) {
                assertTrue("cancelled: its toggle goes off", waitUntil(() -> !c.isCorrelationComputationActive(d) && !toggleOn(d)));
                flushEventThread();
                assertFalse("cancelled: not pressed", c.shouldCorrelationToggleShowOn(ad));
            } else {
                assertTrue("pressed at its end", waitUntil(() -> settled(d) && c.shouldCorrelationToggleShowOn(ad)));
            }
        }
    }

    /**
     * A computation that ends on its own thread after the request has returned, out of memory: the toggle stays on
     * while it runs, then goes off once it has ended.
     */
    @Test
    public void aComputationEndingAfterTheRequestReturnedLeavesTheSticksOff() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        progressListener = (s, percentage, message) -> {
            if (s == structure && started.getCount() > 0) {
                started.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                throw new OutOfMemoryError("the computation ran out of memory (a test's)");
            }
        };
        CorrelationPairsFixture.controller.getCorrelationManager().addProgressListener(progressListener);

        click(structure);
        assertTrue("the computation did not start", started.await(30, TimeUnit.SECONDS));
        flushEventThread();
        assertTrue("the toggle was not on while the computation ran", toggleOn(structure));
        assertTrue(CorrelationPairsFixture.controller.isCorrelationComputationActive(structure));

        release.countDown();

        assertTrue("the toggle stayed on after the computation ended", waitUntil(() -> !toggleOn(structure)));
        assertFalse(buttonsOn(structure));
        assertTrue(CorrelationPairsFixture.chartResults(structure).isEmpty());
        assertTrue(listener.changes.toString(), listener.changes.stream().allMatch(c -> c.endsWith(" on the event thread")));
        assertTrue(RecordingDialogs.MESSAGES.toString(), RecordingDialogs.MESSAGES.isEmpty());
    }

    /**
     * A request skipped before it computes (chains with no normal modes), from a caller other than the buttons, as the
     * automatic recomputation asks: the toggle a click had set goes off.
     */
    @Test
    public void aSkippedRequestLeavesTheSticksOff() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;
        SwingUtilities.invokeAndWait(() -> CorrelationPairsFixture.controller.setCorrelationToggleState(structure, true));

        SwingUtilities.invokeAndWait(() -> CorrelationPairsFixture.controller.computeCorrelationsForChains(
                Collections.singletonMap(structure, Collections.singletonList("B")), () -> {
        }));

        assertTrue("the toggle stayed on after the skipped request", waitUntil(() -> !toggleOn(structure)));
        assertFalse(buttonsOn(structure));
    }

    /**
     * Structure A's correlations computed and its sticks drawn; then a request for B that the memory check refuses. B's
     * toggle goes off; A's toggle, correlations, sticks and everything the automatic recomputation reads stay as they
     * were; no other toggle changes; the listeners hear of B only; the button over both reads off (K10: B shows nothing).
     */
    @Test
    public void aRefusalForBLeavesTheSticksOfADrawn() throws Exception {
        Structure a = activeHelix(5);
        Structure b = activeHelix(10);
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;
        click(a);
        assertTrue("A's correlations were not published", waitUntil(() -> settled(a)));
        flushEventThread();
        List<Object> aBefore = sticksOf(a);
        assertEquals(Boolean.TRUE, aBefore.get(0));
        assertNotNull(CorrelationPairsFixture.controller.getActiveCorrelationChartResult(a));
        Map<Structure, Boolean> togglesBefore = new HashMap<>(CorrelationPairsFixture.controller.getCorrelationStickBooleanStructMap());
        int mark = listener.changes.size();
        CorrelationMemoryEstimate.availableHeap = () -> 0L;

        click(b);

        assertTrue(RecordingDialogs.MESSAGES.toString(), waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        assertTrue("B's toggle stayed on after the refusal", waitUntil(() -> !toggleOn(b) && !buttonsOn(b)));
        // a settling time for what must NOT change below; nothing positive is read on the strength of it
        Thread.sleep(200);
        flushEventThread();
        assertTrue(RecordingDialogs.MESSAGES.get(0), RecordingDialogs.MESSAGES.get(0).contains(b.getName()));
        assertFalse(RecordingDialogs.MESSAGES.get(0), RecordingDialogs.MESSAGES.get(0).contains(a.getName() + " "));
        assertFalse(buttonsOn(b));
        assertEquals("A's sticks changed", aBefore, sticksOf(a));
        assertSame(togglesBefore.get(a), CorrelationPairsFixture.controller.getCorrelationStickBooleanStructMap().get(a));
        Map<Structure, Boolean> togglesAfter = new HashMap<>(CorrelationPairsFixture.controller.getCorrelationStickBooleanStructMap());
        togglesBefore.remove(b);
        togglesAfter.remove(b);
        assertEquals("a toggle other than B's changed", togglesBefore, togglesAfter);
        assertEquals(listener.changes.toString(), Collections.emptyList(), changesOf(a, mark));
        // K10 (apply 159): B shows nothing, so the button over both reads off
        assertFalse(CorrelationPairsFixture.controller.shouldCorrelationToggleShowOn(new HashSet<>(Arrays.asList(a, b))));
    }

    /**
     * One request for A and B: A computed, B refused by the memory check (A's 25 pairs fit the heap, B's 100 do not).
     * B's toggle goes off; A ends with its toggle on and its correlations shown, as a request for A alone leaves it;
     * the listeners never hear A switched off; the button over both reads off (K10: B shows nothing).
     */
    @Test
    public void oneRequestComputingAAndRefusingBLeavesASticksDrawn() throws Exception {
        Structure a = activeHelix(5);
        Structure b = activeHelix(10);
        CorrelationMemoryEstimate.availableHeap = () -> CorrelationMemoryEstimate.requiredBytes(25);
        int mark = listener.changes.size();

        click(a, b);

        assertTrue(RecordingDialogs.MESSAGES.toString(), waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        assertTrue("B's toggle stayed on after the refusal", waitUntil(() -> !toggleOn(b) && !buttonsOn(b)));
        assertTrue("A's correlations were not published", waitUntil(() -> settled(a)));
        flushEventThread();
        String message = RecordingDialogs.MESSAGES.get(0);
        assertTrue(message, message.contains(b.getName() + " (100 pairs of residues)"));
        assertFalse(message, message.contains(a.getName() + " "));
        assertFalse(buttonsOn(b));
        List<Object> aAfter = sticksOf(a);
        assertEquals(Boolean.TRUE, aAfter.get(0));
        assertEquals(Boolean.TRUE, aAfter.get(1));
        assertNotNull(CorrelationPairsFixture.controller.getActiveCorrelationChartResult(a));
        assertEquals(5, aAfter.get(4));
        assertEquals(Boolean.TRUE, aAfter.get(5));
        assertEquals(CorrelationPairsFixture.CHAINS, aAfter.get(6));
        assertEquals(Boolean.FALSE, aAfter.get(7));
        assertFalse(listener.changes.toString(), changesOf(a, mark).contains(a.getName() + " off on the event thread"));
        assertTrue(listener.changes.toString(), changesOf(b, mark).contains(b.getName() + " off on the event thread"));
        // K10 (apply 159): B shows nothing, so the button over both reads off
        assertFalse(CorrelationPairsFixture.controller.shouldCorrelationToggleShowOn(new HashSet<>(Arrays.asList(a, b))));
    }

    /** A request that computes keeps its sticks on, with the correlations to draw, and shows no dialog. */
    @Test
    public void aRequestThatComputesKeepsTheSticksOn() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;

        click(structure);

        assertTrue("the correlations were not published", waitUntil(() -> settled(structure)));
        flushEventThread();
        assertTrue(toggleOn(structure));
        assertTrue(buttonsOn(structure));
        Set<?> results = CorrelationPairsFixture.chartResults(structure);
        assertEquals(1, results.size());
        assertTrue(RecordingDialogs.MESSAGES.toString(), RecordingDialogs.MESSAGES.isEmpty());
    }
}
