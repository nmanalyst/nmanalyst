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
 * The controller's own colouring step, {@code colorChangedFluctuations}, which sets the fluctuation colouring again
 * on a structure of a loaded workspace when its active modes change: the colouring reaches the atom colours the 3D
 * view keeps for the structure's sticks, also when the structure is not the Coloring panel's.
 *
 * <p>A real controller (built as in the other controller tests), the real colouring controller and the renderer's
 * own colour cache. The structure is flagged as one that uses the fluctuation colouring, as a workspace load flags
 * it, and holds fluctuations.</p>
 */
public class ColourChangedFluctuationsTest {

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

    /** Where on the tint's scale of 0 to 100 the stand-in puts every residue: any value far from the atom colours. */
    private static final int MOBILE_PERCENT = 95;

    private static NMAController controller;
    private static StructureColorController colors;
    private static StructureColorCache cache;
    private static ColoringStrategy fluctuation;
    private static ColoringStrategy byElement;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 31_000_000;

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
        File home = Files.createTempDirectory("nma-controller-colouring-test").toFile();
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
        cache = new StructureColorCache();
        colors.registerColoringStrategy(new Tint(colors, colors.RESIDUE_COLORING_TYPE));
        fluctuation = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
        byElement = colors.getColoringStrategy(colors.ATOM_COLORING_TYPE, "Atom element (structure)");
        assertNotNull("no fluctuation colouring is registered", fluctuation);
        assertNotNull("no colouring by atom element is registered", byElement);
    }

    @Test
    public void theColouringSetAgainOnAStructureThatIsNotTheColoringPanelsReachesItsKeptAtomColours() throws Exception {
        Structure coloured = structureWithFluctuations();
        Structure panels = structureWithFluctuations();
        Atom atom = coloured.getAtoms().get(0);
        colors.setActiveColorable(panels);
        controller.setStructureFluctuationColoring(coloured, true);
        // the 3D view has drawn the structure's sticks by element: its atom colours are kept
        Color drawnBefore = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        Color wanted = ((AtomColoringStrategy) fluctuation).getColor(atom, profileOf(coloured));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", drawnBefore, wanted);

        // on the event thread, as a change of the marked modes calls it
        SwingUtilities.invokeAndWait(() -> controller.colorChangedFluctuations(coloured));

        assertSame("the structure's profile carries the fluctuation colouring", fluctuation, profileOf(coloured).getColoringStrategy());
        assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
        assertSame("the Coloring panel is put back on the structure it was on", panels, colors.getActiveColorable());
        colors.setActiveColorable(null);
    }

    @Test
    public void theColouringAtTheEndOfAWorkspaceLoadReachesTheKeptAtomColoursOfAStructureThatIsNotTheColoringPanels()
            throws Exception {
        Structure loaded = structureWithFluctuations();
        Structure panels = structureWithFluctuations();
        Atom atom = loaded.getAtoms().get(0);
        colors.setActiveColorable(panels);
        // the 3D view has drawn the structure's sticks by element: its atom colours are kept
        Color drawnBefore = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        Color wanted = ((AtomColoringStrategy) fluctuation).getColor(atom, profileOf(loaded));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", drawnBefore, wanted);

        // the step the load runs at its end for a structure it decided to colour by fluctuation, on the event thread
        // as the load runs it
        Method atLoadEnd = NMAController.class.getDeclaredMethod("colourByFluctuationAtLoadEnd", Structure.class);
        atLoadEnd.setAccessible(true);
        Throwable[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                atLoadEnd.invoke(controller, loaded);
            } catch (ReflectiveOperationException ex) {
                thrown[0] = ex.getCause() != null ? ex.getCause() : ex;
            }
        });
        if (thrown[0] != null) {
            throw new AssertionError("the step threw", thrown[0]);
        }

        assertSame("the structure's profile carries the fluctuation colouring", fluctuation, profileOf(loaded).getColoringStrategy());
        assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
        assertEquals("the structure is held as coloured by fluctuation", Boolean.TRUE,
                controller.getFluctuationBooleanStructMap().get(loaded));
        assertSame("the Coloring panel is put back on the structure it was on", panels, colors.getActiveColorable());
        colors.setActiveColorable(null);
    }

    /** A structure of one isoleucine with a mode and a fluctuation for it, coloured by element. */
    private static Structure structureWithFluctuations() throws Exception {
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
        StructureColorProfile profile = new StructureColorProfile(colors, StructureColoringGroup.ATOMS_AND_BONDS);
        profile.setColoringStrategy(byElement);
        colors.assignColoringProfile(structure, profile);
        NMAs nmas = new NMAs(1, new NMAResult(1, structure), null);
        controller.getFluctMapRawByMode(structure).put(new NMA(0, 0, nmas), Collections.singletonMap(residue, 1.0));
        return structure;
    }

    private static StructureColorProfile profileOf(Structure structure) {
        return (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }
}
