package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.SuggestRangeNotice;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.computation.SphereRangeRefusedException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.ComboPopup;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Wherever a range ranking's order is named, the text names the range; with the whole tunnel every text is as before.
 * The texts the window builds, by its text helpers (the two combos' tooltips, the Computed for label, the status line,
 * the beyond-range notice) and by the two combos' own renderer, open and closed, with the open list measured again when
 * the range changed; the window's handling of a refused range (its log line); the RANK_DUMP header and its range field
 * in Locale.ROOT; and the log lines that name the ranking (settings, the range's own line, the summary, store, display,
 * the tunnel switch, a tunnel's clear). Not exercised here: when the window refreshes its tooltips, and the RANK_DUMP
 * line as logRankedScoreDump joins it. The save's and reopen's lines are in {@link SphereRangeSaveReopenTest}.
 */
public class RankingRangeLabelsTest {

    private static final SphereRange OUTER = SphereRange.of(38, 55);

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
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
    public void theWindowsTextsNameTheRangeAndTheWholeTunnelsReadAsBefore() throws Exception {
        // the two combos' items: the closed box (open false) keeps one line; the open list shows a range's entry on two
        // lines (apply 212); with the whole tunnel every item reads as before, open or closed
        for (boolean open : new boolean[]{false, true}) {
            for (String item : Arrays.asList("Mode number", "Avg overlap", "Enhance", "Default")) {
                assertEquals("whole tunnel, open " + open, item, SingleNMATopComponent.rankingItemText(item, null, open));
            }
            for (String item : Arrays.asList("Mode number", "Enhance", "Default")) {
                assertEquals("a range, open " + open, item, SingleNMATopComponent.rankingItemText(item, OUTER, open));
            }
        }
        assertEquals("Avg overlap, spheres 38 to 55", SingleNMATopComponent.rankingItemText("Avg overlap", OUTER, false));
        assertEquals("<html>Avg overlap<br>spheres 38 to 55</html>", SingleNMATopComponent.rankingItemText("Avg overlap", OUTER, true));

        assertEquals("Order the chart columns by mode number, average overlap, or enhancement.",
                SingleNMATopComponent.rankingTooltip(true, null));
        assertEquals("Color the chart column headers by default, average overlap, or enhancement.",
                SingleNMATopComponent.rankingTooltip(false, null));
        assertEquals("Order the chart columns by mode number, average overlap over spheres 38 to 55, or enhancement.",
                SingleNMATopComponent.rankingTooltip(true, OUTER));
        assertEquals("Color the chart column headers by default, average overlap over spheres 38 to 55, or enhancement.",
                SingleNMATopComponent.rankingTooltip(false, OUTER));

        assertEquals("<html><font color='#707070'>Computed for:</font> <b>tun_cl_025_1</b></html>",
                SingleNMATopComponent.computedForText("tun_cl_025_1", null));
        assertEquals("<html><font color='#707070'>Computed for:</font> <b>tun_cl_025_1</b><br>"
                + "<font color='#707070'>ranked over</font> spheres 38 to 55</html>",
                SingleNMATopComponent.computedForText("tun_cl_025_1", OUTER));
        assertEquals("<html><font color='#707070'>Computed for:</font> —</html>", SingleNMATopComponent.computedForText(null, OUTER));

        assertEquals("Composition suggestions completed for outp [Full SC]",
                SingleNMATopComponent.suggestStatusText("outp", " [Full SC]", null, ""));
        assertEquals("Composition suggestions completed for outp [Full SC]. Ranked among the first 6 but not displayed: x",
                SingleNMATopComponent.suggestStatusText("outp", " [Full SC]", null, "Ranked among the first 6 but not displayed: x"));
        assertEquals("Composition suggestions completed for outp [Full SC] over spheres 38 to 55",
                SingleNMATopComponent.suggestStatusText("outp", " [Full SC]", OUTER, ""));

        List<Integer> ranked = Arrays.asList(61, 64, 134, 199, 217, 21);
        SuggestRangeNotice notice = SuggestRangeNotice.of(ranked, 6, 130);
        assertEquals(notice.text(), notice.text(null));
        assertTrue(notice.text(), notice.text().startsWith("Ranked among the first 6 but not displayed: mode 134 (rank 3)"));
        assertEquals(notice.text().replace("Ranked among the first 6 but", "Ranked among the first 6 over spheres 38 to 55 but"),
                notice.text(OUTER));
        assertEquals("", SuggestRangeNotice.of(ranked, 6, 300).text(OUTER));
    }

    /**
     * (S5, F2) The Computed for label names the range only while the ranking orders the columns (Column order "Avg
     * overlap") or colours their headers (Header color "Avg overlap"): with Mode number and the default colours, or with
     * Enhance, no range is named, since the chart's order is not the ranking's.
     */
    @Test
    public void theComputedForLabelNamesTheRangeOnlyWhileTheRankingOrdersOrColoursTheChart() {
        assertTrue(SingleNMATopComponent.rankingInUse(true, true, NMAController.HeaderColorMode.NONE));
        assertTrue(SingleNMATopComponent.rankingInUse(false, false, NMAController.HeaderColorMode.AVG_OVERLAP));
        assertTrue(SingleNMATopComponent.rankingInUse(true, false, NMAController.HeaderColorMode.AVG_OVERLAP));
        assertFalse("Mode number, default colours", SingleNMATopComponent.rankingInUse(false, false, NMAController.HeaderColorMode.NONE));
        assertFalse("Enhance order", SingleNMATopComponent.rankingInUse(true, false, NMAController.HeaderColorMode.NONE));
        assertFalse("Enhance colours", SingleNMATopComponent.rankingInUse(false, false, NMAController.HeaderColorMode.ENHANCE));
        assertFalse("the avg-overlap flag without sorting", SingleNMATopComponent.rankingInUse(false, true, NMAController.HeaderColorMode.NONE));
    }

    /**
     * (S5, F1) The beyond-range notice speaks of the ranking on screen, so it names that ranking's own range whatever its
     * age: a run that stored nothing leaves an older range ranking shown, and the notice about its order names it.
     */
    @Test
    public void theNoticeNamesTheShownRankingsOwnRangeWhateverItsAge() throws Exception {
        java.lang.reflect.Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        Structure s = (Structure) ((sun.misc.Unsafe) u.get(null)).allocateInstance(Structure.class);
        SuggestionResult older = new SuggestionResult.Builder().structure(s).tunnelInternalId(1).tunnelName("t")
                .rankedModes(new java.util.LinkedHashMap<cz.caver.nma.model.NMA, Double>()).computationTimestamp(1L)
                .sphereRange(OUTER).build();
        SuggestRangeNotice notice = SuggestRangeNotice.of(Arrays.asList(61, 64, 134, 199, 217, 21), 6, 130);
        assertEquals(notice.text(OUTER), SingleNMATopComponent.suggestNoticeText(notice, older));
        assertTrue(SingleNMATopComponent.suggestNoticeText(notice, older).contains("over spheres 38 to 55"));
        SuggestionResult whole = new SuggestionResult.Builder().structure(s).tunnelInternalId(1).tunnelName("t")
                .rankedModes(new java.util.LinkedHashMap<cz.caver.nma.model.NMA, Double>()).computationTimestamp(1L).build();
        assertEquals(notice.text(), SingleNMATopComponent.suggestNoticeText(notice, whole));
        assertEquals(notice.text(), SingleNMATopComponent.suggestNoticeText(notice, null));
    }

    /**
     * (apply 212) The combos' own renderer, built as the window builds it (here with its own range and usable inputs):
     * the closed box (index -1) keeps one line, "Avg
     * overlap, spheres 38 to 55"; the open list (index 0 and up) shows a range ranking's entry on two lines, "Avg
     * overlap" and "spheres 38 to 55" under it, about twice a one-line row's height; every other item, and every item
     * with the whole tunnel, reads and measures as before, open or closed.
     */
    @Test
    public void theOpenListShowsTheRangeOnASecondLineAndTheClosedBoxKeepsOneLine() throws Exception {
        AtomicReference<SphereRange> range = new AtomicReference<>();
        SingleNMATopComponent.ModeOptionRenderer renderer = new SingleNMATopComponent.ModeOptionRenderer(range::get, v -> true);
        List<String> problems = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            JList<String> list = new JList<>(new String[]{"Mode number", "Avg overlap", "Enhance"});
            int oneLine = row(renderer, list, "Mode number", 0).getPreferredSize().height;
            for (int index : new int[]{-1, 0, 1, 2}) {
                for (String item : Arrays.asList("Mode number", "Avg overlap", "Enhance")) {
                    JLabel l = row(renderer, list, item, index);
                    if (!item.equals(l.getText()) || l.getPreferredSize().height != oneLine) {
                        problems.add("whole tunnel, index " + index + ": " + l.getText() + ", " + l.getPreferredSize().height);
                    }
                }
            }
            range.set(OUTER);
            JLabel closed = row(renderer, list, "Avg overlap", -1);
            if (!"Avg overlap, spheres 38 to 55".equals(closed.getText()) || closed.getPreferredSize().height != oneLine) {
                problems.add("closed: " + closed.getText() + ", " + closed.getPreferredSize().height + " against " + oneLine);
            }
            JLabel open = row(renderer, list, "Avg overlap", 1);
            int two = open.getPreferredSize().height;
            if (!"<html>Avg overlap<br>spheres 38 to 55</html>".equals(open.getText()) || two < 1.6 * oneLine || two > 2.6 * oneLine) {
                problems.add("open: " + open.getText() + ", " + two + " against one line " + oneLine);
            }
            for (String item : Arrays.asList("Mode number", "Enhance")) {
                JLabel l = row(renderer, list, item, 0);
                if (!item.equals(l.getText()) || l.getPreferredSize().height != oneLine) {
                    problems.add("a range, " + item + ": " + l.getText() + ", " + l.getPreferredSize().height);
                }
            }
        });
        assertEquals(new ArrayList<String>(), problems);
    }

    /**
     * (apply 212) The open list measures its rows again when it opens after the shown ranking's range changed. A list
     * keeps its rows' heights until its model, renderer or font changes, and the range changes none of them: without
     * this the list opened after a range ranking would draw the two-line entry in a one-line row, cut. So: measured with
     * the whole tunnel, every row one line, and opened twice with it, the renderer never replaced; opened with a range,
     * "Avg overlap" two lines and the others one; opened with the whole tunnel again, one line. The opening is the
     * combo's own event (fired here, no window on the screen); the window's other way in, its refresh of the ranking's
     * texts, calls the same step and is not exercised here.
     */
    @Test
    public void theOpenListMeasuresItsRowsAgainWhenTheRangeChanged() throws Exception {
        AtomicReference<SphereRange> range = new AtomicReference<>();
        int[] h = new int[7];
        Object[] kept = new Object[2];
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<String> box = new JComboBox<>(new String[]{"Mode number", "Avg overlap", "Enhance"});
            box.setRenderer(new SingleNMATopComponent.ModeOptionRenderer(range::get, v -> true));
            SingleNMATopComponent.remeasureListOnOpen(box);
            JList<?> list = ((ComboPopup) box.getUI().getAccessibleChild(box, 0)).getList();
            h[0] = list.getCellBounds(0, 0).height;
            h[1] = list.getCellBounds(1, 1).height;
            kept[0] = box.getRenderer();
            box.firePopupMenuWillBecomeVisible();
            box.firePopupMenuWillBecomeVisible();
            kept[1] = box.getRenderer();
            range.set(OUTER);
            box.firePopupMenuWillBecomeVisible();
            h[2] = list.getCellBounds(0, 0).height;
            h[3] = list.getCellBounds(1, 1).height;
            h[4] = list.getCellBounds(2, 2).height;
            range.set(null);
            box.firePopupMenuWillBecomeVisible();
            h[5] = list.getCellBounds(1, 1).height;
            h[6] = list.getCellBounds(0, 0).height;
        });
        String all = Arrays.toString(h);
        assertSame("the whole tunnel throughout: the renderer never replaced", kept[0], kept[1]);
        assertEquals("whole tunnel, one line each: " + all, h[0], h[1]);
        assertTrue("a range: Avg overlap on two lines: " + all, h[3] > 1.6 * h[0] && h[3] < 2.6 * h[0]);
        assertEquals("a range: the other rows one line: " + all, h[0], h[2]);
        assertEquals("a range: the other rows one line: " + all, h[0], h[4]);
        assertEquals("the whole tunnel again: one line: " + all, h[0], h[5]);
        assertEquals("the whole tunnel again: one line: " + all, h[0], h[6]);
    }

    /**
     * (apply 212, from the review) An open list stays open: a new renderer closes an open list, so while the list shows,
     * a change of the range replaces nothing; the list is measured again when it next opens. The list's showing is the
     * combo's own question to its look and feel, answered here by a stand-in (no window on the screen).
     */
    @Test
    public void anOpenListIsNotReplacedWhileItShows() throws Exception {
        AtomicReference<SphereRange> range = new AtomicReference<>();
        boolean[] open = {false};
        Object[] r = new Object[3];
        Method remeasure = SingleNMATopComponent.class.getDeclaredMethod("remeasureList", JComboBox.class);
        remeasure.setAccessible(true);
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                JComboBox<String> box = new JComboBox<>(new String[]{"Mode number", "Avg overlap", "Enhance"});
                box.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
                    @Override
                    @SuppressWarnings("rawtypes")
                    public boolean isPopupVisible(JComboBox c) {
                        return open[0];
                    }
                });
                box.setRenderer(new SingleNMATopComponent.ModeOptionRenderer(range::get, v -> true));
                SingleNMATopComponent.remeasureListOnOpen(box);
                r[0] = box.getRenderer();
                range.set(OUTER);
                open[0] = true;
                remeasure.invoke(null, box);
                r[1] = box.getRenderer();
                open[0] = false;
                box.firePopupMenuWillBecomeVisible();
                r[2] = box.getRenderer();
            } catch (Exception e) {
                thrown[0] = e;
            }
        });
        assertNull(String.valueOf(thrown[0]), thrown[0]);
        assertSame("not replaced while the list shows", r[0], r[1]);
        assertNotSame("replaced when the list next opens", r[1], r[2]);
    }

    /**
     * (apply 212, from the review) A range change met off the screen thread (the window's refresh can be called from a
     * listener on another thread) replaces the renderer on the screen thread: while the screen thread is held, the
     * renderer is the old one; once it runs, the new one.
     */
    @Test
    public void aRangeChangeMetOffTheScreenThreadIsMeasuredOnIt() throws Exception {
        AtomicReference<SphereRange> range = new AtomicReference<>();
        @SuppressWarnings("unchecked")
        JComboBox<String>[] box = new JComboBox[1];
        SwingUtilities.invokeAndWait(() -> {
            box[0] = new JComboBox<>(new String[]{"Mode number", "Avg overlap", "Enhance"});
            box[0].setRenderer(new SingleNMATopComponent.ModeOptionRenderer(range::get, v -> true));
        });
        Object before = box[0].getRenderer();
        range.set(OUTER);
        Method remeasure = SingleNMATopComponent.class.getDeclaredMethod("remeasureList", JComboBox.class);
        remeasure.setAccessible(true);
        java.util.concurrent.CountDownLatch held = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            held.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        assertTrue("the screen thread held", held.await(30, TimeUnit.SECONDS));
        Object whileHeld;
        try {
            remeasure.invoke(null, box[0]);
            whileHeld = box[0].getRenderer();
        } finally {
            release.countDown();
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        assertSame("not replaced off the screen thread", before, whileHeld);
        assertNotSame("replaced on the screen thread", before, box[0].getRenderer());
    }

    /**
     * (apply 212, F4) "Cleared suggestion result for tunnel ID" is logged only for a tunnel that shows a ranking, as
     * before the range option: with ten tunnels ranked over the whole tunnel and one of them ranked again, the oldest
     * tunnel's ranking is no longer shown (the limit of ten), and removing that tunnel logs no such line.
     */
    @Test
    public void aClearIsLoggedOnlyForATunnelThatShowsARanking() throws Exception {
        Structure s = (Structure) unsafe().allocateInstance(Structure.class);
        Method store = NMAController.class.getDeclaredMethod("storeSuggestionResult", SuggestionResult.class);
        store.setAccessible(true);
        try {
            for (int t = 1; t <= 10; t++) {
                store.invoke(NetworkFixture.nma, ranking(s, t, t, null));
            }
            // tunnel 2 ranked again: at the limit the oldest ranking, tunnel 1's, is no longer shown
            store.invoke(NetworkFixture.nma, ranking(s, 2, 11, null));
            assertNull("tunnel 1 shows no ranking", NetworkFixture.nma.getSuggestionResult(s, 1));
            int from = RoundTrip.log.lines.size();
            NetworkFixture.nma.clearSuggestionResult(s, 1);
            NetworkFixture.nma.clearSuggestionResult(s, 2);
            List<String> lines = new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()));
            assertFalse("no line for tunnel 1, which showed none: " + lines, endsWith(lines, "Cleared suggestion result for tunnel ID: 1"));
            assertTrue("tunnel 2's line: " + lines, endsWith(lines, "Cleared suggestion result for tunnel ID: 2"));
        } finally {
            NetworkFixture.nma.clearAllSuggestionResults(s);
        }
    }

    /**
     * (apply 212, F9) A refused range is logged once, at WARN, where it is refused: the controller's line. The window,
     * which shows the refusal on the status line, logs it no more. Here the refusal before the run (a range beyond the
     * tunnel), then the window's own handling of the failed request, as the window's completion step calls it.
     */
    @Test
    public void aRefusedRangeIsLoggedOnce() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("labels_refused");
        int from = RoundTrip.log.lines.size();
        Throwable failure = null;
        try {
            NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, p.tunnel,
                    SuggestSphereRangeTest.with(SuggestSphereRangeTest.CALPHA, SphereRange.of(50, 56))).get(60, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            failure = e.getCause() == null ? e : e.getCause();
        }
        assertNotNull("refused", failure);
        SphereRangeRefusedException refused = SphereRangeRefusedException.in(failure);
        assertNotNull("the refusal: " + failure, refused);
        SingleNMATopComponent window = (SingleNMATopComponent) unsafe().allocateInstance(SingleNMATopComponent.class);
        Method handle = SingleNMATopComponent.class.getDeclaredMethod("handleSuggestionError", Throwable.class,
                Structure.class, String.class);
        handle.setAccessible(true);
        final Throwable given = failure;
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                handle.invoke(window, given, p.structure, "composition");
            } catch (Exception e) {
                thrown[0] = e;
            }
        });
        assertNull("the window's handling: " + thrown[0], thrown[0]);
        List<String> withIt = new ArrayList<>();
        for (String line : RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size())) {
            if (line.contains(refused.getMessage())) {
                withIt.add(line);
            }
        }
        assertEquals("logged once: " + withIt, 1, withIt.size());
        assertTrue(withIt.get(0), withIt.get(0).startsWith("WARN|"));
    }

    /**
     * The RANK_DUMP header (rankDumpHeader) and its range field (rankDumpRangeField), each in Locale.ROOT under a
     * default locale that writes a decimal comma; the line logRankedScoreDump joins from them is not exercised here.
     */
    @Test
    public void theRankDumpHeaderAndItsRangeFieldAreWrittenInLocaleRoot() throws Exception {
        Locale was = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("nb", "NO"));
            Method header = NMAController.class.getDeclaredMethod("rankDumpHeader", String.class, String.class, int.class,
                    String.class, float.class, int.class, int.class, int.class, String.class);
            header.setAccessible(true);
            String base = (String) header.invoke(null, "outp", "tun_cl_025_1", 60, "FULL_SC", 5.0f, 0, 0, 1209, "both");
            Method field = NMAController.class.getDeclaredMethod("rankDumpRangeField", SphereRange.class);
            field.setAccessible(true);
            assertEquals("", field.invoke(null, (Object) null));
            assertEquals(" | sphereRange=38-55", field.invoke(null, OUTER));
            assertTrue(base, base.contains("amplitude=5.000000e+00"));
        } finally {
            Locale.setDefault(was);
        }
    }

    @Test
    public void theLogLinesNameTheRangeAndTheWholeTunnelsReadAsBefore() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("labels_log");
        String tunnel = p.tunnel.getName();
        int from = RoundTrip.log.lines.size();
        SuggestionResult whole = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.CALPHA);
        List<String> wholeLines = new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()));
        assertTrue(wholeLines.toString(), has(wholeLines, "Suggestion settings: SuggestionSettings[mode=CALPHA_ONLY]"));
        assertTrue(has(wholeLines, "Stored suggestion result for " + p.structure.getName() + ", tunnel " + tunnel + " (ID: "
                + p.tunnel.getInternalId() + ")"));
        assertFalse("no line names a sphere range with the whole tunnel: " + wholeLines, has(wholeLines, "spheres 0 to")
                || has(wholeLines, "SuggestionSettings[mode=CALPHA_ONLY, spheres=") || has(wholeLines, "Suggest ranking over")
                || has(wholeLines, "), spheres "));
        assertFalse(whole.getLogSummary(), whole.getLogSummary().contains("Spheres:"));

        from = RoundTrip.log.lines.size();
        SuggestionResult range = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(SuggestSphereRangeTest.CALPHA, OUTER));
        NetworkFixture.nma.getReturnSortedMapByStruct(p.structure);
        List<String> lines = new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()));
        List<String> missing = new ArrayList<>();
        for (String expected : Arrays.asList(
                "Suggestion settings: SuggestionSettings[mode=CALPHA_ONLY, spheres=38 to 55]",
                "Suggest ranking over spheres 38 to 55 of the 56 spheres of " + tunnel,
                "Stored suggestion result for " + p.structure.getName() + ", tunnel " + tunnel + " (ID: "
                + p.tunnel.getInternalId() + "), spheres 38 to 55",
                "Displaying suggestion results for tunnel: " + tunnel + ", spheres 38 to 55 (computed")) {
            if (!has(lines, expected)) {
                missing.add(expected);
            }
        }
        assertTrue(range.getLogSummary(), range.getLogSummary().contains("| Tunnel: " + tunnel + " (56 spheres) | Spheres: 38 to 55\n"));

        // the tunnel switch: away to another tunnel and back
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        Tunnel other = SuggestSphereRangeTest.withTunnel(p, "tun_labels_other", spheres);
        from = RoundTrip.log.lines.size();
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        SuggestSphereRangeTest.drain();
        // the tunnel controller's event, as the window's tunnel list sends it (the harness delivers none)
        javax.swing.SwingUtilities.invokeAndWait(NetworkFixture.nma::activeTunnelSetsChanged);
        SuggestSphereRangeTest.drain();
        List<String> back = new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()));
        if (!has(back, "Found cached suggestion results for tunnel '" + tunnel + "', spheres 38 to 55 (computed")
                && !has(back, "Using cached suggestion results for tunnel: " + tunnel + ", spheres 38 to 55")) {
            missing.add("the switch back names the range: " + back);
        }
        assertTrue(other.getName(), other.getInternalId() != p.tunnel.getInternalId());
        assertEquals(new ArrayList<String>(), missing);
    }

    private static JLabel row(SingleNMATopComponent.ModeOptionRenderer renderer, JList<String> list, String item, int index) {
        return (JLabel) renderer.getListCellRendererComponent(list, item, index, false, false);
    }

    private static SuggestionResult ranking(Structure s, int tunnel, long timestamp, SphereRange range) {
        return new SuggestionResult.Builder().structure(s).tunnelInternalId(tunnel).tunnelName("t" + tunnel)
                .rankedModes(new java.util.LinkedHashMap<cz.caver.nma.model.NMA, Double>()).computationTimestamp(timestamp)
                .sphereRange(range).build();
    }

    private static sun.misc.Unsafe unsafe() throws Exception {
        java.lang.reflect.Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        return (sun.misc.Unsafe) u.get(null);
    }

    private static boolean endsWith(List<String> lines, String end) {
        for (String line : lines) {
            if (line.endsWith(end)) {
                return true;
            }
        }
        return false;
    }

    private static boolean has(List<String> lines, String fragment) {
        for (String line : lines) {
            if (line.contains(fragment)) {
                return true;
            }
        }
        return false;
    }
}
