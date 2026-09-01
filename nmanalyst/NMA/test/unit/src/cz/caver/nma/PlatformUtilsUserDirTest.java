package cz.caver.nma;

import com.caversoft.core.utilities.PlatformUtils;
import java.io.File;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Assume;
import org.junit.Test;
import org.openide.modules.Places;

/**
 * {@code PlatformUtils.getDefaultUserDir()} must not throw when
 * {@code app.version} is unset.
 *
 * <p><b>THE DEFECT.</b> The method built its result with
 * {@code new File(parent, System.getProperty("app.version"))}. That constructor
 * throws {@link NullPointerException} on a null child, so an unset property was
 * not a degraded answer — it was an exception, thrown from a getter with no
 * declared failure mode. It reached the user as a startup stack trace from
 * {@code HeapNotificationManager.notifyMaximumHeapSize}, whose only effect was
 * that the heap-size advice silently never appeared.</p>
 *
 * <p><b>WHEN THE PROPERTY IS ACTUALLY MISSING.</b> Never in a distributed
 * build: {@code build.xml} injects {@code -J-Dapp.version} into the shipped
 * {@code .conf}'s {@code default_options}. Never when the SUITE is run from the
 * IDE either, because the suite's {@code run.args.extra} supplies it. It goes
 * missing when a single MODULE is run from the IDE and that module declares its
 * own {@code run.args.extra}: the harness loads {@code nbproject/project.properties}
 * relative to the module, Ant properties are immutable, and the suite's value
 * never gets a chance to apply. So the fault is invisible in every shipped
 * configuration and appears only in the one a developer uses daily.</p>
 *
 * <p><b>THE FALLBACK IS NOT ARBITRARY.</b> {@code "dev"} is the same default
 * {@code build.xml} substitutes when {@code app.version} is unset at build time,
 * so an unversioned run resolves to one directory name rather than two.</p>
 *
 * <p><b>WHY THIS TEST LIVES IN THE NMA MODULE.</b> It exercises
 * {@code com.caversoft.core}, not NMA. NMA is where the working standalone
 * runner is, and NMA already declares a compile and run dependency on
 * {@code com.caversoft.core}, so the class is on the test classpath. Moving the
 * test to {@code core} would mean standing up a second runner for one test.</p>
 *
 * @author pierreb
 */
public class PlatformUtilsUserDirTest {

    private static final String APP_VERSION = "app.version";
    private static final String NETBEANS_USER = "netbeans.user";

    /**
     * The regression. With no {@code app.version}, the call must return a
     * directory rather than throw, and the version segment must be {@code dev}.
     */
    @Test
    public void aMissingAppVersionYieldsDevRatherThanThrowing() {
        String savedVersion = System.getProperty(APP_VERSION);
        String savedUser = System.getProperty(NETBEANS_USER);
        try {
            File userDir = withUserDir("1.2");
            System.clearProperty(APP_VERSION);

            File resolved = PlatformUtils.getDefaultUserDir();

            assertNotNull("must resolve a directory, not null", resolved);
            assertEquals("the version segment must be the build's own fallback",
                    "dev", resolved.getName());
            assertEquals("only the version segment changes; the parent is untouched",
                    userDir.getParentFile(), resolved.getParentFile());
        } finally {
            restore(APP_VERSION, savedVersion);
            restore(NETBEANS_USER, savedUser);
        }
    }

    /**
     * The other half of the guard: the fallback must not shadow a real value.
     *
     * <p>A default is one character away from being unconditional, and that
     * mistake would point every shipped build at {@code …/dev} — which is a
     * silently wrong userdir, not a crash, and so much harder to notice than
     * the defect it replaced.</p>
     */
    @Test
    public void anExplicitAppVersionIsUsedVerbatim() {
        String savedVersion = System.getProperty(APP_VERSION);
        String savedUser = System.getProperty(NETBEANS_USER);
        try {
            withUserDir("1.2");
            System.setProperty(APP_VERSION, "9.9");

            File resolved = PlatformUtils.getDefaultUserDir();

            assertNotNull(resolved);
            assertEquals("an explicit version must win over the fallback",
                    "9.9", resolved.getName());
        } finally {
            restore(APP_VERSION, savedVersion);
            restore(NETBEANS_USER, savedUser);
        }
    }

    /**
     * Points {@link Places#getUserDirectory()} at a real temporary directory.
     *
     * <p>Without {@code netbeans.user} the platform returns null and
     * {@code getDefaultUserDir} fails on the PARENT rather than the version —
     * a different fault, and one this test is not about. Setting the property
     * is what keeps the assertions below about the thing under test. If a host
     * ever declines to honour it, the test skips rather than reporting a
     * failure it cannot attribute.</p>
     */
    private static File withUserDir(String versionSegment) {
        File dir = new File(System.getProperty("java.io.tmpdir"),
                "nmanalyst-userdir-test/" + versionSegment);
        dir.mkdirs();
        System.setProperty(NETBEANS_USER, dir.getAbsolutePath());

        File userDir = Places.getUserDirectory();
        Assume.assumeNotNull(userDir);
        Assume.assumeNotNull(userDir.getParentFile());
        return userDir;
    }

    /** {@code setProperty(name, null)} throws, so a null original must clear. */
    private static void restore(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }
}
