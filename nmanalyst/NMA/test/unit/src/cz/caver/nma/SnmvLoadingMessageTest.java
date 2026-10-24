package cz.caver.nma;

import com.caversoft.structure.controller.StorableStructure;
import cz.caver.visualization.matrix.MatrixPlot;
import java.util.HashMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * After a workspace load that restores no SNMV chart, the SNMV panel shows the no-data text a fresh start shows, not
 * "Loading workspace...". The load sets that text, and only the display of an SNMV dataset replaced it, so a workspace
 * without one, such as a structure with no tunnel, left it up for good.
 * <p>
 * Whether a load restores an SNMV chart is decided from what the workspace holds, not from the order in which the
 * restore and the end of the load happen.
 *
 * <p>No controller instance, no window: both decisions are static functions.</p>
 *
 * @author pierreb
 */
public class SnmvLoadingMessageTest {

    /** "Loading workspace..." gives way to the text a fresh SNMV plot shows. */
    @Test
    public void theLoadingTextGivesWayToTheFreshPlotsText() {
        String fresh = new MatrixPlot(null).getNoDataMessage();

        assertEquals("Loading workspace...", NMAController.SNMV_LOADING_WORKSPACE_TEXT);
        assertEquals(fresh, NMAController.snmvNoDataMessageAfterLoad(NMAController.SNMV_LOADING_WORKSPACE_TEXT));
    }

    /** Any other text is left as it is. */
    @Test
    public void anyOtherTextIsLeftAlone() {
        for (String other : new String[] {"Computation was cancelled", "Rendering 12 data items...",
            "There are no data items to display, please compute some data first.", "No chart data available"}) {
            assertEquals(other, NMAController.snmvNoDataMessageAfterLoad(other));
        }
    }

    /** A load restores an SNMV chart exactly when the workspace holds one. */
    @Test
    public void aLoadRestoresAnSnmvChartOnlyWhenTheWorkspaceHoldsOne() {
        StorableNMAResultsAndActiveModes none = new StorableNMAResultsAndActiveModes();
        none.nmaCharts = new HashMap<>();
        StorableNMAResultsAndActiveModes one = new StorableNMAResultsAndActiveModes();
        one.nmaCharts = new HashMap<>();
        one.nmaCharts.put(new StorableStructure(), new StorableNMAChart());

        assertFalse(NMAController.restoresSnmvChart(none));
        assertFalse(NMAController.restoresSnmvChart(new StorableNMAResultsAndActiveModes()));
        assertFalse(NMAController.restoresSnmvChart(null));
        assertTrue(NMAController.restoresSnmvChart(one));
    }
}
