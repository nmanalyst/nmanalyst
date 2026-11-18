package cz.caver.nma.workspace;

import com.caversoft.console.Console;
import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import com.caversoft.loader.LoaderController;
import com.caversoft.loader.util.ManifestManager;
import com.caversoft.loader.util.PathResolutionEngine;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Dialog;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.openide.util.Lookup;

/**
 * A workspace's whole round trip for a test, with the application's own controllers and real files in a home of the
 * test's own: a structure file read into the session by the loader, the workspace saved by the workspace controller
 * with the loader as its member, then opened again by the workspace controller, its dialogs answered as a user
 * would. The module system is not booted; the services are installed as the other controller tests install them.
 */
final class RoundTrip {

    /** The residues of the test structures: a short chain whose middle residue the decoy changes, as in check 42. */
    private static final String[] RESIDUES = {"ALA", "GLN", "GLY"};
    private static final String[] BACKBONE = {"N", "CA", "C", "O"};
    private static final String[] GLN_SIDE = {"CB", "CG", "CD", "OE1", "NE2"};
    private static final String[] GLU_SIDE = {"CB", "CG", "CD", "OE1", "OE2"};

    /**
     * The application's log lines, appended to without copying: a copy-on-write list copied all of itself at every
     * line, up to 85 us a line at ChartStopTest's end in the slow tier, which held a thread logging after its work's
     * end in run() that long. Read by index or by iteration, which never throws for a line added meanwhile (a line added
     * during an iteration may be seen); cleared as before.
     */
    static final class LogLines extends java.util.AbstractList<String> implements java.util.RandomAccess {

        private Object[] items = new Object[4096];
        private volatile int size;

        @Override
        public synchronized boolean add(String line) {
            if (size == items.length) {
                items = Arrays.copyOf(items, items.length * 2);
            }
            items[size] = line;
            size++;
            return true;
        }

        @Override
        public synchronized String get(int index) {
            if (index < 0 || index >= size) {
                throw new IndexOutOfBoundsException("line " + index + " of " + size);
            }
            return (String) items[index];
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public synchronized void clear() {
            items = new Object[4096];
            size = 0;
        }
    }

    /** Keeps every message of the application's log; built without its constructor (it needs the platform). */
    public static class CapturingLog extends LogController {

        public List<String> lines;

        @Override
        public void log(String source, SeverityLevel level, String msg) {
            lines.add(level + "|" + msg);
        }
    }

    /**
     * The NMA tests' stand-in window manager with a main window: the application's dialogs place themselves on it,
     * and it is never shown.
     */
    public static class WindowsOfATest extends StubWindowManager {

        private static final java.awt.Frame MAIN = new java.awt.Frame("NMAnalyst test main window");

        @Override
        public java.awt.Frame getMainWindow() {
            return MAIN;
        }

        /** A window a test shows: found by its id and open, as the window system has it (none unless a test sets it). */
        private static volatile org.openide.windows.TopComponent shown;
        private static volatile String shownId;

        static void show(org.openide.windows.TopComponent window, String id) {
            shown = window;
            shownId = id;
        }

        @Override
        public org.openide.windows.TopComponent findTopComponent(String tcID) {
            org.openide.windows.TopComponent s = shown;
            return s != null && tcID != null && tcID.equals(shownId) ? s : super.findTopComponent(tcID);
        }

        @Override
        protected boolean topComponentIsOpened(org.openide.windows.TopComponent tc) {
            return tc != null && tc == shown;
        }
    }

    static CapturingLog log;
    /** The JVM's own temp folder, put back by {@link #uninstall()}. */
    private static String systemTemp;
    static File home;
    static WorkspaceControllerImpl workspace;
    static LoaderController loader;
    static StructureController structures;

    private static final ExecutorService LOADS = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RoundTrip-load");
        t.setDaemon(true);
        return t;
    });

    private RoundTrip() {
    }

    static void install(Class<?>... more) throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        log = (CapturingLog) ((sun.misc.Unsafe) uf.get(null)).allocateInstance(CapturingLog.class);
        log.lines = new LogLines();
        Field level = LogController.class.getDeclaredField("level");
        level.setAccessible(true);
        level.set(log, SeverityLevel.ALL);
        Field logController = Log.class.getDeclaredField("logController");
        logController.setAccessible(true);
        logController.set(null, log);
        // the loader's two slf4j users log through an adapter that looks the platform's log controller up, which a
        // test JVM has not got: their loggers write to the capturing log instead
        for (Class<?> c : new Class<?>[]{PathResolutionEngine.class, ManifestManager.class}) {
            Field held = c.getDeclaredField("LOG");
            held.setAccessible(true);
            Object logger = held.get(null);
            Field lc = logger.getClass().getDeclaredField("lc");
            lc.setAccessible(true);
            lc.set(logger, log);
        }
        // the stand-in window manager of the NMA tests: the load's post-processing asks it for windows that a test
        // JVM cannot build
        List<Class<?>> services = new ArrayList<>(Arrays.asList(Console.class, StructureController.class,
                LoaderController.class, WindowsOfATest.class));
        services.addAll(Arrays.asList(more));
        home = TestWorkspace.install(services.toArray(new Class<?>[0]));
        workspace = TestWorkspace.controller();
        // the application's start-up registration (initWorkspace) does not run in a test JVM: the session's workspace is
        // taken as registered, so that its loads and saves go on (T18)
        TestWorkspace.markRegistered(workspace);
        structures = Lookup.getDefault().lookup(StructureController.class);
        loader = Lookup.getDefault().lookup(LoaderController.class);
        assertNotNull("StructureController did not install", structures);
        assertNotNull("LoaderController did not install", loader);
        // the loader is the workspace's member for structures, as its registration makes it in the application
        workspace.addWorkspaceListener(loader);
        workspace.addWorkspaceDataListener(loader);
        Field listening = cz.caver.controller.selection.SelectionController.class.getDeclaredField("selectionListeners");
        listening.setAccessible(true);
        selectionListeners = (List<?>) listening.get(cz.caver.controller.selection.SelectionController.getDefault());
        atInstall = leaks();
        isolate();
        // the lookup must not reach the JVM's own temp folder (it holds other programs' files, some protected)
        systemTemp = System.getProperty("java.io.tmpdir");
        System.setProperty("java.io.tmpdir", folder("tmp").getAbsolutePath());
    }

    /** Puts the JVM's own temp folder back; fails the class that leaves more of {@link #LEAKS} than its install found. */
    static void uninstall() {
        if (systemTemp != null) {
            System.setProperty("java.io.tmpdir", systemTemp);
        }
        int[] now = leaks();
        String more = java.util.stream.IntStream.range(0, atInstall == null ? 0 : LEAKS.length).filter(i -> now[i] > atInstall[i])
                .mapToObj(i -> " " + LEAKS[i] + " " + atInstall[i] + " -> " + now[i] + ";").collect(java.util.stream.Collectors.joining());
        assertTrue(Arrays.stream(new Throwable().getStackTrace()).map(StackTraceElement::getClassName).filter(c -> c.endsWith("Test"))
                .findFirst().orElse("a class") + " ends with more than it began with:" + more, more.isEmpty());
    }

    private static final String[] LEAKS = {"tunnel sets", "active selections", "loaded structures", "correlation windows"};
    private static int[] atInstall;
    private static List<?> selectionListeners; // a correlation window listens here and to the structure and NMA controllers
    private static int[] leaks() {
        java.util.Set<Object> windows = new java.util.HashSet<>(structures.getSpecificListeners(CorrelationTopComponent.class));
        selectionListeners.stream().filter(CorrelationTopComponent.class::isInstance).forEach(windows::add);
        windows.addAll(NetworkFixture.nma == null ? java.util.Collections.emptySet() : NetworkFixture.nma.getSpecificListeners(CorrelationTopComponent.class));
        return new int[]{Lookup.getDefault().lookup(com.caversoft.tunnel.controller.TunnelController.class).getTunnelResults().size(),
            cz.caver.controller.selection.SelectionController.getDefault().getActiveSelections().size(), structures.getStructures().size(), windows.size()};
    }

    /**
     * Keeps the round trip to the workspace and the loader. A load's post-processing creates the application's
     * NMAController, which builds the renderer and the windows a test JVM cannot build; what they attach to the
     * structure controller and the workspace controller (listeners that then fail on every structure added or
     * removed, and a second workspace member) is taken off again before each step.
     */
    static void isolate() throws Exception {
        Field listeners = StructureController.class.getDeclaredField("structureListeners");
        listeners.setAccessible(true);
        ((List<?>) listeners.get(structures)).removeIf(l -> l != loader);
        for (String name : new String[]{"workspaceListeners", "dataListeners", "stateListeners"}) {
            Field f = WorkspaceControllerImpl.class.getDeclaredField(name);
            f.setAccessible(true);
            ((List<?>) f.get(workspace)).removeIf(l -> l != loader);
        }
        // The renderer's listeners on the dynamics controller (RenderManager, LSMSurfaceManager), built half in some test
        // JVMs and not in others, fail on its every event; a trajectory's save stops its playback, which tells them, so
        // that save failed in the JVMs that built them (B2b-6c).
        DynamicsController dynamics = Lookup.getDefault().lookup(DynamicsController.class);
        if (dynamics != null) {
            for (DynamicsListener l : new ArrayList<>(dynamics.getSpecificListeners(DynamicsListener.class))) {
                dynamics.removeListener(l);
            }
        }
    }

    /** Whether the application's log holds a line with the fragment. */
    static boolean logged(String fragment) {
        for (String line : log.lines) {
            if (line.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    /** The application's log lines that hold the fragment, for a failure's message. */
    static String linesWith(String fragment) {
        StringBuilder sb = new StringBuilder();
        for (String line : log.lines) {
            if (line.contains(fragment)) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    /** Until the open's re-apply of its stored alignment ends (its end line past endsBefore; none if negative), or fails. */
    static void awaitAlignmentReapplied(int endsBefore) throws Exception {
        for (long end = System.currentTimeMillis() + 120_000; endsBefore >= 0 && alignmentEnds() <= endsBefore; Thread.sleep(20)) {
            assertTrue("the stored alignment's re-apply did not end within two minutes of the open", System.currentTimeMillis() < end);
        }
    }

    /** The end lines so far of a load's re-apply of a stored alignment: applied (or found not one to one), or failed. */
    static int alignmentEnds() {
        return (linesWith("alignment loaded and applied successfully") + linesWith("Failed to load and apply structural")).split("\n", -1).length - 1;
    }

    /** A folder of the test's home, made. */
    static File folder(String relative) {
        File f = new File(home, relative);
        f.mkdirs();
        return f;
    }

    /**
     * Writes a PDB file of three residues: the right one ("GLN"), or a decoy whose middle residue is a glutamate,
     * with every x moved by the given shift.
     */
    static File writePdb(File file, boolean glutamate, double shiftX) throws Exception {
        List<String> lines = new ArrayList<>();
        lines.add("HEADER    TEST STRUCTURE FOR THE WORKSPACE ROUND TRIP");
        int serial = 0;
        for (int r = 0; r < RESIDUES.length; r++) {
            String name = r == 1 && glutamate ? "GLU" : RESIDUES[r];
            List<String> atoms = new ArrayList<>(Arrays.asList(BACKBONE));
            if (r == 1) {
                atoms.addAll(Arrays.asList(glutamate ? GLU_SIDE : GLN_SIDE));
            }
            for (int a = 0; a < atoms.size(); a++) {
                serial++;
                String atom = atoms.get(a);
                double x = 10.0 + 1.5 * r + 0.3 * a + shiftX;
                double y = 5.0 + 0.7 * a;
                double z = -2.0 + 0.4 * r - 0.2 * a;
                lines.add(String.format(Locale.ROOT, "ATOM  %5d %-4s %3s %c%4d    %8.3f%8.3f%8.3f%6.2f%6.2f          %2s",
                        serial, atom.length() < 4 ? " " + atom : atom, name, 'A', 180 + r, x, y, z, 1.0, 20.0,
                        atom.substring(0, 1)));
            }
        }
        lines.add("END");
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), lines, StandardCharsets.US_ASCII);
        return file;
    }

    /**
     * The loader as a fresh start of the application has it: no archive copy registered, no folder of extra data,
     * nothing in the path engine's cache. For a test that must not depend on what earlier tests left in this JVM.
     */
    static void asAFreshStart() throws Exception {
        for (String name : new String[]{"extraDataSourceRegistry", "fileNameSourceRegistry"}) {
            Field f = LoaderController.class.getDeclaredField(name);
            f.setAccessible(true);
            ((java.util.Map<?, ?>) f.get(loader)).clear();
        }
        Field last = LoaderController.class.getDeclaredField("lastExtraDataDirectory");
        last.setAccessible(true);
        last.set(loader, null);
        PathResolutionEngine.getInstance().clearAllCaches();
    }

    /** Reads a structure file into the session, as File, Open Structure does, and names it as the case study does. */
    static Structure open(File file, String name) throws Exception {
        isolate();
        List<Structure> loaded = loader.loadStructureFromPDB(file).get();
        assertTrue("the loader read no structure from " + file, loaded != null && !loaded.isEmpty());
        Structure s = loaded.get(0);
        SwingUtilities.invokeAndWait(() -> structures.renameStructure(s, name));
        return s;
    }

    /** Saves the session's workspace to the file, with or without the input files. */
    static boolean save(File target, boolean includeInputFiles) throws Exception {
        isolate();
        return workspace.save(target, includeInputFiles, true);
    }

    /** Empties the session, as opening another workspace does before it loads. */
    static void clearSession() throws Exception {
        isolate();
        SwingUtilities.invokeAndWait(structures::clearStructures);
    }

    /** The structure of the session by name, or null. */
    static Structure structure(String name) {
        for (Structure s : structures.getStructures()) {
            if (name.equals(s.getName())) {
                return s;
            }
        }
        return null;
    }

    /** The text of the loader's manifest in a workspace file, or null when the workspace has none. */
    static String manifestOf(File cws) throws Exception {
        byte[] extra = member(Files.readAllBytes(cws.toPath()), "extra");
        if (extra == null) {
            return null;
        }
        byte[] manifest = member(extra, "LoaderController/structure_mapping.json");
        return manifest == null ? null : new String(manifest, StandardCharsets.UTF_8);
    }

    /** A copy of a workspace file without the loader's folder in its extra data, as a save without input files left it before this round. */
    static File withoutLoaderFolder(File cws, File out) throws Exception {
        return rewriteExtra(cws, out, (name, bytes) -> name.startsWith("LoaderController/") ? null : bytes);
    }

    /** A copy of a workspace file whose manifest holds no record of the structures' files, as one saved before records. */
    static File withoutRecords(File cws, File out) throws Exception {
        return rewriteExtra(cws, out, (name, bytes) -> {
            if (!name.equals("LoaderController/structure_mapping.json")) {
                return bytes;
            }
            String json = new String(bytes, StandardCharsets.UTF_8)
                    .replaceAll("(?m)^\\s*\"(atomCount|residueNamesSha256|coordinatesSha256)\"\\s*:[^\\n]*\\n", "");
            // a field removed last leaves a comma before the closing brace
            json = json.replaceAll(",(\\s*\\})", "$1");
            return json.getBytes(StandardCharsets.UTF_8);
        });
    }

    private static byte[] member(byte[] zip, String name) throws Exception {
        try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (java.util.zip.ZipEntry e; (e = in.getNextEntry()) != null;) {
                if (e.getName().equals(name)) {
                    return readAll(in);
                }
            }
        }
        return null;
    }

    private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0;) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private static File rewriteExtra(File cws, File out, java.util.function.BiFunction<String, byte[], byte[]> change) throws Exception {
        try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(new java.io.FileInputStream(cws));
                java.util.zip.ZipOutputStream o = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(out))) {
            for (java.util.zip.ZipEntry e; (e = in.getNextEntry()) != null;) {
                byte[] bytes = readAll(in);
                if (e.getName().equals("extra")) {
                    java.io.ByteArrayOutputStream extra = new java.io.ByteArrayOutputStream();
                    try (java.util.zip.ZipInputStream xin = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes));
                            java.util.zip.ZipOutputStream xo = new java.util.zip.ZipOutputStream(extra)) {
                        for (java.util.zip.ZipEntry x; (x = xin.getNextEntry()) != null;) {
                            byte[] kept = change.apply(x.getName(), readAll(xin));
                            if (kept != null) {
                                xo.putNextEntry(new java.util.zip.ZipEntry(x.getName()));
                                xo.write(kept);
                                xo.closeEntry();
                            }
                        }
                    }
                    bytes = extra.toByteArray();
                }
                o.putNextEntry(new java.util.zip.ZipEntry(e.getName()));
                o.write(bytes);
                o.closeEntry();
            }
        }
        return out;
    }

    /** A load of a workspace file by the workspace controller, on a thread of its own. */
    static final class Load {

        final Future<Boolean> result;

        Load(File workspaceFile) throws Exception {
            isolate();
            result = LOADS.submit(() -> workspace.load(workspaceFile));
        }

        /** The next dialog the load shows, or null when the load ended without showing one. */
        Dialog nextDialog() throws Exception {
            long end = System.currentTimeMillis() + ModalDriver.WAIT_MS;
            while (System.currentTimeMillis() < end) {
                for (java.awt.Window w : java.awt.Window.getWindows()) {
                    if (w instanceof Dialog && w.isShowing()) {
                        return (Dialog) w;
                    }
                }
                if (result.isDone()) {
                    return null;
                }
                Thread.sleep(50);
            }
            throw new AssertionError("the load neither ended nor showed a dialog within " + ModalDriver.WAIT_MS + " ms");
        }

        boolean finished() throws Exception {
            return result.get(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS);
        }
    }
}
