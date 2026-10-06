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
import java.util.Map;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The colouring a structure comes back with when a workspace loads: the one it was saved with. The fluctuation
 * colouring comes back only for a structure saved on it; any other colouring, the default colouring of a colouring
 * type among them, comes back as saved, and the structure is then not held as coloured by fluctuation.
 *
 * <p>The two steps of the load that decide it, called as the load calls them: the note of the colouring each
 * structure was saved with, taken before any normal-mode data is read, and the step at the load's end. A real
 * controller (built as in the other controller tests), the real colouring controller and the renderer's own colour
 * cache; each structure carries a colour profile for each representation, as a loaded structure does, and holds
 * fluctuations.</p>
 */
public class LoadColouringTest {

    /** The fluctuation tint with the controller's answer replaced by one value; the name the controller asks for. */
    private static final class Tint extends NormalModeColoringStrategy {

        Tint(ColorController controller, ColoringType type) {
            super(controller, type, false);
        }

        @Override
        public Color getColor(Atom atom, ColorProfile profile) {
            return getColor(MOBILE_PERCENT, profile);
        }
    }

    /** Where on the tint's scale of 0 to 100 the stand-in puts every residue: any value will do here. */
    private static final int MOBILE_PERCENT = 95;

    private static NMAController controller;
    private static StructureColorController colors;
    private static StructureColorCache cache;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 35_000_000;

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
        File home = Files.createTempDirectory("nma-load-colouring-test").toFile();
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
        // the colouring a structure has when it is opened
        byElement = colors.getDefaultColoringStrategy(colors.ATOM_COLORING_TYPE);
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        assertNotNull("the atom colourings have no default", byElement);
    }

    @Test
    public void aStructureSavedOnAColouringTypesDefaultColouringWithItsToggleOffComesBackOnThatColouring() throws Exception {
        ColoringStrategy typesDefault = colors.getDefaultColoringStrategy(colors.RESIDUE_COLORING_TYPE);
        assertNotNull("the residue colourings have no default", typesDefault);
        Structure structure = structureSavedOn(typesDefault, false);

        loadDecidesTheColouringOf(structure);

        assertOnEveryProfile(typesDefault, structure);
        assertFalse("the load decided on the fluctuation colouring", controller.shouldUseFluctuationColoring(structure));
        assertEquals("held as coloured by fluctuation", Boolean.FALSE, controller.getFluctuationBooleanStructMap().get(structure));
    }

    @Test
    public void aStructureSavedOnTheFluctuationColouringComesBackOnIt() throws Exception {
        Structure structure = structureSavedOn(fluctuation, true);

        loadDecidesTheColouringOf(structure);

        assertOnEveryProfile(fluctuation, structure);
        assertTrue("the load decided against the fluctuation colouring", controller.shouldUseFluctuationColoring(structure));
        assertEquals("held as coloured by fluctuation", Boolean.TRUE, controller.getFluctuationBooleanStructMap().get(structure));
    }

    @Test
    public void aStructureSavedOnAColouringThatIsNoTypesDefaultComesBackOnIt() throws Exception {
        ColoringStrategy notADefault = notTheDefaultOf(colors.RESIDUE_COLORING_TYPE);
        Structure structure = structureSavedOn(notADefault, false);

        loadDecidesTheColouringOf(structure);

        assertOnEveryProfile(notADefault, structure);
        assertFalse("the load decided on the fluctuation colouring", controller.shouldUseFluctuationColoring(structure));
        assertEquals("held as coloured by fluctuation", Boolean.FALSE, controller.getFluctuationBooleanStructMap().get(structure));
    }

    @Test
    public void ofTwoStructuresTheOneSavedOnTheFluctuationColouringComesBackOnItAndTheOtherOnItsOwn() throws Exception {
        ColoringStrategy notADefault = notTheDefaultOf(colors.RESIDUE_COLORING_TYPE);
        Structure on = structureSavedOn(fluctuation, true);
        Structure off = structureSavedOn(notADefault, false);

        loadDecidesTheColouringOf(on);
        loadDecidesTheColouringOf(off);

        assertOnEveryProfile(fluctuation, on);
        assertOnEveryProfile(notADefault, off);
        assertEquals("the first is held as coloured by fluctuation", Boolean.TRUE, controller.getFluctuationBooleanStructMap().get(on));
        assertEquals("the second is held as coloured by fluctuation", Boolean.FALSE, controller.getFluctuationBooleanStructMap().get(off));
    }

    /**
     * A load opens each structure first, and the 3D view draws it in the colouring a structure opens with and keeps
     * those atom colours; the saved colouring is put on the profiles after that. A structure that is not the Coloring
     * panel's must not stay drawn in the colours it opened with.
     */
    @Test
    public void aStructureThatIsNotTheColoringPanelsIsDrawnInTheTypesDefaultColouringItWasSavedOn() throws Exception {
        ColoringStrategy typesDefault = colors.getDefaultColoringStrategy(colors.RESIDUE_COLORING_TYPE);
        assertNotNull("the residue colourings have no default", typesDefault);
        assertTheSticksEndInTheColouringSaved(typesDefault);
    }

    @Test
    public void aStructureThatIsNotTheColoringPanelsIsDrawnInTheOtherColouringItWasSavedOn() throws Exception {
        assertTheSticksEndInTheColouringSaved(notTheDefaultOf(colors.RESIDUE_COLORING_TYPE));
    }

    /**
     * The load's last restore: a colouring decision deferred while the load restored the active modes is applied when
     * the load leaves its loading context, after the step at the load's end. It reaches the kept atom colours of a
     * structure that is not the Coloring panel's as that step does.
     */
    @Test
    public void aDeferredDecisionForAStructureThatIsNotTheColoringPanelsReachesTheAtomColoursKeptForItsSticks() throws Exception {
        ColoringStrategy saved = notTheDefaultOf(colors.RESIDUE_COLORING_TYPE);
        Structure panels = structureSavedOn(saved, false);
        Structure other = structureSavedOn(byElement, false);
        Atom atom = other.getAtoms().get(0);
        // opened: the 3D view draws the structure's sticks by element and keeps those atom colours
        Color opened = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        // then the workspace's colouring is put on its profiles
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            colors.getColorProfile(group, other).setColoringStrategy(saved);
        }
        Color wanted = ((AtomColoringStrategy) saved).getColor(atom,
                (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, other));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", opened, wanted);
        Method note = NMAController.class.getDeclaredMethod("noteColouringSavedWith", Structure.class, StructureColorController.class);
        note.setAccessible(true);
        Field deferredField = NMAController.class.getDeclaredField("deferredColoringDecisions");
        deferredField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, Boolean> deferred = (Map<Structure, Boolean>) deferredField.get(controller);
        colors.setActiveColorable(panels);
        Throwable[] thrown = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    controller.setWorkspaceLoadingContext(true);
                    note.invoke(controller, other, colors);
                    // what a change of the structure's single active mode leaves while the load restores the modes
                    deferred.put(other, Boolean.TRUE);
                    controller.setWorkspaceLoadingContext(false);
                } catch (ReflectiveOperationException ex) {
                    thrown[0] = ex.getCause() != null ? ex.getCause() : ex;
                }
            });
            if (thrown[0] != null) {
                throw new AssertionError("a step of the load threw", thrown[0]);
            }
            // the deferred decisions are queued behind the step that left the loading context: let them run
            SwingUtilities.invokeAndWait(() -> {
            });

            assertTrue("the deferred decisions were not applied", deferred.isEmpty());
            assertOnEveryProfile(saved, other);
            assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                    wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
            assertSame("the Coloring panel stays on its structure", panels, colors.getActiveColorable());
        } finally {
            deferred.clear();
            colors.setActiveColorable(null);
        }
    }

    private static void assertTheSticksEndInTheColouringSaved(ColoringStrategy saved) throws Exception {
        Structure panels = structureSavedOn(saved, false);
        Structure other = structureSavedOn(byElement, false);
        Atom atom = other.getAtoms().get(0);
        // opened: the 3D view draws the structure's sticks by element and keeps those atom colours
        Color opened = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        // then the workspace's colouring is put on its profiles
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            colors.getColorProfile(group, other).setColoringStrategy(saved);
        }
        Color wanted = ((AtomColoringStrategy) saved).getColor(atom,
                (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, other));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", opened, wanted);
        colors.setActiveColorable(panels);
        try {
            loadDecidesTheColouringOf(other);

            assertOnEveryProfile(saved, other);
            assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                    wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
            assertSame("the Coloring panel stays on its structure", panels, colors.getActiveColorable());
        } finally {
            colors.setActiveColorable(null);
        }
    }

    /**
     * The two steps of the load for one structure, on the event thread as the load runs them: the colouring it was
     * saved with is noted, then the load's end restores it.
     */
    private static void loadDecidesTheColouringOf(Structure structure) throws Exception {
        Method note = NMAController.class.getDeclaredMethod("noteColouringSavedWith", Structure.class, StructureColorController.class);
        note.setAccessible(true);
        Method atLoadEnd = NMAController.class.getDeclaredMethod("restoreColouringAtLoadEnd", Structure.class, boolean.class);
        atLoadEnd.setAccessible(true);
        Throwable[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                note.invoke(controller, structure, colors);
                // the structure's fluctuations were stored in the workspace
                atLoadEnd.invoke(controller, structure, true);
            } catch (ReflectiveOperationException ex) {
                thrown[0] = ex.getCause() != null ? ex.getCause() : ex;
            }
        });
        if (thrown[0] != null) {
            throw new AssertionError("a step of the load threw", thrown[0]);
        }
    }

    private static void assertOnEveryProfile(ColoringStrategy expected, Structure structure) {
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            assertSame("colouring of the profile " + group.getName(), expected, colors.getColorProfile(group, structure).getColoringStrategy());
        }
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

    /**
     * A structure of one isoleucine as a workspace's colouring member restores it: a colour profile for each
     * representation on the given colouring, its fluctuations stored, and the Fluctuations toggle as saved.
     */
    private static Structure structureSavedOn(ColoringStrategy strategy, boolean toggle) throws Exception {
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
        controller.setFluctuationBooleanStructMap(structure, toggle);
        return structure;
    }
}
