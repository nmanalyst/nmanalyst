package cz.caver.nma.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Test;

/**
 * Pins the platform test used by the {@code isWindowsOS()} helpers.
 * <p>
 * The codebase answered "am I on Windows?" with
 * {@code System.getProperty("os.name").toLowerCase().contains("win")} in fifteen places.
 * {@code "darwin".contains("win")} is TRUE, so any host reporting {@code darwin} was classified as
 * Windows. HotSpot reports {@code Mac OS X} rather than {@code darwin}, so it never fired — but it
 * is a substring collision sitting under every cross-platform path decision in the suite, and the
 * one site where it also gated {@code setExecutable(true)} would have failed silently rather than
 * visibly.
 * <p>
 * {@code startsWith("windows")} is exact: it agrees with the old test on all 23 {@code os.name}
 * values a HotSpot JVM emits (Windows 98 through Server 2022, Mac OS X, macOS, Linux, the BSDs,
 * Solaris, AIX, HP-UX, z/OS, OS/2) and differs only on {@code darwin}.
 * <p>
 * These tests mutate the {@code os.name} system property, which is global to the JVM, so
 * {@link #restore()} puts it back after every case.
 */
public class OsDetectionTest {

    private final String realOsName = System.getProperty("os.name");

    @After
    public void restore() {
        System.setProperty("os.name", realOsName);
    }

    @Test
    public void darwinIsNotWindows() {
        // The whole point. Fails against contains("win").
        System.setProperty("os.name", "darwin");
        assertFalse("darwin must not be classified as Windows", PathSanitizer.isWindowsOS());
        System.setProperty("os.name", "Darwin");
        assertFalse("Darwin must not be classified as Windows either", PathSanitizer.isWindowsOS());
    }

    @Test
    public void everyRealWindowsNameIsStillWindows() {
        for (String os : new String[]{"Windows 10", "Windows 11", "Windows 7", "Windows XP",
            "Windows Vista", "Windows 2000", "Windows 98", "Windows NT",
            "Windows Server 2019", "Windows Server 2022"}) {
            System.setProperty("os.name", os);
            assertTrue(os + " must be classified as Windows", PathSanitizer.isWindowsOS());
        }
    }

    @Test
    public void noNonWindowsPlatformIsClassifiedAsWindows() {
        for (String os : new String[]{"Mac OS X", "macOS", "Linux", "SunOS", "Solaris",
            "FreeBSD", "OpenBSD", "NetBSD", "AIX", "HP-UX", "Irix", "OS/2", "z/OS"}) {
            System.setProperty("os.name", os);
            assertFalse(os + " must not be classified as Windows", PathSanitizer.isWindowsOS());
        }
    }
}
