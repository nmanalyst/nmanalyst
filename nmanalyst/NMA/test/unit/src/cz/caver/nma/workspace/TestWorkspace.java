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

    /** Whether the next install colours as the application does (see {@link #colourAsTheApplicationDoes}). */
    private static boolean colours;

    /**
     * For the next {@link #install} only: what the color module's installer introduces at the application's start
     * (com.caversoft.color.Installer), the colors folder under the home. Without it no ColorSchemeManager, and so no
     * TunnelColorController, can be built, and the lookup keeps that failure; NMAController, built later, then holds no
     * tunnel coloring (NMAController 1812) and a load's restore step stops where it colours (fireActiveNMAsChangedEvent).
     * Only for the tests that need that step to run to its end: coloring adds work to every other test's session.
     */
    static void colourAsTheApplicationDoes() {
        colours = true;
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
        if (colours) {
            colours = false;
            // what the color module's installer introduces at start
            configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").getPath());
            // the tunnel coloring built now, as the application builds it when its modules start: before any coloring
            // panel (made when the window system is ready) listens to the color schemes it adds
            assertNotNull("the tunnel coloring could not be built",
                    Lookup.getDefault().lookup(com.caversoft.tunnel.color.TunnelColorController.class));
        }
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
     * The workspace's start-up registration taken as ended, as the application's initWorkspace ends it (T18); a tree
     * without it has nothing to end.
     */
    static void markRegistered(WorkspaceControllerImpl workspace) throws Exception {
        java.util.concurrent.CountDownLatch registration = registration(workspace);
        if (registration != null) {
            registration.countDown();
        }
    }

    /**
     * The workspace's start-up registration made to run again, held until the returned latch is counted down (T18's
     * tests); null in a tree without it.
     */
    static java.util.concurrent.CountDownLatch holdRegistration(WorkspaceControllerImpl workspace) throws Exception {
        try {
            Field f = WorkspaceControllerImpl.class.getDeclaredField("registration");
            f.setAccessible(true);
            java.util.concurrent.CountDownLatch held = new java.util.concurrent.CountDownLatch(1);
            f.set(workspace, held);
            return held;
        } catch (NoSuchFieldException none) {
            return null;
        }
    }

    /**
     * The held start-up registration ended as a registration that throws ends it (step 2 of apply 116): through the
     * workspace's own failure path, registrationFailed. A tree without that path leaves the registration held, as a
     * throwing initWorkspace leaves it there. Returns whether the failure path exists.
     */
    static boolean failRegistration(WorkspaceControllerImpl workspace, Throwable cause) throws Exception {
        Method failed;
        try {
            failed = WorkspaceControllerImpl.class.getDeclaredMethod("registrationFailed", Throwable.class);
        } catch (NoSuchMethodException none) {
            return false;
        }
        failed.setAccessible(true);
        failed.invoke(workspace, cause);
        return true;
    }

    /** A failed registration taken back (the session's workspace serves every later test). */
    static void clearRegistrationFailure(WorkspaceControllerImpl workspace) throws Exception {
        try {
            Field f = WorkspaceControllerImpl.class.getDeclaredField("registrationFailure");
            f.setAccessible(true);
            f.set(workspace, null);
        } catch (NoSuchFieldException none) {
            // a tree without it
        }
    }

    private static java.util.concurrent.CountDownLatch registration(WorkspaceControllerImpl workspace) throws Exception {
        try {
            Field f = WorkspaceControllerImpl.class.getDeclaredField("registration");
            f.setAccessible(true);
            return (java.util.concurrent.CountDownLatch) f.get(workspace);
        } catch (NoSuchFieldException none) {
            return null;
        }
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
