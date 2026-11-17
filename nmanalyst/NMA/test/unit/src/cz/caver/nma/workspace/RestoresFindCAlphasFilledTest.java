package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A workspace that holds an SNMV and a CNMV chart is opened: its two restores run at once, and each structure's chains
 * fill their list of C-alphas at its first call without a lock (structure module), which two first callers at once can
 * break (an ArrayIndexOutOfBoundsException at a load, three times in applies 143 and 144). At the moment each restore
 * starts (its first log line, on its own thread), every chain of the structure must already have its list filled.
 * Lines start with "CALPHA|".
 */
public class RestoresFindCAlphasFilledTest {

    private static final String SNMV_START = "Starting to process NMA Chart for structure: ";
    private static final String CNMV_START = "Starting to process Combine NMA Chart for structure: ";

    @BeforeClass
    public static void install() throws Exception {
        TunnelSetsSharingCaverIdTest.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        // the tunnel set the reopen restored leaves the tunnel controller, as a later class's save would keep it
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        Lookup.getDefault().lookup(TunnelController.class).clearActiveTunnels();
        RoundTrip.clearSession();
        TunnelSetsSharingCaverIdTest.uninstall();
    }

    /** The application's log list, with each restore's first line answered by the state of the structure's chains. */
    static final class Watching extends java.util.AbstractList<String> {

        final List<String> lines;
        final List<String> seen = new CopyOnWriteArrayList<>();

        Watching(List<String> lines) {
            this.lines = lines;
        }

        @Override
        public boolean add(String line) {
            for (String start : new String[]{SNMV_START, CNMV_START}) {
                int at = line.indexOf(start);
                if (at >= 0) {
                    seen.add((start == SNMV_START ? "SNMV" : "CNMV") + " restore of " + chains(line.substring(at + start.length()).trim()));
                }
            }
            return lines.add(line);
        }

        @Override
        public String get(int index) {
            return lines.get(index);
        }

        @Override
        public int size() {
            return lines.size();
        }

        @Override
        public void clear() {
            lines.clear();
        }
    }

    /** "<name>: A filled, B empty", read from each chain's list (null until its first call). */
    static String chains(String name) {
        Structure s = RoundTrip.structure(name);
        if (s == null) {
            return name + ": not loaded";
        }
        List<String> out = new ArrayList<>();
        try {
            Field f = Chain.class.getDeclaredField("alphaCarbons");
            f.setAccessible(true);
            for (Chain c : s.getChains()) {
                out.add(c.getIdentifier() + (f.get(c) != null ? " filled" : " empty"));
            }
        } catch (ReflectiveOperationException e) {
            return name + ": not read, " + e;
        }
        return name + ": " + String.join(", ", out);
    }

    @Test
    public void bothRestoresStartWithEveryChainsCAlphasFilled() throws Exception {
        NMAController nma = NetworkFixture.nma;
        TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = TunnelSetsSharingCaverIdTest.tunnelOf("tun_cl_025_1", study);
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(s, 1, "SET#1", t);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        TunnelSetsSharingCaverIdTest.compute(s, result, t);
        tunnels.addActiveTunnel(t);
        File cws = new File(RoundTrip.folder("calphas"), "calphas.cws");
        assertTrue("the workspace was saved",
                TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(cws, true, true)));
        System.out.println("CALPHA|saved with " + RoundTrip.linesWith("Saving SingleNMAChart").split("\n").length
                + " SNMV and " + RoundTrip.linesWith("Saving CombineNMAChart").split("\n").length + " CNMV save line(s)");

        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        RoundTrip.clearSession();
        int nmaLoaded = TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully");
        List<String> kept = RoundTrip.log.lines;
        Watching watching = new Watching(kept);
        RoundTrip.log.lines = watching;
        try {
            boolean loaded = TunnelSetsSharingCaverIdTest.withMembers(() -> {
                ExecutorService loader = Executors.newSingleThreadExecutor();
                try {
                    return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
                } finally {
                    loader.shutdown();
                }
            });
            long end = System.currentTimeMillis() + 240_000;
            while (System.currentTimeMillis() < end
                    && TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully") < nmaLoaded + 1) {
                Thread.sleep(50);
            }
            ChartStopTest.waitForCharts();
            assertTrue("the workspace was reopened", loaded && RoundTrip.structure("outp") != null);
        } finally {
            RoundTrip.log.lines = kept;
        }
        for (String x : watching.seen) {
            System.out.println("CALPHA|" + x);
        }
        assertEquals("one SNMV and one CNMV restore started: " + watching.seen, 2, watching.seen.size());
        for (String x : watching.seen) {
            assertTrue("at its start, every chain of the structure has its C-alphas filled: " + x, !x.contains("empty") && !x.contains("not "));
        }
    }
}
