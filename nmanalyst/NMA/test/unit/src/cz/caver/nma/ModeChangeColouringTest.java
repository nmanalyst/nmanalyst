package cz.caver.nma;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.renderer.util.StructureColorCache;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Collections;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The colouring of a structure when its active modes or its mode range change ({@code colorChangedFluctuations}): the
 * colouring the structure carries at that moment decides. A structure on the fluctuation colouring is coloured again
 * with the fluctuations of the modes now active, also when it is not the Coloring panel's; a structure on any other
 * colouring keeps it. Neither the colouring a workspace load noted for the structure nor the load's decision for it
 * is put back: a colouring chosen after the load stays.
 *
 * <p>A real controller (built as in the other controller tests), the real colouring controller and the renderer's
 * own colour cache; each structure carries a colour profile for each representation and holds fluctuations.</p>
 */
public class ModeChangeColouringTest {

    /** The fluctuation tint with the controller's answer replaced by the value the test sets for the active modes. */
    private static final class Tint extends NormalModeColoringStrategy {

        Tint(ColorController controller, ColoringType type) {
            super(controller, type, false);
        }

        @Override
        public Color getColor(Atom atom, ColorProfile profile) {
            return getColor(percentOfTheActiveModes, profile);
        }
    }

    /** Where on the tint's scale of 0 to 100 the stand-in puts every residue: two values far apart, one for each set of modes. */
    private static final int EARLIER_MODES_PERCENT = 15;
    private static final int NEW_MODES_PERCENT = 90;

    private static volatile int percentOfTheActiveModes = EARLIER_MODES_PERCENT;
    private static NMAController controller;
    private static StructureColorController colors;
    private static StructureColorCache cache;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 36_000_000;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-mode-change-colouring-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
        controller = new NMAController();
        NoRenderManager.installOn(controller);
        // the controller of the application looks the colouring controller up when it is built
        Field held = NMAController.class.getDeclaredField("structureColorController");
        held.setAccessible(true);
        held.set(controller, colors);
        colors.registerColoringStrategy(new Tint(colors, colors.RESIDUE_COLORING_TYPE));
        cache = new StructureColorCache();
        fluctuation = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
        byElement = colors.getDefaultColoringStrategy(colors.ATOM_COLORING_TYPE);
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        assertNotNull("the atom colourings have no default", byElement);
    }

    @Test
    public void aStructureOnTheFluctuationColouringThatIsNotTheColoringPanelsIsDrawnWithTheFluctuationsOfTheNewModes() throws Exception {
        Structure coloured = structureOn(fluctuation);
        Structure panels = structureOn(byElement);
        Atom atom = coloured.getAtoms().get(0);
        colors.setActiveColorable(panels);
        try {
            // the 3D view has drawn the structure's sticks with the fluctuations of the earlier modes: those colours are kept
            percentOfTheActiveModes = EARLIER_MODES_PERCENT;
            Color drawnBefore = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
            // the active modes change: the fluctuation of every residue is another one
            percentOfTheActiveModes = NEW_MODES_PERCENT;
            Color wanted = ((AtomColoringStrategy) fluctuation).getColor(atom, profileOf(coloured));
            assertNotEquals("the fixture is vacuous: both sets of modes give the atom one colour", drawnBefore, wanted);

            modesChangeFor(coloured);

            assertOnEveryProfile(fluctuation, coloured);
            assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                    wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
            assertSame("the Coloring panel stays on its structure", panels, colors.getActiveColorable());
        } finally {
            percentOfTheActiveModes = EARLIER_MODES_PERCENT;
            colors.setActiveColorable(null);
        }
    }

    @Test
    public void aStructureOfALoadSwitchedToTheFluctuationColouringAfterTheLoadKeepsIt() throws Exception {
        ColoringStrategy saved = colors.getDefaultColoringStrategy(colors.RESIDUE_COLORING_TYPE);
        assertNotNull("the residue colourings have no default", saved);
        Structure structure = structureOn(saved);
        loadNotesTheColouringOf(structure);
        // after the load the user switches the Fluctuations toggle on
        putOnEveryProfile(fluctuation, structure);

        modesChangeFor(structure);

        assertOnEveryProfile(fluctuation, structure);
    }

    @Test
    public void aStructureSavedOnTheFluctuationColouringAndPutOnAnotherOneAfterTheLoadKeepsThatOne() throws Exception {
        Structure structure = structureOn(fluctuation);
        loadNotesTheColouringOf(structure);
        // after the load the user switches the Fluctuations toggle off
        putOnEveryProfile(byElement, structure);

        modesChangeFor(structure);

        assertOnEveryProfile(byElement, structure);
    }

    @Test
    public void aStructureOfALoadPutOnAnotherColouringAfterTheLoadKeepsThatOne() throws Exception {
        ColoringStrategy saved = colors.getDefaultColoringStrategy(colors.RESIDUE_COLORING_TYPE);
        ColoringStrategy chosen = notTheDefaultOf(colors.RESIDUE_COLORING_TYPE);
        Structure structure = structureOn(saved);
        loadNotesTheColouringOf(structure);
        // after the load the user chooses another colouring in the Coloring panel
        putOnEveryProfile(chosen, structure);

        modesChangeFor(structure);

        assertOnEveryProfile(chosen, structure);
    }

    @Test
    public void aStructureWithOneRepresentationOnTheFluctuationColouringKeepsTheColouringOfEachRepresentation() throws Exception {
        Structure structure = structureOn(byElement);
        colors.getColorProfile(StructureColoringGroup.CARTOON, structure).setColoringStrategy(fluctuation);
        // a load that found the fluctuation colouring on the structure decided on it for the whole structure
        controller.setStructureFluctuationColoring(structure, true);

        modesChangeFor(structure);

        assertSame("colouring of the cartoon", fluctuation,
                colors.getColorProfile(StructureColoringGroup.CARTOON, structure).getColoringStrategy());
        assertSame("colouring of the atoms and bonds", byElement,
                colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure).getColoringStrategy());
        assertSame("colouring of the surface", byElement,
                colors.getColorProfile(StructureColoringGroup.SURFACE, structure).getColoringStrategy());
    }

    /** The controller's colouring step, on the event thread, as a change of the active modes or of the range calls it. */
    private static void modesChangeFor(Structure structure) throws Exception {
        SwingUtilities.invokeAndWait(() -> controller.colorChangedFluctuations(structure));
    }

    /** The step of a workspace load that notes the colouring a structure was saved with, on the event thread. */
    private static void loadNotesTheColouringOf(Structure structure) throws Exception {
        Method note = NMAController.class.getDeclaredMethod("noteColouringSavedWith", Structure.class, StructureColorController.class);
        note.setAccessible(true);
        Throwable[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                note.invoke(controller, structure, colors);
            } catch (ReflectiveOperationException ex) {
                thrown[0] = ex.getCause() != null ? ex.getCause() : ex;
            }
        });
        if (thrown[0] != null) {
            throw new AssertionError("the load's note of the colouring threw", thrown[0]);
        }
    }

    private static void putOnEveryProfile(ColoringStrategy strategy, Structure structure) {
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            colors.getColorProfile(group, structure).setColoringStrategy(strategy);
        }
    }

    private static void assertOnEveryProfile(ColoringStrategy expected, Structure structure) {
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            assertSame("colouring of the profile " + group.getName(), expected, colors.getColorProfile(group, structure).getColoringStrategy());
        }
    }

    private static StructureColorProfile profileOf(Structure structure) {
        return (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }

    /** A colouring of the type that is not the type's default one. */
    private static ColoringStrategy notTheDefaultOf(ColoringType type) {
        ColoringStrategy typesDefault = colors.getDefaultColoringStrategy(type);
        for (ColoringStrategy strategy : colors.getColoringStrategies(Collections.<ColoringGroup>emptySet(), type)) {
            if (strategy != typesDefault && strategy != fluctuation) {
                return strategy;
            }
        }
        throw new AssertionError("the colouring type " + type.getName() + " holds its default colouring only");
    }

    /** A structure of one isoleucine with a colour profile for each representation on the given colouring, and fluctuations. */
    private static Structure structureOn(ColoringStrategy strategy) throws Exception {
        Structure structure = new Structure();
        structure.setId(++nextStructureId);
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
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            StructureColorProfile profile = new StructureColorProfile(colors, group);
            profile.setColoringStrategy(strategy);
            colors.assignColoringProfile(structure, profile);
        }
        NMAs nmas = new NMAs(1, new NMAResult(1, structure), null);
        controller.getFluctMapRawByMode(structure).put(new NMA(0, 0, nmas), Collections.singletonMap(residue, 1.0));
        return structure;
    }
}
