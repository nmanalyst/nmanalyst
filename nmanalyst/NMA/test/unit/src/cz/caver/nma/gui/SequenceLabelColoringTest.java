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
import cz.caver.gui.structure.sequence.FastResidueSymbol;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The letter of a residue in the Sequence View takes the colour the residue has under the current
 * residue colouring: its amino-acid colour, its hydrophobicity or its charge.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code FastResidueSymbol.refreshColor} asked the colour profile for
 * {@code getColor(RESIDUE_COLORING_TYPE, residue.getTypeId())}: an index into the colour table of
 * whichever residue strategy is current. Only the "Amino acid" strategy keys its table by residue
 * type id. "Hydrophobicity" and "Charge" hold four entries each (ids 1 to 4: the two ends of the
 * scale, neutral, unknown) and compute a residue's colour from the residue itself in
 * {@code getColor(Atom, ColorProfile)}. Indexed by type id, their tables gave the four entries to
 * ALA (1), ARG (2), ASN (3) and ASP (4) and the default colour to every other residue, so the
 * letters could not show either property.</p>
 *
 * <p>Headless, real classes: StructureColorController with its registered strategies and built-in
 * colour schemes, StructureColorProfile, the strategies, Structure, Residue, Atom and
 * FastResidueSymbol. The symbol's constructor is skipped (Unsafe.allocateInstance) because it needs
 * a FastSequencePanel for its font metrics; {@code refreshColor} reads only the residue, which is
 * injected.</p>
 */
public class SequenceLabelColoringTest {

    private static StructureColorController colors;

    private Structure structure;
    private Map<String, Residue> residues;
    private StructureColorProfile profile;

    @BeforeClass
    public static void installTheColourControllerWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-sequence-colour-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        // The color module's Installer introduces this in the application; ColorSchemeManager
        // cannot be built without it, and the colour controller cannot be built without that.
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());

        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);
    }

    @Before
    public void buildFixture() {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);

        // Type ids 1 to 4 (ALA, ARG, ASN, ASP) are the ones a four-entry table answers for; ILE is
        // the most hydrophobic residue type (1.81) and GLU the most hydrophilic (-1.14); LYS is
        // positive, GLU and ASP negative.
        residues = new LinkedHashMap<>();
        for (String identifier : new String[]{"ALA", "ARG", "ASN", "ASP", "GLU", "ILE", "LYS", "LEU"}) {
            Residue residue = new Residue();
            residue.setSequenceNumber(chain.getResidues().size() + 1);
            residue.setIdentifier(identifier);
            residue.setChain(chain);
            chain.addResidue(residue);
            structure.addResidue(residue);
            Atom atom = new Atom();
            atom.setName("CA");
            atom.setElement((byte) 6);
            residue.addAtom(atom);
            residues.put(identifier, residue);
        }

        profile = new StructureColorProfile(colors, StructureColoringGroup.ATOMS_AND_BONDS);
    }

    @Test
    public void underHydrophobicityALetterTakesItsResiduesHydrophobicityColour() throws Exception {
        ColoringStrategy hydrophobicity = residueStrategy("Hydrophobicity");
        profile.setColoringStrategy(hydrophobicity);

        assertNotEquals("the fixture is vacuous: both ends of the scale have one colour in the 3D view",
                colourIn3D(hydrophobicity, "ILE"), colourIn3D(hydrophobicity, "GLU"));
        assertEquals("letters whose colour is not their residue's under Hydrophobicity",
                "", lettersThatDifferFromThe3DView(hydrophobicity));
    }

    @Test
    public void underChargeALetterTakesItsResiduesChargeColour() throws Exception {
        ColoringStrategy charge = residueStrategy("Charge");
        profile.setColoringStrategy(charge);

        assertNotEquals("the fixture is vacuous: a positive and a negative residue have one colour in the 3D view",
                colourIn3D(charge, "LYS"), colourIn3D(charge, "GLU"));
        assertEquals("letters whose colour is not their residue's under Charge",
                "", lettersThatDifferFromThe3DView(charge));
    }

    /** The default must not move: under "Amino acid" the letter keeps the colour of its residue type. */
    @Test
    public void underAminoAcidALetterKeepsItsResidueTypeColour() throws Exception {
        ColoringStrategy aminoAcid = residueStrategy("Amino acid");
        profile.setColoringStrategy(aminoAcid);

        for (Map.Entry<String, Residue> e : residues.entrySet()) {
            assertEquals("letter of " + e.getKey() + " under Amino acid",
                    asLetter(profile.getColor(colors.RESIDUE_COLORING_TYPE, e.getValue().getTypeId())),
                    letterColour(e.getKey()));
        }
    }

    private static ColoringStrategy residueStrategy(String name) {
        ColoringStrategy strategy = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, name);
        assertNotNull("no residue colouring strategy named " + name, strategy);
        return strategy;
    }

    /** One line per residue whose letter is not the colour the strategy gives the residue; empty when all agree. */
    private String lettersThatDifferFromThe3DView(ColoringStrategy strategy) throws Exception {
        StringBuilder wrong = new StringBuilder();
        for (String identifier : residues.keySet()) {
            Color expected = asLetter(colourIn3D(strategy, identifier));
            Color letter = letterColour(identifier);
            if (!expected.equals(letter)) {
                wrong.append("\n  ").append(identifier).append(" (type id ")
                        .append(residues.get(identifier).getTypeId()).append("): expected ")
                        .append(expected).append(", letter is ").append(letter);
            }
        }
        return wrong.toString();
    }

    /** What the 3D view draws the residue with: the strategy's colour for one of its atoms. */
    private Color colourIn3D(ColoringStrategy strategy, String identifier) {
        Atom atom = residues.get(identifier).getAtoms().get(0);
        return ((AtomColoringStrategy) strategy).getColor(atom, profile);
    }

    /**
     * The letter's own legibility rule (FastResidueSymbol.refreshColor), which is not under test: a
     * dark colour is used as it is, any other is darkened to 85 %.
     */
    private static Color asLetter(Color c) {
        if ((Color.pythDist(c, Color.BLACK) < 280) && (c.getGreen() < 180)) {
            return c;
        }
        return new Color((int) (c.getRed() * 0.85), (int) (c.getGreen() * 0.85), (int) (c.getBlue() * 0.85));
    }

    /** Builds the residue's symbol without its panel, colours it from the profile and reads the colour. */
    private Color letterColour(String identifier) throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        FastResidueSymbol symbol = (FastResidueSymbol) ((sun.misc.Unsafe) theUnsafe.get(null))
                .allocateInstance(FastResidueSymbol.class);
        Field residue = FastResidueSymbol.class.getDeclaredField("residue");
        residue.setAccessible(true);
        residue.set(symbol, residues.get(identifier));

        symbol.refreshColor(profile);

        Field foreground = FastResidueSymbol.class.getSuperclass().getDeclaredField("foregroundColor");
        foreground.setAccessible(true);
        return (Color) foreground.get(symbol);
    }
}
