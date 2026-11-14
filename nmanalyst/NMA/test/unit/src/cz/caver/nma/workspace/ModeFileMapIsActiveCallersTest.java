package cz.caver.nma.workspace;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * NMAController.isActive(Map) is true for two empty maps, so a structure without modes would read as having the active
 * mode file if anything asked. Nothing does: no class of the suite's cluster other than NMAController itself holds a
 * reference to that method. This test keeps it so: a class that starts calling it fails here, and must then show that a
 * structure without modes cannot be taken as having an active mode. Lines start with "ISACTIVE|".
 */
public class ModeFileMapIsActiveCallersTest {

    private static final byte[] OWNER = "cz/caver/nma/NMAController".getBytes(StandardCharsets.UTF_8);
    private static final byte[] NAME = "isActive".getBytes(StandardCharsets.UTF_8);
    private static final byte[] DESCRIPTOR = "(Ljava/util/Map;)Z".getBytes(StandardCharsets.UTF_8);

    private static boolean holds(byte[] data, byte[] part) {
        outer:
        for (int i = 0; i + part.length <= data.length; i++) {
            for (int j = 0; j < part.length; j++) {
                if (data[i + j] != part[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static byte[] read(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0;) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    @Test
    public void noClassButItsOwnReferencesIsActiveOfAMap() throws Exception {
        File modules = new File(NetworkFixture.suite(), "build/cluster/modules");
        File[] jars = modules.listFiles((d, n) -> n.endsWith(".jar"));
        assertTrue("the suite's cluster modules at " + modules, jars != null && jars.length > 10);
        int classes = 0;
        boolean ownerSeen = false;
        List<String> callers = new ArrayList<>();
        for (File jar : jars) {
            try (ZipFile zip = new ZipFile(jar)) {
                for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
                    ZipEntry entry = e.nextElement();
                    if (!entry.getName().endsWith(".class")) {
                        continue;
                    }
                    classes++;
                    byte[] data;
                    try (InputStream in = zip.getInputStream(entry)) {
                        data = read(in);
                    }
                    if (!holds(data, NAME) || !holds(data, DESCRIPTOR) || !holds(data, OWNER)) {
                        continue;
                    }
                    if (entry.getName().equals("cz/caver/nma/NMAController.class")) {
                        ownerSeen = true;
                        continue;
                    }
                    callers.add(jar.getName() + "!" + entry.getName());
                }
            }
        }
        System.out.println("ISACTIVE|" + jars.length + " jars, " + classes + " classes; NMAController seen " + ownerSeen
                + "; other classes holding isActive (Map) with NMAController: " + callers);
        assertTrue("NMAController.class was read", ownerSeen);
        assertEquals("classes that may call NMAController.isActive(Map)", new ArrayList<String>(), callers);
    }
}
