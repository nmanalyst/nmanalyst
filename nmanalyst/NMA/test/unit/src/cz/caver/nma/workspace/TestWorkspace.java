package cz.caver.nma.workspace;

import com.caversoft.configuration.Configuration;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import static org.junit.Assert.assertNotNull;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The workspace controller of the application, installed for a test without booting the module system, with what
 * the Workspace module's installer and its first initialisation would give it: the workspace folder parameter and the
 * workspace's registration timestamp. A home of the test's own under user.home (a fake home in every test JVM).
 */
final class TestWorkspace {

    private TestWorkspace() {
    }

    /** Installs the configuration and the workspace controller, with the given further services, and a new home. */
    static File install(Class<?>... more) throws Exception {
        List<Class<?>> services = new ArrayList<>();
        services.add(Configuration.class);
        services.add(WorkspaceControllerImpl.class);
        services.addAll(Arrays.asList(more));
        MockServices.setServices(services.toArray(new Class<?>[0]));
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory(new File(System.getProperty("user.home")).toPath(), "workspace-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        File workspaces = new File(home, "workspace");
        workspaces.mkdirs();
        // what the Workspace module's installer introduces at start
        configuration.introduceParameter(WorkspaceController.PARAM_WORKSPACE_DIR, workspaces.getPath());
        WorkspaceControllerImpl workspace = controller();
        assertNotNull("WorkspaceControllerImpl did not install", workspace);
        // what the controller's initialisation reads from the modules' workspace registrations
        Field timestamp = WorkspaceControllerImpl.class.getDeclaredField("timestamp");
        timestamp.setAccessible(true);
        if (timestamp.get(workspace) == null) {
            timestamp.set(workspace, new Date());
        }
        return home;
    }

    static WorkspaceControllerImpl controller() {
        return Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
    }
}
