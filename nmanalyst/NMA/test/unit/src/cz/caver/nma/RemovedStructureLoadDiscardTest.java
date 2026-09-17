package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import net.tascalate.concurrent.Promise;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit test for the load pipeline refusing to wait on a structure the user has removed.
 * <p>
 * WHY IT MATTERS THAT THIS RETURNS AT ONCE. Once the loader stops re-publishing a removed
 * structure's NMA result, nothing will ever satisfy this wait: the entry it looks for is gone from
 * both maps and the event it would otherwise listen for is never fired. It would then fall through
 * to its timeout — and because every structure's promise is joined by {@code Promises.all} before
 * the final UI step, the WHOLE workspace finalisation would stall for that timeout, logging an
 * error, for a structure nobody is waiting for any more. The early return is therefore not an
 * optimisation; without it, the loader half of this change would introduce a regression.
 * <p>
 * NO CONTROL CASE, DELIBERATELY. The obvious counterpart — "a live structure DOES wait" — would
 * register a listener and arm a real timeout in the test JVM, and the shortest one the code can
 * arm is 20 s. Asserting it would either leave a pending listener and a timer running past the end
 * of the test, or cost 20 s on every suite run. The behaviour for live structures is unchanged by
 * this commit and is covered by the timeout tests in {@code WaitTimeoutSchedulingTest}.
 */
public class RemovedStructureLoadDiscardTest {

    private static NMAController controller;

    /** Same recipe and reasoning as {@code SphereRadiusClearanceTest} — see its {@code @BeforeClass}. */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-load-discard-test").toString());

        controller = new NMAController();
    }

    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    @Test
    public void theWaitIsAlreadyOverForARemovedStructure() throws Exception {
        Structure structure = structureWithId(7101);
        controller.markStructureRemoved(structure);

        Promise<Void> wait = controller.waitForNMAResultAdded(structure);

        assertTrue("a removed structure must not hold the load's final step", wait.isDone());
        // get() would throw if the wait had been completed exceptionally, which would fail the
        // chain rather than let it finish.
        assertNull(wait.get(1, TimeUnit.SECONDS));
    }

    @Test
    public void theRecordIsWhatDrivesIt() {
        Structure removed = structureWithId(7102);
        Structure loaded = structureWithId(7103);

        controller.markStructureRemoved(removed);

        assertTrue(controller.isStructureRemoved(removed));
        assertTrue("an untouched structure must not be mistaken for a removed one",
                !controller.isStructureRemoved(loaded));
    }
}
