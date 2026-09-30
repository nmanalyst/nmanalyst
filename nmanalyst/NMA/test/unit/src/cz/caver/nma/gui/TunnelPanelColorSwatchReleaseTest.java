package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorListener;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.visitlab.gui.controls.AbstractDataPanel;
import cz.visitlab.gui.controls.actions.ActionButton;
import cz.visitlab.gui.controls.actions.ColorActionButton;
import cz.visitlab.gui.molecule.tunnel.TunnelPanel;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * A TunnelPanel registers a {@link ColorActionButton} (the color swatch of the tunnel) with the tunnel color
 * controller, and the controller never releases a listener by itself. Before the fix nothing did, so the swatches
 * of every panel of a previous workspace stayed registered for the whole session: each colouring event asked
 * them for the color of a tunnel that no longer existed (TunnelUtils.warnDefaultColor: two WARN lines per swatch,
 * 717 swatches = 1434 lines per event after the second workspace load) and they kept the panel, its tunnel and
 * the structure reachable.
 * <p>
 * The panel already receives {@code tunnelRemoved} and {@code tunnelResultRemoved} from the TunnelController
 * (it registers itself in its constructor); those two events are where the swatch has to be released.
 * <p>
 * Headless, real classes: ColorActionButton, AbstractDataPanel (base class of TunnelPanel), ColorController,
 * TunnelPanel, Tunnel, TunnelResult, TunnelEvent. The TunnelPanel constructor is skipped
 * (Unsafe.allocateInstance) because it needs a RenderManager, a TunnelGraphController and a parent
 * TunnelResultPanel; the handlers under test read only {@code controlledDataItem} and {@code buttons}, which are
 * injected. The swatches themselves are built by the real constructor through the real
 * {@code registerColorActionButton}.
 */
public class TunnelPanelColorSwatchReleaseTest {

    /** A color controller that exposes its (protected) listener list. */
    private static final class Controller extends ColorController {

        boolean listens(ColorListener l) {
            return colorListeners.contains(l);
        }
    }

    /** Builds a real color swatch the way TunnelPanel does (AbstractDataPanel.registerColorActionButton). */
    private static final class SwatchOwner extends AbstractDataPanel<Tunnel> {

        int colorAsked = 0;
        final ColorActionButton swatch;

        SwatchOwner(Tunnel tunnel, ColorController controller) {
            super(tunnel, null, 20, true);
            swatch = registerColorActionButton("Set color for " + tunnel, "Color",
                    ControlsLocation.RIGHT_CONTROLLS_START, controller,
                    () -> {
                        colorAsked++;
                        return Color.GRAY;
                    }, c -> {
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

    /** One tunnel with its swatch and a TunnelPanel that holds it, as after workspace load. */
    private static final class Fixture {

        final Tunnel tunnel;
        final SwatchOwner owner;
        final TunnelPanel panel;

        Fixture(int id, TunnelResult result, Controller controller) throws Exception {
            tunnel = new Tunnel(id);
            tunnel.setName("tun_cl_" + id + "_1");
            tunnel.setTunnelResult(result);
            owner = new SwatchOwner(tunnel, controller);
            panel = allocateTunnelPanel();
            set(panel, "controlledDataItem", tunnel);
            set(panel, "buttons", new ArrayList<ActionButton>(owner.getActionButtons()));
        }
    }

    private static TunnelPanel allocateTunnelPanel() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (TunnelPanel) ((sun.misc.Unsafe) f.get(null)).allocateInstance(TunnelPanel.class);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = AbstractDataPanel.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static TunnelEvent tunnelRemoved(TunnelResult result, Tunnel tunnel) {
        return new TunnelEvent("test", null, result, tunnel, null);
    }

    private static TunnelEvent resultRemoved(TunnelResult result) {
        return new TunnelEvent("test", null, result, null, null);
    }

    @Test
    public void removedTunnelReleasesItsOwnSwatchAndNoOtherSwatch() throws Exception {
        Controller controller = new Controller();
        TunnelResult result = new TunnelResult();
        Fixture a = new Fixture(1, result, controller);
        Fixture b = new Fixture(2, result, controller);
        assertTrue(controller.listens(a.owner.swatch));
        assertTrue(controller.listens(b.owner.swatch));

        // TunnelController delivers the event to every registered TunnelPanel
        TunnelEvent e = tunnelRemoved(result, a.tunnel);
        a.panel.tunnelRemoved(e);
        b.panel.tunnelRemoved(e);

        assertFalse("the swatch of the removed tunnel must be unregistered", controller.listens(a.owner.swatch));
        assertTrue("the swatch of another tunnel must stay registered", controller.listens(b.owner.swatch));
    }

    @Test
    public void removedTunnelResultReleasesTheSwatchesOfThatResultOnly() throws Exception {
        Controller controller = new Controller();
        TunnelResult removedResult = new TunnelResult();
        TunnelResult keptResult = new TunnelResult();
        Fixture a1 = new Fixture(1, removedResult, controller);
        Fixture a2 = new Fixture(2, removedResult, controller);
        Fixture b1 = new Fixture(3, keptResult, controller);

        TunnelEvent e = resultRemoved(removedResult);
        a1.panel.tunnelResultRemoved(e);
        a2.panel.tunnelResultRemoved(e);
        b1.panel.tunnelResultRemoved(e);

        assertFalse(controller.listens(a1.owner.swatch));
        assertFalse(controller.listens(a2.owner.swatch));
        assertTrue("a swatch of a result that was not removed must stay registered", controller.listens(b1.owner.swatch));
    }

    @Test
    public void releasedSwatchIsNotAskedForAColorAgain() throws Exception {
        Controller controller = new Controller();
        TunnelResult result = new TunnelResult();
        Fixture stale = new Fixture(1, result, controller);
        Fixture live = new Fixture(2, new TunnelResult(), controller);
        int staleAtStart = stale.owner.colorAsked;
        int liveAtStart = live.owner.colorAsked;

        // workspace 1 is cleared: its result is removed
        stale.panel.tunnelResultRemoved(resultRemoved(result));
        live.panel.tunnelResultRemoved(resultRemoved(result));
        // ... and the next workspace load fires the colouring event
        controller.fireColoringChanged();

        assertEquals("a released swatch must not be asked for a color (that call is what logs 'Default (gray)')",
                staleAtStart, stale.owner.colorAsked);
        assertEquals("a live swatch is still refreshed", liveAtStart + 1, live.owner.colorAsked);
    }

    /**
     * Builds one panel with its swatch, delivers the removal event and returns only weak references, so that no
     * local variable of the caller can keep the objects alive (the interpreter does not null dead locals).
     */
    private static WeakReference<?>[] releaseAndForget(Controller controller) throws Exception {
        TunnelResult result = new TunnelResult();
        Fixture f = new Fixture(1, result, controller);
        WeakReference<?>[] refs = new WeakReference<?>[]{
            new WeakReference<Object>(f.owner.swatch), new WeakReference<Object>(f.owner)};
        f.panel.tunnelResultRemoved(resultRemoved(result));
        return refs;
    }

    @Test
    public void releasedSwatchAndItsPanelBecomeCollectable() throws Exception {
        Controller controller = new Controller();
        WeakReference<?>[] refs = releaseAndForget(controller);
        // Under the Aqua look and feel a pending EDT event can hold a fresh component for a moment, so the event queue is
        // flushed between the collections; the wait is bounded (4 s) and normally ends at the first pass.
        for (int i = 0; i < 40 && (refs[0].get() != null || refs[1].get() != null); i++) {
            javax.swing.SwingUtilities.invokeAndWait(() -> {
            });
            System.gc();
            Thread.sleep(100);
        }
        assertNull("the color controller must not keep a released swatch reachable", refs[0].get());
        assertNull("nor the panel the swatch belongs to", refs[1].get());
    }
}
