package cz.caver.nma;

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
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.model.NMAResult;
import cz.caver.renderer.util.StructureColorCache;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.junit.After;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * A new normal-mode result and the colouring. The controller's {@code nmaResultAdded} sets the fluctuation colouring
 * in one case: the structure's Fluctuations toggle is on and its fluctuations have to be computed for the result. It
 * then colours the structure the result belongs to, also when the Coloring panel is on another structure, and
 * colours none while a workspace loads.
 *
 * <p>A real controller (built as in the other controller tests) whose fluctuation computation ends at once, the real
 * colouring controller and the renderer's own colour cache. The cache keeps a structure's atom colours from the first
 * time they are asked for, as the 3D view asks when it draws the sticks, so each test says when that drawing
 * happens.</p>
 */
public class ResultAddedColouringTest {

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

    /** The controller with a fluctuation computation that computes nothing and has ended when it returns. */
    private static final class Controller extends NMAController {

        final List<Structure> fluctuationsAskedFor = new ArrayList<>();
        int refreshes;

        @Override
        public Promise<Void> computeFluctuations(NMAResult nmaRes) {
            fluctuationsAskedFor.add(nmaRes.getStructure());
            return Promises.success(null);
        }

        /** What the listener's step does after its colouring: counted, so that a step that never ran is seen. */
        @Override
        public void colorChangeForStructuresAndRefresh() {
            refreshes++;
            super.colorChangeForStructuresAndRefresh();
        }
    }

    /** Where on the tint's scale of 0 to 100 the stand-in puts every residue: any value far from the atom colours. */
    private static final int MOBILE_PERCENT = 95;

    private static Controller controller;
    private static StructureColorController colors;
    private static StructureColorCache cache;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 32_000_000;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class,
                // the listener queues its colouring with invokeWhenUIReady: the platform's own window manager,
                // which the lookup would otherwise find, holds such a call back until a main window shows
                StubWindowManager.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-result-colouring-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
        controller = new Controller();
        NoRenderManager.installOn(controller);
        // the controller of the application looks the colouring controller up when it is built
        Field held = NMAController.class.getDeclaredField("structureColorController");
        held.setAccessible(true);
        held.set(controller, colors);
        cache = new StructureColorCache();
        colors.registerColoringStrategy(new Tint(colors, colors.RESIDUE_COLORING_TYPE));
        fluctuation = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
        byElement = colors.getColoringStrategy(colors.ATOM_COLORING_TYPE, "Atom element (structure)");
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        assertNotNull("no colouring by atom element is registered", byElement);
    }

    @After
    public void leaveNoLoadAndNoColoringPanelStructure() {
        controller.setGlobalLoadingFromWorkspace(false);
        controller.fluctuationsAskedFor.clear();
        controller.refreshes = 0;
        colors.setActiveColorable(null);
    }

    @Test
    public void aResultForAStructureWhoseToggleIsOnColoursThatStructureOnceItsFluctuationsAreComputed() throws Exception {
        Structure arrived = structureColouredBy(byElement);
        Structure panels = structureColouredBy(byElement);
        controller.setFluctuationBooleanStructMap(arrived, true);
        colors.setActiveColorable(panels);
        // the 3D view has drawn both structures' sticks by element: those atom colours are kept
        assertEquals(colourOf(byElement, arrived), kept(arrived));
        assertEquals(colourOf(byElement, panels), kept(panels));

        resultArrivesFor(arrived);

        assertTrue("its fluctuations are computed first", controller.fluctuationsAskedFor.contains(arrived));
        assertEquals("the step that follows the computation ran, to its refresh", 1, controller.refreshes);
        assertSame("the structure the result belongs to", fluctuation, profileOf(arrived).getColoringStrategy());
        assertEquals("kept atom colour of the structure the result belongs to", colourOf(fluctuation, arrived), kept(arrived));
        assertSame("the Coloring panel's structure keeps its colouring", byElement, profileOf(panels).getColoringStrategy());
        assertEquals("kept atom colour of the Coloring panel's structure", colourOf(byElement, panels), kept(panels));
        assertSame("the Coloring panel stays on its structure", panels, colors.getActiveColorable());
    }

    @Test
    public void aResultThatArrivesWhileAWorkspaceLoadsComputesTheFluctuationsAndChangesNoColouring() throws Exception {
        Structure arrived = structureColouredBy(byElement);
        Structure panels = structureColouredBy(byElement);
        controller.setFluctuationBooleanStructMap(arrived, true);
        colors.setActiveColorable(panels);
        controller.setGlobalLoadingFromWorkspace(true);

        resultArrivesFor(arrived);

        assertTrue("its fluctuations are computed", controller.fluctuationsAskedFor.contains(arrived));
        assertEquals("the step that follows the computation ran, to its refresh", 1, controller.refreshes);
        assertSame("the structure the result belongs to keeps the colouring it loads with", byElement,
                profileOf(arrived).getColoringStrategy());
        assertSame("the Coloring panel's structure keeps the colouring it loads with", byElement,
                profileOf(panels).getColoringStrategy());
    }

    /** The controller's listener called on the event thread, as a deferred event and a cached result call it. */
    private static void resultArrivesFor(Structure structure) throws Exception {
        NMAResult result = new NMAResult(1, structure);
        SwingUtilities.invokeAndWait(() -> controller.nmaResultAdded(new NMAEvent(controller, structure, result, null)));
        // the colouring after a fluctuation computation is queued behind the listener
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** A structure of one isoleucine with its colour profiles on the given colouring; it holds no fluctuations. */
    private static Structure structureColouredBy(ColoringStrategy strategy) {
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
        // a colour profile for each representation, as an opened structure has: the Coloring panel holds all of them
        for (StructureColoringGroup group : StructureColoringGroup.values()) {
            StructureColorProfile profile = new StructureColorProfile(colors, group);
            profile.setColoringStrategy(strategy);
            colors.assignColoringProfile(structure, profile);
        }
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour",
                colourOf(byElement, structure), colourOf(fluctuation, structure));
        return structure;
    }

    /** The atom colour the renderer keeps for the structure's sticks, filled from the profile when it holds none. */
    private static Color kept(Structure structure) {
        return cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, structure.getAtoms().get(0));
    }

    private static Color colourOf(ColoringStrategy strategy, Structure structure) {
        return ((AtomColoringStrategy) strategy).getColor(structure.getAtoms().get(0), profileOf(structure));
    }

    private static StructureColorProfile profileOf(Structure structure) {
        return (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }
}
