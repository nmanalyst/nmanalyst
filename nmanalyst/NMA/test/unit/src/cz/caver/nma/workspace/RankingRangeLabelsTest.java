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
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Wherever a range ranking's order is named, the text names the range; with the whole tunnel every text is as before.
 * The window's texts (the two combos' items and tooltips, the Computed for label, the status line, the beyond-range
 * notice), the RANK_DUMP header in Locale.ROOT, and the log lines that name the ranking (settings, the range's own
 * line, the summary, store, display, the tunnel switch). The save's and reopen's lines are in
 * {@link SphereRangeSaveReopenTest}.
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
        assertEquals("Avg overlap", SingleNMATopComponent.rankingItemText("Avg overlap", null));
        assertEquals("Avg overlap, spheres 38 to 55", SingleNMATopComponent.rankingItemText("Avg overlap", OUTER));
        assertEquals("Mode number", SingleNMATopComponent.rankingItemText("Mode number", OUTER));
        assertEquals("Enhance", SingleNMATopComponent.rankingItemText("Enhance", OUTER));
        assertEquals("Default", SingleNMATopComponent.rankingItemText("Default", OUTER));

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

    @Test
    public void theRankDumpHeaderNamesTheRangeInLocaleRoot() throws Exception {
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

    private static boolean has(List<String> lines, String fragment) {
        for (String line : lines) {
            if (line.contains(fragment)) {
                return true;
            }
        }
        return false;
    }
}
