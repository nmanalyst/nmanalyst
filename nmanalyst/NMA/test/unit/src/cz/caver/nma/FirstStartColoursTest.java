package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;
import org.openide.util.SharedClassObject;

/**
 * A first start on a fresh user folder (apply 117, step 5): a CAVER home with no colours folder and no settings file,
 * so CAVER_COLORS_DIR is not set until the color module's Installer sets it. In the application the module system
 * starts color before structure, tunnel and NMA (they depend on it), and NMA's Installer builds the first NMAController.
 * Here the color Installer runs as at a start, then NMAController is built first of all, before the structure and
 * tunnel Installers would look up their colour controllers: the colour controllers can be created after it, and it
 * holds them. Run alone, before the test bootstrap made them (step 6a), this is the JVM's first creation, which also
 * makes the colours folder. The platform's lookup keeps one Configuration for the JVM: a CAVER_COLORS_DIR introduced
 * earlier (by the test bootstrap) is taken out first, as a fresh user folder has none.
 */
public class FirstStartColoursTest {

    private static File colours;
    private static boolean folderBefore;
    private static boolean hadTheParameter;
    private static NMAController controller;

    @BeforeClass
    public static void aFirstStart() throws Exception {
        MockServices.setServices(Configuration.class, StructureController.class, TunnelController.class);
        File home = Files.createTempDirectory("nma-first-start").toFile();
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.getPath());
        colours = new File(home, "colors");
        folderBefore = colours.exists();
        // a fresh user folder has no CAVER_COLORS_DIR; the platform's lookup keeps one Configuration for the JVM, so a
        // parameter an earlier class or the test bootstrap introduced is taken out first
        Field parameters = Configuration.class.getDeclaredField("parameters");
        parameters.setAccessible(true);
        hadTheParameter = ((java.util.Map<?, ?>) parameters.get(configuration)).remove("CAVER_COLORS_DIR") != null;
        // the color module's Installer, as the module system runs it at a start
        SharedClassObject.findObject(com.caversoft.color.Installer.class, true).restored();
        // NMA's Installer builds the first NMAController (through NMAArrowVectorfieldStrategy's static field)
        controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            controller = new NMAController();
        }
    }

    @Test
    public void theColourControllersAreCreatedAfterNMAControllerStarts() throws Exception {
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        Object structureColours = field("structureColorController");
        Object tunnelColours = field("tunnelColorController");
        System.out.println("FIRSTSTART|CAVER_COLORS_DIR set before (taken out) " + hadTheParameter
                + "; colours folder before " + folderBefore + ", after " + colours.isDirectory()
                + "; CAVER_COLORS_DIR set by the color Installer " + colours.getPath().equals(
                        configuration.getParameter("CAVER_COLORS_DIR")) + "; structure colour controller "
                + (StructureColorController.getDefault() != null) + " (held " + (structureColours != null)
                + "), tunnel colour controller " + (TunnelColorController.getDefault() != null) + " (held "
                + (tunnelColours != null) + ")");
        assertTrue("a fresh user folder has no colours folder", !folderBefore);
        assertEquals("the color Installer sets the colours folder's parameter", colours.getPath(),
                configuration.getParameter("CAVER_COLORS_DIR"));
        assertNotNull("the structure colour controller", StructureColorController.getDefault());
        assertNotNull("the tunnel colour controller", TunnelColorController.getDefault());
        assertNotNull("NMAController holds the structure colour controller", structureColours);
        assertNotNull("NMAController holds the tunnel colour controller", tunnelColours);
    }

    private static Object field(String name) throws Exception {
        Field f = NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(controller);
    }
}
