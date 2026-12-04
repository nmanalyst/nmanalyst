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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
        controller = new NMAController();
        NoRenderManager.installOn(controller);
    }

    @After
    public void forgetTheStructures() throws ReflectiveOperationException {
        Field modes = NMAController.class.getDeclaredField("nmasMapByStruct"); // static: every controller's
        modes.setAccessible(true);
        Map<?, ?> modeLists = (Map<?, ?>) modes.get(null);
        for (Structure s : made) {
            controller.getActiveCombinationStructMap().remove(s);
            controller.getGuiSateMapByStruct().remove(s);
            modeLists.remove(s);
        }
        made.clear();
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
}
