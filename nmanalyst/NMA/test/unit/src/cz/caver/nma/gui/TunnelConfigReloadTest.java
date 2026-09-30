package cz.caver.nma.gui;

import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.gui.tunnel.TunnelTopComponent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * When config.txt changes on disk, the Tunnel panel's watcher calls {@code reloadCaver3Config}. It set the spinners,
 * but not the included and excluded residue types, the excluded residues or the excluded atoms, and a run takes those
 * from the parameters, not from the file (Caver3.compute, Caver3CalculationSettingsBuilder.convert). The reload now
 * puts the ones the file states into the parameters (the panel shows the parameters through its property-change
 * handler, and through loadCaverParams when the window opens), and leaves them alone when the file does not state
 * them, which is how a run and a workspace load write the file. The save-visualization setting is not stored in
 * config.txt at all (Caver3.java: "this is only Java option, not stored"), so no file can change it.
 * <p>
 * The panel is built without its constructor (it needs the platform); the reload reads only the fields injected
 * here. The file is the factory config.txt of the tunnel module with the lines of each test added, in a temporary
 * directory, never under user.home.
 */
public class TunnelConfigReloadTest {

    private static Configuration configuration;
    private static StructureController structureController;
    private static String factoryText;
    private static sun.misc.Unsafe unsafe;

    private TunnelTopComponent panel;
    private Caver3Params params;
    private File caverHome;

    @BeforeClass
    public static void services() throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        unsafe = (sun.misc.Unsafe) uf.get(null);

        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        assertNotNull("StructureController service did not install", structureController);

        try (InputStream in = TunnelController.class.getResourceAsStream("/resources/data/viewer/config.txt")) {
            assertNotNull("the tunnel module's factory config.txt is not on the classpath", in);
            byte[] bytes = new byte[in.available()];
            int n = 0;
            while (n < bytes.length) {
                n += in.read(bytes, n, bytes.length - n);
            }
            factoryText = new String(bytes, StandardCharsets.UTF_8);
        }
        assertFalse("the factory text already states included or excluded residues",
                factoryText.matches("(?s).*\\n(include|exclude)_(residue|atom)_\\w+ .*"));
    }

    @Before
    public void panelWithTheFactoryParameters() throws Exception {
        caverHome = Files.createTempDirectory("tunnel-config-reload").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, caverHome.getAbsolutePath());

        // start frame, end frame, tunnel count, max distance, desired radius, probe radius,
        // clustering threshold, shell depth, shell radius: the factory values
        params = new Caver3Params(1, 1, 1, 3.0, 5.0, 0.9, 3.5, 4.0, 3.0);

        panel = (TunnelTopComponent) unsafe.allocateInstance(TunnelTopComponent.class);
        set("log", new Log(TunnelTopComponent.class));
        set("configuration", configuration);
        set("structureController", structureController);
        set("caverParams", params);
        for (String spinner : Arrays.asList("maxDistanceSpinner", "desiredRadiusSpinner", "minProbeRadiusSpinner",
                "clusteringThresholdSpinner", "shellDepthSpinner", "shellRadiusSpinner")) {
            set(spinner, new JSpinner(new SpinnerNumberModel(1.0, 0.0, 100.0, 0.1)));
        }
        for (String spinner : Arrays.asList("dynamicSparsitySpinner", "dynamicFromFrameSpinner", "dynamicToFrameSpinner")) {
            set(spinner, new JSpinner(new SpinnerNumberModel(1, 1, 100000, 1)));
        }
        set("approximationNumberCombo", new JComboBox<Integer>(new Integer[]{4, 8, 12, 16, 20}));
    }

    private void set(String name, Object value) throws Exception {
        Field f = TunnelTopComponent.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(panel, value);
    }

    private Object get(String name) throws Exception {
        Field f = TunnelTopComponent.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(panel);
    }

    /** Writes the factory text plus the given lines to caver3/config.txt and hands it to the reload. */
    private void reload(String... lines) throws Exception {
        File dir = new File(caverHome, "caver3");
        assertTrue(dir.mkdirs() || dir.isDirectory());
        File config = new File(dir, "config.txt");
        StringBuilder text = new StringBuilder(factoryText).append('\n');
        for (String line : lines) {
            text.append(line).append('\n');
        }
        File tmp = new File(dir, "config.txt.tmp");
        Files.write(tmp.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
        Files.move(tmp.toPath(), config.toPath(), StandardCopyOption.REPLACE_EXISTING);

        Method m = TunnelTopComponent.class.getDeclaredMethod("reloadCaver3Config", File.class);
        m.setAccessible(true);
        m.invoke(panel, config);
    }

    private static Set<String> strings(String... values) {
        return new TreeSet<>(Arrays.asList(values));
    }

    @Test
    public void theIncludedResidueTypesOfTheFileReachTheParameters() throws Exception {
        reload("clustering_threshold 2.7", "include_residue_names 20_AA HEM");

        assertEquals("the spinners take the file, as before", 2.7,
                ((Number) ((JSpinner) get("clusteringThresholdSpinner")).getValue()).doubleValue(), 0.0);
        assertEquals("20_AA is the panel's AA, HEM stays HEM", strings("AA", "HEM"),
                new TreeSet<>(params.getIncludedResidueTypes()));
        assertTrue(params.getExcludedResidueTypes().isEmpty());
        assertTrue(params.getExcludedResidues().isEmpty());
    }

    @Test
    public void theExclusionsOfTheFileReachTheParameters() throws Exception {
        reload("exclude_residue_names HOH", "exclude_residue_ids A:117 B:10-B:12", "exclude_atom_numbers 100 102-104");

        assertEquals(strings("HOH"), new TreeSet<>(params.getExcludedResidueTypes()));
        assertEquals("a range within one chain is listed residue by residue", strings("A:117", "B:10", "B:11", "B:12"),
                new TreeSet<>(params.getExcludedResidues()));
        assertEquals(new TreeSet<>(Arrays.asList(100, 102, 103, 104)), new TreeSet<>(params.getExcludedAtoms()));
    }

    @Test
    public void aFileThatStatesNoneOfThemChangesNothing() throws Exception {
        params.setIncludedResidueTypes(new HashSet<>(Arrays.asList("AA", "HEM")));
        params.setExcludedAtoms(new HashSet<>(Collections.singletonList(7)));

        // the file a run or a workspace load writes: without these keys
        reload("clustering_threshold 3.0");

        assertEquals(strings("AA", "HEM"), new TreeSet<>(params.getIncludedResidueTypes()));
        assertEquals(new TreeSet<>(Collections.singletonList(7)), new TreeSet<>(params.getExcludedAtoms()));
        assertFalse("save visualization is not a setting of config.txt", params.getSaveVisualization());
    }

    @Test
    public void theIncludedTypesOfTheFileGoFirstAsInTheWindow() throws IOException, Exception {
        // the parameters hold either included types or excluded ones; loadCaverParams shows the included ones first
        reload("include_residue_names 20_AA", "exclude_residue_names HOH");

        assertEquals(strings("AA"), new TreeSet<>(params.getIncludedResidueTypes()));
        assertTrue(params.getExcludedResidueTypes().isEmpty());
    }
}
