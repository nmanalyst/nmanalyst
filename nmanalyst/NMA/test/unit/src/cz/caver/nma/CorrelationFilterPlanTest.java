package cz.caver.nma;

import cz.caver.nma.NMAController.CorrelationFilterPlan;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.properties.CorrelationProperty;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The index split inside {@link CorrelationFilterPlan}.
 *
 * <p><b>WHY THIS IS WORTH A TEST.</b> The correlation filter used to flip
 * visibility item by item as it walked the dataset, so "which item gets which
 * value" was decided and applied in the same statement and could not drift. The
 * plan splits those apart: the decision produces two lists, and the application
 * walks a single index across both — hides first, then shows. Chunking makes
 * that arithmetic load-bearing, because a chunk boundary lands in the middle of
 * the combined range rather than at a list edge. An off-by-one would leave one
 * item at the wrong visibility, which on a correlation matrix is a single
 * mis-coloured cell out of ~160 000: invisible in review, and impossible to
 * spot on screen.</p>
 *
 * <p><b>WHY IT ONLY TESTS THE PLAN.</b> {@code planCorrelationFilter} needs a
 * live {@code SelectionController}, a parsed {@code Structure} and a populated
 * dataset, and {@code applyCorrelationFilterPlan} needs the EDT and a real
 * {@code CorrelationPlot}. Neither is available to the standalone runner, so
 * this covers the one piece of the new logic that is a pure function.</p>
 *
 * @author pierreb
 */
public class CorrelationFilterPlanTest {

    /**
     * {@code CorrelationDataItem}'s constructor resolves {@code CORRELATION}
     * through the property registry, which the running application fills during
     * {@code NMAController} startup. The standalone runner has no such startup,
     * so the one property these items need is registered here.
     */
    @BeforeClass
    public static void registerCorrelationProperty() {
        PropertyController_OLD controller = PropertyController_OLD.getDefault();
        try {
            controller.getProperty(NMAPropertyID.CORRELATION);
        } catch (IllegalStateException notRegisteredYet) {
            controller.registerProperty(NMAPropertyID.CORRELATION, new CorrelationProperty());
        }
    }

    /** Items carry no residues: only {@code setVisibility} is exercised here. */
    private static CorrelationDataItem item() {
        return new CorrelationDataItem(null, null, 0f);
    }

    private static CorrelationFilterPlan plan(int hideCount, int showCount) {
        List<CorrelationDataItem> hide = new ArrayList<>();
        List<CorrelationDataItem> show = new ArrayList<>();
        HashSet<IDataItem_OLD> all = new HashSet<>();
        for (int i = 0; i < hideCount; i++) {
            CorrelationDataItem it = item();
            it.setVisibility(true);          // start visible, as a fresh dataset is
            hide.add(it);
            all.add(it);
        }
        for (int i = 0; i < showCount; i++) {
            CorrelationDataItem it = item();
            it.setVisibility(false);         // start hidden, so a missed show is visible as a failure
            show.add(it);
            all.add(it);
        }
        return new CorrelationFilterPlan(true, "feedback",
                new LinkedHashSet<>(), hide, show, all);
    }

    /** {@code total()} must span both lists, or the last items are never applied. */
    @Test
    public void totalSpansBothLists() {
        assertEquals(7, plan(3, 4).total());
        assertEquals(0, plan(0, 0).total());
        assertEquals(5, plan(5, 0).total());
        assertEquals(5, plan(0, 5).total());
    }

    /**
     * Walking every index once must leave exactly the show list visible. This is
     * the property the chunked applier relies on: it splits this walk into
     * slices, so any index it can reach must land on the right item.
     */
    @Test
    public void walkingEveryIndexAssignsEachItemItsPlannedVisibility() {
        CorrelationFilterPlan p = plan(4, 3);

        for (int i = 0; i < p.total(); i++) {
            p.applyAt(i);
        }

        for (CorrelationDataItem hidden : p.toHide) {
            assertFalse("a planned hide must end hidden", hidden.isVisible());
        }
        for (CorrelationDataItem shown : p.toShow) {
            assertTrue("a planned show must end visible", shown.isVisible());
        }
    }

    /**
     * Hides must be applied before shows. The applier depends on it: if a chunk
     * boundary interrupts the walk, the items already done must be the hides, so
     * a partly-applied filter can never show something the finished filter hides.
     */
    @Test
    public void hidesAreAppliedBeforeShows() {
        CorrelationFilterPlan p = plan(3, 3);

        for (int i = 0; i < p.toHide.size(); i++) {
            p.applyAt(i);
        }

        for (CorrelationDataItem hidden : p.toHide) {
            assertFalse("the first indices must be the hides", hidden.isVisible());
        }
        for (CorrelationDataItem shown : p.toShow) {
            assertFalse("no show may be applied while hides remain unfinished",
                    shown.isVisible());
        }
    }

    /**
     * A boundary that falls inside the combined range must not skip or repeat an
     * item. Mirrors what {@code applyCorrelationFilterChunk} does with a chunk
     * size far smaller than the real 50 000, so the seam lands mid-plan.
     */
    @Test
    public void chunkedApplicationMatchesAWholeWalk() {
        CorrelationFilterPlan p = plan(5, 4);
        final int chunk = 2;

        int start = 0;
        while (start < p.total()) {
            int end = Math.min(start + chunk, p.total());
            for (int i = start; i < end; i++) {
                p.applyAt(i);
            }
            start = end;
        }

        for (CorrelationDataItem hidden : p.toHide) {
            assertFalse("chunking must not skip a hide", hidden.isVisible());
        }
        for (CorrelationDataItem shown : p.toShow) {
            assertTrue("chunking must not skip a show", shown.isVisible());
        }
    }

    /** An empty plan must be a no-op rather than an index error. */
    @Test
    public void anEmptyPlanAppliesNothing() {
        CorrelationFilterPlan p = plan(0, 0);
        assertEquals(0, p.total());
        for (int i = 0; i < p.total(); i++) {
            p.applyAt(i);
        }
    }

    /** A rejected plan carries no work and must not be mistaken for an empty one. */
    @Test
    public void aRejectedPlanIsNotApplicableAndCarriesItsMessage() {
        CorrelationFilterPlan p = CorrelationFilterPlan.rejected("no selection");
        assertFalse(p.applicable);
        assertEquals("no selection", p.feedback);
        assertEquals(0, p.total());
    }
}
