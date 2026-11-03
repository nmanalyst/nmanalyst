package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.CorrelationLoader;
import cz.caver.nma.CorrelationsExport;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * What the controller keeps of a structure once it is removed: no correlation generation (the map would otherwise
 * hold the closed structure), while the correlation loads of the structures still open publish as before.
 */
public class RemovedStructureStateTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, ?> generations() throws Exception {
        Field f = NMAController.class.getDeclaredField("correlationGenerationByStruct");
        f.setAccessible(true);
        return (Map<Structure, ?>) f.get(NetworkFixture.nma);
    }

    private static long nextGeneration(Structure s) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("nextCorrelationGeneration", Structure.class);
        m.setAccessible(true);
        return (Long) m.invoke(NetworkFixture.nma, s);
    }

    private static boolean isCurrent(Structure s, long generation) {
        try {
            Method m = NMAController.class.getDeclaredMethod("isCurrentCorrelationGeneration", Structure.class, long.class);
            m.setAccessible(true);
            return (Boolean) m.invoke(NetworkFixture.nma, s, generation);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void publish(CorrelationLoader.Loaded loaded, long generation) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("publishLoadedCorrelations", CorrelationLoader.Loaded.class, long.class);
        m.setAccessible(true);
        m.invoke(NetworkFixture.nma, loaded, generation);
    }

    @Test
    public void aRemovedStructureKeepsNoCorrelationGenerationAndAnotherStillPublishes() throws Exception {
        Structure gone = NetworkFixture.open(NetworkFixture.t3r(), "generation_gone", "A");
        long started = nextGeneration(gone);   // a correlation load or computation starts for it
        assertTrue(generations().containsKey(gone));
        NetworkFixture.close(gone);
        assertFalse("a correlation generation is kept for the removed structure", generations().containsKey(gone));
        assertFalse("a load started before the removal is still current", isCurrent(gone, started));

        Structure kept = NetworkFixture.open(NetworkFixture.t3r(), "generation_kept", "A");
        try {
            NMAResult result = NetworkFixture.modes(kept);
            List<String> chains = NetworkFixture.chosenChains(kept);
            CorrelationDataset dataset = NetworkFixture.correlations(result, chains);
            NetworkFixture.nma.processComputationResult(dataset, kept, chains);
            File file = new File(RoundTrip.folder("generation"), "generation_kept_corr.dat");
            CorrelationsExport.saveCorrelationData(kept, file.getPath(), dataset, NetworkFixture.nma);
            long generation = nextGeneration(kept);
            CorrelationLoader.Loaded loaded = new CorrelationLoader()
                    .load(kept, file, () -> isCurrent(kept, generation))
                    .get(600, TimeUnit.SECONDS);
            publish(loaded, generation);
            assertSame("the load of an open structure published its matrix", loaded.correlationMap,
                    NetworkFixture.nma.getCorrMapByStruct(kept));
        } finally {
            NetworkFixture.close(kept);
        }
    }
}
