package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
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
import cz.caver.gui.structure.sequence.FastSequencePanel;
import cz.caver.gui.structure.sequence.SequenceTopComponent;
import java.awt.EventQueue;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The letters of the Sequence View follow a change of the structure colouring.
 *
 * <p><b>WHY THIS EXISTS.</b> A letter is coloured when its symbol is built ({@code FastResidueSymbol}'s
 * constructor) and {@code FastSequencePanel.refreshColors} had one caller,
 * {@code SequenceTopComponent.refreshSequenceColors}, which nothing called: no class of the sequence
 * package listened for colouring events. Switching the scheme, or computing modes (which applies the
 * fluctuation colouring), recoloured the 3D view and left the letters as they were built.</p>
 *
 * <p>Headless, real classes: StructureColorController, its strategies, StructureColorProfile,
 * FastResidueSymbol, FastSequencePanel.refreshColors and the SequenceTopComponent's own handler. The
 * three GUI objects are allocated without their constructors (Unsafe.allocateInstance), which need
 * the window system, a RenderManager and font metrics; the fields the handler reads are injected.
 * What the test does NOT cover is the one line of {@code init()} that registers the window with the
 * colour controller: the test makes that registration itself.</p>
 */
public class SequenceFollowsColoringChangeTest {

    private static StructureColorController colors;
    private static sun.misc.Unsafe unsafe;

    private Structure structure;
    private StructureColorProfile profile;
    private Map<String, Residue> residues;
    private Map<String, FastResidueSymbol> symbols;
    private Object window;
    /** The colour controller's active colourable as the set-up found it, put back by the clean-up. */
    private Colorable activeColorableFound;

    @BeforeClass
    public static void installTheColourControllerWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("nma-sequence-follow-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        colors = StructureColorController.getDefault();
        assertNotNull("StructureColorController did not install", colors);

        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (sun.misc.Unsafe) theUnsafe.get(null);
    }

    @Before
    public void buildAStructureWithItsSequencePanelAlreadyBuilt() throws Exception {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        residues = new LinkedHashMap<>();
        for (String identifier : new String[]{"ALA", "ASP", "GLU", "ILE", "LYS", "LEU"}) {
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

        // the structure as it is after loading: one profile, "Amino acid" the current residue strategy
        profile = new StructureColorProfile(colors, StructureColoringGroup.ATOMS_AND_BONDS);
        profile.setColoringStrategy(residueStrategy("Amino acid"));
        colors.assignColoringProfile(structure, profile);
        // the structure is the Coloring panel's one, as when a user changes its scheme; the test sets this itself
        // rather than taking whatever an earlier test class left in the shared controller
        activeColorableFound = colors.getActiveColorable();
        colors.setActiveColorable(structure);

        // its sequence panel, with every letter coloured when it was built
        symbols = new LinkedHashMap<>();
        List<FastResidueSymbol> built = new ArrayList<>();
        for (Map.Entry<String, Residue> e : residues.entrySet()) {
            FastResidueSymbol symbol = (FastResidueSymbol) unsafe.allocateInstance(FastResidueSymbol.class);
            set(FastResidueSymbol.class, symbol, "residue", e.getValue());
            symbol.refreshColor(profile);
            symbols.put(e.getKey(), symbol);
            built.add(symbol);
        }
        FastSequencePanel panel = (FastSequencePanel) unsafe.allocateInstance(FastSequencePanel.class);
        set(FastSequencePanel.class, panel, "structure", structure);
        set(FastSequencePanel.class, panel, "colorController", colors);
        set(FastSequencePanel.class, panel, "residueSymbols", built);
        set(FastSequencePanel.class, panel, "chainSymbols", new ArrayList<>());
        // a component allocated without its constructor has no AppContext, which repaint() needs
        set(java.awt.Component.class, panel, "appContext", sun.awt.AppContext.getAppContext());

        // the Sequence window holding that panel, registered as init() registers it
        window = unsafe.allocateInstance(SequenceTopComponent.class);
        Map<Structure, FastSequencePanel> panels = new HashMap<>();
        panels.put(structure, panel);
        set(SequenceTopComponent.class, window, "sequencePanels", panels);
        if (window instanceof ColorListener) {
            colors.addColorListener((ColorListener) window);
        }
    }

    @After
    public void putTheActiveColourableBack() {
        colors.setActiveColorable(activeColorableFound);
    }

    @Test
    public void switchingTheSchemeToHydrophobicityRecoloursTheLettersThatExist() throws Exception {
        ColoringStrategy hydrophobicity = residueStrategy("Hydrophobicity");
        Map<String, Color> asBuilt = letters();

        colors.setColoringStrategy(hydrophobicity, structure);      // what the colouring panel does
        EventQueue.invokeAndWait(() -> { });                        // let the window's handler run

        StringBuilder wrong = new StringBuilder();
        for (String identifier : residues.keySet()) {
            Atom atom = residues.get(identifier).getAtoms().get(0);
            Color expected = asLetter(((AtomColoringStrategy) hydrophobicity).getColor(atom, profile));
            Color letter = letters().get(identifier);
            if (!expected.equals(letter)) {
                wrong.append("\n  ").append(identifier).append(": expected ").append(expected)
                        .append(", letter is ").append(letter)
                        .append(letter.equals(asBuilt.get(identifier)) ? " (unchanged since it was built)" : " (changed)");
            }
        }
        assertNotEquals("the fixture is vacuous: Amino acid and Hydrophobicity give ILE one colour",
                asBuilt.get("ILE"),
                asLetter(((AtomColoringStrategy) hydrophobicity).getColor(residues.get("ILE").getAtoms().get(0), profile)));
        assertEquals("letters that do not show the new scheme", "", wrong.toString());
    }

    private Map<String, Color> letters() throws Exception {
        Field foreground = FastResidueSymbol.class.getSuperclass().getDeclaredField("foregroundColor");
        foreground.setAccessible(true);
        Map<String, Color> letters = new LinkedHashMap<>();
        for (Map.Entry<String, FastResidueSymbol> e : symbols.entrySet()) {
            letters.put(e.getKey(), (Color) foreground.get(e.getValue()));
        }
        return letters;
    }

    private static ColoringStrategy residueStrategy(String name) {
        ColoringStrategy strategy = colors.getColoringStrategy(colors.RESIDUE_COLORING_TYPE, name);
        assertNotNull("no residue colouring strategy named " + name, strategy);
        return strategy;
    }

    /** The letter's own legibility rule (FastResidueSymbol.refreshColor), which is not under test. */
    private static Color asLetter(Color c) {
        if ((Color.pythDist(c, Color.BLACK) < 280) && (c.getGreen() < 180)) {
            return c;
        }
        return new Color((int) (c.getRed() * 0.85), (int) (c.getGreen() * 0.85), (int) (c.getBlue() * 0.85));
    }

    private static void set(Class<?> owner, Object target, String field, Object value) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }
}
