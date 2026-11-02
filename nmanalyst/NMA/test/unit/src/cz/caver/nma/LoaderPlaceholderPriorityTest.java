package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import com.caversoft.loader.LoaderController;
import com.caversoft.structure.controller.StorableStructure;
import cz.caver.workspace.LoadContext;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;

/**
 * {@code LoaderController.handleTrajectoryPlaceholders} looks for the base PDB of a placeholder structure in three
 * steps: Priority 1 the registry filled from the workspace's own copy (ExtraDataSourceRegistry), Priority 2 a file
 * guessed from the placeholder sources ({@code <parent of the first source>/<structure>.pdb}), Priority 3 the user.
 * Priority 2 had no {@code originalPdbFile == null} guard, so it ran after a successful Priority 1 and
 * <ul>
 * <li>logged the ERROR "Cannot find original PDB ... using fallback mechanism" whenever the guess did not exist
 * (58 times in 52 of 274 logs, every one of them a load that had just succeeded through Priority 1), and</li>
 * <li>replaced the Priority 1 file by the guessed file when that existed (once, 9 August 2026, 1cqw).</li>
 * </ul>
 * The method is private, so it is called by reflection; the LoaderController constructor (it needs the platform) is
 * skipped and only the two fields the method reads before it loads anything are injected. The loading itself fails
 * fast on the missing controllers (caught inside the method), so the observable is the log: the message
 * "Attempting to load base structure for placeholder [X] from: PATH" names the file that would be loaded. The services
 * are put back to the bootstrap's own first: with those of an earlier test class still installed the load goes on, and
 * its failure leaves a modal "Loading of structure file ... failed" dialog showing in the JVM.
 */
public class LoaderPlaceholderPriorityTest {

    /**
     * Keeps every message; built without its constructor (it needs the platform). It replaces the JVM-wide log
     * controller, so threads left running by other test classes write to it while a test reads it: copy-on-write.
     */
    public static class CapturingLog extends LogController {

        public List<String> lines;

        @Override
        public void log(String source, SeverityLevel level, String msg) {
            lines.add(level + "|" + msg);
        }
    }

    private static sun.misc.Unsafe unsafe;
    private static CapturingLog capture;
    private static Field logControllerField;
    private static Object previousLogController;

    private File dir;
    private File importCopy;
    private File guessed;
    private List<File> placeholderSources;

    @BeforeClass
    public static void captureLog() throws Exception {
        MockServices.setServices(SuiteBootstrapTest.StandInModules.class);
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        unsafe = (sun.misc.Unsafe) uf.get(null);
        capture = (CapturingLog) unsafe.allocateInstance(CapturingLog.class);
        capture.lines = new CopyOnWriteArrayList<>();
        logControllerField = Log.class.getDeclaredField("logController");
        logControllerField.setAccessible(true);
        previousLogController = logControllerField.get(null);
        logControllerField.set(null, capture);
    }

    @AfterClass
    public static void restoreLog() throws Exception {
        logControllerField.set(null, previousLogController);
    }

    /** The 9 August layout: an import copy from the workspace, and the original next to the placeholder sources. */
    @Before
    public void createFiles() throws IOException {
        capture.lines.clear();
        dir = Files.createTempDirectory("placeholder-priority").toFile();
        File importDir = new File(dir, "import/20260809150340");
        File originalDir = new File(dir, "original");
        assertTrue(importDir.mkdirs());
        assertTrue(originalDir.mkdirs());
        importCopy = new File(importDir, "1cqw.pdb");
        guessed = new File(originalDir, "1cqw.pdb");
        Files.write(importCopy.toPath(), "ATOM  import copy\n".getBytes(StandardCharsets.UTF_8));
        Files.write(guessed.toPath(), "ATOM  original file\n".getBytes(StandardCharsets.UTF_8));
        // the workspace stores the placeholder sources as <original>/<name>.pdb-<amplitude>
        placeholderSources = Collections.singletonList(new File(originalDir, "1cqw.pdb-5.0"));
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = LoaderController.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private LoaderController controller(File registeredPriorityOne) throws Exception {
        LoaderController lc = (LoaderController) unsafe.allocateInstance(LoaderController.class);
        set(lc, "log", new Log(LoaderController.class));
        ConcurrentHashMap<String, File> registry = new ConcurrentHashMap<>();
        if (registeredPriorityOne != null) {
            registry.put("1cqw", registeredPriorityOne);
        }
        set(lc, "extraDataSourceRegistry", registry);
        set(lc, "fileNameSourceRegistry", new ConcurrentHashMap<String, File>());
        return lc;
    }

    private void handle(LoaderController lc) throws Exception {
        StorableStructure ss = new StorableStructure();
        ss.name = "1cqw";
        ss.sources = placeholderSources;
        ss.active = true;
        Method m = LoaderController.class.getDeclaredMethod("handleTrajectoryPlaceholders",
                StorableStructure.class, List.class, LoadContext.class);
        m.setAccessible(true);
        m.invoke(lc, ss, ss.sources, null);
    }

    private String fileAboutToBeLoaded() {
        String prefix = "Attempting to load base structure for placeholder [1cqw] from: ";
        for (String line : capture.lines) {
            int i = line.indexOf(prefix);
            if (i >= 0) {
                return line.substring(i + prefix.length());
            }
        }
        return null;
    }

    private boolean logged(String level, String fragment) {
        for (String line : capture.lines) {
            if (line.startsWith(level + "|") && line.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void priorityOneFileIsNotReplacedByTheGuessedFile() throws Exception {
        handle(controller(importCopy));

        assertNotNull("the method must reach the load", fileAboutToBeLoaded());
        assertEquals("Priority 1 (the workspace's own copy) must be the file that is loaded",
                importCopy.getAbsolutePath(), fileAboutToBeLoaded());
        assertFalse("no 'Using FALLBACK PDB' after a successful Priority 1", logged("WARN", "Using FALLBACK PDB"));
    }

    @Test
    public void noErrorWhenPriorityOneSucceededAndTheGuessedFileDoesNotExist() throws Exception {
        assertTrue(guessed.delete());

        handle(controller(importCopy));

        assertEquals(importCopy.getAbsolutePath(), fileAboutToBeLoaded());
        assertFalse("the ERROR was logged after every successful placeholder load (58 of them in 274 logs)",
                logged("ERROR", "Cannot find original PDB"));
    }

    @Test
    public void theGuessedFileIsStillUsedWhenPriorityOneFindsNothing() throws Exception {
        handle(controller(null));

        assertEquals("Priority 2 must keep working when the registry has no entry",
                guessed.getAbsolutePath(), fileAboutToBeLoaded());
        assertTrue(logged("WARN", "Using FALLBACK PDB"));
    }

    @Test
    public void theGuessedFileIsStillUsedWhenPriorityOneIsNotAPdb() throws Exception {
        File notPdb = new File(dir, "import/1cqw.txt");
        Files.write(notPdb.toPath(), "x".getBytes(StandardCharsets.UTF_8));

        handle(controller(notPdb));

        assertTrue(logged("WARN", "doesn't seem to be a PDB"));
        assertEquals(guessed.getAbsolutePath(), fileAboutToBeLoaded());
    }
}
