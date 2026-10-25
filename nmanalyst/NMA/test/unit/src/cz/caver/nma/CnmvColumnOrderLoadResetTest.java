package cz.caver.nma;

import cz.caver.nma.gui.CombineNMATopComponent;
import java.util.Arrays;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Every workspace load starts the CNMV's column order from "Mode number", whatever the workspace loaded before it
 * showed. The order is a controller flag plus the window's combo; both used to survive a load, so after a ranked
 * workspace a workspace without a matching table could show "Gate opening (rank)" over a mode-number chart, which the
 * combo's handler is written to prevent. The reset runs on the event thread with the combo's handler suppressed, and
 * without a window it sets the flag alone.
 * <p>
 * Each load here is the real {@code NMAController.load} with an empty workspace, then the event thread drained.
 */
public class CnmvColumnOrderLoadResetTest {

    private CnmvWindowFixture f;

    @BeforeClass
    public static void installServices() throws Exception {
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

    /**
     * The user ranked the chart; the next load (a workspace without a saved order) starts from "Mode number": the
     * combo, the handler's memory of the last valid choice, and the flag.
     */
    @Test
    public void aLoadAfterARankedChartStartsFromModeNumber() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.choose(window, CnmvWindowFixture.GATE_OPENING);
        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(window));
        assertTrue(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());

        CnmvWindowFixture.load();

        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.selected(window));
        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.lastValid(window));
        assertFalse(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }

    /**
     * The reset never runs the combo's handler: the load writes the flag exactly once, off. A handler run on "Mode
     * number" would write it a second time.
     */
    @Test
    public void theResetDoesNotRunTheCombosHandler() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.choose(window, CnmvWindowFixture.GATE_OPENING);
        CnmvWindowFixture.controller.orderWrites.clear();

        CnmvWindowFixture.load();

        assertEquals(Arrays.asList(false), CnmvWindowFixture.controller.orderWrites);
    }

    /**
     * With no CNMV window, the load sets the flag off by itself.
     */
    @Test
    public void withoutAWindowTheLoadSetsTheFlagOff() throws Exception {
        CnmvWindowFixture.controller.setCnmvOrderByGateOpening(true);
        CnmvWindowFixture.controller.orderWrites.clear();

        CnmvWindowFixture.load();

        assertFalse(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
        assertEquals(Arrays.asList(false), CnmvWindowFixture.controller.orderWrites);
    }

    /**
     * A window built after the reset (a load that builds it later) starts from "Mode number" as its constructor sets
     * it; the reset left nothing behind that the constructor would have to undo.
     */
    @Test
    public void aWindowBuiltAfterTheLoadShowsModeNumber() throws Exception {
        CnmvWindowFixture.controller.setCnmvOrderByGateOpening(true);

        CnmvWindowFixture.load();
        CombineNMATopComponent window = f.buildWindow();

        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.selected(window));
        assertFalse(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }
}
