package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/**
 * The SNMV window's "Computed for" label names the tunnel of the chart on screen, read from that chart's record (round
 * BZ apply 102 B2c-2, step 5).
 * <p>
 * On outp with its modes, two tunnels each get their SNMV chart; each chart is then shown in turn, by making its tunnel
 * active, as a user does. The label must name the shown chart's tunnel each time, whatever order the structure's
 * explorations are kept in; follow a replaced chart without a refresh of the window; and name no tunnel when no chart is
 * shown. The window is the real one, allocated without its constructor, with the fields the label reads set.
 *
 * @author Pierre Bedoucha
 */
public class ShownChartLabelTest {

    private static final String NONE = "\u2014";

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    @Test
    public void theLabelNamesTheShownChartsTunnel() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("label_p");
        ChartContextTest.Prepared q = second(p);
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        NetworkFixture.nma.setActiveTunnel(q.tunnel, true);
        drain();
        ChartStopTest.settle(ChartContextTest.snmv(q, 5f));
        drain();
        SingleNMATopComponent w = window();
        List<String> failed = new ArrayList<>();

        // each tunnel's chart shown in turn: the label names the tunnel of the chart on screen
        for (Tunnel t : Arrays.asList(p.tunnel, q.tunnel, p.tunnel)) {
            NetworkFixture.nma.setActiveTunnel(t, true);
            drain();
            assertEquals("the chart on screen is " + t.getName() + "'s", t.getInternalId(), shownTunnelId());
            String text = label(w);
            if (!text.contains("<b>" + t.getName() + "</b>")) {
                failed.add("with " + t.getName() + "'s chart shown, the label reads " + text);
            }
        }

        // the chart replaced: the window's replacement handler refreshes the label, with no other refresh
        setText(w, "stale");
        NetworkFixture.nma.setActiveTunnel(q.tunnel, true);
        drain();
        assertEquals("the chart on screen is " + q.tunnel.getName() + "'s", q.tunnel.getInternalId(), shownTunnelId());
        w.onDatasetReplaced(NMADataType.NMA, NetworkFixture.nma.getDataset(NMADataType.NMA));
        drain();
        String replaced = text(w);
        if (!replaced.contains("<b>" + q.tunnel.getName() + "</b>")) {
            failed.add("after the chart's replacement, the label reads " + replaced);
        }

        // no chart on screen: the label names no tunnel
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        drain();
        String none = label(w);
        if (none.contains("<b>") || !none.contains(NONE)) {
            failed.add("with no chart shown, the label reads " + none);
        }
        assertEquals(new ArrayList<String>(), failed);
    }

    // ---------------------------------------------------------------- the fixture

    /** The same structure and modes with a second tunnel: the case study's first 20 spheres, new objects. */
    private static ChartContextTest.Prepared second(ChartContextTest.Prepared p) {
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        ChartContextTest.Prepared q = new ChartContextTest.Prepared();
        q.structure = p.structure;
        q.result = p.result;
        q.tunnel = NetworkFixture.tunnel(p.structure, "tun_label_second", spheres);
        q.tunnel.setTunnelResult(p.tunnel.getTunnelResult());
        return q;
    }

    /** The SNMV window, allocated without its constructor: the controller, the structures and the label set. */
    private static SingleNMATopComponent window() throws Exception {
        Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        SingleNMATopComponent w = (SingleNMATopComponent) ((sun.misc.Unsafe) u.get(null))
                .allocateInstance(SingleNMATopComponent.class);
        set(w, "nmaController", NetworkFixture.nma);
        set(w, "structureController", RoundTrip.structures);
        set(w, "computedForLabel", new JLabel());
        return w;
    }

    /** The tunnel the shown SNMV chart's items were computed for, or -1. */
    private static int shownTunnelId() {
        IDataset<?> d = NetworkFixture.nma.getDataset(NMADataType.NMA);
        if (d == null || d.getDataItems() == null || d.getDataItems().isEmpty()) {
            return -1;
        }
        IDataItem_OLD first = d.getDataItems().get(0);
        return first instanceof NMADataItem ? ((NMADataItem) first).getComputedForTunnelInternalId() : -1;
    }

    /** The label after the window's own update, run on the screen's thread. */
    private static String label(SingleNMATopComponent w) throws Exception {
        Method m = SingleNMATopComponent.class.getDeclaredMethod("updateComputedForLabel");
        m.setAccessible(true);
        Exception[] failed = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(w);
            } catch (Exception e) {
                failed[0] = e;
            }
        });
        if (failed[0] != null) {
            throw failed[0];
        }
        return text(w);
    }

    private static String text(SingleNMATopComponent w) throws Exception {
        return ((JLabel) field(w, "computedForLabel")).getText();
    }

    private static void setText(SingleNMATopComponent w, String text) throws Exception {
        JLabel l = (JLabel) field(w, "computedForLabel");
        SwingUtilities.invokeAndWait(() -> l.setText(text));
    }

    /** The screen's queue, twice, and the charts' workers. */
    private static void drain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
