package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NormalModeColoringStrategy;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The colouring of a structure once the fluctuations a normal-mode computation computed for it are there
 * ({@code afterFluctuationsComputed}): it is put on the fluctuation colouring whether or not it is still active.
 *
 * <p>WHY THIS CLASS EXISTS. The colouring is the sign that the fluctuations of a structure are there. A structure
 * deactivated while they were computed used to be left on the colouring it had, with its fluctuations computed and
 * nothing on screen to say so. The window is still updated for the active structures only (see
 * {@code FluctuationColouringScope}); the colouring no longer depends on that. The step sat inside the completion of
 * the computation, three callbacks deep, where no test could reach it; it is its own method now, and this class
 * drives it.</p>
 *
 * <p>The step under test is the window's own, on the fixture of the slider tests: the real window allocated without
 * its constructor over a real controller, with the real colouring controller. It is called on the test's thread, as
 * the computation's completion calls it, not on the event thread.</p>
 */
public class ComputedFluctuationsColouringTest {

    /** The fluctuation tint with the controller's answer replaced by one value; the name the window asks for. */
    private static final class Tint extends NormalModeColoringStrategy {

        Tint(ColorController controller, ColoringType type) {
            super(controller, type, false);
        }

        @Override
        public Color getColor(Atom atom, ColorProfile profile) {
            return getColor(95, profile);
        }
    }

    private static StructureColorController colors;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;

    private NMATopComponentFixture stillActive;
    private NMATopComponentFixture deactivated;

    @BeforeClass
    public static void installTheColourControllerAndTheWindowsFixture() throws Exception {
        // The colouring controller is built the first time it is looked up, and only when the colours directory is
        // set by then. The fixture's controller looks it up when it is built, so the directory comes first: this
        // class then installs the same way whether or not a colouring test ran before it.
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-computed-fluctuations-colouring-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        assertNotNull("StructureColorController did not install", StructureColorController.getDefault());

        NMATopComponentFixture.install();
        Lookup.getDefault().lookup(Configuration.class)
                .introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController is gone after the fixture installed", colors);
        colors.registerColoringStrategy(new Tint(colors, colors.RESIDUE_COLORING_TYPE));
        fluctuation = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        byElement = colors.getColoringStrategy(colors.ATOM_COLORING_TYPE, "Atom element (structure)");
        assertNotNull("no colouring by atom element is registered", byElement);
    }

    @AfterClass
    public static void uninstall() {
        NMATopComponentFixture.uninstall();
    }

    /**
     * Two structures coloured by element whose fluctuations are stored, neither held as coloured by fluctuation: the
     * first is active, the second was deactivated while its fluctuations were computed.
     */
    @Before
    public void oneActiveStructureAndOneDeactivatedMeanwhile() throws Exception {
        stillActive = new NMATopComponentFixture();
        deactivated = new NMATopComponentFixture();
        withStoredFluctuations(stillActive, byElement, false);
        withStoredFluctuations(deactivated, byElement, false);
        NMATopComponentFixture.structureController.getActiveStructures().clear();
        NMATopComponentFixture.structureController.getActiveStructures().add(stillActive.structure);
        NMATopComponentFixture.structureController.getStructures().add(stillActive.structure);
        NMATopComponentFixture.structureController.getStructures().add(deactivated.structure);
        NMATopComponentFixture.set(stillActive.topComponent, "structureColorController", colors);
        NMATopComponentFixture.set(stillActive.topComponent, "jToggleFluctuation", new JToggleButton());
    }

    @After
    public void dispose() {
        colors.setActiveColorable(null);
        stillActive.dispose();
        deactivated.dispose();
    }

    @Test
    public void aStructureDeactivatedMeanwhileIsColouredByFluctuation() throws Exception {
        theFluctuationsArriveFor(deactivated, true);

        assertOnEveryProfile("the structure deactivated meanwhile", fluctuation, deactivated.structure);
        assertEquals("it is held as coloured by fluctuation", Boolean.TRUE, heldAsColoured(deactivated));
        assertOnEveryProfile("the other structure", byElement, stillActive.structure);
    }

    @Test
    public void aStructureStillActiveIsColouredByFluctuation() throws Exception {
        theFluctuationsArriveFor(stillActive, true);

        assertOnEveryProfile("the structure still active", fluctuation, stillActive.structure);
        assertEquals("it is held as coloured by fluctuation", Boolean.TRUE, heldAsColoured(stillActive));
        assertOnEveryProfile("the other structure", byElement, deactivated.structure);
    }

    /** The computation can be asked not to colour: then neither kind of structure changes colouring. */
    @Test
    public void whenTheComputationIsNotToColourNoStructureChangesColouring() throws Exception {
        theFluctuationsArriveFor(deactivated, false);
        theFluctuationsArriveFor(stillActive, false);

        assertOnEveryProfile("the structure deactivated meanwhile", byElement, deactivated.structure);
        assertOnEveryProfile("the structure still active", byElement, stillActive.structure);
        assertFalse("the first is held as coloured by fluctuation", Boolean.TRUE.equals(heldAsColoured(deactivated)));
        assertFalse("the second is held as coloured by fluctuation", Boolean.TRUE.equals(heldAsColoured(stillActive)));
    }

    /** The window's step as the completion of the computation calls it: on the calling thread. */
    private void theFluctuationsArriveFor(NMATopComponentFixture each, boolean colouringWanted) throws Exception {
        assertFalse("this test has to call the step off the event thread", SwingUtilities.isEventDispatchThread());
        stillActive.invoke("afterFluctuationsComputed",
                new Class<?>[]{Structure.class, List.class, boolean.class, ProgressHandle.class, int.class},
                each.structure, Collections.singletonList("A"), colouringWanted, null, 1);
        NMATopComponentFixture.flush();
        NMATopComponentFixture.flush();
        NMATopComponentFixture.flush();
    }

    private static Boolean heldAsColoured(NMATopComponentFixture each) {
        return NMATopComponentFixture.controller.getFluctuationBooleanStructMap().get(each.structure);
    }

    private static void assertOnEveryProfile(String which, ColoringStrategy expected, Structure structure) {
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            assertSame(which + ", colouring of the profile " + group.getName(), expected,
                    colors.getColorProfile(group, structure).getColoringStrategy());
        }
    }

    /**
     * One isoleucine in chain A, a colour profile for each representation on the given colouring, fluctuations
     * stored, and whether the structure is held as coloured by fluctuation.
     */
    private static void withStoredFluctuations(NMATopComponentFixture each, ColoringStrategy savedOn, boolean held) {
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(each.structure);
        each.structure.addChain(chain);
        Residue residue = new Residue();
        residue.setSequenceNumber(1);
        residue.setIdentifier("ILE");
        residue.setChain(chain);
        chain.addResidue(residue);
        each.structure.addResidue(residue);
        Atom atom = new Atom();
        atom.setName("CA");
        atom.setElement((byte) 6);
        residue.addAtom(atom);
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            StructureColorProfile profile = new StructureColorProfile(colors, group);
            profile.setColoringStrategy(savedOn);
            colors.assignColoringProfile(each.structure, profile);
        }
        NMATopComponentFixture.controller.getFluctMapRawByMode(each.structure)
                .put(each.modes.get(NMATopComponentFixture.FIRST_SHOWN), Collections.singletonMap(residue, 1.0));
        NMATopComponentFixture.controller.setFluctuationBooleanStructMap(each.structure, held);
    }
}
