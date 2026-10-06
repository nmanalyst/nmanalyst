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
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * A colouring set on a structure reaches the atom colours the 3D view keeps for its sticks, also when the structure is
 * not the one the Coloring panel is on, which is the case of every structure but one when several are active.
 *
 * <p>The cache under test is the renderer's own class, registered with the real colouring controller as the
 * renderer's instance is. Each structure carries the one colour profile the sticks are drawn from.</p>
 */
public class StructureColouringChangeTest {

    private static StructureColorController colors;
    private static StructureColorCache cache;
    /**
     * Structures are equal when their ids are, and the controller and the cache key their maps by structure. A
     * structure built here would otherwise share its id, 0, with every structure another test of the suite builds.
     */
    private static int nextStructureId = 30_000_000;

    @BeforeClass
    public static void installTheColourControllerAndTheRenderersColourCache() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-colouring-change-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
        cache = new StructureColorCache();
    }

    @Test
    public void aColouringSetOnAStructureThatIsNotTheColoringPanelsReachesItsKeptAtomColours() {
        Structure coloured = structure();
        Structure panels = structure();
        Atom atom = coloured.getAtoms().get(0);
        colors.setActiveColorable(panels);
        // the 3D view has drawn the structure's sticks: its atom colours are kept
        Color drawnBefore = cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        ColoringStrategy hydrophobicity = residueStrategy("Hydrophobicity");

        StructureColouringChange.apply(colors, hydrophobicity, coloured);

        Color wanted = ((AtomColoringStrategy) hydrophobicity).getColor(atom, profileOf(coloured));
        assertNotEquals("the fixture is vacuous: both colourings give the atom one colour", drawnBefore, wanted);
        assertEquals("the atom colour the 3D view keeps for the structure's sticks",
                wanted, cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
        assertSame("the Coloring panel is put back on the structure it was on", panels, colors.getActiveColorable());
    }

    @Test
    public void theColoringPanelsOwnStructureIsColouredAndStaysThePanels() {
        Structure coloured = structure();
        Atom atom = coloured.getAtoms().get(0);
        colors.setActiveColorable(coloured);
        cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom);
        ColoringStrategy hydrophobicity = residueStrategy("Hydrophobicity");

        StructureColouringChange.apply(colors, hydrophobicity, coloured);

        assertEquals(((AtomColoringStrategy) hydrophobicity).getColor(atom, profileOf(coloured)),
                cache.getColor(StructureColoringGroup.ATOMS_AND_BONDS, atom));
        assertSame(coloured, colors.getActiveColorable());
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
