package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import java.lang.reflect.Field;
import java.nio.file.Files;
import static org.junit.Assert.assertNotNull;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * A test class that builds an NMAController before any colours folder exists, as the first class of its JVM (apply
 * 117, step 6a). The colour controllers are there after it, and the controller holds them: the test bootstrap made them,
 * with a colours folder, before any class could build a controller. Without that, the controller's lookup was the
 * JVM's first, failed for want of a colours folder, and the platform's lookup kept them as not creatable for every later
 * class. Run alone (after the bootstrap) to be the first class of a fresh JVM.
 */
public class ColourControllersAfterAControllerTest {

    private static NMAController controller;

    @BeforeClass
    public static void aControllerFirstWithNoColoursFolder() throws Exception {
        MockServices.setServices(Configuration.class, StructureController.class, TunnelController.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-colours-after-a-controller").toString());
        // no colours folder: CAVER_COLORS_DIR is not introduced
        controller = new NMAController();
    }

    @Test
    public void theColourControllersAreThereAndTheControllerHoldsThem() throws Exception {
        Object structureColours = field("structureColorController");
        Object tunnelColours = field("tunnelColorController");
        System.out.println("COLOURS|after a controller built first: the structure colour controller "
                + (StructureColorController.getDefault() != null) + " (held by the controller " + (structureColours != null)
                + "), the tunnel colour controller " + (TunnelColorController.getDefault() != null)
                + " (held by the controller " + (tunnelColours != null) + ")");
        assertNotNull("the structure colour controller", StructureColorController.getDefault());
        assertNotNull("the tunnel colour controller", TunnelColorController.getDefault());
        assertNotNull("held by the controller: structure colours", structureColours);
        assertNotNull("held by the controller: tunnel colours", tunnelColours);
    }

    private static Object field(String name) throws Exception {
        Field f = NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(controller);
    }
}
