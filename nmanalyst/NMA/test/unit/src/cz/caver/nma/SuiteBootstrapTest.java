package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.modules.Dependency;
import org.openide.modules.ModuleInfo;
import org.openide.modules.Modules;
import org.openide.modules.SpecificationVersion;
import org.openide.util.Lookup;

/**
 * Puts the JVM into one fixed state before any test class runs, so that the order in which the runner
 * lists the classes cannot matter, and does it without booting the NetBeans module system.
 * <p>
 * WHY IT IS NEEDED. Two class initializers fail for good when they first run in the wrong JVM state,
 * and which state they meet depends on the class the runner starts with. That order is whatever
 * {@code find} returns in build-nma.sh, so it follows the file system: hash order on APFS,
 * alphabetical on NTFS.
 * <ul>
 * <li>{@code Chemistry} asks the module system which module owns it
 * ({@code Modules.getDefault().ownerOf}). If the first thing to touch the default Lookup in the JVM
 * is {@code MockServices.setServices}, the Lookup that comes into existence has no module system,
 * {@code ownerOf} answers null and the initializer throws NullPointerException. A class whose
 * initializer failed stays failed, so every later class that builds an Atom or a Residue dies with
 * NoClassDefFoundError.</li>
 * <li>{@code OsDetectionTest} sets {@code os.name} to Windows names. If that is when
 * {@code java.util.prefs.Preferences} is first initialized (Log, LogController, Configuration,
 * NbPreferences), the JDK selects its Windows factory and throws InternalError, and Preferences, Log
 * and everything that logs stay unusable.</li>
 * </ul>
 * The other way to keep {@code Chemistry} alive, touching the default Lookup before the first
 * {@code MockServices.setServices}, has a price of its own: the platform's Lookup then boots the NetBeans
 * module system, whose Installers write to {@code user.home} (the tunnel Installer replaces
 * {@code nmanalyst/caver3/config.txt} and {@code bin/*}).
 * <p>
 * WHAT IT DOES. Before anything has touched the Lookup it installs one service through
 * {@code MockServices}: {@link StandInModules}, which answers {@code ownerOf} from the module's own
 * manifest. {@code Chemistry} then initializes under the plain Lookup that MockServices creates, the
 * platform Lookup is never created, and no module is booted. Every later
 * {@code MockServices.setServices} in the suite replaces the service list as before. Initializing
 * {@code Chemistry} also runs the static initializer of {@code Log}, whose LogController lookup
 * constructs {@code Configuration} and reaches {@code Preferences} (LogController.java:71-75, before the
 * constructor fails outside the platform) under the real {@code os.name}: that is what protects
 * {@code OsDetectionTest} in every order.
 * <p>
 * WHY A STATIC INITIALIZER. {@code JUnitCore} initializes every class named on its command line
 * ({@code Class.forName(name, true, loader)} in {@code org.junit.internal.Classes}) while it parses
 * the arguments, before it runs any test, so this block runs first whatever the order. It relies on
 * that runner behaviour and on this class being in the list, which build-nma.sh guarantees by naming
 * every {@code *Test} class it finds. Do not move the work into a {@code @BeforeClass}: that runs when
 * the class is reached, which can be after another class has installed MockServices.
 */
public class SuiteBootstrapTest {

    private static final Throwable BOOTSTRAP_FAILURE;
    /** Why the colour controllers could not be made, or null (apply 117, step 6a). */
    private static final Throwable COLOURS_FAILURE;

    static {
        Throwable failure = null;
        try {
            MockServices.setServices(StandInModules.class);
            Class.forName("com.caversoft.structure.chemistry.Chemistry");
        } catch (Throwable t) {
            failure = t;
        }
        BOOTSTRAP_FAILURE = failure;
        COLOURS_FAILURE = makeTheColourControllers();
    }

    /**
     * The colour controllers, made once with a colours folder (in the test home's temporary folder), before any test
     * class can build an NMAController. NMAController's constructor looks them up; made first without a colours
     * folder they fail, and the platform's lookup then keeps them as not creatable for the rest of the JVM
     * (MetaInfServicesLookup's CantInstantiate), so the order of the classes would decide whether a later class finds
     * them. Made here, the lookup keeps these instances for the JVM, whatever comes first.
     */
    private static Throwable makeTheColourControllers() {
        try {
            MockServices.setServices(StandInModules.class, Configuration.class, StructureController.class,
                    TunnelController.class);
            Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
            File home = Files.createTempDirectory("nma-bootstrap-colours").toFile();
            configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.getPath());
            configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").getPath());
            if (StructureColorController.getDefault() == null || TunnelColorController.getDefault() == null) {
                return new IllegalStateException("a colour controller could not be made");
            }
            return null;
        } catch (Throwable t) {
            return t;
        }
    }

    @Test
    public void chemistryIsUsableAndTheModuleSystemWasNeverBooted() {
        assertNull("the bootstrap failed to initialize Chemistry: " + BOOTSTRAP_FAILURE, BOOTSTRAP_FAILURE);
        assertTrue("Chemistry loaded no residue types", Chemistry.getKnownResiduesCount() > 0);
        assertFalse("the platform's own Lookup exists: the module system was booted, and its Installers"
                + " write to user.home", Lookup.getDefault().getClass().getName().endsWith(".MainLookup"));
    }

    @Test
    public void theColourControllersAreMadeBeforeAnyTestClass() {
        assertNull("the bootstrap could not make the colour controllers: " + COLOURS_FAILURE, COLOURS_FAILURE);
    }

    /**
     * A {@code Modules} service for a Lookup that has no module system: the owner of a class is the
     * module whose jar (or classes directory) holds it, named by the manifest's {@code OpenIDE-Module}
     * entry. Public with a public constructor because MockServices instantiates it.
     */
    public static final class StandInModules extends Modules {

        public StandInModules() {
        }

        @Override
        public ModuleInfo ownerOf(Class<?> clazz) {
            String codeNameBase = codeNameBaseOf(clazz);
            return codeNameBase == null ? null : new Owner(codeNameBase);
        }

        @Override
        public ModuleInfo findCodeNameBase(String codeNameBase) {
            return null;
        }

        static String codeNameBaseOf(Class<?> clazz) {
            try {
                File where = new File(clazz.getProtectionDomain().getCodeSource().getLocation().toURI());
                Manifest manifest;
                if (where.isFile()) {
                    try (JarFile jar = new JarFile(where)) {
                        manifest = jar.getManifest();
                    }
                } else {
                    try (InputStream in = new FileInputStream(new File(where, "META-INF/MANIFEST.MF"))) {
                        manifest = new Manifest(in);
                    }
                }
                String codeName = manifest.getMainAttributes().getValue("OpenIDE-Module");
                return codeName == null ? null : codeName.replaceFirst("/\\d+$", "");
            } catch (Exception e) {
                return null;
            }
        }

        private static final class Owner extends ModuleInfo {

            private final String codeNameBase;

            Owner(String codeNameBase) {
                this.codeNameBase = codeNameBase;
            }

            @Override
            public String getCodeNameBase() {
                return codeNameBase;
            }

            @Override
            public int getCodeNameRelease() {
                return -1;
            }

            @Override
            public String getCodeName() {
                return codeNameBase;
            }

            @Override
            public SpecificationVersion getSpecificationVersion() {
                return null;
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Object getAttribute(String attribute) {
                return null;
            }

            @Override
            public Object getLocalizedAttribute(String attribute) {
                return null;
            }

            @Override
            public Set<Dependency> getDependencies() {
                return Collections.emptySet();
            }

            @Override
            public boolean owns(Class<?> clazz) {
                return codeNameBase.equals(codeNameBaseOf(clazz));
            }
        }
    }
}
