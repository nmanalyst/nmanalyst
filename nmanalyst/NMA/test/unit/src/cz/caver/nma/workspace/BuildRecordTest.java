package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.BuildInfo;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The build that made every result (T24): the session log carries the build line; a saved workspace records the build
 * that saved it in an archive entry of its own (extra/NMAController/0/nmanalyst-build.txt), and a load says it, or that
 * the file records none. With NMA_BUILD_KEEP naming a folder, the saved file is kept there, for an older build to open.
 */
public class BuildRecordTest {

    private static final String NAME = "build_t3r";

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @After
    public void close() throws Exception {
        unlisten();
        waitForWorkers();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void record(String line) {
        System.out.println("BUILD|" + line);
    }

    private static void listen() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
    }

    private static void unlisten() {
        RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
    }

    /** Waits for the session's trajectory workers and the event queue (on the session's own controller). */
    @SuppressWarnings("unchecked")
    private static void waitForWorkers() throws Exception {
        java.lang.reflect.Field f = cz.caver.nma.NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        java.util.Map<Object, Object> running = (java.util.Map<Object, Object>) f.get(NetworkFixture.nma);
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end && !running.isEmpty()) {
            Thread.sleep(20);
        }
        javax.swing.SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    /**
     * Loads the workspace in a fresh session and waits for the load's last step, then for the structure's NMA result,
     * which the load reads on its own thread after load returns (as WorkspaceOpensTest waits for it): a structure closed
     * before that part ends keeps its result, and the next save writes it. Returns whether that part had ended by the
     * last step.
     */
    private static boolean load(File cws, String structure) throws Exception {
        String nmaLoaded = "structure " + structure + " (NMA load part) completed successfully";
        int nmaBefore = lines(nmaLoaded);
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        listen();
        int restores = lines("Processing testListSel state for");
        try {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                assertTrue("the workspace loaded", loader.submit(() -> RoundTrip.workspace.load(cws))
                        .get(600, TimeUnit.SECONDS));
            } finally {
                loader.shutdown();
            }
        } finally {
            unlisten();
        }
        long end = System.currentTimeMillis() + 120_000;
        while (lines("Processing testListSel state for") <= restores && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        boolean endedByTheLastStep = lines(nmaLoaded) > nmaBefore;
        end = System.currentTimeMillis() + 300_000;
        while (lines(nmaLoaded) <= nmaBefore && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the structure's NMA result loaded", lines(nmaLoaded) > nmaBefore);
        waitForWorkers();
        return endedByTheLastStep;
    }

    /** The text of an entry inside the workspace's extra archive, or null. */
    private static String extraEntry(File cws, String suffix) throws Exception {
        try (ZipFile zip = new ZipFile(cws)) {
            ZipEntry extra = zip.getEntry("extra");
            assertNotNull("the workspace has an extra archive", extra);
            byte[] bytes = new byte[(int) extra.getSize()];
            try (java.io.DataInputStream in = new java.io.DataInputStream(zip.getInputStream(extra))) {
                in.readFully(bytes);
            }
            try (ZipInputStream inner = new ZipInputStream(new ByteArrayInputStream(bytes))) {
                for (ZipEntry e = inner.getNextEntry(); e != null; e = inner.getNextEntry()) {
                    if (e.getName().endsWith(suffix)) {
                        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                        byte[] buffer = new byte[4096];
                        int n;
                        while ((n = inner.read(buffer)) > 0) {
                            out.write(buffer, 0, n);
                        }
                        return e.getName() + "\n" + new String(out.toByteArray(), StandardCharsets.UTF_8);
                    }
                }
            }
        }
        return null;
    }

    @Test
    public void theSessionLogCarriesTheBuildLine() {
        int before = lines("Build: " + BuildInfo.line());
        BuildInfo.log();
        record("session log: " + RoundTrip.linesWith("Build: NMAnalyst").trim());
        assertEquals("the build line, logged under a name a release does not turn off", before + 1,
                lines("Build: " + BuildInfo.line()));
    }

    @Test
    public void aSavedWorkspaceRecordsItsBuildAndALoadSaysIt() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), NAME, "A");
        NetworkFixture.modes(s);
        File cws = new File(RoundTrip.folder("build"), "build.cws");
        listen();
        try {
            assertTrue("saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            unlisten();
        }
        NetworkFixture.close(s);
        String state = TrajectoryReopenRecordTest.state(cws);
        assertTrue("the save names no structure but its own", !state.contains("reopen_i"));
        String entry = extraEntry(cws, "/" + BuildInfo.WORKSPACE_ENTRY);
        record("saved: entry " + (entry == null ? "none" : entry.replace("\n", " | ").trim()));
        assertNotNull("the workspace records its build in an entry of its own", entry);
        List<String> parts = java.util.Arrays.asList(entry.split("\n"));
        assertTrue("under NMA's member: " + parts.get(0), parts.get(0).matches("(NMA)?Controller/0/" + BuildInfo.WORKSPACE_ENTRY));
        assertEquals("the build line", BuildInfo.line(), parts.get(1).trim());
        String keep = System.getenv("NMA_BUILD_KEEP");
        if (keep != null && !keep.isEmpty()) {
            Files.copy(cws.toPath(), new File(keep, "saved-by-the-new-build.cws").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            record("kept in " + keep);
        }
        int said = lines("Workspace saved by " + BuildInfo.line());
        boolean ended = load(cws, NAME);
        record("loaded (NMA part ended by the last step: " + ended + "): " + RoundTrip.linesWith("Workspace saved by").trim().replaceAll(".*\n", ""));
        assertEquals("the load says which build saved it", said + 1, lines("Workspace saved by " + BuildInfo.line()));
        assertNotNull("and it loaded the structure", RoundTrip.structure(NAME));
    }

    @Test
    public void aFileSavedBeforeBuildRecordsLoadsAndSaysItRecordsNone() throws Exception {
        File fixture = new File(System.getProperty("user.home"), "nmanalyst/b2b6a-saved/i.cws");
        Assume.assumeTrue("the fixture b2b6a-saved is absent", fixture.isFile());
        File copy = new File(RoundTrip.folder("build/old"), "i.cws");
        Files.copy(fixture.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
        int none = lines("The workspace records no build");
        boolean ended = load(copy, "reopen_i");
        record("old file loaded (NMA part ended by the last step: " + ended + "): " + RoundTrip.linesWith("The workspace records no build").trim().replaceAll(".*\n", ""));
        assertEquals("the load says the file records no build", none + 1, lines("The workspace records no build"));
    }
}
