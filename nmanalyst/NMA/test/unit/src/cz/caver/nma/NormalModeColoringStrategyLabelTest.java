package cz.caver.nma;

import com.caversoft.color.ColoringType;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * Unit tests for what the colouring panels display for the normal-mode strategy, as opposed to
 * what identifies it.
 * <p>
 * WHY THIS CLASS EXISTS. Both colouring panels list strategies in a {@code JComboBox} whose default
 * renderer shows {@code toString()}, which for every strategy returns its name -- so this one
 * appeared as the class name "NormalModeColoringStrategy" beside "B-factor", "Rainbow" and
 * "Secondary structure type". The obvious fix, changing the name, would break things silently:
 * the name is the key the colour controller files strategies under, it is compared as a literal
 * across the NMA module, and it is written into saved colour schemes as their {@code strategy}
 * attribute. So only the label changes, and both halves of that split are pinned here: the label
 * reads like its neighbours, and the identity does not move.
 */
public class NormalModeColoringStrategyLabelTest {

    private static final ColoringType RESIDUE = new ColoringType(0, 0, "Residue", false);

    @Test
    public void thePanelShowsAReadableLabel() {
        assertEquals("Normal mode fluctuation",
                new NormalModeColoringStrategy(null, RESIDUE, false).toString());
    }

    /**
     * Changing this would orphan every lookup by name and every colour scheme already saved to
     * disk with this strategy, and nothing would fail loudly -- the strategy would simply stop
     * being found.
     */
    @Test
    public void theIdentityIsUnchanged() {
        assertEquals("NormalModeColoringStrategy",
                new NormalModeColoringStrategy(null, RESIDUE, false).getName());
    }

    /**
     * The selection colouring panel lists a wrapper around the same strategy. The wrapper delegates
     * its label and its identity separately, so it must pick up the new label and keep the old name
     * without an override of its own.
     */
    @Test
    public void theSelectionPanelShowsTheSameLabelAndKeepsTheSameIdentity() {
        SelectionNMAColoringStrategy selection = new SelectionNMAColoringStrategy(null, RESIDUE, false);

        assertEquals("Normal mode fluctuation", selection.toString());
        assertEquals("NormalModeColoringStrategy", selection.getName());
    }
}
