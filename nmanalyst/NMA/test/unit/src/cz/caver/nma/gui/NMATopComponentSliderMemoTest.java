package cz.caver.nma.gui;

import cz.caver.nma.model.NMACombination;
import static cz.caver.nma.gui.NMATopComponentFixture.FIRST_SHOWN;
import static cz.caver.nma.gui.NMATopComponentFixture.MODE_COUNT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The memo maps ({@code NMAController.getInitialLowerSliderValueMapByStruct()} and the upper one) hold
 * "the range the spinners are compared with": {@code NMATopComponent.handleSliderInteractionFinished}
 * returns at once when the edited range equals them. After a slider DRAG they kept the drag START
 * values (the mouse press and the first adjusting event write them; nothing writes them at the
 * release), so a spinner edit that landed on those values was taken for "nothing changed": the
 * spinners and the slider then read the typed range while the active set kept the dragged one.
 * <p>
 * The REAL {@code NMATopComponent} is driven through its widgets' own events, see
 * {@link NMATopComponentFixture}.
 */
public class NMATopComponentSliderMemoTest {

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

    private void assertWidgetsShow(String step, int lower, int upper) {
        assertEquals(step + ": " + fixture.widgets() + " (slider lower)", lower, fixture.slider.getLowerValue());
        assertEquals(step + ": " + fixture.widgets() + " (slider upper)", upper, fixture.slider.getUpperValue());
        assertEquals(step + ": " + fixture.widgets() + " (lower spinner)", lower, ((Integer) fixture.lowerSpinner.getValue()).intValue());
        assertEquals(step + ": " + fixture.widgets() + " (upper spinner)", upper, ((Integer) fixture.upperSpinner.getValue()).intValue());
    }

    private void assertActiveSetIsTheRange(String step, int lower, int upper) {
        assertEquals(step + ": the active set must be the range the widgets show, " + fixture.widgets(),
                lower + "-" + upper, fixture.activeModes());
    }

    // ---- the fault ----
    /**
     * The reproduction from the round: drag [7, 106] to [30, 106] (only the lower thumb moves), then
     * type 7 into the lower spinner. The handler compared (7, 106) with the memo, which still held the
     * drag START (7, 106), and returned: the widgets read [7, 106] and the active set stayed 30 to 106.
     */
    @Test
    public void typingTheDragStartValueIntoTheLowerSpinnerAfterADragAppliesIt() throws Exception {
        fixture.dragLowerThumbTo(30);
        assertWidgetsShow("after the drag", 30, MODE_COUNT);
        assertActiveSetIsTheRange("after the drag", 30, MODE_COUNT);

        fixture.typeLower(7);

        assertWidgetsShow("after typing 7", 7, MODE_COUNT);
        assertActiveSetIsTheRange("after typing 7", 7, MODE_COUNT);
    }

    /**
     * The same fault on the upper thumb: drag to [7, 70], type 106 into the upper spinner.
     */
    @Test
    public void typingTheDragStartValueIntoTheUpperSpinnerAfterADragAppliesIt() throws Exception {
        fixture.dragUpperThumbTo(70);
        assertWidgetsShow("after the drag", FIRST_SHOWN, 70);
        assertActiveSetIsTheRange("after the drag", FIRST_SHOWN, 70);

        fixture.typeUpper(MODE_COUNT);

        assertWidgetsShow("after typing 106", FIRST_SHOWN, MODE_COUNT);
        assertActiveSetIsTheRange("after typing 106", FIRST_SHOWN, MODE_COUNT);
    }

    /**
     * The memo is the range the last change applied: after a drag it must be the range the drag
     * ended on, not the range it started from.
     */
    @Test
    public void afterADragTheMemoIsTheRangeTheDragEndedOn() throws Exception {
        fixture.dragLowerThumbTo(30);

        assertEquals("memo lower", Integer.valueOf(30), fixture.memoLower());
        assertEquals("memo upper", Integer.valueOf(MODE_COUNT), fixture.memoUpper());
    }

    /**
     * Two drags: the second one starts from 30, so the memo held (30, 106) after its press. Typing 30
     * into the lower spinner (back to where the second drag started) must not be ignored either.
     */
    @Test
    public void typingTheStartOfTheSecondDragAfterTwoDragsAppliesIt() throws Exception {
        fixture.dragLowerThumbTo(30);
        fixture.dragLowerThumbTo(50);
        assertActiveSetIsTheRange("after the second drag", 50, MODE_COUNT);

        fixture.typeLower(30);

        assertWidgetsShow("after typing 30", 30, MODE_COUNT);
        assertActiveSetIsTheRange("after typing 30", 30, MODE_COUNT);
    }

    // ---- the same fault through the other door: the Fluctuation window sets the range ----
    /**
     * In comparative mode the Fluctuation window moves the range and the controller applies it; the
     * main window then only shows it (syncComparativeSliderFromController, a guarded widget write).
     * Nothing recorded that range as the one a spinner edit is compared with, so typing the value
     * the range had before was ignored the same way: [7, 106] moved to [30, 106] by the Fluctuation
     * window, 7 typed into the lower spinner.
     */
    @Test
    public void typingTheOldValueAfterTheFluctuationWindowMovedTheRangeAppliesIt() throws Exception {
        fixture.setActive(30, MODE_COUNT);
        fixture.topComponent.syncComparativeSliderFromController(fixture.structure, 30, MODE_COUNT);
        NMATopComponentFixture.flush();
        assertWidgetsShow("after the Fluctuation window's move", 30, MODE_COUNT);

        fixture.typeLower(7);

        assertWidgetsShow("after typing 7", 7, MODE_COUNT);
        assertActiveSetIsTheRange("after typing 7", 7, MODE_COUNT);
    }

    // ---- what must keep working ----
    /**
     * A typed value that is not the drag start was always applied.
     */
    @Test
    public void typingAnotherValueAfterADragStillAppliesIt() throws Exception {
        fixture.dragLowerThumbTo(30);

        fixture.typeLower(40);

        assertWidgetsShow("after typing 40", 40, MODE_COUNT);
        assertActiveSetIsTheRange("after typing 40", 40, MODE_COUNT);
    }

    /**
     * The drag alone still sets the active set to the dragged range.
     */
    @Test
    public void aDragAloneStillAppliesTheDraggedRange() throws Exception {
        fixture.dragLowerThumbTo(30);
        fixture.dragUpperThumbTo(80);

        assertWidgetsShow("after two drags", 30, 80);
        assertActiveSetIsTheRange("after two drags", 30, 80);
    }

    /**
     * The early return of handleSliderInteractionFinished is for an event that changes nothing: the
     * range the spinners show is the range last applied. After a drag that range is the drag's end,
     * so a spinner event with the widgets untouched must leave the active set alone (before the
     * memo followed the drag, it was compared with the drag start and rebuilt the active set).
     */
    @Test
    public void aSpinnerEventThatChangesNothingAfterADragDoesNotRebuildTheActiveSet() throws Exception {
        fixture.dragLowerThumbTo(30);
        NMACombination before = fixture.controller.getActiveCombinationByStruct(fixture.structure);

        fixture.invoke("modeRangeLowerSpinnerStateChanged", new Class<?>[]{javax.swing.event.ChangeEvent.class},
                new javax.swing.event.ChangeEvent(fixture.lowerSpinner));
        NMATopComponentFixture.flush();

        assertSame("the active combination is not rebuilt", before,
                fixture.controller.getActiveCombinationByStruct(fixture.structure));
        assertActiveSetIsTheRange("after an event that changes nothing", 30, MODE_COUNT);
    }
}
