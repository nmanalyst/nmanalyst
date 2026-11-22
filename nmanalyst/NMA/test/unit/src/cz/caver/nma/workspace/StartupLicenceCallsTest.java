package cz.caver.nma.workspace;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.security.Permission;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * The licence module's start-up calls are gone. {@code a}: the two module installers (the Security module's and
 * Bioprodict's, with their inner classes) name none of the licence and trial classes and start no program, read from
 * their class files (so the old installers can be shown red without running them: on macOS their trial records go into
 * the real user's Java preferences, whatever the test home is). {@code b}: run, the Security installer's restored()
 * starts no process and writes nothing in the test home's NMAnalyst folder (where the trial's .version file and the
 * licence files went). Its update logic, which stays, makes NetBeans' autoupdate cache folders under the test home;
 * every write is printed.
 */
public class StartupLicenceCallsTest {

    private static final String[] INSTALLERS = {"cz/caver/security/Installer", "cz/caver/bioprodict/Installer"};
    private static final String[] FORBIDDEN = {"cz/caver/security/installer/TrialInstaller", "cz/caver/security/gui/trial/TrialDialog",
        "cz/caver/security/licences/LicenceManager", "cz/caver/security/licences/Licence", "cz/caver/security/registry/Registry",
        "cz/caver/security/Hardware4", "readLicence", "java/lang/Runtime", "java/lang/ProcessBuilder"};

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    /** The CONSTANT_Utf8 strings of a class file's constant pool. */
    private static List<String> utf8s(byte[] b) throws IOException {
        List<String> out = new ArrayList<>();
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(b));
        in.readInt();
        in.readUnsignedShort();
        in.readUnsignedShort();
        int n = in.readUnsignedShort();
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1: out.add(in.readUTF()); break;
                case 7: case 8: case 16: case 19: case 20: in.readUnsignedShort(); break;
                case 15: in.readUnsignedByte(); in.readUnsignedShort(); break;
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: in.readInt(); break;
                case 5: case 6: in.readLong(); i++; break;
                default: throw new IOException("constant pool tag " + tag);
            }
        }
        return out;
    }

    private static byte[] read(String resource) throws IOException {
        InputStream s = StartupLicenceCallsTest.class.getClassLoader().getResourceAsStream(resource);
        if (s == null) {
            return null;
        }
        try (InputStream in = s) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int r; (r = in.read(buf)) > 0; ) {
                o.write(buf, 0, r);
            }
            return o.toByteArray();
        }
    }

    @Test
    public void a_installersNameNoLicenceOrTrialCode() throws Exception {
        Set<String> found = new LinkedHashSet<>();
        int classes = 0;
        for (String inst : INSTALLERS) {
            List<String> names = new ArrayList<>();
            names.add(inst + ".class");
            for (int i = 1; i <= 20; i++) {
                names.add(inst + "$" + i + ".class");
            }
            for (String res : names) {
                byte[] b = read(res);
                if (b == null) {
                    continue;
                }
                classes++;
                for (String u : utf8s(b)) {
                    for (String f : FORBIDDEN) {
                        if (u.contains(f)) {
                            found.add(res + " names " + f);
                        }
                    }
                }
            }
        }
        System.out.println("STARTUP|installer classes read " + classes + "|forbidden names " + found);
        assertEquals("installer classes read", true, classes >= 2);
        assertEquals("the installers name licence, trial or process code", Collections.emptySet(), found);
    }

    @Test
    public void b_restoredStartsNoProcessAndWritesNothingInTheTestHome() throws Exception {
        final String home = new File(System.getProperty("user.home")).getCanonicalPath();
        final List<String> execs = Collections.synchronizedList(new ArrayList<String>());
        final List<String> writes = Collections.synchronizedList(new ArrayList<String>());
        File version = new File(home, "nmanalyst" + File.separator + ".version");
        boolean versionBefore = version.exists();
        SecurityManager old = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override
            public void checkPermission(Permission perm) {
            }

            @Override
            public void checkPermission(Permission perm, Object context) {
            }

            @Override
            public void checkExec(String cmd) {
                execs.add(cmd);
            }

            @Override
            public void checkWrite(String file) {
                if (file != null && new File(file).getAbsolutePath().startsWith(home)) {
                    writes.add(file);
                }
            }
        });
        try {
            new cz.caver.security.Installer().restored();
            for (int i = 0; i < 3; i++) {
                SwingUtilities.invokeAndWait(() -> { });
                Thread.sleep(300);
            }
        } finally {
            System.setSecurityManager(old);
        }
        final String nmanalyst = new File(home, "nmanalyst").getPath();
        List<String> inNmanalyst = new ArrayList<>();
        for (String w : new ArrayList<>(writes)) {
            if (new File(w).getAbsolutePath().startsWith(nmanalyst)) {
                inNmanalyst.add(w);
            }
        }
        System.out.println("STARTUP|processes started " + execs.size() + "|files written in the test home " + writes.size()
                + " " + writes + "|in its NMAnalyst folder " + inNmanalyst.size() + "|.version before " + versionBefore + " after " + version.exists());
        assertEquals("processes started by restored()", Collections.emptyList(), new ArrayList<>(execs));
        assertEquals("files written in the test home's NMAnalyst folder by restored()", Collections.emptyList(), inNmanalyst);
        assertFalse("a .version file in the test home", !versionBefore && version.exists());
    }
}
