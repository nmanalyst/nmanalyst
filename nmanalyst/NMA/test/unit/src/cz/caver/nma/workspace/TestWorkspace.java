package cz.caver.nma.workspace;

import com.caversoft.configuration.Configuration;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.workspace.migration.MigrationConstants;
import cz.caver.workspace.xml.DeadTypeNode;
import cz.caver.workspace.xml.MemberNode;
import cz.caver.workspace.xml.MigrationNode;
import cz.caver.workspace.xml.TypeNode;
import cz.caver.workspace.xml.WorkspaceRoot;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.xml.bind.JAXBContext;
import javax.xml.transform.stream.StreamSource;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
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

    /**
     * What the application's start does (WorkspaceControllerImpl.initWorkspace) and {@link #install} leaves out, for the
     * tests that open a workspace the application saved: every module's META-INF/workspace.xml read; its types, dead
     * types and migrations registered, so the reading XStream knows each type's aliases (a workspace stores
     * StorableDatasetPropertyValues.rangeFilterMax as "rangeFilterMap"); and the members of the given types made under
     * their ids, so each receives its own state (an application-saved state is keyed by member id, not by class). The
     * members' window lookups are left out. Only for those tests: registered types change what a test's own save writes.
     *
     * @return the members, registered by {@link #registerMembers} before each load (RoundTrip.isolate removes them)
     */
    @SuppressWarnings("unchecked")
    static List<Object> registerAsTheApplicationDoes(WorkspaceControllerImpl workspace, Class<?>... memberTypes)
            throws Exception {
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
        if (cl == null) {
            cl = Thread.currentThread().getContextClassLoader();
        }
        JAXBContext jaxb = JAXBContext.newInstance("cz.caver.workspace.xml", WorkspaceControllerImpl.class.getClassLoader());
        Set<TypeNode> types = new HashSet<>();
        Set<DeadTypeNode> dead = new HashSet<>();
        Set<MigrationNode> migrations = new HashSet<>();
        List<MemberNode> members = new ArrayList<>();
        Set<String> wanted = new HashSet<>();
        for (Class<?> type : memberTypes) {
            wanted.add(type.getName());
        }
        for (Enumeration<URL> e = cl.getResources(MigrationConstants.GENERATED_WORKSPACE); e.hasMoreElements();) {
            try (InputStream in = e.nextElement().openStream()) {
                WorkspaceRoot root = jaxb.createUnmarshaller().unmarshal(new StreamSource(in), WorkspaceRoot.class).getValue();
                types.addAll(root.getTypes());
                dead.addAll(root.getDeadTypes());
                migrations.addAll(root.getMigrations());
                for (MemberNode member : root.getMembers()) {
                    if (wanted.contains(member.getType())) {
                        members.add(member);
                    }
                }
            }
        }
        assertTrue("no module's workspace types found", !types.isEmpty());
        invoke(workspace, "registerTypes", Set.class, types);
        invoke(workspace, "registerDeadTypes", Set.class, dead);
        invoke(workspace, "registerMigrations", Set.class, migrations);
        List<Object> made = (List<Object>) invoke(workspace, "initMembers", Collection.class, members);
        assertEquals("the members made, of " + wanted, wanted.size(), made.size());
        return made;
    }

    /** Registers the members {@link #registerAsTheApplicationDoes} made, as the application's start registers them. */
    static void registerMembers(WorkspaceControllerImpl workspace, List<Object> members) throws Exception {
        invoke(workspace, "registerMembers", List.class, members);
    }

    private static Object invoke(WorkspaceControllerImpl workspace, String name, Class<?> parameter, Object argument)
            throws Exception {
        Method method = WorkspaceControllerImpl.class.getDeclaredMethod(name, parameter);
        method.setAccessible(true);
        return method.invoke(workspace, argument);
    }
}
