package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import static org.junit.Assert.assertEquals;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The public method through which the Fluctuation window sets the main window's mode-range slider and
 * its spinners when it switches comparative mode on: {@code syncComparativeSliderFromToggle}.
 * <p>
 * {@code RangeSlider.setLowerValue} clamps to the current upper thumb and {@code setUpperValue} to
 * the current lower one, so writing "lower, then upper" leaves the wrong lower thumb whenever the
 * new range lies wholly to the right of the old one. The method wrote the slider that way. (The test
 * also tested {@code syncComparativeSliderFromFluctuationTopComp}, which had the same fault; it had no
 * caller and was deleted, with its cases.)
 * <p>
 * The REAL {@code NMATopComponent} is driven, see {@link NMATopComponentFixture}.
 */
public class NMATopComponentSliderSyncTest {

    private NMATopComponentFixture fixture;

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        NMATopComponentFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        NMATopComponentFixture.uninstall();
    }

    @Before
    public void aStructureShowingEverySeventhToHundredAndSixthMode() throws Exception {
        fixture = new NMATopComponentFixture();
    }

    @After
    public void leaveTheSharedControllersAsTheyWere() {
        fixture.dispose();
    }

    private void assertWidgetsShow(String step, int lower, int upper) {
        assertEquals(step + ": " + fixture.widgets() + " (slider)", lower + "-" + upper,
                fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue());
        assertEquals(step + ": " + fixture.widgets() + " (spinners)", lower + "-" + upper,
                fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue());
    }

    private void toggleSync(int lower, int upper) throws Exception {
        fixture.invoke("syncComparativeSliderFromToggle", new Class<?>[]{Structure.class, int.class, int.class},
                fixture.structure, lower, upper);
        NMATopComponentFixture.flush();
    }

    // ---- syncComparativeSliderFromToggle ----
    @Test
    public void theToggleSyncShowsARangeWhollyToTheRightOnTheSliderAndTheSpinners() throws Exception {
        fixture.showRange(7, 20);

        toggleSync(40, 60);

        assertWidgetsShow("[7, 20] to [40, 60]", 40, 60);
    }

    @Test
    public void theToggleSyncShowsARangeWhollyToTheLeft() throws Exception {
        fixture.showRange(40, 60);

        toggleSync(7, 20);

        assertWidgetsShow("[40, 60] to [7, 20]", 7, 20);
    }

    @Test
    public void theToggleSyncShowsAnOverlappingRange() throws Exception {
        fixture.showRange(7, 33);

        toggleSync(20, 50);

        assertWidgetsShow("[7, 33] to [20, 50]", 20, 50);
    }

    @Test
    public void theToggleSyncRecordsTheRangeAsTheOneTheSpinnersAreComparedWith() throws Exception {
        fixture.showRange(7, 20);

        toggleSync(40, 60);

        assertEquals("memo", "40-60", fixture.memoLower() + "-" + fixture.memoUpper());
    }
}
