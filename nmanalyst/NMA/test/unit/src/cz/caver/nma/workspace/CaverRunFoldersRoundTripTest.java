package cz.caver.nma.workspace;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.StorableNMAResult;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import cz.caver.nma.util.DataZipBundler;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.impl.StructureDirectoryRegistry;
import cz.caver.workspace.impl.command.WorkspaceCommand;
import cz.caver.workspace.impl.gui.SaveWorkspaceAction;
import java.awt.Dialog;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;

/**
 * A workspace's data folders keep one time suffix in the caver3 folder, whatever the number of loads and saves, and a
 * long name is extracted too: a structure named with 60 characters keeps the folder of its normal modes and the folder
 * of its CAVER run through load, save, load. Before, each load added a suffix to a saved run folder's name, and a
 * folder name over 50 characters was skipped, so such a structure lost its normal modes and its run at the first load.
 * <p>
 * A save that records a CAVER run whose folder is missing asks once, naming the run, whether to save without it:
 * Cancel leaves the user's file as it was and the workspace unsaved, and reads as cancelled (no second message, no
 * ERROR in the log), whichever way the save was started; saving writes the workspace. A workspace whose tunnels came
 * from the stored state, its run folder missing at its load, so still saves.
 * <p>
 * Real files in a home of the test's own: the workspace controller with the loader and the tunnel controller as its
 * members, and the real Save Workspace action where what a user sees is checked. A member of the test writes the
 * structure's data folder at a save, as NMAController writes its normal modes there (DataZipBundler), and the
 * application's resolver of that file (CrossPlatformWorkspaceManager.resolveFilePath) looks for it after a load. A
 * dialog displayer of the test answers the question about missing runs.
 */
public class CaverRunFoldersRoundTripTest {

    /** A structure name of 60 characters. */
    private static final String LONG_NAME = "outp_abcdefghijabcdefghijabcdefghijabcdefghijabcdefghij12345";
    /** A CAVER run folder's name for a structure, as a computation names it, without the structure name. */
    private static final String RUN = "out_20261026120000_";
    private static final Pattern TWO_SUFFIXES = Pattern.compile(".*_\\d{14}_\\d{14}$");

    /** Records every message, and answers the question about missing runs as the test says. */
    public static final class AnsweringDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();
        static volatile boolean saveWithoutMissingRuns;

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            Object[] options = descriptor.getOptions();
            if (options != null) {
                for (Object option : options) {
                    if (saveWithoutMissingRuns ? "Save without them".equals(option) : option == NotifyDescriptor.CANCEL_OPTION) {
                        return option;
                    }
                }
            }
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    /** Writes each structure's data folder into the workspace's data at a save, as NMAController writes its normal modes. */
    public static final class StructureData implements WorkspaceListener {

        @Override
        public Object save(SaveContext context) throws Exception {
            File staging = RoundTrip.workspace.createTempDirectory("data");
            for (Structure structure : RoundTrip.structures.getStructures()) {
                File folder = new File(staging, structure.getName());
                assertTrue(folder.mkdirs());
                Files.write(new File(folder, structure.getName() + "_nma.dat").toPath(),
                        normalModes(structure.getName()).getBytes(StandardCharsets.US_ASCII));
            }
            DataZipBundler.bundleStagingIntoDataZip(RoundTrip.workspace.getTempDataFolder(), staging);
            return "structure data";
        }

        @Override
        public void load(Object data, LoadContext context) {
        }
    }

    private static TunnelController tunnels;
    private static final StructureData STRUCTURE_DATA = new StructureData();

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install(TunnelController.class, AnsweringDialogs.class,
                FailedSaveIsNotSavedTest.RecordingLifecycleManager.class);
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        assertNotNull(tunnels);
    }

    @AfterClass
    public static void putBack() {
        RoundTrip.uninstall();
    }

    @Before
    public void noMessages() {
        AnsweringDialogs.MESSAGES.clear();
        AnsweringDialogs.saveWithoutMissingRuns = false;
    }

    @After
    public void emptyTheSession() throws Exception {
        forgetTheTunnels();
        RoundTrip.clearSession();
        ModalDriver.closeAll();
    }

    @Test
    public void aLongNameKeepsItsNormalModesAndItsRunThroughLoadSaveLoad() throws Exception {
        Structure structure = RoundTrip.open(pdb(LONG_NAME), LONG_NAME);
        File run = runFolder(LONG_NAME);
        aRun(structure, run);
        File first = new File(RoundTrip.folder("saved"), "long-1.cws");
        assertTrue(save(first));
        // as on a machine without the computation's own folder
        delete(run);

        String firstLoad = load(first);
        File firstRun = new File(caver3(), RUN + LONG_NAME + "_" + firstLoad);
        assertLoaded(firstLoad, firstRun);

        File second = new File(RoundTrip.folder("saved"), "long-2.cws");
        assertTrue(save(second));
        // as on a machine without the first load's folder
        delete(firstRun);
        String secondLoad = load(second);
        File secondRun = new File(caver3(), RUN + LONG_NAME + "_" + secondLoad);
        assertLoaded(secondLoad, secondRun);

        List<String> twoSuffixes = new ArrayList<>();
        for (String name : caver3().list()) {
            if (TWO_SUFFIXES.matcher(name).matches()) {
                twoSuffixes.add(name);
            }
        }
        assertEquals("folders of two time suffixes", Collections.emptyList(), twoSuffixes);
        assertTrue(AnsweringDialogs.MESSAGES.toString(), AnsweringDialogs.MESSAGES.isEmpty());
    }

    /** After a load, the structure's normal modes and its run are found in the folders this load extracted. */
    private static void assertLoaded(String load, File runFolder) throws Exception {
        Structure loaded = RoundTrip.structure(LONG_NAME);
        assertNotNull("the structure was not loaded", loaded);

        CrossPlatformWorkspaceManager registry
                = (CrossPlatformWorkspaceManager) Lookup.getDefault().lookup(StructureDirectoryRegistry.class);
        Optional<File> modes = registry.resolveFilePath(loaded, new StorableNMAResult(), "nma");
        assertTrue("the normal modes were not found:\n" + RoundTrip.linesWith("Skipping"), modes.isPresent());
        assertEquals(new File(new File(caver3(), LONG_NAME + "_" + load), LONG_NAME + "_nma.dat"), modes.get());
        assertEquals(normalModes(LONG_NAME), new String(Files.readAllBytes(modes.get().toPath()), StandardCharsets.US_ASCII));

        List<TunnelResult> results = tunnels.getTunnelResults(loaded);
        assertNotNull("no tunnel result was loaded", results);
        assertEquals(1, results.size());
        assertEquals(runFolder, results.get(0).getComputationDirectory());
        assertEquals("tunnels of the run\n", new String(Files.readAllBytes(new File(runFolder, "tunnels.csv").toPath()),
                StandardCharsets.US_ASCII));
    }

    @Test
    public void cancellingTheQuestionAboutAMissingRunLeavesTheFileAndTheWorkspaceUnsaved() throws Exception {
        Structure structure = RoundTrip.open(pdb("outpcancel"), "outpcancel");
        File missing = new File(caver3(), RUN + "outpcancel");
        aRun(structure, missing);
        File target = new File(RoundTrip.folder("saved"), "cancel.cws");
        byte[] before = "the user's earlier workspace\n".getBytes(StandardCharsets.US_ASCII);
        Files.write(target.toPath(), before);
        RoundTrip.workspace.setSaved(false);

        int errors = errorLines();
        saveThroughTheAction(target);
        ModalDriver.press(ModalDriver.waitForText("already exists"), "Yes");

        assertCancelledReadAsCancelled(target, errors);
        assertFalse("the cancelled save marked the workspace saved", RoundTrip.workspace.isSaved());
        assertArrayEquals("the cancelled save changed the user's file", before, Files.readAllBytes(target.toPath()));
        assertOneQuestionNaming("Tunnels 1 of outpcancel (" + missing.getAbsolutePath() + ")");
    }

    /** Cancel in the save the quit question starts: as cancelled, and the application stays open. */
    @Test
    public void cancellingTheSaveTheQuitQuestionStartsLeavesTheApplicationOpen() throws Exception {
        Structure structure = RoundTrip.open(pdb("outpquit"), "outpquit");
        File missing = new File(caver3(), RUN + "outpquit");
        aRun(structure, missing);
        File target = new File(RoundTrip.folder("saved"), "quit.cws");
        RoundTrip.workspace.setSaved(false);
        FailedSaveIsNotSavedTest.RecordingLifecycleManager.EXITS.set(0);
        int errors = errorLines();
        members();

        boolean[] closing = {true};
        SwingUtilities.invokeLater(() -> closing[0] = RoundTrip.workspace.checkWorkspaceSave());
        ModalDriver.press(ModalDriver.waitForText("Do you want to save workspace before closing?"), "Yes");
        Dialog save = ModalDriver.waitForTitle("Save Workspace File");
        ModalDriver.type(save, target.getAbsolutePath());
        ModalDriver.press(save, "Save");

        assertCancelledReadAsCancelled(target, errors);
        // the listener that would quit runs after the status; give it the time the status took
        Thread.sleep(500);
        assertEquals("the application was asked to quit after the cancelled save", 0,
                FailedSaveIsNotSavedTest.RecordingLifecycleManager.EXITS.get());
        assertFalse("the quit question let the application close", closing[0]);
        assertFalse(RoundTrip.workspace.isSaved());
        assertFalse(target.exists());
        assertOneQuestionNaming("Tunnels 1 of outpquit (" + missing.getAbsolutePath() + ")");
    }

    /** Cancel in a save the console's workspace command starts: no error for the command, and no ERROR logged. */
    @Test
    public void cancellingTheConsolesSaveIsNoError() throws Exception {
        Structure structure = RoundTrip.open(pdb("outpconsole"), "outpconsole");
        aRun(structure, new File(caver3(), RUN + "outpconsole"));
        File target = new File(RoundTrip.folder("saved"), "console.cws");
        RoundTrip.workspace.setSaved(false);
        int errors = errorLines();
        members();

        WorkspaceCommand command = new WorkspaceCommand();
        command.setParameters("save " + target.getAbsolutePath());
        command.execute();

        assertTrue("the command reports an error: " + command.getError(),
                command.getError() == null || command.getError().isEmpty());
        assertEquals("the cancel was logged as an ERROR:\n" + RoundTrip.linesWith("ERROR|"), errors, errorLines());
        assertTrue(RoundTrip.workspace.isLastSaveCancelled());
        assertFalse(RoundTrip.workspace.isSaved());
        assertFalse(target.exists());
        assertEquals(1, questions());
    }

    @Test
    public void savingWithoutTheMissingRunWritesTheWorkspace() throws Exception {
        Structure structure = RoundTrip.open(pdb("outpwithout"), "outpwithout");
        File missing = new File(caver3(), RUN + "outpwithout");
        aRun(structure, missing);
        File target = new File(RoundTrip.folder("saved"), "without.cws");
        RoundTrip.workspace.setSaved(false);
        AnsweringDialogs.saveWithoutMissingRuns = true;

        saveThroughTheAction(target);

        assertTrue("the save did not end", ModalDriver.waitUntil(
                () -> StatusDisplayer.getDefault().getStatusText().contains(target.getPath())));
        assertTrue(StatusDisplayer.getDefault().getStatusText(),
                StatusDisplayer.getDefault().getStatusText().startsWith("Workspace saved"));
        // the action sets the status first, then the saved flag
        assertTrue("the save did not mark the workspace saved", ModalDriver.waitUntil(RoundTrip.workspace::isSaved));
        assertTrue(target.isFile());
        assertOneQuestionNaming("Tunnels 1 of outpwithout (" + missing.getAbsolutePath() + ")");
        assertTrue(RoundTrip.logged("Saving the workspace without the CAVER output of Tunnels 1 of outpwithout"));
    }

    /**
     * A workspace saved without its run, loaded (its tunnels come from the stored state), saves again and loads again
     * with its tunnels: the save asks each time, and goes on when told to.
     */
    @Test
    public void aWorkspaceWhoseTunnelsCameFromTheStoredStateStillSaves() throws Exception {
        Structure structure = RoundTrip.open(pdb("outpstate"), "outpstate");
        aRun(structure, new File(caver3(), RUN + "outpstate"));
        AnsweringDialogs.saveWithoutMissingRuns = true;
        File first = new File(RoundTrip.folder("saved"), "state-1.cws");
        assertTrue(save(first));

        load(first);
        Structure loaded = RoundTrip.structure("outpstate");
        assertEquals("Tunnel 1", tunnels.getTunnelResults(loaded).get(0).getTunnels().get(0).getName());
        assertFalse(tunnels.getTunnelResults(loaded).get(0).getComputationDirectory().isDirectory());

        File second = new File(RoundTrip.folder("saved"), "state-2.cws");
        assertTrue("the workspace whose tunnels came from the stored state did not save", save(second));
        load(second);
        Structure reloaded = RoundTrip.structure("outpstate");
        assertEquals("Tunnel 1", tunnels.getTunnelResults(reloaded).get(0).getTunnels().get(0).getName());
        assertEquals(2, questions());
    }

    // ---- the session ----
    private static File caver3() {
        return new File(RoundTrip.home, "caver3");
    }

    private static File pdb(String name) throws Exception {
        return RoundTrip.writePdb(new File(RoundTrip.folder("structures/" + name), name + ".pdb"), false, 0);
    }

    private static String normalModes(String name) {
        return "normal modes of " + name + "\n";
    }

    /** A CAVER run's folder for the structure, as a computation leaves it. */
    private static File runFolder(String structureName) throws Exception {
        File folder = new File(caver3(), RUN + structureName);
        assertTrue(folder.mkdirs());
        Files.write(new File(folder, "tunnels.csv").toPath(), "tunnels of the run\n".getBytes(StandardCharsets.US_ASCII));
        return folder;
    }

    /** One tunnel result of one tunnel for the structure, computed into the given folder. */
    private static TunnelResult aRun(Structure structure, File folder) {
        TunnelResult result = new TunnelResult(1, new Site(structure, SiteSource.PDB), new HashSet<String>());
        result.setName("Tunnels 1");
        Tunnel tunnel = new Tunnel(1);
        tunnel.setName("Tunnel 1");
        result.addTunnel(tunnel);
        result.setComputationDirectory(folder);
        tunnels.addTunnelResult(structure, result);
        return result;
    }

    /**
     * The members of a save or a load, in the application's order: the structures, their tunnels, their data. As
     * RoundTrip.isolate does for the structure and workspace controllers, what a load's post-processing attached to the
     * tunnel controller (the renderer, which a test JVM cannot build) is taken off.
     */
    @SuppressWarnings("unchecked")
    private static void members() throws Exception {
        RoundTrip.isolate();
        Field listeners = TunnelController.class.getDeclaredField("tunnelEventListeners");
        listeners.setAccessible(true);
        ((List<?>) listeners.get(tunnels)).clear();
        RoundTrip.workspace.addWorkspaceListener(tunnels);
        RoundTrip.workspace.addWorkspaceListener(STRUCTURE_DATA);
    }

    private static boolean save(File target) throws Exception {
        members();
        return RoundTrip.workspace.save(target, false, true);
    }

    private static void saveThroughTheAction(File target) throws Exception {
        members();
        SwingUtilities.invokeLater(() -> new SaveWorkspaceAction().actionPerformed(null));
        Dialog save = ModalDriver.waitForTitle("Save Workspace File");
        ModalDriver.type(save, target.getAbsolutePath());
        ModalDriver.press(save, "Save");
    }

    /**
     * Opens the workspace into an emptied session, in a second after any earlier load's (a load's time suffix counts
     * seconds), and returns the time suffix of this load.
     */
    private static String load(File cws) throws Exception {
        forgetTheTunnels();
        RoundTrip.clearSession();
        SimpleDateFormat second = new SimpleDateFormat("yyyyMMddHHmmss");
        String earlier = second.format(new Date());
        while (second.format(new Date()).equals(earlier)) {
            Thread.sleep(50);
        }
        members();
        assertTrue("the load failed", RoundTrip.workspace.load(cws));
        return ((CrossPlatformWorkspaceManager) Lookup.getDefault().lookup(StructureDirectoryRegistry.class))
                .getCurrentWorkspaceTimestamp();
    }

    /** The tunnel controller forgets the session's tunnel results, as the removal of their structures makes it do. */
    @SuppressWarnings("unchecked")
    private static void forgetTheTunnels() throws Exception {
        Field results = TunnelController.class.getDeclaredField("tunnelResults");
        results.setAccessible(true);
        ((Map<Structure, List<TunnelResult>>) results.get(tunnels)).clear();
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        assertTrue("could not delete " + file, file.delete());
    }

    private static int questions() {
        int count = 0;
        for (String message : AnsweringDialogs.MESSAGES) {
            if (message.contains("CAVER output folder")) {
                count++;
            }
        }
        return count;
    }

    /** The ERROR lines of the application's log so far. */
    private static int errorLines() {
        int count = 0;
        for (String line : RoundTrip.log.lines) {
            if (line.startsWith("ERROR|")) {
                count++;
            }
        }
        return count;
    }

    /**
     * A save of the target cancelled in its question reads as cancelled: the status says so, no "failed" message
     * shows (its dialog would hold the status back until answered), no ERROR is logged since the given count.
     */
    private static void assertCancelledReadAsCancelled(File target, int errorsBefore) throws Exception {
        assertTrue("the status never named the target: " + ModalDriver.showingTitles(), ModalDriver.waitUntil(
                () -> StatusDisplayer.getDefault().getStatusText().contains(target.getPath())));
        assertEquals("Saving of workspace to file " + target.getPath() + " was cancelled.",
                StatusDisplayer.getDefault().getStatusText());
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            if (w instanceof Dialog && w.isShowing()) {
                assertFalse("a dialog shows after the cancel: " + ModalDriver.texts((Dialog) w),
                        ModalDriver.texts((Dialog) w).toString().contains("failed"));
            }
        }
        assertEquals("the cancel was logged as an ERROR:\n" + RoundTrip.linesWith("ERROR|"), errorsBefore, errorLines());
        assertTrue(RoundTrip.workspace.isLastSaveCancelled());
    }

    private static void assertOneQuestionNaming(String run) {
        assertEquals(AnsweringDialogs.MESSAGES.toString(), 1, questions());
        String question = AnsweringDialogs.MESSAGES.get(0);
        assertTrue(question, question.contains(run));
    }
}
