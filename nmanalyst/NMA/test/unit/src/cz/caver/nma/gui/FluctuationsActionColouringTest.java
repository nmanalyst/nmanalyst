package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.renderer.util.StructureColorCache;
import java.io.File;
import java.nio.file.Files;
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
 * The Fluctuations action of the Visualization menu and the Tools toolbar, switched on for a structure whose
 * fluctuations it has to compute first: the colouring it sets once they are there reaches the atom colours the 3D
 * view keeps for the structure's sticks, also when the structure is not the Coloring panel's.
 *
 * <p>The action itself cannot be made here: when it is first used it registers with the render manager, which needs
 * the OpenGL display. Its colouring step asks for no instance, and is called as the action calls it, with the real
 * colouring controller and the renderer's own colour cache.</p>
 */
public class FluctuationsActionColouringTest {

    private static StructureColorController colors;
    private static StructureColorCache cache;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 33_000_000;

    @BeforeClass
    public static void installTheColourControllerAndTheRenderersColourCache() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-action-colouring-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
        cache = new StructureColorCache();
    }

    @Test
    public void afterTheActionsOwnComputationTheColouringReachesTheKeptAtomColoursOfAStructureThatIsNotTheColoringPanels()
            throws Exception {
        Structure computed = structure();
        Structure panels = structure();
        Atom atom = computed.getAtoms().get(0);
        colors.setActiveColorable(panels);
        // the 3D view has drawn the structure's sticks: its atom colours are kept
        Color drawnBefore = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        ColoringStrategy wantedColouring = residueStrategy("Hydrophobicity");
        Color wanted = ((AtomColoringStrategy) wantedColouring).getColor(atom, profileOf(computed));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", drawnBefore, wanted);

        // on the event thread, as the action runs it once its computation has ended
        SwingUtilities.invokeAndWait(()
                -> StructureFluctuationsViewAction1.colourAfterComputation(colors, wantedColouring, computed));

        assertSame("the structure's profile carries the colouring", wantedColouring, profileOf(computed).getColoringStrategy());
        assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
        assertSame("the Coloring panel is put back on the structure it was on", panels, colors.getActiveColorable());
        colors.setActiveColorable(null);
    }

    /** A structure of one isoleucine with an id of its own, coloured by residue type as a loaded structure may be. */
    private static Structure structure() {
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
        profile.setColoringStrategy(residueStrategy("Amino acid"));
        colors.assignColoringProfile(structure, profile);
        return structure;
    }

    private static StructureColorProfile profileOf(Structure structure) {
        return (StructureColorProfile) colors.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }

    private static ColoringStrategy residueStrategy(String name) {
        ColoringStrategy strategy = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, name);
        assertNotNull("no residue colouring strategy named " + name, strategy);
        return strategy;
    }
}
