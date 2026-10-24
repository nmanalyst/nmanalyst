package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import static org.junit.Assert.assertEquals;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The main window's mode-range slider when the window is built during a workspace load, after the
 * controller reported that the load's NMA results were added (nmaBatchProcessingComplete, the event that
 * raises the slider's maximum). The window is built on demand by the load's correlation step
 * (NMAController.loadCorrelationFileFromWs); the restored combination's event, sent by the load's final
 * step, can reach it before anything raised its maximum from the form default 106. The sync then wrote the
 * restored span through ModeRangeSliderWriter, which clamps to the slider's maximum: 11 to 130 became
 * 11 to 106, in the spinners, the memo and the controller.
 * <p>
 * The REAL NMATopComponent is driven, see {@link NMATopComponentSliderMaximumFixture}.
 */
public class NMATopComponentBuiltDuringTheLoadTest {

    private NMATopComponentSliderMaximumFixture fixture;
    private Structure other;

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        NMATopComponentSliderMaximumFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        NMATopComponentSliderMaximumFixture.uninstall();
    }

    /**
     * The window as the load's correlation step builds it: the form default maximum 106 and the label "max",
     * the structure's NMA result already stored, and no batch-complete event received.
     */
    @Before
    public void aWindowBuiltAfterTheLoadsNmaResultsWereAdded() throws Exception {
        fixture = new NMATopComponentSliderMaximumFixture();
        fixture.storeResult();
    }

    @After
    public void leaveTheSharedControllersAsTheyWere() {
        if (other != null) {
            NMAController controller = NMATopComponentSliderMaximumFixture.controller;
            controller.removeActiveCombination(other, false);
            controller.getGuiSateMapByStruct().remove(other);
            other = null;
        }
        fixture.dispose();
    }

    @Test
    public void theRestoredCombinationShowsItsWholeSpan() throws Exception {
        fixture.setActive(11, 33, 61, 63, 69, 130);
        fixture.syncSliderFromActiveSelection();    // the restored combination's event

        assertEquals("slider and spinners; " + fixture.widgets(), "11-130 / 11-130", rangeShown());
        assertEquals(fixture.widgets(), "memo [11, 130], controller slider range [11, 130]",
                fixture.memoAndControllerRange());
        assertEquals("right label; " + fixture.widgets(), "1221", fixture.maxLabel.getText());
        assertEquals("slider maximum; " + fixture.widgets(), 1221, fixture.slider.getMaximum());
        assertEquals("active set", "11,33,61,63,69,130", fixture.activeModes());
    }

    /**
     * A span that fits under the form default (1Z8O's workspace restores 7 to 106) is written as before.
     */
    @Test
    public void aSpanUnderTheFormDefaultIsUnchanged() throws Exception {
        fixture.setActiveRange(7, 106);
        fixture.syncSliderFromActiveSelection();

        assertEquals("slider and spinners; " + fixture.widgets(), "7-106 / 7-106", rangeShown());
        assertEquals(fixture.widgets(), "memo [7, 106], controller slider range [7, 106]",
                fixture.memoAndControllerRange());
        assertEquals("active set", "7-106", fixture.activeModes());
    }

    /**
     * A combination event about a structure the window does not show (not the single active one, here a
     * structure with 1206 modes while the window shows one with 1221): the sync writes that structure's span,
     * and the label and the maximum must then be that structure's too, never the shown structure's. The
     * shown structure's own memo and controller range are not touched.
     */
    @Test
    public void anEventForAnotherStructureNeverMixesItsRangeWithTheShownMaximum() throws Exception {
        fixture.setMaxModeValueToSliderAndLabel();  // the shown structure's maximum, as an open window has it
        fixture.setActive(11, 33, 61, 63, 69, 130);
        fixture.syncSliderFromActiveSelection();
        String shownStructureState = fixture.memoAndControllerRange();
        other = otherStructureWithActiveRange(1206, 7, 106);

        fixture.invoke("syncSliderFromActiveSelection", new Class<?>[]{Structure.class}, other);
        NMATopComponentSliderMaximumFixture.flush();

        assertEquals("slider and spinners; " + fixture.widgets(), "7-106 / 7-106", rangeShown());
        assertEquals("right label; " + fixture.widgets(), "1206", fixture.maxLabel.getText());
        assertEquals("slider maximum; " + fixture.widgets(), 1206, fixture.slider.getMaximum());
        assertEquals("upper spinner maximum; " + fixture.widgets(), 1206,
                ((javax.swing.SpinnerNumberModel) fixture.upperSpinner.getModel()).getMaximum());
        assertEquals("the shown structure's memo and controller range", shownStructureState,
                fixture.memoAndControllerRange());
        assertEquals("the shown structure's active set", "11,33,61,63,69,130", fixture.activeModes());
    }

    private String rangeShown() {
        return fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue() + " / "
                + fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue();
    }

    /**
     * A second structure, not active (so the window does not show it), with its own stored NMA result of
     * {@code modeCount} modes and the displayed modes {@code lower} to {@code upper} as its active combination.
     */
    private static Structure otherStructureWithActiveRange(int modeCount, int lower, int upper) throws Exception {
        NMAController controller = NMATopComponentSliderMaximumFixture.controller;
        Structure structure = new Structure();
        structure.setId(9900);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        result.setNMAs(nmas);
        List<NMA> modes = new ArrayList<>();
        for (int i = 0; i < modeCount; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        nmas.addAll(modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
        controller.storeLatestNMAResult(structure, result);
        controller.setNmaListByStruct(structure, modes);
        LinkedHashSet<NMA> members = new LinkedHashSet<>(modes.subList(lower - 1, upper));
        controller.setActiveCombinationByStruct(structure,
                new NMACombination(controller.generateNMACombinationId(), structure, members, java.awt.Color.CYAN),
                false, false);
        return structure;
    }
}
