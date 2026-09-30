package cz.caver.nma.verification;

import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * The parts of the verification session that run without the window system: the save guard, the answer to
 * "Reload results?", the SESSION_CHECK line, and the start-up hook, which must do nothing without its property.
 * Every file is made in a temporary directory, never under user.home.
 */
public class VerificationSessionPartsTest {

    private File output;
    private File original;

    @Before
    public void folders() throws Exception {
        File root = Files.createTempDirectory("verification-session").toFile();
        output = new File(root, "session");
        assertTrue(output.mkdirs());
        File workspaces = new File(root, "workspace");
        assertTrue(workspaces.mkdirs());
        original = new File(workspaces, "NMAnalyst_study_H.cws");
        Files.write(original.toPath(), "original".getBytes(StandardCharsets.UTF_8));
    }

    private SessionGuard guard() {
        return new SessionGuard(output, Arrays.asList(original));
    }

    // ---- saves ---------------------------------------------------------------------------------------------------

    @Test
    public void aSaveInsideTheOutputFolderUnderABz12NameIsAllowed() {
        assertNull(guard().refusalFor(new File(output, "NMAnalyst_study_H_BZ12.cws")));
    }

    @Test
    public void aSaveOutsideTheOutputFolderIsRefused() {
        String refusal = guard().refusalFor(new File(original.getParentFile(), "NMAnalyst_study_H_BZ12.cws"));
        assertNotNull("a save next to the originals must be refused", refusal);
        assertTrue(refusal, refusal.contains("outside the output folder"));
    }

    @Test
    public void aSaveOverAnOriginalIsRefusedHoweverItsPathIsWritten() {
        assertNotNull(guard().refusalFor(original));
        File roundabout = new File(new File(original.getParentFile(), "../workspace"), original.getName());
        String refusal = guard().refusalFor(roundabout);
        assertNotNull("the original written with '..' is still the original", refusal);
        assertTrue(refusal, refusal.contains("original"));
    }

    @Test
    public void anOriginalInsideTheOutputFolderIsStillRefused() throws Exception {
        File inside = new File(output, "NMAnalyst_study_6_BZ12.cws");
        Files.write(inside.toPath(), "x".getBytes(StandardCharsets.UTF_8));
        SessionGuard guard = new SessionGuard(output, Arrays.asList(original, inside));
        assertNotNull(guard.refusalFor(inside));
    }

    @Test
    public void aSaveWithoutTheBz12MarkIsRefused() {
        assertNotNull(guard().refusalFor(new File(output, "NMAnalyst_study_H.cws")));
        assertNotNull(guard().refusalFor(output));
        assertNotNull(guard().refusalFor(null));
    }

    @Test
    public void sha256OfAKnownText() throws Exception {
        assertEquals("sha256 of \"original\"",
                "0682c5f2076f099c34cfdd15a9e063849ed437a49677e6fcc5b4198c76575be5", SessionGuard.sha256(original));
        assertEquals("absent", SessionGuard.sha256(new File(output, "none")));
    }

    // ---- "Reload results?" ---------------------------------------------------------------------------------------

    private static JDialog dialog(String title, JOptionPane pane) {
        return pane.createDialog(null, title);
    }

    @Test
    public void reloadResultsIsAnsweredNo() {
        JOptionPane pane = new JOptionPane("Do you want to use last computed results and avoid repetitive recomputation?",
                JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_OPTION);
        JDialog d = dialog(ReloadResultsAnswerer.TITLE, pane);
        try {
            assertTrue(ReloadResultsAnswerer.answerNo(d));
            assertEquals("the value the No button sets", JOptionPane.NO_OPTION, pane.getValue());
        } finally {
            d.dispose();
        }
    }

    @Test
    public void anyOtherDialogIsLeftAlone() {
        JOptionPane pane = new JOptionPane("Save changes?", JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_OPTION);
        JDialog d = dialog("Save workspace", pane);
        try {
            assertFalse(ReloadResultsAnswerer.answerNo(d));
            assertEquals(JOptionPane.UNINITIALIZED_VALUE, pane.getValue());
        } finally {
            d.dispose();
        }
    }

    // ---- SESSION_CHECK lines -------------------------------------------------------------------------------------

    @Test
    public void theSessionCheckLineHasSixFields() {
        String line = SessionCheck.compare("2", "clusteringThresholdSpinner", 2.5, 2.5).line();
        assertEquals("SESSION_CHECK 2 clusteringThresholdSpinner expected=2.5 read=2.5 PASS", line);
        assertEquals(6, line.split(" ").length);
    }

    @Test
    public void aDifferentValueFailsAndWhiteSpaceNeverSplitsAField() {
        String line = SessionCheck.compare("8d", "residues included", "[LYS 67 unticked]", null).line();
        assertEquals("SESSION_CHECK 8d residues_included expected=[LYS_67_unticked] read=null FAIL", line);
        assertEquals(6, line.split(" ").length);
    }

    @Test
    public void aRecordedReadingIsNeitherPassNorFail() {
        SessionCheck check = new SessionCheck("5", "snmv.dat", "run H", "saved", SessionCheck.Verdict.RECORDED, null);
        assertTrue(check.line().endsWith(" RECORDED"));
    }

    @Test
    public void aReadingThatCouldNotBeMadeIsNotReadAndNeverPass() {
        SessionCheck check = SessionCheck.notRead("2", "tunnelGraphListeners", 717, "class not found");
        assertEquals(SessionCheck.Verdict.NOT_READ, check.getVerdict());
        assertEquals("SESSION_CHECK 2 tunnelGraphListeners expected=717 read=NOT_READ NOT_READ", check.line());
        assertEquals(6, check.line().split(" ").length);
    }

    // ---- the header clicks' selection gesture --------------------------------------------------------------------

    /** What the chart panel's mouse listener receives from the session's click made with the given selection mask. */
    private static MouseEvent clickWith(int selectionMask) {
        JPanel panel = new JPanel();
        List<MouseEvent> clicked = new ArrayList<>();
        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                clicked.add(e);
            }
        });
        VerificationSession.click(panel, 5, 7, SessionUi.downMaskOf(selectionMask));
        assertEquals("one click reaches the listener", 1, clicked.size());
        return clicked.get(0);
    }

    @Test
    public void aSelectionClickPassesThePanelsOwnTestOnEveryPlatform() {
        // AbstractVisPanel's selectionMask is ALT_MASK on macOS and CTRL_MASK elsewhere; SingleNMAPanel and
        // CombineNMAPanel test (event.getModifiers() & selectionMask) == selectionMask
        for (int mask : new int[]{InputEvent.ALT_MASK, InputEvent.CTRL_MASK}) {
            MouseEvent e = clickWith(mask);
            assertEquals("mask " + mask, mask, e.getModifiers() & mask);
            assertEquals(MouseEvent.BUTTON1, e.getButton());
            assertEquals(5, e.getX());
            assertEquals(7, e.getY());
        }
    }

    @Test
    public void aCtrlClickIsNoAltClickAndTheReverse() {
        assertEquals(0, clickWith(InputEvent.CTRL_MASK).getModifiers() & InputEvent.ALT_MASK);
        assertEquals(0, clickWith(InputEvent.ALT_MASK).getModifiers() & InputEvent.CTRL_MASK);
    }

    @Test
    public void eachKeyMaskHasItsDownMask() {
        assertEquals(InputEvent.ALT_DOWN_MASK, SessionUi.downMaskOf(InputEvent.ALT_MASK));
        assertEquals(InputEvent.CTRL_DOWN_MASK, SessionUi.downMaskOf(InputEvent.CTRL_MASK));
        assertEquals(InputEvent.META_DOWN_MASK, SessionUi.downMaskOf(InputEvent.META_MASK));
        assertEquals(InputEvent.SHIFT_DOWN_MASK, SessionUi.downMaskOf(InputEvent.SHIFT_MASK));
        assertEquals(InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK,
                SessionUi.downMaskOf(InputEvent.CTRL_MASK | InputEvent.SHIFT_MASK));
    }

    // ---- the plan -------------------------------------------------------------------------------------------------

    @Test
    public void withoutThePlanPropertyTheFullPlanRuns() {
        assertEquals(SessionPlan.F, SessionPlan.from(null));
        assertEquals(SessionPlan.F, SessionPlan.from("  "));
    }

    @Test
    public void eachPlanIsSelectedByItsName() {
        assertEquals(SessionPlan.G1, SessionPlan.from("G1"));
        assertEquals(SessionPlan.G2, SessionPlan.from("g2"));
        assertEquals(SessionPlan.G1B, SessionPlan.from(" G1b "));
        assertEquals(SessionPlan.S1, SessionPlan.from("S1"));
        assertEquals(SessionPlan.F, SessionPlan.from("F"));
    }

    @Test
    public void anUnknownPlanIsRefusedNotRunAsTheFullOne() {
        assertNull(SessionPlan.from("G3"));
        assertNull(SessionPlan.from("full"));
    }

    // ---- the tunnel, chosen by its result's folder and its name ---------------------------------------------------

    @Test
    public void theStudysTunnelIsTheOneOfItsFolder() {
        TunnelChoice study = new TunnelChoice("out_20260815230618_outp", "tun_cl_025_1");
        assertTrue(study.matches("out_20260815230618_outp", "tun_cl_025_1"));
        assertFalse("another set's tunnel of the same name", study.matches("out_20260815224329_outp", "tun_cl_025_1"));
        assertFalse(study.matches("out_20260815230618_outp", "tun_cl_002_1"));
        assertFalse(study.matches(null, "tun_cl_025_1"));
    }

    @Test
    public void aLoadsCopyOfTheFolderStillMatchesButNoOtherSuffix() {
        TunnelChoice study = new TunnelChoice("out_20260815230618_outp", "tun_cl_025_1");
        assertTrue(study.matches("out_20260815230618_outp_20260930152732", "tun_cl_025_1"));
        assertFalse(study.matches("out_20260815230618_outp_2026093015273", "tun_cl_025_1"));
        assertFalse(study.matches("out_20260815230618_outp_x", "tun_cl_025_1"));
    }

    @Test
    public void aTunnelOfASeparatedSetIsChosenByThatSetNotByAFolder() {
        // round BZ apply 15: the golden tunnel belongs to a set of separated tunnels loaded from a PDB, whose result has
        // no computation directory
        TunnelChoice golden = TunnelChoice.separated("outp_tun_cl_002_1");
        assertTrue(golden.matches(null, "outp_tun_cl_002_1"));
        assertFalse("a CAVER result's tunnel of the same name", golden.matches("out_20260815224118_outp", "outp_tun_cl_002_1"));
        assertFalse(golden.matches(null, "outp_tun_cl_003_1"));
        assertFalse("a folder choice never takes a separated set's tunnel",
                new TunnelChoice("outp_20260927181756", "outp_tun_cl_002_1").matches(null, "outp_tun_cl_002_1"));
    }

    // ---- when the load's base fill ran against the trajectory's store swap -------------------------------------------

    @Test
    public void theLoadTimingSaysWhichCameFirst() {
        assertEquals("base fill started 12 ms before the store swap", LoadTiming.describe(1000L, 1012L));
        assertEquals("base fill started 5 ms after the store swap", LoadTiming.describe(2005L, 2000L));
        assertEquals("base fill started 0 ms before the store swap", LoadTiming.describe(3000L, 3000L));
    }

    @Test
    public void aLoadWithoutTrajectoryOrWithoutFillSaysSo() {
        assertEquals("no trajectory store swap at this load", LoadTiming.describe(1000L, null));
        assertEquals("no base fill logged at this load", LoadTiming.describe(null, null));
    }

    @Test
    public void aTrajectoryLoadWithoutAnSnmvFileSaysTheLoaderFilledTheBase() {
        // since 712e3a930 the loader fills the base before the swap without a log line (round BZ apply 18)
        assertEquals("no SNMV file: the loader filled the base before the store swap, without a log line",
                LoadTiming.describe(null, 1000L));
    }

    @Test
    public void onlyAStaticStructuresFingerprintCarriesTheFrameZeroNote() {
        assertEquals("a static structure's frame 0 is its only one", VerificationSession.fingerprintNote(
                "static structure: atoms 3173, at frame 0 3173, structure snapshots 1"));
        assertNull(VerificationSession.fingerprintNote(
                "all loaded positions: atoms 3173, at frame 0 0, structure snapshots 17"));
        assertNull(VerificationSession.fingerprintNote(
                "mixed: atoms 3173, at frame 0 100 (serials 3074-3173), structure snapshots 17"));
        assertNull(VerificationSession.fingerprintNote("no base for the structure"));
    }

    // ---- the log observer skips the script's own lines -------------------------------------------------------------

    @Test
    public void theScriptsOwnLinesAreNotCounted() {
        assertTrue(SessionRecorder.isOwnLogLine(
                "[15:27:57][INFO][NMAnalyst.VerificationSession]: SESSION_CHECK 2 x expected=0 read=0 RECORDED  # 'Default (gray)'"));
        assertFalse(SessionRecorder.isOwnLogLine(
                "[15:28:01][WARN][com.caversoft.tunnel.util.TunnelUtils]: Default (gray) color returned for tunnel t"));
        assertFalse("a line that only quotes the logger's name in its message",
                SessionRecorder.isOwnLogLine("[15:28:01][INFO][cz.caver.nma.NMAController]: see [NMAnalyst.VerificationSession]"));
        assertFalse(SessionRecorder.isOwnLogLine("no header at all"));
    }

    // ---- the start-up hook ---------------------------------------------------------------------------------------

    @Test
    public void withoutThePropertyTheHookDoesNothing() {
        List<File> started = new ArrayList<>();
        assertFalse(VerificationSessionHook.start(null, started::add));
        assertFalse(VerificationSessionHook.start("", started::add));
        assertFalse(VerificationSessionHook.start("   ", started::add));
        assertTrue("nothing may be started without the property", started.isEmpty());
    }

    @Test
    public void theHooksRunDoesNothingWhenThePropertyIsNotSet() throws Exception {
        String before = System.getProperty(VerificationSessionHook.PROPERTY);
        System.clearProperty(VerificationSessionHook.PROPERTY);
        try {
            new VerificationSessionHook().run();
            Thread.sleep(50);
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                assertFalse("the session thread must not start", "NMA-VerificationSession".equals(t.getName()));
            }
        } finally {
            if (before != null) {
                System.setProperty(VerificationSessionHook.PROPERTY, before);
            }
        }
    }

    @Test
    public void withThePropertyTheHookHandsOverTheOutputFolder() {
        List<File> started = new ArrayList<>();
        assertTrue(VerificationSessionHook.start(" " + output.getPath() + " ", started::add));
        assertEquals(Arrays.asList(output), started);
    }
}
