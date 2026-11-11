package cz.caver.nma;

import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.gui.CombineNMAPanel;
import cz.caver.nma.gui.CombineNMAPlot;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.nma.model.NMACombination;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.jfree.chart.JFreeChart;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * T46 (B2d): the CNMV window's conformer button is disabled while its structure's gate ranking runs, as the rank button
 * is, and enabled again when the ranking ends, finished or stopped. The real window (allocated by the fixture) over the
 * real controller's ranking work; the chart shows the fixture's combination selected, with a clean gate peak.
 */
public class CnmvConformerButtonTest {

    private CnmvWindowFixture f;

    @BeforeClass
    public static void install() throws Exception {
        CnmvWindowFixture.install();
    }

    @Before
    public void chartOnScreen() throws Exception {
        f = new CnmvWindowFixture();
    }

    @After
    public void dispose() {
        if (f != null) {
            f.dispose();
        }
    }

    @Test
    public void theConformerButtonWaitsForItsStructuresRanking() throws Exception {
        // the shown column's signs (a column has its own), and a clean gate peak for it, so that the button may compute
        List<Float> signs = new ArrayList<>();
        for (int k = 0; k < f.combination.getNmaSet().size(); k++) {
            signs.add(1f);
        }
        f.combination.setPhases(signs);
        StorableGateScanRow row = new StorableGateScanRow();
        row.key = GateScanTable.foldedKey(f.combination);
        row.peakCoeff = 2.5;
        row.cleanInWindow = Boolean.TRUE;
        GateScanTable empty = CnmvWindowFixture.gateTable(CnmvWindowFixture.TUNNEL, CnmvWindowFixture.CAVER_ID);
        CnmvWindowFixture.controller.setGateScanTableByStruct(f.structure,
                new GateScanTable(empty.getProvenance(), Collections.singletonList(row)));

        CombineNMATopComponent window = f.buildWindow();
        JButton conformer = new JButton();
        JLabel readout = new JLabel();
        CnmvWindowFixture.set(window, "computeConformerTrajectoryButton", conformer);
        CnmvWindowFixture.set(window, "conformerAmplitudeReadout", readout);
        CnmvWindowFixture.set(window, "combineNMAPanel1", shown(f.combination));

        List<Boolean> states = new ArrayList<>();
        refresh(window);
        GateScanLookup.Result resolved = GateScanLookup.resolve(f.combination);
        assertTrue("the shown column can compute before any ranking (" + readout.getText() + "; row " + resolved.hasRow()
                + ", " + resolved.unavailableReason + ", key " + row.key + ", matches " + GateScanLookup.tableMatchesChart(f.combination)
                + ")", conformer.isEnabled());
        states.add(conformer.isEnabled());
        // a ranking of the structure starts (the rank button registers its work, then the window refreshes)
        ComputationHandle finished = CnmvWindowFixture.controller.startGateRankingWork(f.structure);
        refresh(window);
        states.add(conformer.isEnabled());
        // it ends, finished (its task's listener refreshes the window)
        CnmvWindowFixture.controller.endGateRankingWork(f.structure, finished);
        refresh(window);
        states.add(conformer.isEnabled());
        // another, stopped by its bar's Cancel
        ComputationHandle stopped = CnmvWindowFixture.controller.startGateRankingWork(f.structure);
        refresh(window);
        states.add(conformer.isEnabled());
        stopped.cancel("its bar's Cancel");
        CnmvWindowFixture.controller.endGateRankingWork(f.structure, stopped);
        refresh(window);
        states.add(conformer.isEnabled());
        assertEquals("the conformer button before, during and after a finished ranking, then during and after a stopped one",
                Arrays.asList(true, false, true, false, true), states);
    }

    /**
     * T47 (apply 97 B2-2): while a sign-scan batch runs on the column's structure, the conformer and rank buttons are
     * disabled, and enabled again at its end, finished or stopped. The batch's start and end reach the window by the
     * controller's own notification (the fixture's window manager hands it the window): no refresh by the test.
     */
    @Test
    public void theButtonsWaitForItsStructuresBatch() throws Exception {
        List<Float> signs = new ArrayList<>();
        for (int k = 0; k < f.combination.getNmaSet().size(); k++) {
            signs.add(1f);
        }
        f.combination.setPhases(signs);
        StorableGateScanRow row = new StorableGateScanRow();
        row.key = GateScanTable.foldedKey(f.combination);
        row.peakCoeff = 2.5;
        row.cleanInWindow = Boolean.TRUE;
        GateScanTable empty = CnmvWindowFixture.gateTable(CnmvWindowFixture.TUNNEL, CnmvWindowFixture.CAVER_ID);
        CnmvWindowFixture.controller.setGateScanTableByStruct(f.structure,
                new GateScanTable(empty.getProvenance(), Collections.singletonList(row)));

        CombineNMATopComponent window = f.buildWindow();
        JButton conformer = new JButton();
        JButton rank = new JButton();
        JLabel readout = new JLabel();
        CnmvWindowFixture.set(window, "computeConformerTrajectoryButton", conformer);
        CnmvWindowFixture.set(window, "rankByGateOpeningButton", rank);
        CnmvWindowFixture.set(window, "conformerAmplitudeReadout", readout);
        CnmvWindowFixture.set(window, "combineNMAPanel1", shown(f.combination));

        List<String> states = new ArrayList<>();
        refresh(window);
        states.add(conformer.isEnabled() + "/" + rank.isEnabled());
        ComputationHandle finished = CnmvWindowFixture.controller.startSignScanWork(f.structure);
        screen();
        states.add(conformer.isEnabled() + "/" + rank.isEnabled());
        CnmvWindowFixture.controller.endSignScanWork(f.structure, finished);
        screen();
        states.add(conformer.isEnabled() + "/" + rank.isEnabled());
        ComputationHandle stopped = CnmvWindowFixture.controller.startSignScanWork(f.structure);
        screen();
        states.add(conformer.isEnabled() + "/" + rank.isEnabled());
        stopped.cancel("its bar's Cancel");
        CnmvWindowFixture.controller.endSignScanWork(f.structure, stopped);
        screen();
        states.add(conformer.isEnabled() + "/" + rank.isEnabled());
        assertEquals("the conformer and rank buttons before, during and after a finished batch, then during and after a"
                + " stopped one", Arrays.asList("true/true", "false/false", "true/true", "false/false", "true/true"), states);
    }

    /** The screen thread's queue, done (twice: a step it posts runs too). */
    private static void screen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static void refresh(CombineNMATopComponent window) throws Exception {
        SwingUtilities.invokeAndWait(window::updateConformerReadout);
    }

    /** The chart panel showing the combination selected, as a header click on its column selects it. */
    private static CombineNMAPanel shown(NMACombination selected) throws Exception {
        SelectedPlot plot = CnmvWindowFixture.allocate(SelectedPlot.class);
        plot.selected = selected;
        JFreeChart chart = CnmvWindowFixture.allocate(JFreeChart.class);
        CnmvWindowFixture.set(chart, "plot", plot);
        ShownPanel panel = CnmvWindowFixture.allocate(ShownPanel.class);
        panel.shownChart = chart;
        return panel;
    }

    /** Allocated without a constructor: only its selection is read. */
    static final class SelectedPlot extends CombineNMAPlot {

        NMACombination selected;

        SelectedPlot() {
            super(null);
        }

        @Override
        public NMACombination findSelectedCombination() {
            return selected;
        }
    }

    /** Allocated without a constructor: only its chart is read. */
    static final class ShownPanel extends CombineNMAPanel {

        JFreeChart shownChart;

        @Override
        public JFreeChart getChart() {
            return shownChart;
        }
    }
}
