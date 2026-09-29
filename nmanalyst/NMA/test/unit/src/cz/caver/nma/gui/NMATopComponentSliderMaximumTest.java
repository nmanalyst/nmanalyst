package cz.caver.nma.gui;

import static org.junit.Assert.assertEquals;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The maximum of the main window's mode-range slider, and the text of its right label, when the window
 * is already open as a workspace loads (it is restored open at start-up).
 * <p>
 * Every call of setMaxModeValueToSliderAndLabel of such a window comes too early: structureAdded runs
 * when the structure is added and onWorkspaceLoadFinished right after the load's post-processing is
 * launched, both before the NMA result is parsed; nmaResultAdded skips the call during a load; the
 * restored combination arrives as a combination event, which does not make it. The slider then keeps the
 * form default maximum 106 and the label "max", and the spinners refuse every number above 106, until a
 * single mode is made active. The SNMV raises its own maximum when the controller reports that the
 * load's NMA results have been added (nmaBatchProcessingComplete); this window did nothing on that event.
 * <p>
 * The REAL NMATopComponent is driven, see {@link NMATopComponentSliderMaximumFixture}.
 */
public class NMATopComponentSliderMaximumTest {

    private NMATopComponentSliderMaximumFixture fixture;

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        NMATopComponentSliderMaximumFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        NMATopComponentSliderMaximumFixture.uninstall();
    }

    /**
     * The window as it is when the workspace's NMA result arrives: open before the load, the structure
     * added and the load finished while the result did not exist yet.
     */
    @Before
    public void aWindowOpenBeforeTheLoadAskedForTheMaximumTooEarly() throws Exception {
        fixture = new NMATopComponentSliderMaximumFixture();
        fixture.structureAddedMaximumAndMemo();     // structureAdded, 6798
        fixture.setMaxModeValueToSliderAndLabel();  // onWorkspaceLoadFinished, 7476
    }

    @After
    public void leaveTheSharedControllersAsTheyWere() {
        fixture.dispose();
    }

    @Test
    public void theLoadsNmaResultsRaiseTheMaximumToTheModeCount() throws Exception {
        fixture.storeResult();
        fixture.controllerFiresBatchComplete();

        assertEquals("right label; " + fixture.widgets(), "1221", fixture.maxLabel.getText());
        assertEquals("slider maximum; " + fixture.widgets(), 1221, fixture.slider.getMaximum());
        assertEquals("upper spinner maximum; " + fixture.widgets(), 1221,
                ((javax.swing.SpinnerNumberModel) fixture.upperSpinner.getModel()).getMaximum());
        assertEquals("lower spinner maximum; " + fixture.widgets(), 1221,
                ((javax.swing.SpinnerNumberModel) fixture.lowerSpinner.getModel()).getMaximum());
    }

    @Test
    public void aModeAboveTheFormDefaultTypedIntoTheUpperSpinnerThenReachesTheActiveSet() throws Exception {
        fixture.storeResult();
        fixture.controllerFiresBatchComplete();
        fixture.setActive(11, 33, 36, 61, 63, 69);
        fixture.syncSliderFromActiveSelection();    // the restored combination's event, 14:48:05

        String typed = fixture.typeIntoUpperSpinner("200");

        assertEquals("active set after typing 200 (" + typed + "); " + fixture.widgets(), "11-200", fixture.activeModes());
        assertEquals("slider and spinners; " + fixture.widgets(), "11-200 / 11-200",
                fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue() + " / "
                + fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue());
    }

    /**
     * What the fix must keep: the event changes bounds only, never the range shown, the memo or the
     * active set (no computed number can move).
     */
    @Test
    public void theEventMovesNoThumbAndChangesNoMode() throws Exception {
        fixture.storeResult();
        fixture.setActive(11, 33, 36, 61, 63, 69);
        fixture.syncSliderFromActiveSelection();
        String before = fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue() + " / "
                + fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue() + " / "
                + fixture.activeModes() + " / " + fixture.memoAndControllerRange();

        fixture.controllerFiresBatchComplete();

        assertEquals(fixture.widgets(), before,
                fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue() + " / "
                + fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue() + " / "
                + fixture.activeModes() + " / " + fixture.memoAndControllerRange());
    }

    /**
     * With several structures active no single structure is selected: the event must not reset a label
     * that already shows a mode count to "max" (setMaxModeValueToSliderAndLabel(null) would).
     */
    @Test
    public void withNoSingleStructureSelectedTheEventLeavesTheLabelAlone() throws Exception {
        fixture.storeResult();
        fixture.setMaxModeValueToSliderAndLabel();  // e.g. a single-mode event before the second structure
        fixture.addSecondActiveStructure();

        fixture.controllerFiresBatchComplete();

        assertEquals("right label; " + fixture.widgets(), "1221", fixture.maxLabel.getText());
        assertEquals("slider maximum", 1221, fixture.slider.getMaximum());
    }
}
