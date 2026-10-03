package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.structure.sequence.FastResidueSymbol;
import cz.caver.nma.NormalModeColoringStrategy;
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
 * The letters of the Sequence View under the NMA fluctuation colouring, the colouring every structure
 * has once its modes are computed (NMATopComponent: AUTO_APPLY_FLUCTUATION_COLORING).
 *
 * <p><b>WHY THIS EXISTS.</b> {@code FastResidueSymbol.refreshColor} asked {@code
 * getColor(RESIDUE_COLORING_TYPE, residue.getTypeId())}. {@code NormalModeColoringStrategy.getColor(int,
 * ColorProfile)} reads that index as a fluctuation in percent and answers the colour that far from
 * blue to red, without asking the controller for anything. Every letter was therefore tinted by its
 * residue TYPE, alanine at 1 percent and valine at 20 percent, whatever the residue's fluctuation:
 * two alanines with fluctuations 0.05 and 0.95 had one colour. The Sequence View took that tint the
 * first time it was rebuilt after a mode computation, that is at the first trajectory.</p>
 *
 * <p>No NMAController is built. {@link Stubbed} answers the fluctuation from a map and then does
 * what the real {@code getColor(Atom, ColorProfile)} does with it (its last line), so the test shows
 * that the letter asks the strategy for the residue's own colour and uses the answer. The real
 * lookup of the controller and of the residue's fluctuation is not covered here.</p>
 */
public class SequenceLabelFluctuationTest {

    /** The fluctuation tint with the controller's answer replaced by a map; nothing else changed. */
    private static final class Stubbed extends NormalModeColoringStrategy {

        final Map<Residue, Double> fluctuation = new LinkedHashMap<>();

        Stubbed(ColorController controller, ColoringType type) {
            super(controller, type, false);
        }

        @Override
        public Color getColor(Atom atom, ColorProfile profile) {
            Double value = fluctuation.get(atom.getResidue());
            return getColor((int) (value * 100), profile);      // NormalModeColoringStrategy.getColor(Atom, ...)
        }
    }

    private static StructureColorController colors;

    private Structure structure;
    private Chain chain;
    private StructureColorProfile profile;
    private Stubbed tint;

    @BeforeClass
    public static void installTheColourControllerWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-sequence-fluctuation-test").toFile();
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
        chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        profile = new StructureColorProfile(colors, StructureColoringGroup.ATOMS_AND_BONDS);
        // the strategy the NMA Installer registers, made the structure's current strategy as
        // NMATopComponent.applyFluctuationColoring makes it
        tint = new Stubbed(colors, colors.RESIDUE_COLORING_TYPE);
        profile.setColoringStrategy(tint);
    }

    /** The letter is the colour the 3D view gives the residue, which follows its fluctuation and not its type. */
    @Test
    public void aLetterFollowsItsResiduesFluctuation() throws Exception {
        Residue rigidAlanine = newResidue("ALA", 0.05);
        Residue mobileAlanine = newResidue("ALA", 0.95);
        Residue rigidValine = newResidue("VAL", 0.05);

        Color rigid = tint.getColor(5, profile);
        Color mobile = tint.getColor(95, profile);
        assertNotEquals("the fixture is vacuous: 0.05 and 0.95 have one colour", rigid, mobile);

        assertEquals("letter of an alanine with fluctuation 0.05", rigid, letterColour(rigidAlanine));
        assertEquals("letter of an alanine with fluctuation 0.95", mobile, letterColour(mobileAlanine));
        assertEquals("letter of a valine with fluctuation 0.05", rigid, letterColour(rigidValine));
    }

    private Residue newResidue(String identifier, double fluctuation) {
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
        tint.fluctuation.put(residue, fluctuation);
        return residue;
    }

    /** Builds the residue's symbol without its panel, colours it from the profile and reads the colour. */
    private Color letterColour(Residue r) throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        FastResidueSymbol symbol = (FastResidueSymbol) ((sun.misc.Unsafe) theUnsafe.get(null))
                .allocateInstance(FastResidueSymbol.class);
        Field residue = FastResidueSymbol.class.getDeclaredField("residue");
        residue.setAccessible(true);
        residue.set(symbol, r);

        symbol.refreshColor(profile);

        Field foreground = FastResidueSymbol.class.getSuperclass().getDeclaredField("foregroundColor");
        foreground.setAccessible(true);
        return (Color) foreground.get(symbol);
    }
}
