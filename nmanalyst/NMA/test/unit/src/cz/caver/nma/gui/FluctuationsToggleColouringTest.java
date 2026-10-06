package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NormalModeColoringStrategy;
import cz.caver.renderer.util.StructureColorCache;
import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

/**
 * The Fluctuations toggle of the Normal Mode Analysis window with two structures active: switched on and switched
 * off, the colouring reaches the atom colours the 3D view keeps for the sticks of each structure, also of the one
 * that is not the Coloring panel's.
 *
 * <p>The handler under test is the window's own, on the fixture of the slider tests: the real window allocated
 * without its constructor over a real controller, with the real colouring controller and the renderer's own colour
 * cache. Both structures hold fluctuations already, so the toggle colours them at once and computes nothing. The
 * cache keeps a structure's atom colours from the first time they are asked for, as the 3D view asks when it draws
 * the sticks, so each test says when that drawing happens.</p>
 */
public class FluctuationsToggleColouringTest {

    /** The fluctuation tint with the controller's answer replaced by one value; the name the window asks for. */
    private static final class Tint extends NormalModeColoringStrategy {

        Tint(ColorController controller, ColoringType type) {
            super(controller, type, false);
        }

        @Override
        public Color getColor(Atom atom, ColorProfile profile) {
            return getColor(MOBILE_PERCENT, profile);
        }
    }

    /** Where on the tint's scale of 0 to 100 the stand-in puts every residue: any value far from the atom colours. */
    private static final int MOBILE_PERCENT = 95;

    private static StructureColorController colors;
    private static StructureColorCache cache;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;

    private NMATopComponentFixture panels;
    private NMATopComponentFixture other;
    private JToggleButton toggle;

    @BeforeClass
    public static void installTheWindowsFixtureAndTheColourController() throws Exception {
        NMATopComponentFixture.install();
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        File home = Files.createTempDirectory("nma-toggle-colouring-test").toFile();
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
        cache = new StructureColorCache();
        colors.registerColoringStrategy(new Tint(colors, colors.RESIDUE_COLORING_TYPE));
        // looked up as the window looks them up
        fluctuation = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
        byElement = colors.getColoringStrategy(colors.ATOM_COLORING_TYPE, "Atom element (structure)");
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        assertNotNull("no colouring by atom element is registered", byElement);
    }

    @AfterClass
    public static void uninstall() {
        NMATopComponentFixture.uninstall();
    }

    /** Two active structures with fluctuations, coloured by element; the Coloring panel is on the first. */
    @Before
    public void twoActiveStructuresColouredByElement() throws Exception {
        panels = new NMATopComponentFixture();
        other = new NMATopComponentFixture();
        for (NMATopComponentFixture each : new NMATopComponentFixture[]{panels, other}) {
            Residue residue = oneResidue(each.structure);
            StructureColorProfile profile = new StructureColorProfile(colors, StructureColoringGroup.ATOMS_AND_BONDS);
            profile.setColoringStrategy(byElement);
            colors.assignColoringProfile(each.structure, profile);
            NMATopComponentFixture.controller.getFluctMapRawByMode(each.structure)
                    .put(each.modes.get(NMATopComponentFixture.FIRST_SHOWN), Collections.singletonMap(residue, 1.0));
        }
        NMATopComponentFixture.structureController.getActiveStructures().clear();
        NMATopComponentFixture.structureController.getActiveStructures().add(panels.structure);
        NMATopComponentFixture.structureController.getActiveStructures().add(other.structure);
        colors.setActiveColorable(panels.structure);
        toggle = new JToggleButton();
        NMATopComponentFixture.set(panels.topComponent, "structureColorController", colors);
        NMATopComponentFixture.set(panels.topComponent, "jToggleFluctuation", toggle);
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour",
                colourOf(byElement, other.structure), colourOf(fluctuation, other.structure));
    }

    @After
    public void dispose() {
        colors.setActiveColorable(null);
        panels.dispose();
        other.dispose();
    }

    @Test
    public void switchedOnTheColouringReachesTheKeptAtomColoursOfBothStructures() throws Exception {
        // the 3D view has drawn both structures' sticks by element: those atom colours are kept
        assertEquals(colourOf(byElement, panels.structure), kept(panels.structure));
        assertEquals(colourOf(byElement, other.structure), kept(other.structure));

        press(true);

        assertEquals("kept atom colour of the Coloring panel's structure",
                colourOf(fluctuation, panels.structure), kept(panels.structure));
        assertEquals("kept atom colour of the structure that is not the Coloring panel's",
                colourOf(fluctuation, other.structure), kept(other.structure));
        assertSame("the Coloring panel stays on its structure", panels.structure, colors.getActiveColorable());
    }

    @Test
    public void switchedOffTheKeptAtomColoursOfBothStructuresGoBackToTheElement() throws Exception {
        press(true);
        // the 3D view draws both structures' sticks for the first time now: the colours it keeps are the fluctuation's
        assertEquals(colourOf(fluctuation, panels.structure), kept(panels.structure));
        assertEquals(colourOf(fluctuation, other.structure), kept(other.structure));

        press(false);

        assertEquals("kept atom colour of the Coloring panel's structure",
                colourOf(byElement, panels.structure), kept(panels.structure));
        assertEquals("kept atom colour of the structure that is not the Coloring panel's",
                colourOf(byElement, other.structure), kept(other.structure));
        assertSame("the Coloring panel stays on its structure", panels.structure, colors.getActiveColorable());
    }

    @Test
    public void afterTheTogglesOwnComputationTheColouringReachesTheKeptAtomColoursOfAStructureThatIsNotTheColoringPanels()
            throws Exception {
        // the 3D view has drawn the structure's sticks by element: those atom colours are kept
        assertEquals(colourOf(byElement, other.structure), kept(other.structure));

        // the step the toggle runs for a structure once the fluctuations it had to compute first are there, on the
        // event thread as the toggle runs it
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                panels.invoke("colourAfterComputation", new Class<?>[]{ColoringStrategy.class, Structure.class},
                        fluctuation, other.structure);
            } catch (Exception ex) {
                thrown[0] = ex;
            }
        });
        if (thrown[0] != null) {
            throw thrown[0];
        }
        NMATopComponentFixture.flush();

        assertSame("the structure's profile carries the fluctuation colouring", fluctuation,
                colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, other.structure).getColoringStrategy());
        assertEquals("kept atom colour of the structure that is not the Coloring panel's",
                colourOf(fluctuation, other.structure), kept(other.structure));
        assertSame("the Coloring panel stays on its structure", panels.structure, colors.getActiveColorable());
    }

    /**
     * The user's press: the button takes its new state, then its action runs the window's handler, on the event
     * thread as a click does.
     */
    private void press(boolean selected) throws Exception {
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            toggle.setSelected(selected);
            try {
                panels.invoke("jToggleFluctuationAction", new Class<?>[0]);
            } catch (Exception ex) {
                thrown[0] = ex;
            }
        });
        if (thrown[0] != null) {
            throw thrown[0];
        }
        NMATopComponentFixture.flush();
    }

    /** The atom colour the renderer keeps for the structure's sticks, filled from the profile when it holds none. */
    private static Color kept(Structure structure) {
        return cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, structure.getAtoms().get(0));
    }

    private static Color colourOf(ColoringStrategy strategy, Structure structure) {
        return ((AtomColoringStrategy) strategy).getColor(structure.getAtoms().get(0),
                (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure));
    }

    private static Residue oneResidue(Structure structure) {
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        Residue residue = new Residue();
        residue.setSequenceNumber(1);
        residue.setIdentifier("ILE");
        residue.setChain(chain);
        chain.addResidue(residue);
        structure.addResidue(residue);
        Atom atom = new Atom();
        atom.setName("CA");
        atom.setElement((byte) 6);
        residue.addAtom(atom);
        return residue;
    }
}
