package cz.caver.nma.workspace;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.workspace.xml.TypeNode;
import java.io.File;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Arrays in a saved workspace load as they were saved (T22). A test-only workspace type, registered as the
 * application registers its types, holds a byte array, the same byte array and the same object (itself holding a byte
 * array) referred to twice, and arrays of floats, ints and objects; it is saved through the workspace controller and
 * loaded back in the same session. XStream's save writes a byte array as one base64 value; the load must read it so.
 */
public class WorkspaceByteArraysTest {

    private static final String HOLDER_UUID = "6f1d2a8e-5b3c-4e71-9a0d-2c4b7e8f1a31";
    private static final String PART_UUID = "0c9e4b7a-3d21-4f6e-8b5a-7e2d1c0f9b42";

    /** The test-only workspace type. */
    @WorkspaceType(uuid = HOLDER_UUID, fieldOrder = {"name", "data", "same", "part", "partAgain", "floats", "ints",
        "objects"})
    public static class Holder {

        @XStreamAlias("name")
        public String name;
        @XStreamAlias("data")
        public byte[] data;
        @XStreamAlias("same")
        public byte[] same;
        @XStreamAlias("part")
        public Part part;
        @XStreamAlias("partAgain")
        public Part partAgain;
        @XStreamAlias("floats")
        public float[] floats;
        @XStreamAlias("ints")
        public int[] ints;
        @XStreamAlias("objects")
        public Object[] objects;
    }

    /** An object referred to twice, holding a byte array of its own. */
    @WorkspaceType(uuid = PART_UUID, fieldOrder = {"label", "bytes"})
    public static class Part {

        @XStreamAlias("label")
        public String label;
        @XStreamAlias("bytes")
        public byte[] bytes;
    }

    /** A workspace member that saves the holder it is given and keeps what the load hands it. */
    public static class Member implements WorkspaceListener {

        Object saved;
        Object loaded;

        @Override
        public Object save(SaveContext context) {
            return saved;
        }

        @Override
        public void load(Object data, LoadContext context) {
            loaded = data;
        }
    }

    private static Holder saved;
    private static Holder loaded;

    @BeforeClass
    public static void install() throws Exception {
        RoundTrip.install();
        Set<TypeNode> types = new HashSet<>();
        types.add(new TypeNode(UUID.fromString(HOLDER_UUID), "test-bytes-holder", Holder.class.getName(),
                new String[]{"name", "data", "same", "part", "partAgain", "floats", "ints", "objects"}));
        types.add(new TypeNode(UUID.fromString(PART_UUID), "test-bytes-part", Part.class.getName(),
                new String[]{"label", "bytes"}));
        // the session's types as they were, put back at the end: the controller is one for the whole test JVM, and a
        // registered type is in every later save's metadata
        java.lang.reflect.Field registry = WorkspaceControllerImpl.class.getDeclaredField("types");
        registry.setAccessible(true);
        typesBefore = new java.util.ArrayList<>(((cz.visitlab.core.collections.TwoKeyMap<?, ?, ?>) registry.get(RoundTrip.workspace)).values());
        Method register = WorkspaceControllerImpl.class.getDeclaredMethod("registerTypes", Set.class);
        register.setAccessible(true);
        register.invoke(RoundTrip.workspace, types);
        roundTrip();
    }

    private static java.util.List<Object> typesBefore;

    @AfterClass
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void uninstall() throws Exception {
        if (typesBefore != null) {
            java.lang.reflect.Field registry = WorkspaceControllerImpl.class.getDeclaredField("types");
            registry.setAccessible(true);
            cz.visitlab.core.collections.TwoKeyMap map = (cz.visitlab.core.collections.TwoKeyMap) registry.get(RoundTrip.workspace);
            map.clear();
            for (Object info : typesBefore) {
                Method getUuid = info.getClass().getDeclaredMethod("getUUID");
                Method getType = info.getClass().getDeclaredMethod("getType");
                getUuid.setAccessible(true);
                getType.setAccessible(true);
                Object uuid = getUuid.invoke(info);
                Object type = getType.invoke(info);
                map.put(uuid, type, info);
            }
        }
        RoundTrip.uninstall();
    }

    private static byte[] bytes(int n, int seed) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) {
            b[i] = (byte) (i * 31 + seed);
        }
        b[0] = Byte.MIN_VALUE;
        b[n - 1] = Byte.MAX_VALUE;
        return b;
    }

    private static void roundTrip() throws Exception {
        saved = new Holder();
        saved.name = "bytes";
        saved.data = bytes(1000, 7);
        saved.same = saved.data;
        saved.part = new Part();
        saved.part.label = "part";
        saved.part.bytes = bytes(300, 3);
        saved.partAgain = saved.part;
        saved.floats = new float[]{0.1f, -2.5f, Float.MAX_VALUE, Float.MIN_VALUE, -0.0f};
        saved.ints = new int[]{1, -2, Integer.MAX_VALUE, Integer.MIN_VALUE};
        saved.objects = new Object[]{"text", 7, saved.part};
        Member member = new Member();
        member.saved = saved;
        File file = new File(RoundTrip.folder("bytes"), "bytes.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(member);
        try {
            int from = RoundTrip.log.lines.size();
            boolean done = RoundTrip.workspace.save(file, true, true);
            if (!done) {
                // the save's own reason is in the session's log
                java.util.List<String> lines = new java.util.ArrayList<>(RoundTrip.log.lines);
                for (String line : lines.subList(Math.min(from, lines.size()), lines.size())) {
                    if (line.startsWith("ERROR|")) {
                        System.out.println("BYTES|save: " + (line.length() > 300 ? line.substring(0, 300) : line));
                    }
                }
            }
            assertTrue("the workspace saved", done);
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(member);
        }
        RoundTrip.clearSession();
        RoundTrip.isolate();
        member.saved = null;
        RoundTrip.workspace.addWorkspaceListener(member);
        try {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                assertTrue("the workspace loaded",
                        loader.submit(() -> RoundTrip.workspace.load(file)).get(120, TimeUnit.SECONDS));
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(member);
        }
        assertNotNull("the member's state came back", member.loaded);
        loaded = (Holder) member.loaded;
        System.out.println("BYTES|data " + (loaded.data == null ? "null" : loaded.data.length) + " bytes, part "
                + (loaded.part == null || loaded.part.bytes == null ? "null" : loaded.part.bytes.length) + " bytes, file "
                + file.length() + " bytes");
    }

    @Test
    public void aByteArrayLoadsAsSaved() {
        assertEquals("the holder's name", "bytes", loaded.name);
        assertArrayEquals("the byte array", saved.data, loaded.data);
    }

    @Test
    public void bWhatIsReferredToTwiceLoadsTwiceWithItsBytes() {
        assertArrayEquals("the same byte array, its second reference", saved.data, loaded.same);
        assertSame("one array, referred to twice", loaded.data, loaded.same);
        assertNotNull("the part", loaded.part);
        assertArrayEquals("the part's bytes", saved.part.bytes, loaded.part.bytes);
        assertSame("one part, referred to twice", loaded.part, loaded.partAgain);
        assertSame("the part in the object array is the same part", loaded.part, loaded.objects[2]);
    }

    @Test
    public void cOtherArraysLoadAsBefore() {
        assertArrayEquals("the floats", saved.floats, loaded.floats, 0f);
        for (int i = 0; i < saved.floats.length; i++) {
            assertEquals("float bits " + i, Float.floatToIntBits(saved.floats[i]), Float.floatToIntBits(loaded.floats[i]));
        }
        assertArrayEquals("the ints", saved.ints, loaded.ints);
        assertEquals("the objects' size", 3, loaded.objects.length);
        assertEquals("the objects' text", "text", loaded.objects[0]);
        assertEquals("the objects' number", 7, loaded.objects[1]);
        assertEquals("the objects' part", "part", ((Part) loaded.objects[2]).label);
    }
}
