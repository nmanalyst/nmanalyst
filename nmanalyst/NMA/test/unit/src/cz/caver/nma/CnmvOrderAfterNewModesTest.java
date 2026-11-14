package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.gui.CombineNMATopComponent;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * New normal modes of the structure the CNMV shows drop its gate-scan table (and its chart): the column order box then
 * reads its default, "Mode number", and the next combined chart is in the order the box names. Before, the box kept
 * "Gate opening (rank)" over a chart no table ranked. New modes of another structure leave the ranking of the chart on
 * screen as it is.
 */
public class CnmvOrderAfterNewModesTest {

    private CnmvWindowFixture f;

    @BeforeClass
    public static void installServices() throws Exception {
        CnmvWindowFixture.install();
    }

    @Before
    public void chartOnScreen() throws Exception {
        f = new CnmvWindowFixture();
    }

    @After
    public void dispose() {
        if (f != null) {
            f.dispose();
        }
    }

    /** What new modes of the structure drop, on the event thread, as the new-modes path runs it. */
    private static void dropWhatOldModesGave(Structure structure) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("dropWhatOldModesGave", Structure.class);
        m.setAccessible(true);
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(CnmvWindowFixture.controller, structure);
            } catch (InvocationTargetException e) {
                failure[0] = e.getCause();
            } catch (ReflectiveOperationException e) {
                failure[0] = e;
            }
        });
        if (failure[0] != null) {
            throw new AssertionError("dropWhatOldModesGave threw", failure[0]);
        }
        CnmvWindowFixture.flush();
        CnmvWindowFixture.flush();
    }

    @Test
    public void newModesOfTheShownStructureReturnTheBoxToModeNumber() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.choose(window, CnmvWindowFixture.GATE_OPENING);
        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(window));
        assertTrue(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());

        dropWhatOldModesGave(f.structure);
        assertEquals("the gate-scan table is dropped", null, CnmvWindowFixture.controller.getGateScanTableByStruct(f.structure));
        // the next combined chart of the structure
        f.showCombineChart();
        CnmvWindowFixture.flush();

        assertEquals("the box reads its default", CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.selected(window));
        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.lastValid(window));
        assertFalse("the chart is not ordered by a ranking", CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
        assertEquals("the chart's order is the one the box names",
                CnmvWindowFixture.GATE_OPENING.equals(CnmvWindowFixture.selected(window)),
                CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }

    @Test
    public void newModesOfAnotherStructureKeepTheRanking() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.choose(window, CnmvWindowFixture.GATE_OPENING);
        Structure other = new Structure();
        other.setId(9699);
        other.setName("other");

        dropWhatOldModesGave(other);

        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(window));
        assertTrue(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }
}
