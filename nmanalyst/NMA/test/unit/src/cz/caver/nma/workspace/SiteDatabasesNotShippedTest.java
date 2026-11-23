package cz.caver.nma.workspace;

import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.sites.SiteController;
import cz.caver.controller.algorithm.mutagenesis.RotamerLibraryLoader;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/**
 * The application ships neither the two site databases (Catalytic Site Atlas 2.0, LigASite 9.7) nor the rotamer library
 * of RPBS 2003, whose sources state no right to pass them on: none of the three can be found on the class path, by the
 * classes that read them or by any other loader; and the Sites module's start, as the module system runs it (the class
 * its manifest names as OpenIDE-Module-Install, if any), makes no libraries/csa and no libraries/ligasite in a home of
 * the test's own and logs no warning of a resource not found.
 */
public class SiteDatabasesNotShippedTest {

    private static final String[] RESOURCES = {
        "/resources/mutagenesis/lib/rpbs.lib",
        "/resources/csa/CSA_2_0_121113.dat",
        "/resources/ligasite/ligasite_9-7.csv",
    };

    private static final List<String> WARNINGS = new ArrayList<>();
    private static final Handler RECORD = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.WARNING.intValue()) {
                synchronized (WARNINGS) {
                    WARNINGS.add(r.getLevel() + " " + r.getMessage());
                }
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeClass
    public static void install() throws Exception {
        RoundTrip.install(SiteController.class);
        Logger.getLogger(ResourceUtils.class.getName()).addHandler(RECORD);
    }

    @AfterClass
    public static void putBack() {
        Logger.getLogger(ResourceUtils.class.getName()).removeHandler(RECORD);
        RoundTrip.uninstall();
    }

    @Test
    public void noneOfTheThreeIsOnTheClassPath() {
        List<String> found = new ArrayList<>();
        ClassLoader lookup = Lookup.getDefault().lookup(ClassLoader.class);
        for (String resource : RESOURCES) {
            for (Object where : new Object[]{SiteController.class, RotamerLibraryLoader.class, lookup,
                Thread.currentThread().getContextClassLoader()}) {
                URL url = where instanceof Class ? ((Class<?>) where).getResource(resource)
                        : where == null ? null : ((ClassLoader) where).getResource(resource.substring(1));
                if (url != null) {
                    found.add(resource + " via " + where + ": " + url);
                }
            }
        }
        assertEquals("resources found", new ArrayList<String>(), found);
    }

    @Test
    public void theSitesModuleStartCopiesNoDatabase() throws Exception {
        URL jar = SiteController.class.getProtectionDomain().getCodeSource().getLocation();
        assertNotNull("the Sites module's jar is not known", jar);
        String install;
        try (JarFile file = new JarFile(new File(jar.toURI()))) {
            install = file.getManifest().getMainAttributes().getValue("OpenIDE-Module-Install");
        }
        if (install != null) {
            // what the module system does at the application's start: the named class made and restored()
            String name = install.replace('/', '.').replaceAll("\\.class$", "");
            Object installer = Class.forName(name, true, SiteController.class.getClassLoader()).newInstance();
            Method restored = installer.getClass().getMethod("restored");
            restored.invoke(installer);
        }
        File libraries = new File(RoundTrip.home, "libraries");
        assertFalse("the Sites module's start (" + install + ") made libraries/csa", new File(libraries, "csa").exists());
        assertFalse("the Sites module's start (" + install + ") made libraries/ligasite",
                new File(libraries, "ligasite").exists());
        synchronized (WARNINGS) {
            List<String> notFound = new ArrayList<>();
            for (String w : WARNINGS) {
                if (w.contains("not found")) {
                    notFound.add(w);
                }
            }
            assertEquals("warnings of a resource not found", new ArrayList<String>(), notFound);
        }
    }
}
