package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.AsyncStateHandler;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.IDataType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * (apply 230, card R240) A block that holds one of the controller's shared maps' own lock must not call out while it
 * holds it: no event to the windows, no chart repaint, no callback of another component, no lock taken by code the
 * block does not control. Apply 230's reading by eye found five blocks that did; these tests hold them to it.
 * <p>
 * (a) Removing the active combination: the combination event reaches its listeners, and the NMA chart is repainted,
 * after activeCombinationStructMap's lock is released (the clearing of the CNMV column selection runs there too).
 * <p>
 * (e) The state handler the selection setters signal: completing its future runs, on the completing thread, every
 * callback a window registered with waitForState().thenRun (Swing work, the controller's setters and their map locks);
 * they run after the handler's own lock is released, so that lock is only ever held for a field write.
 * <p>
 * (b, c, d) Setting the chain-component indices, setting and removing a structure's mode-list indices: each signals the
 * state handler; a callback registered on its future while the change runs (as a window registers one on the screen's
 * thread while a worker sets) runs after the map's lock is released.
 * <p>
 * (f) The chain-component pair on two threads, with a time limit: one thread holds the chain list's lock and then reads
 * the selection, which takes the indices' lock inside it (getActiveChainCompSelectionByStruct's order); the other sets
 * the indices, and a callback registered meanwhile sets the chain list (the chain list's value-changed callback does
 * so), which takes the chain list's lock. While the indices' setter ran its callbacks inside its own lock, the two
 * threads waited for each other: the test fails on its time limit. Fresh maps of the kind the controller holds
 * (synchronized maps since apply 232, whose own get and put take the lock the setters' blocks take) and a handler of the
 * test's own stand in the controller's fields for that test, so threads that cannot end hold none of the controller's
 * own locks.
 * <p>
 * (g) The handler keeps one current future for the whole application. With the stable state signalled after the map's
 * lock, another change can begin between a setter's change and its stable state (apply 230's review, T2-1): each
 * setter must then end its own change, so the waiters registered during it run and the other change's waiters wait for
 * that change's own end. The test runs the other change in between on the same thread, from the setter's second request
 * for the state handler (the one for its stable state), through a hook of the class's controller.
 * <p>
 * The class builds its own controller, as EmptiedListOption2Test does, with a render manager that draws nothing
 * ({@link NoRenderManager}); each test takes off the listeners, datasets and structures it put in.
 */
public class NoCallUnderAMapLockTest {

    private static final int MODE_COUNT = 12;

    private static NMAController controller;
    private static int nextStructureId = 23_000;

    private final List<Structure> made = new ArrayList<>();

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class, TunnelController.class, WorkspaceControllerImpl.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-no-call-under-a-map-lock").toString());
        controller = new NMAController() {
            @Override
            public AsyncStateHandler getAsyncStateHandler() {
                // test g's hook: runs once, at the armed thread's second request (a setter's stable state)
                Runnable hook = onSecondHandlerRequest;
                if (hook != null && ++handlerRequests.get()[0] == 2) {
                    onSecondHandlerRequest = null;
                    hook.run();
                }
                return super.getAsyncStateHandler();
            }
        };
        NoRenderManager.installOn(controller);
    }

    private static volatile Runnable onSecondHandlerRequest;
    private static final ThreadLocal<int[]> handlerRequests = ThreadLocal.withInitial(() -> new int[1]);

    @After
    public void forgetTheStructures() throws ReflectiveOperationException {
        Field modes = NMAController.class.getDeclaredField("nmasMapByStruct"); // static: every controller's
        modes.setAccessible(true);
        Map<?, ?> modeLists = (Map<?, ?>) modes.get(null);
        Map<?, ?> chainLists = (Map<?, ?>) field("activeChainCompSelListByStruct");
        Map<?, ?> chainIndices = (Map<?, ?>) field("activeSelectedChainCompSelListIndicesByStruct");
        for (Structure s : made) {
            controller.getActiveCombinationStructMap().remove(s);
            controller.getGuiSateMapByStruct().remove(s);
            modeLists.remove(s);
            controller.getTestListSelIndexMapByStructObject().remove(s);
            chainLists.remove(s);
            chainIndices.remove(s);
        }
        made.clear();
    }

    private static Object field(String name) throws ReflectiveOperationException {
        Field f = NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(controller);
    }

    private Structure structure() throws Exception {
        Structure s = new Structure();
        s.setId(nextStructureId++);
        made.add(s);
        NMAs nmas = new NMAs(1, new NMAResult(1, s), null);
        List<NMA> modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(s, modes);
        controller.getGuiSateMapByStruct().put(s, new GUIState());
        return s;
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> datasets() throws ReflectiveOperationException {
        Field datasets = Class.forName("cz.caver.visualization.controllers.AbstractVisController")
                .getDeclaredField("datasets");
        datasets.setAccessible(true);
        return (Map<Object, Object>) datasets.get(controller);
    }

    /** Records, for each call it hears, whether the calling thread held the watched lock. */
    private static final class Heard {

        private final Object watched;
        int calls;
        int underTheLock;

        Heard(Object watched) {
            this.watched = watched;
        }

        void heard() {
            calls++;
            if (Thread.holdsLock(watched)) {
                underTheLock++;
            }
        }
    }

    @Test
    public void a_removingTheActiveCombinationSendsItsEventAndRepaintsAfterTheLock() throws Exception {
        Structure s = structure();
        Object map = controller.getActiveCombinationStructMap();
        LinkedHashSet<NMA> members = new LinkedHashSet<>(controller.getNmaListByStruct(s).subList(2, 7));
        controller.setActiveCombinationByStruct(s,
                new NMACombination(controller.generateNMACombinationId(), s, members, Color.CYAN), false, false);

        Heard events = new Heard(map);
        Heard repaints = new Heard(map);
        NMACombinationListener listener = new NMACombinationListener() {
            @Override
            public void activeNMACombinationsChanged(NMACombinationEvent e) {
                if (s.equals(e.getStructure())) {
                    events.heard();
                }
            }

            @Override
            public void activeNMACombinationSetsChanged() {
            }

            @Override
            public IDataType getDataType() {
                return null;
            }

            @Override
            public void onDatasetReplaced(IDataType visType,
                    cz.caver.visualization.dataset.IDataset<? extends cz.caver.visualization.dataitem.interfaces.IDataItem_OLD> dataset) {
            }
        };
        NMADataset chart = new NMADataset() {
            @Override
            public void repaintJFreeChart() {
                repaints.heard();
            }
        };
        Map<Object, Object> datasets = datasets();
        Object shown = datasets.put(NMADataType.NMA, chart);
        controller.registerListener(listener);
        try {
            controller.removeActiveCombination(s, true);
        } catch (NullPointerException e) {
            // the colour refresh at the end has no colour controller here; the event and the repaint came before it
            assertTrue("the removal ended before its event: " + e, events.calls > 0);
        } finally {
            controller.removeListener(listener);
            if (shown == null) {
                datasets.remove(NMADataType.NMA);
            } else {
                datasets.put(NMADataType.NMA, shown);
            }
        }

        assertTrue("the combination was removed", controller.getActiveCombinationByStruct(s) == null);
        assertEquals("the removal sent one combination event", 1, events.calls);
        assertTrue("the removal repainted the NMA chart", repaints.calls > 0);
        assertEquals("events sent under the active combination map's lock", 0, events.underTheLock);
        assertEquals("NMA chart repaints asked under the active combination map's lock", 0, repaints.underTheLock);
    }

    private static Object lockOf(AsyncStateHandler handler) throws ReflectiveOperationException {
        Field lock = AsyncStateHandler.class.getDeclaredField("lock");
        lock.setAccessible(true);
        return lock.get(handler);
    }

    @Test
    public void e_theStateHandlerRunsAWaitersCallbackWithoutItsOwnLock() throws Exception {
        AsyncStateHandler handler = new AsyncStateHandler();
        Heard callbacks = new Heard(lockOf(handler));
        handler.signalStateChange();
        handler.waitForState().thenRun(callbacks::heard); // a window waiting while the state changes
        handler.signalStateStable();

        assertEquals("the waiter's callback ran once", 1, callbacks.calls);
        assertEquals("callbacks run under the state handler's own lock", 0, callbacks.underTheLock);
    }

    /** A state handler that registers a waiter's callback each time a change begins, as a window does meanwhile. */
    private static final class WaiterDuringTheChange extends AsyncStateHandler {

        private final Runnable callback;

        WaiterDuringTheChange(Runnable callback) {
            this.callback = callback;
        }

        @Override
        public void signalStateChange() {
            super.signalStateChange();
            waitForState().thenRun(callback);
        }
    }

    private static void withAWaiter(Runnable callback, Runnable change) {
        AsyncStateHandler own = controller.getAsyncStateHandler();
        controller.setAsyncStateHandler(new WaiterDuringTheChange(callback));
        try {
            change.run();
        } finally {
            controller.setAsyncStateHandler(own);
        }
    }

    @Test
    public void b_settingTheChainComponentIndicesRunsAWaitersCallbackAfterTheMapLock() throws Exception {
        Structure s = structure();
        Heard callbacks = new Heard(field("activeSelectedChainCompSelListIndicesByStruct"));
        withAWaiter(callbacks::heard, () -> controller.setActiveSelectedChainCompSelListIndicesByStruct(
                s, new HashSet<>(Arrays.asList(0, 2)), true));

        assertEquals("the indices were set", new HashSet<>(Arrays.asList(0, 2)),
                controller.getActiveSelectedChainCompSelListIndicesByStruct(s));
        assertEquals("the waiter's callback ran once", 1, callbacks.calls);
        assertEquals("callbacks run under the chain-component indices map's lock", 0, callbacks.underTheLock);
    }

    @Test
    public void c_settingTheModeListIndicesRunsAWaitersCallbackAfterTheMapLock() throws Exception {
        Structure s = structure();
        Heard callbacks = new Heard(controller.getTestListSelIndexMapByStructObject());
        withAWaiter(callbacks::heard,
                () -> controller.setTestListSelIndexMapByStruct(s, new HashSet<>(Arrays.asList(1, 3))));

        assertEquals("the indices were set", new HashSet<>(Arrays.asList(1, 3)),
                controller.getTestListSelIndexSetByStruct(s));
        assertEquals("the waiter's callback ran once", 1, callbacks.calls);
        assertEquals("callbacks run under the mode-list indices map's lock", 0, callbacks.underTheLock);
    }

    @Test
    public void d_removingTheModeListIndicesRunsAWaitersCallbackAfterTheMapLock() throws Exception {
        Structure s = structure();
        controller.setTestListSelIndexMapByStruct(s, new HashSet<>(Arrays.asList(1, 3)));
        Heard callbacks = new Heard(controller.getTestListSelIndexMapByStructObject());
        withAWaiter(callbacks::heard, () -> controller.removeStructInTestListSelIndexMapByStruct(s));

        assertTrue("the indices were removed", controller.getTestListSelIndexSetByStruct(s) == null);
        assertEquals("the waiter's callback ran once", 1, callbacks.calls);
        assertEquals("callbacks run under the mode-list indices map's lock", 0, callbacks.underTheLock);
    }

    private static final long TIME_LIMIT_MS = 10_000;

    private static void awaitBriefly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    public void f_theChainComponentPairIsTakenInOneOrderOnTwoThreads() throws Exception {
        Structure s = structure();
        Field listField = NMAController.class.getDeclaredField("activeChainCompSelListByStruct");
        Field indicesField = NMAController.class.getDeclaredField("activeSelectedChainCompSelListIndicesByStruct");
        listField.setAccessible(true);
        indicesField.setAccessible(true);
        Object ownList = listField.get(controller);
        Object ownIndices = indicesField.get(controller);
        AsyncStateHandler ownHandler = controller.getAsyncStateHandler();
        Map<Structure, List<String>> list = Collections.synchronizedMap(new HashMap<>());
        Map<Structure, Set<Integer>> indices = Collections.synchronizedMap(new HashMap<>());
        CountDownLatch listHeld = new CountDownLatch(1);
        CountDownLatch inTheCallback = new CountDownLatch(1);
        Thread listThenIndices = new Thread(() -> {
            synchronized (list) {
                listHeld.countDown();
                awaitBriefly(inTheCallback);
                controller.getActiveChainCompSelectionByStruct(s); // takes the indices' lock inside the chain list's
            }
        }, "chain list, then indices");
        Thread indicesThenList = new Thread(() -> controller.setActiveSelectedChainCompSelListIndicesByStruct(
                s, new HashSet<>(Arrays.asList(0)), true), "indices, then chain list");
        listThenIndices.setDaemon(true);
        indicesThenList.setDaemon(true);
        boolean ended;
        listField.set(controller, list);
        indicesField.set(controller, indices);
        try {
            controller.setAsyncStateHandler(new WaiterDuringTheChange(() -> {
                // the chain list's value-changed callback: it sets the chain list
                inTheCallback.countDown();
                awaitBriefly(listHeld);
                controller.setActiveChainComplSelListByStruct(s, Arrays.asList("A", "B"));
            }));
            listThenIndices.start();
            indicesThenList.start();
            listThenIndices.join(TIME_LIMIT_MS);
            indicesThenList.join(TIME_LIMIT_MS);
            ended = !listThenIndices.isAlive() && !indicesThenList.isAlive();
        } finally {
            listField.set(controller, ownList);
            indicesField.set(controller, ownIndices);
            controller.setAsyncStateHandler(ownHandler);
        }

        assertTrue("the two orders of the chain-component pair waited for each other past the time limit ("
                + TIME_LIMIT_MS + " ms)", ended);
        assertEquals("the callback set the chain list", Arrays.asList("A", "B"), list.get(s));
        assertEquals("the indices were set", new HashSet<>(Arrays.asList(0)), indices.get(s));
    }

    /**
     * Runs the first setter; between its change and its stable state (at its second request for the state handler) a
     * waiter registers on the current future, as a window does, and the second setter runs whole. Answers how many
     * times the waiter ran.
     */
    private static int waitersOfTheFirstChangeReleased(Runnable first, Runnable between) {
        int[] ran = {0};
        handlerRequests.get()[0] = 0;
        onSecondHandlerRequest = () -> {
            controller.getAsyncStateHandler().waitForState().thenRun(() -> ran[0]++);
            between.run();
        };
        try {
            first.run();
        } finally {
            onSecondHandlerRequest = null;
        }
        return ran[0];
    }

    private static Set<Integer> indices(Integer... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    @Test
    public void g_aChangeBetweenAnotherChangeAndItsStableStateLeavesNoWaiterBehind() throws Exception {
        Structure s1 = structure();
        Structure s2 = structure();
        Structure s3 = structure();
        Structure s4 = structure();

        assertEquals("waiters of a mode-list change that another came between, released", 1,
                waitersOfTheFirstChangeReleased(
                        () -> controller.setTestListSelIndexMapByStruct(s1, indices(1)),
                        () -> controller.setTestListSelIndexMapByStruct(s2, indices(2))));
        assertEquals("waiters of a mode-list removal that another change came between, released", 1,
                waitersOfTheFirstChangeReleased(
                        () -> controller.removeStructInTestListSelIndexMapByStruct(s1),
                        () -> controller.setTestListSelIndexMapByStruct(s2, indices(3))));
        assertEquals("waiters of a chain-component change that another came between, released", 1,
                waitersOfTheFirstChangeReleased(
                        () -> controller.setActiveSelectedChainCompSelListIndicesByStruct(s3, indices(0), true),
                        () -> controller.setActiveSelectedChainCompSelListIndicesByStruct(s4, indices(1), true)));
        assertTrue("the hook ran each time", onSecondHandlerRequest == null);
    }
}
