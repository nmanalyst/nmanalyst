package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Compute Modes for more than two structures of more than 500 residues: two places at a time. Four copies of 1CQZ
 * (1,028 residues); the limit's two places taken as two running computations take them (its permits and their works,
 * at the limit's own place, so that no decomposition runs). Then Compute Modes for a third: not started, one message
 * naming the two being computed and the third; then for a third and a fourth together: not started, one message naming
 * both. Everything taken is given back at the end.
 */
public class LargeModesMessageTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void thirdAndFourthLargeStructuresAreNamedNotStarted() throws Exception {
        RoundTrip.clearSession();
        NMAController nma = NetworkFixture.nma;
        List<Structure> s = new ArrayList<>();
        Semaphore limit = (Semaphore) field(nma, "largeStructureComputationLimiter");
        Map<Structure, Object> works = (Map<Structure, Object>) field(nma, "normalModesWorkByStruct");
        Object registry = field(nma, "computationRegistry");
        List<Object> handles = new ArrayList<>();
        int taken = 0;
        try {
            for (int i = 0; i < 4; i++) {
                s.add(NetworkFixture.open(NetworkFixture.cqz(), "large_" + i));
            }
            Class<?> workClass = Class.forName("cz.caver.nma.NMAController$RunningWork");
            for (int i = 0; i < 2; i++) {
                limit.acquire();
                taken++;
                Object handle = registry.getClass().getMethod("startComputation", String.class, Structure.class).invoke(registry, "Modes", s.get(i));
                handles.add(handle);
                Constructor<?> c = workClass.getDeclaredConstructor(handle.getClass());
                c.setAccessible(true);
                works.put(s.get(i), c.newInstance(handle));
            }
            List<String> messages = AsyncTrackingTest.RecordingDialogs.MESSAGES;
            int before = messages.size();
            SwingUtilities.invokeAndWait(() -> assertNull("the third is not started", nma.computeNormalModesAsync(s.get(2), r -> {
            })));
            SwingUtilities.invokeAndWait(() -> {
            });
            assertEquals("one message for the third", before + 1, messages.size());
            assertEquals("Normal modes are being computed for large_0 and large_1. Not started: large_2 (two structures of more than 500"
                    + " residues at a time). Press Compute Modes again for it when these have finished.", messages.get(before));
            SwingUtilities.invokeAndWait(() -> {
                assertNull("the third is not started", nma.computeNormalModesAsync(s.get(2), r -> {
                }));
                assertNull("the fourth is not started", nma.computeNormalModesAsync(s.get(3), r -> {
                }));
            });
            SwingUtilities.invokeAndWait(() -> {
            });
            assertEquals("one message for the third and the fourth", before + 2, messages.size());
            assertEquals("Normal modes are being computed for large_0 and large_1. Not started: large_2 and large_3 (two structures of"
                    + " more than 500 residues at a time). Press Compute Modes again for them when these have finished.", messages.get(before + 1));
        } finally {
            for (int i = 0; i < handles.size(); i++) {
                works.remove(s.get(i));
                registry.getClass().getMethod("unregister", handles.get(i).getClass()).invoke(registry, handles.get(i));
            }
            limit.release(taken);
            for (Structure x : s) {
                NetworkFixture.close(x);
            }
            RoundTrip.clearSession();
        }
    }
}
