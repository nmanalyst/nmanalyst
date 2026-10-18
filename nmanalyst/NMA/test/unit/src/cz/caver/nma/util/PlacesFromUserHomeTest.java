package cz.caver.nma.util;

import cz.caver.nma.NMAController;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The places of this machine that NMA's lookups use are built from user.home, never from "/Users/" and user.name
 * (item C2): on Linux, or with a home elsewhere, those name folders that do not exist, and with a user name that is
 * not the home's folder name they name another user's folders.
 *
 * <p>Each JVM of the suite runs with a fake user.home; here user.home is a folder of the test's own and user.name a
 * user that has no folder, both put back afterwards. The real NMAController, CrossPlatformPathResolver,
 * CrossPlatformWorkspaceManager and DefaultPathConfigurationProvider code; the two without a constructor a test
 * can run are built without it, as the other controller tests build NMAController.</p>
 */
public class PlacesFromUserHomeTest {

    private static final String NOBODY = "apply40-nobody";

    private String home;
    private String name;
    private File fakeHome;

    @Before
    public void aHomeAndAUserOfTheTestsOwn() throws Exception {
        home = System.getProperty("user.home");
        name = System.getProperty("user.name");
        fakeHome = Files.createTempDirectory(new File(home).toPath(), "places-from-home").toFile();
        System.setProperty("user.home", fakeHome.getAbsolutePath());
        System.setProperty("user.name", NOBODY);
    }

    @After
    public void putThemBack() {
        System.setProperty("user.home", home);
        System.setProperty("user.name", name);
    }

    @Test
    public void everyPlaceOfThisMachineIsUnderUserHome() throws Exception {
        sun.misc.Unsafe unsafe = unsafe();
        List<String> places = new ArrayList<>();

        NMAController nma = (NMAController) unsafe.allocateInstance(NMAController.class);
        for (File f : nma.getStandardSearchLocations()) {
            places.add(f.getPath());
        }
        places.addAll(paths(call(nma, NMAController.class, "getStandardBaseDirectories")));

        CrossPlatformPathResolver resolver = new CrossPlatformPathResolver(new DefaultPathConfigurationProvider());
        places.addAll(paths(call(resolver, CrossPlatformPathResolver.class, "getStandardBaseDirectories")));
        places.addAll(paths(call(resolver, CrossPlatformPathResolver.class, "getMacOSRootDirectories")));

        CrossPlatformWorkspaceManager manager = (CrossPlatformWorkspaceManager) unsafe.allocateInstance(CrossPlatformWorkspaceManager.class);
        places.addAll(paths(call(manager, CrossPlatformWorkspaceManager.class, "getStandardBaseDirectories")));

        DefaultPathConfigurationProvider provider = new DefaultPathConfigurationProvider();
        places.addAll(provider.getMacOSRootDirectories());

        for (String place : places) {
            assertFalse("a place built from user.name: " + place, place.startsWith("/Users/" + NOBODY));
        }
        assertTrue("no lookup searches the Documents/nmanalyst folder of user.home: " + places,
                places.contains(new File(fakeHome, "Documents/nmanalyst").getPath()));
    }

    @Test
    public void aPathRecordedOnWindowsIsLookedForUnderUserHome() throws Exception {
        File here = new File(fakeHome, "nmanalyst/caver3/outp_20260815230618/outp_nma.dat");
        assertTrue(here.getParentFile().mkdirs());
        Files.write(here.toPath(), "modes".getBytes(StandardCharsets.US_ASCII));
        String recorded = "C:\\Users\\author\\nmanalyst\\caver3\\outp_20260815230618\\outp_nma.dat";

        CrossPlatformPathResolver resolver = new CrossPlatformPathResolver(new DefaultPathConfigurationProvider());
        Method toMac = CrossPlatformPathResolver.class.getDeclaredMethod("convertWindowsPathToMac", String.class);
        toMac.setAccessible(true);
        Optional<?> found = (Optional<?>) toMac.invoke(resolver, recorded);
        assertEquals("the resolver did not find the file under user.home", Optional.of(here), found);
    }

    private static Object call(Object target, Class<?> type, String method) throws Exception {
        Method m = type.getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static List<String> paths(Object list) {
        List<String> paths = new ArrayList<>();
        for (Object o : (List<?>) list) {
            paths.add(o instanceof File ? ((File) o).getPath() : String.valueOf(o));
        }
        return paths;
    }

    private static sun.misc.Unsafe unsafe() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (sun.misc.Unsafe) f.get(null);
    }
}
