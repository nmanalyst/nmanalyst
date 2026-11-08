package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SafePoints;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertTrue;

/**
 * Two workspace loads at once, or a save while a load runs, after the start-up registration (apply 116, step 3d): two
 * small saved workspaces (1T3R's chain A, under two names), and a load held at NMA's state step (the safe point
 * workspace.load), as one that runs.
 */
final class LoadsAtOnce {

    static final String ONE = "atonce_one";
    static final String TWO = "atonce_two";
    static final String POINT = "workspace.load";
    static final String REFUSED = "was refused: a workspace is being loaded";
    static File one;
    static File two;

    private LoadsAtOnce() {
    }

    static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        one = saved(ONE);
        two = saved(TWO);
    }

    private static File saved(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NetworkFixture.modes(s);
        File cws = new File(RoundTrip.folder("atonce"), name + ".cws");
        listen();
        try {
            assertTrue("saved " + name, RoundTrip.workspace.save(cws, true, true));
        } finally {
            unlisten();
        }
        NetworkFixture.close(s);
        RoundTrip.clearSession();
        return cws;
    }

    static void listen() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
    }

    static void unlisten() {
        RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
    }

    /** A fresh session listening, about to load. */
    static void fresh() throws Exception {
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        listen();
    }

    /** File, Load Workspace of the file (loadAsync on the screen thread); returns once its load is held at NMA's step. */
    static SafePoints.Hold heldFileLoad(File cws) throws Exception {
        SafePoints.Hold hold = SafePoints.hold(POINT, "NMA");
        javax.swing.SwingUtilities.invokeAndWait(() -> RoundTrip.workspace.loadAsync(cws));
        assertTrue("the first load reached NMA's step", hold.awaitReached(120));
        return hold;
    }

    static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    static boolean waitUntil(BooleanSupplier condition, long seconds) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }

    /** The session's structures' names. */
    static List<String> structures() {
        List<String> names = new ArrayList<>();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            names.add(s.getName());
        }
        return names;
    }

    /** The structures holding an NMA result. */
    static List<String> withModes() {
        List<String> names = new ArrayList<>();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            if (NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent()) {
                names.add(s.getName());
            }
        }
        return names;
    }

    static void record(String line) {
        System.out.println("ATONCE|" + line);
    }

    static void closeAll() throws Exception {
        SafePoints.clear();
        unlisten();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }
}
