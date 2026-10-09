package cz.caver.nma.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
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
import java.util.HashMap;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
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
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The colouring of the structures of a workspace when the Normal Mode Analysis window is told the load has finished
 * ({@code onWorkspaceLoadFinished}): each keeps the colouring the load restored for it.
 *
 * <p>WHY THIS CLASS EXISTS. That hook used to run the Fluctuations toggle's own handler for every structure held as
 * coloured by fluctuation. The handler is written for a click: it acts on EVERY active structure, and it decides from
 * what the toggle button shows, not from what each structure was saved with. So with two structures active, one saved
 * on the fluctuation colouring and one on another colouring, the load's end undid the load's own colouring step: with
 * the button showing on, the second structure was put on the fluctuation colouring too; with the button not showing
 * on yet -- nothing redraws it before the hook runs -- both were put on the colouring by atom element. The hook no
 * longer runs the handler. Both states of the button are pinned here, since which one the hook meets depends on the
 * timing of the load.</p>
 *
 * <p>The hook under test is the window's own, on the fixture of the slider tests: the real window allocated without
 * its constructor over a real controller, with the real colouring controller. It is called on the test's thread, as
 * the workspace thread calls it, not on the event thread.</p>
 */
public class LoadFinishedColouringTest {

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
    private static ColoringStrategy another;

    private NMATopComponentFixture onFluctuation;
    private NMATopComponentFixture onAnother;
    private JToggleButton toggle;
    /** The colouring controller's active colourable as the set-up found it: the clean-up puts it back. */
    private Colorable activeColorableFound;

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
        File home = Files.createTempDirectory("nma-load-finished-colouring-test").toFile();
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
        ColoringStrategy typesDefault = colors.getDefaultColoringStrategy(colors.RESIDUE_COLORING_TYPE);
        for (ColoringStrategy strategy : colors.getColoringStrategies(Collections.<ColoringGroup>emptySet(),
                colors.RESIDUE_COLORING_TYPE)) {
            if (strategy != typesDefault && strategy != fluctuation) {
                another = strategy;
                break;
            }
        }
        assertNotNull("the residue colourings hold the default and the fluctuation colouring only", another);
    }

    @AfterClass
    public static void uninstall() {
        NMATopComponentFixture.uninstall();
    }

    /**
     * Two active structures as the load's colouring step leaves them: the first saved on the fluctuation colouring
     * and held as coloured by fluctuation, the second saved on another colouring and not held so.
     */
    @Before
    public void twoActiveStructuresAsTheLoadLeavesThem() throws Exception {
        activeColorableFound = colors.getActiveColorable();
        onFluctuation = new NMATopComponentFixture();
        onAnother = new NMATopComponentFixture();
        asTheLoadLeavesIt(onFluctuation, fluctuation, true);
        asTheLoadLeavesIt(onAnother, another, false);
        NMATopComponentFixture.structureController.getActiveStructures().clear();
        NMATopComponentFixture.structureController.getActiveStructures().add(onFluctuation.structure);
        NMATopComponentFixture.structureController.getActiveStructures().add(onAnother.structure);
        // the hook goes over the structures of the structure controller
        NMATopComponentFixture.structureController.getStructures().add(onFluctuation.structure);
        NMATopComponentFixture.structureController.getStructures().add(onAnother.structure);
        toggle = new JToggleButton();
        NMATopComponentFixture.set(onFluctuation.topComponent, "structureColorController", colors);
        NMATopComponentFixture.set(onFluctuation.topComponent, "jToggleFluctuation", toggle);
        // the other widgets the hook writes before it reaches the Fluctuations toggle
        NMATopComponentFixture.set(onFluctuation.topComponent, "maxModeSlider1", new JLabel());
        NMATopComponentFixture.set(onFluctuation.topComponent, "maxModeValueByStruct", new HashMap<Structure, Integer>());
        NMATopComponentFixture.set(onFluctuation.topComponent, "correlationsSpinnerNeg1",
                new JSpinner(new SpinnerNumberModel(95.0, 95.0, 100.0, 0.1)));
        NMATopComponentFixture.set(onFluctuation.topComponent, "correlationsSpinnerPos1",
                new JSpinner(new SpinnerNumberModel(95.0, 95.0, 100.0, 0.1)));
    }

    @After
    public void dispose() {
        // The controller is the one every test class of the run shares. Leaving it on no structure made a later
        // class's colouring change meet a listener of the application that reads the active colourable's profiles.
        colors.setActiveColorable(activeColorableFound);
        onFluctuation.dispose();
        onAnother.dispose();
    }

    @Test
    public void withTheToggleShowingOnEachStructureKeepsTheColouringTheLoadRestored() throws Exception {
        SwingUtilities.invokeAndWait(() -> toggle.setSelected(true));

        theLoadFinishes();

        assertOnEveryProfile("the structure saved on the fluctuation colouring", fluctuation, onFluctuation.structure);
        assertOnEveryProfile("the structure saved on another colouring", another, onAnother.structure);
        assertEquals("the first is held as coloured by fluctuation", Boolean.TRUE, heldAsColoured(onFluctuation));
        assertFalse("the second is held as coloured by fluctuation", Boolean.TRUE.equals(heldAsColoured(onAnother)));
    }

    @Test
    public void withTheToggleNotShowingOnYetEachStructureKeepsTheColouringTheLoadRestored() throws Exception {
        SwingUtilities.invokeAndWait(() -> toggle.setSelected(false));

        theLoadFinishes();

        assertOnEveryProfile("the structure saved on the fluctuation colouring", fluctuation, onFluctuation.structure);
        assertOnEveryProfile("the structure saved on another colouring", another, onAnother.structure);
        assertEquals("the first is held as coloured by fluctuation", Boolean.TRUE, heldAsColoured(onFluctuation));
        assertFalse("the second is held as coloured by fluctuation", Boolean.TRUE.equals(heldAsColoured(onAnother)));
    }

    /** The hook as the workspace thread calls it at the end of a load: on the calling thread. */
    private void theLoadFinishes() throws Exception {
        assertFalse("this test has to call the hook off the event thread", SwingUtilities.isEventDispatchThread());
        onFluctuation.topComponent.onWorkspaceLoadFinished();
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
     * One isoleucine, a colour profile for each representation on the given colouring, fluctuations stored, the
     * mode range the load restored, and whether the structure is held as coloured by fluctuation.
     */
    private static void asTheLoadLeavesIt(NMATopComponentFixture each, ColoringStrategy savedOn, boolean held) {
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
        NMATopComponentFixture.controller.setModeRangeSliderValue(each.structure, NMATopComponentFixture.FIRST_SHOWN,
                NMATopComponentFixture.MODE_COUNT);
    }
}
