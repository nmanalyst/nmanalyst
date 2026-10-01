package cz.caver.nma;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The tracked build registers no console or script command that computes tunnels (round BZ apply 19; Pierre's
 * decision of 30 September 2026: the release has no tunnel computation).
 * <p>
 * The user interface registers none, but a script reaches every console command: the {@code --script} argument
 * (GUI InputArgsProcessor) and the {@code run} command parse a file through CaverScriptParser, which looks each command
 * up in the Console's registry. The registry is filled by the Console's own constructor and by the classes below, each
 * calling {@code console.addCommand(new ...Command())}; round BZ apply 19 read every such call in the suite. The test
 * reads their bytecode rather than running them (the installers need the platform): every command class a registrar
 * refers to must not call a tunnel computation, that is Functions.computeStaticTunnels or computeDynamicTunnels, or
 * TunnelController.computeTunnels. Before this round GUI's Installer registered TunnelsCommand, which calls the first
 * two.
 */
public class NoTunnelComputationCommandTest {

    /** Every class in the suite that registers console commands. */
    private static final String[] REGISTRARS = {
        "com.caversoft.console.Console",
        "com.caversoft.loader.LoaderController",
        "cz.caver.controller.Installer",
        "cz.caver.gui.Installer",
        "cz.caver.renderer.Installer",
        "cz.caver.workspace.impl.Installer"
    };

    private static final String[] TUNNEL_COMPUTATIONS = {
        "computeStaticTunnels", "computeDynamicTunnels", "computeTunnels"
    };

    private final ClassLoader loader = NoTunnelComputationCommandTest.class.getClassLoader();

    @Test
    public void noRegisteredCommandComputesTunnels() throws Exception {
        Class<?> command = Class.forName("com.caversoft.console.command.Command", false, loader);
        List<String> offenders = new ArrayList<>();
        for (String registrar : REGISTRARS) {
            Set<String> commands = new LinkedHashSet<>();
            List<String> unloadable = new ArrayList<>();
            for (String name : classesReferencedBy(registrar)) {
                Class<?> c;
                try {
                    c = Class.forName(name, false, loader);
                } catch (Throwable t) {
                    if (name.endsWith("Command")) {
                        unloadable.add(name + " (" + t + ")");
                    }
                    continue;
                }
                if (command.isAssignableFrom(c) && !c.isInterface() && !Modifier.isAbstract(c.getModifiers())) {
                    commands.add(name);
                }
            }
            assertTrue(registrar + " refers to command classes that cannot be read: " + unloadable, unloadable.isEmpty());
            assertTrue(registrar + " registers no command class: the list above is out of date", !commands.isEmpty());
            for (String c : commands) {
                Set<String> constants = new HashSet<>(utf8Constants(c));
                for (String nested : classesReferencedBy(c)) {
                    if (nested.startsWith(c + "$")) {
                        constants.addAll(utf8Constants(nested));
                    }
                }
                for (String computation : TUNNEL_COMPUTATIONS) {
                    if (constants.contains(computation)) {
                        offenders.add(c + " (registered by " + registrar + ") calls " + computation);
                    }
                }
            }
        }
        assertTrue("registered script commands that compute tunnels: " + offenders, offenders.isEmpty());
    }

    // ---- the class file's constant pool -----------------------------------------------------------------------------

    private List<String> classesReferencedBy(String className) throws IOException {
        List<String> names = new ArrayList<>();
        ConstantPool pool = constantPool(className);
        for (int index : pool.classNameIndices) {
            String internal = pool.utf8[index];
            if (internal != null && !internal.startsWith("[")) {
                names.add(internal.replace('/', '.'));
            }
        }
        return names;
    }

    private List<String> utf8Constants(String className) throws IOException {
        List<String> strings = new ArrayList<>();
        for (String s : constantPool(className).utf8) {
            if (s != null) {
                strings.add(s);
            }
        }
        return strings;
    }

    private static final class ConstantPool {
        String[] utf8;
        List<Integer> classNameIndices = new ArrayList<>();
    }

    private ConstantPool constantPool(String className) throws IOException {
        String resource = className.replace('.', '/') + ".class";
        InputStream in = loader.getResourceAsStream(resource);
        assertNotNull("no class file for " + className, in);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream is = in) {
            byte[] buffer = new byte[8192];
            for (int n; (n = is.read(buffer)) > 0;) {
                bytes.write(buffer, 0, n);
            }
        }
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        data.readInt();             // magic
        data.readUnsignedShort();   // minor
        data.readUnsignedShort();   // major
        int count = data.readUnsignedShort();
        ConstantPool pool = new ConstantPool();
        pool.utf8 = new String[count];
        for (int i = 1; i < count; i++) {
            int tag = data.readUnsignedByte();
            switch (tag) {
                case 1:                                         // Utf8
                    pool.utf8[i] = data.readUTF();
                    break;
                case 7:                                         // Class
                    pool.classNameIndices.add(data.readUnsignedShort());
                    break;
                case 8: case 16: case 19: case 20:              // String, MethodType, Module, Package
                    data.skipBytes(2);
                    break;
                case 15:                                        // MethodHandle
                    data.skipBytes(3);
                    break;
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
                    data.skipBytes(4);                          // Integer, Float, refs, NameAndType, (Invoke)Dynamic
                    break;
                case 5: case 6:                                 // Long, Double take two slots
                    data.skipBytes(8);
                    i++;
                    break;
                default:
                    throw new IOException("unknown constant pool tag " + tag + " in " + className);
            }
        }
        return pool;
    }
}
