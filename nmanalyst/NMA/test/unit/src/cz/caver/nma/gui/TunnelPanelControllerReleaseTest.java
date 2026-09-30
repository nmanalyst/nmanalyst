package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorListener;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.tunnelgraph.tunnels.GraphTunnelListener;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import cz.visitlab.gui.controls.AbstractDataPanel;
import cz.visitlab.gui.controls.actions.ActionButton;
import cz.visitlab.gui.controls.actions.ColorActionButton;
import cz.visitlab.gui.molecule.tunnel.TunnelPanel;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * A TunnelPanel registers itself with the TunnelController (as a tunnel listener) and with the TunnelGraphController
 * (as a graph listener) in its constructor, and nothing released either registration, so both controllers kept every
 * panel of every earlier workspace, and through each panel its tunnel and its structure, for the whole session (about
 * 25 to 30 MB per workspace load). Round BZ apply 11 released the panel's color swatch when its tunnel or its tunnel
 * result is removed; the two registrations are now released on the same events.
 * <p>
 * The TunnelController notifies its listeners by index, so a panel that unregisters itself while it is notified must
 * not make the controller skip the next listener: a listener registered after the panels still receives the event
 * once.
 * <p>
 * Real classes: TunnelController and TunnelGraphController (their constructors need the platform, so they are built
 * without them and only their listener lists are set), TunnelPanel (built without its constructor, with the fields its
 * handlers read), ColorActionButton through the real AbstractDataPanel.registerColorActionButton.
 */
public class TunnelPanelControllerReleaseTest {

    /** A color controller that exposes its (protected) listener list. */
    private static final class Colors extends ColorController {

        boolean listens(ColorListener l) {
            return colorListeners.contains(l);
        }
    }

    /** Builds a real color swatch the way TunnelPanel does. */
    private static final class SwatchOwner extends AbstractDataPanel<Tunnel> {

        SwatchOwner(Tunnel tunnel, ColorController controller) {
            super(tunnel, null, 20, true);
            registerColorActionButton("Set color for " + tunnel, "Color", ControlsLocation.RIGHT_CONTROLLS_START,
                    controller, () -> Color.GRAY, c -> {
                    });
        }

        @Override
        protected void onPanelClosed() {
        }

        @Override
        protected String getTitle() {
            return "t";
        }

        @Override
        protected String getToolTip() {
            return "t";
        }
    }

    /** Counts the removal events it receives; registered after the panels. */
    private static final class Recorder implements TunnelListener {

        int resultsRemoved = 0;
        int tunnelsRemoved = 0;

        @Override
        public void tunnelResultAdded(TunnelEvent e) {
        }

        @Override
        public void tunnelResultRemoved(TunnelEvent e) {
            resultsRemoved++;
        }

        @Override
        public void tunnelRemoved(TunnelEvent e) {
            tunnelsRemoved++;
        }

        @Override
        public void activeTunnelsChanged(TunnelEvent e) {
        }

        @Override
        public void activeTunnelSetsChanged() {
        }

        @Override
        public void refreshTunnelResultEvent(TunnelEvent e) {
        }
    }

    private static sun.misc.Unsafe unsafe;

    private TunnelController tunnels;
    private TunnelGraphController graphs;
    private Colors colors;
    private final Structure structure = new Structure();

    @Before
    public void controllers() throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        unsafe = (sun.misc.Unsafe) uf.get(null);

        tunnels = (TunnelController) unsafe.allocateInstance(TunnelController.class);
        set(TunnelController.class, tunnels, "tunnelEventListeners", new ArrayList<TunnelListener>());
        graphs = (TunnelGraphController) unsafe.allocateInstance(TunnelGraphController.class);
        set(TunnelGraphController.class, graphs, "listeners", new ArrayList<GraphTunnelListener>());
        colors = new Colors();
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> list(Class<?> owner, Object target, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return (List<T>) f.get(target);
    }

    /** A panel of one tunnel of the result, registered as its constructor does (TunnelPanel.java:110-111). */
    private TunnelPanel panel(int id, TunnelResult result) throws Exception {
        Tunnel tunnel = new Tunnel(id);
        tunnel.setName("tun_cl_" + id + "_1");
        tunnel.setTunnelResult(result);
        SwatchOwner owner = new SwatchOwner(tunnel, colors);
        TunnelPanel p = (TunnelPanel) unsafe.allocateInstance(TunnelPanel.class);
        set(AbstractDataPanel.class, p, "controlledDataItem", tunnel);
        set(AbstractDataPanel.class, p, "buttons", new ArrayList<ActionButton>(owner.getActionButtons()));
        set(TunnelPanel.class, p, "tunnelController", tunnels);
        set(TunnelPanel.class, p, "tunnelGraphController", graphs);
        graphs.addListener(p);
        tunnels.addTunnelEventListener(p);
        return p;
    }

    private ColorActionButton swatchOf(TunnelPanel p) throws Exception {
        List<ActionButton> buttons = list(AbstractDataPanel.class, p, "buttons");
        for (ActionButton b : buttons) {
            if (b instanceof ColorActionButton) {
                return (ColorActionButton) b;
            }
        }
        throw new AssertionError("the panel has no color swatch");
    }

    /** The event a workspace load fires for each result it clears (TunnelController.removeTunnelResult). */
    private void fireResultRemoved(TunnelResult result) throws Exception {
        Method m = TunnelController.class.getDeclaredMethod("fireTunnelResultRemoved",
                Structure.class, TunnelResult.class, Tunnel.class);
        m.setAccessible(true);
        m.invoke(tunnels, structure, result, null);
    }

    /** The event a single tunnel's removal fires (TunnelController.removeTunnel). */
    private void fireTunnelRemoved(TunnelResult result, Tunnel tunnel) throws Exception {
        Method m = TunnelController.class.getDeclaredMethod("fireTunnelRemoved",
                Structure.class, TunnelResult.class, Tunnel.class);
        m.setAccessible(true);
        m.invoke(tunnels, structure, result, tunnel);
    }

    @Test
    public void aRemovedResultsPanelsLeaveBothControllersAndNoOtherListenerMissesTheEvent() throws Exception {
        TunnelResult removed = new TunnelResult();
        TunnelResult kept = new TunnelResult();
        List<TunnelPanel> removedPanels = new ArrayList<>();
        List<TunnelPanel> keptPanels = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            removedPanels.add(panel(i, removed));
            keptPanels.add(panel(10 + i, kept));
        }
        Recorder recorder = new Recorder();
        tunnels.addTunnelEventListener(recorder);

        fireResultRemoved(removed);

        List<TunnelListener> tunnelListeners = list(TunnelController.class, tunnels, "tunnelEventListeners");
        List<GraphTunnelListener> graphListeners = list(TunnelGraphController.class, graphs, "listeners");
        for (TunnelPanel p : removedPanels) {
            assertFalse("the TunnelController must not keep a removed result's panel", tunnelListeners.contains(p));
            assertFalse("the TunnelGraphController must not keep a removed result's panel", graphListeners.contains(p));
            assertFalse("its swatch is released too", colors.listens(swatchOf(p)));
        }
        for (TunnelPanel p : keptPanels) {
            assertTrue("a panel of another result stays registered", tunnelListeners.contains(p));
            assertTrue(graphListeners.contains(p));
            assertTrue(colors.listens(swatchOf(p)));
        }
        assertEquals("a listener after the panels must receive the event once, whatever the panels do", 1,
                recorder.resultsRemoved);
        assertEquals(keptPanels.size() + 1, tunnelListeners.size());
    }

    @Test
    public void aRemovedTunnelsPanelLeavesBothControllersAndNoOtherPanelDoes() throws Exception {
        TunnelResult result = new TunnelResult();
        TunnelPanel first = panel(1, result);
        TunnelPanel second = panel(2, result);
        TunnelPanel third = panel(3, result);
        Recorder recorder = new Recorder();
        tunnels.addTunnelEventListener(recorder);

        Field item = AbstractDataPanel.class.getDeclaredField("controlledDataItem");
        item.setAccessible(true);
        fireTunnelRemoved(result, (Tunnel) item.get(second));

        List<TunnelListener> tunnelListeners = list(TunnelController.class, tunnels, "tunnelEventListeners");
        List<GraphTunnelListener> graphListeners = list(TunnelGraphController.class, graphs, "listeners");
        assertFalse(tunnelListeners.contains(second));
        assertFalse(graphListeners.contains(second));
        assertTrue(tunnelListeners.contains(first) && tunnelListeners.contains(third));
        assertTrue(graphListeners.contains(first) && graphListeners.contains(third));
        assertEquals(1, recorder.tunnelsRemoved);
    }
}
