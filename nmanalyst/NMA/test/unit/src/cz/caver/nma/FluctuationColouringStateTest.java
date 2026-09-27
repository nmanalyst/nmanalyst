package cz.caver.nma;

import com.caversoft.color.ColoringType;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for deciding whether a structure's fluctuation colouring is on, from what it actually
 * displays, and which structures' recorded state has to change.
 * <p>
 * WHY THIS CLASS EXISTS. "Is fluctuation colouring on for this structure?" is recorded in
 * {@code NMAController}'s fluctuation flag, which drives the NMA panel's Fluctuation toggle, the
 * toolbar action's button and what a saved workspace records. Only NMA's own code paths wrote it,
 * so choosing "Normal mode fluctuation" in the colouring panel -- a second control over the same
 * colouring -- left both toggles showing off and the workspace saving off while the structure was
 * visibly coloured. The flag now follows what the structure's colour profiles display, and these
 * are the two decisions that makes: what counts as "on", and which structures changed.
 * <p>
 * Structure-typed in production; generic here so the decisions are tested without building
 * structures.
 */
public class FluctuationColouringStateTest {

    private static final ColoringType RESIDUE = new ColoringType(0, 0, "Residue", false);
    private static final String NMA = FluctuationColouringState.NORMAL_MODE_STRATEGY;

    private static Map<String, Boolean> map(Object... keysAndValues) {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            m.put((String) keysAndValues[i], (Boolean) keysAndValues[i + 1]);
        }
        return m;
    }

    // --- what counts as "on" ----------------------------------------------------

    @Test
    public void aProfileShowingTheNormalModeStrategyIsOn() {
        assertTrue(FluctuationColouringState.isShown(Collections.singletonList(NMA)));
    }

    @Test
    public void otherStrategiesAreOff() {
        assertFalse(FluctuationColouringState.isShown(
                Arrays.asList("Atom element (structure)", "Secondary structure type")));
    }

    /**
     * A structure has a profile per colouring group, and the panel can set one group without the
     * others. Such a structure is not on the fluctuation colouring: each representation keeps its
     * own. It is the rule a change of the active modes goes by too, and what the toggles leave
     * behind is every group on it.
     */
    @Test
    public void showingItInOnlySomeGroupsIsOff() {
        assertFalse(FluctuationColouringState.isShown(
                Arrays.asList("Secondary structure type", NMA, "Atom element (structure)")));
    }

    @Test
    public void showingItInEveryGroupIsOn() {
        assertTrue(FluctuationColouringState.isShown(Arrays.asList(NMA, NMA, NMA)));
    }

    @Test
    public void noProfilesIsOff() {
        assertFalse(FluctuationColouringState.isShown(Collections.<String>emptyList()));
        assertFalse(FluctuationColouringState.isShown(null));
    }

    /** A group with no strategy yet is not showing it, so the structure is not on it in every group. */
    @Test
    public void aProfileWithNoStrategyYetIsOff() {
        assertFalse(FluctuationColouringState.isShown(Arrays.asList((String) null)));
        assertFalse(FluctuationColouringState.isShown(Arrays.asList(null, NMA)));
    }

    // --- which structures changed -----------------------------------------------

    /** THE CASE THIS CLASS WAS WRITTEN FOR: chosen in the colouring panel, never recorded. */
    @Test
    public void choosingItInThePanelTurnsAnUnrecordedStructureOn() {
        assertEquals(map("1bn6", true),
                FluctuationColouringState.changes(new HashMap<String, Boolean>(), map("1bn6", true)));
    }

    @Test
    public void switchingAwayInThePanelTurnsItOff() {
        assertEquals(map("1bn6", false),
                FluctuationColouringState.changes(map("1bn6", true), map("1bn6", false)));
    }

    /**
     * The sync runs on every colouring change; announcing structures whose state did not move would
     * make both toggle controls redraw on every one of them.
     */
    @Test
    public void aStructureWhoseStateAlreadyMatchesIsNotReported() {
        assertTrue(FluctuationColouringState.changes(
                map("1bn6", true, "1t3r", false), map("1bn6", true, "1t3r", false)).isEmpty());
    }

    /** No spurious "off" announcements for structures that were never on. */
    @Test
    public void anUnrecordedStructureThatIsNotShowingItIsNotReported() {
        assertTrue(FluctuationColouringState.changes(
                new HashMap<String, Boolean>(), map("1cqw", false)).isEmpty());
    }

    @Test
    public void onlyTheStructuresThatMovedAreReported() {
        assertEquals(map("1t3r", true),
                FluctuationColouringState.changes(
                        map("1bn6", true, "1t3r", false), map("1bn6", true, "1t3r", true)));
    }

    /**
     * Only the structures currently loaded are examined. One that has gone keeps whatever the
     * removal path does with it; the sync neither reports nor resurrects it.
     */
    @Test
    public void aRecordedStructureThatIsNoLongerExaminedIsLeftAlone() {
        assertTrue(FluctuationColouringState.changes(
                map("removed", true), new HashMap<String, Boolean>()).isEmpty());
    }

    @Test
    public void nullInputsAreTolerated() {
        assertEquals(map("1bn6", true), FluctuationColouringState.changes(null, map("1bn6", true)));
        assertTrue(FluctuationColouringState.changes(map("1bn6", true), null).isEmpty());
    }

    // --- the name it recognises -------------------------------------------------

    /**
     * The sync recognises the strategy by name. If the strategy's identity ever moved, every
     * structure would silently read as "off" and both toggles would go dark, so the two are tied
     * here rather than trusted to stay in step.
     */
    @Test
    public void theRecognisedNameIsTheStrategysIdentity() {
        assertEquals(new NormalModeColoringStrategy(null, RESIDUE, false).getName(), NMA);
    }
}
