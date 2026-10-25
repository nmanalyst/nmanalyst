package cz.caver.nma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for the two pure decisions behind
 * {@link MustangWrapper#constructMustangPath(String)}.
 * <p>
 * Both are tested as decisions rather than through the resolver itself, because the resolver
 * consults {@code InstalledFileLocator} and the filesystem — neither of which is available here,
 * and both of which would make the outcome depend on the machine the suite happens to run on.
 */
public class MustangResolverDecisionTest {

    private static final String WINDOWS_ANCHOR = "lib/mustang/windows/mustang-3.2.4";
    private static final String MAC_ANCHOR = "lib/mustang/mustang-3.2.4";
    private static final String LINUX_ANCHOR = "lib/mustang/linux/mustang-3.2.4";
    /** The spelling OpenJDK reports for 64-bit Intel on Linux and Windows. */
    private static final String AMD64 = "amd64";

    // --- mustangAnchor: which binary, if any, is bundled for this platform -----

    @Test
    public void windowsResolvesToTheWindowsSubdirectory() {
        // The Windows binary has the same name as the macOS and Linux ones, so the sub-directory is load-bearing.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("windows 10", AMD64));
    }

    @Test
    public void macResolvesToTheTopLevel() {
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("mac os x", "aarch64"));
    }

    @Test
    public void linuxResolvesToTheLinuxSubdirectory() {
        // The Linux ELF has its own sub-directory, as the Windows binary does: the top-level file
        // is the macOS Mach-O, which a Linux run must never be handed.
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("linux", AMD64));
    }

    // --- Linux: the one binary is an x86_64 ELF, so the architecture decides ---

    @Test
    public void linuxAmd64GetsTheBinary() {
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("linux", "amd64"));
    }

    @Test
    public void linuxX86_64SpellingGetsTheBinary() {
        // The other spelling a JVM reports for the same architecture.
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("linux", "x86_64"));
    }

    @Test
    public void linuxArchitectureMatchingIsCaseInsensitive() {
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("Linux", "AMD64"));
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("Linux", " X86_64 "));
    }

    @Test
    public void linuxAarch64HasNoBundledBinary() {
        // Handed the x86_64 ELF it would fail only at exec time; null takes the
        // "No Mustang binary is bundled" path instead.
        assertNull(MustangWrapper.mustangAnchor("linux", "aarch64"));
    }

    @Test
    public void linux32BitArmHasNoBundledBinary() {
        assertNull(MustangWrapper.mustangAnchor("linux", "arm"));
    }

    @Test
    public void linux32BitIntelHasNoBundledBinary() {
        assertNull(MustangWrapper.mustangAnchor("linux", "i386"));
        assertNull(MustangWrapper.mustangAnchor("linux", "x86"));
        assertNull(MustangWrapper.mustangAnchor("linux", "i686"));
    }

    @Test
    public void linuxOtherArchitecturesHaveNoBundledBinary() {
        for (String arch : new String[] {"ppc64le", "ppc64", "s390x", "riscv64", "mips64el", "loongarch64"}) {
            assertNull("os.arch " + arch, MustangWrapper.mustangAnchor("linux", arch));
        }
    }

    @Test
    public void linuxWithoutAnArchitectureHasNoBundledBinary() {
        // An unknown architecture is not assumed to be x86_64.
        assertNull(MustangWrapper.mustangAnchor("linux", null));
        assertNull(MustangWrapper.mustangAnchor("linux", ""));
    }

    @Test
    public void macAndWindowsDoNotConsultTheArchitecture() {
        // The macOS binary is universal and the Windows layout is unchanged by this decision:
        // only Linux is gated on os.arch.
        for (String arch : new String[] {"aarch64", "x86_64", "amd64", null}) {
            assertEquals("os.arch " + arch, MAC_ANCHOR, MustangWrapper.mustangAnchor("mac os x", arch));
            assertEquals("os.arch " + arch, WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("windows 11", arch));
        }
    }

    @Test
    public void isX86_64AcceptsBothSpellingsAndNothingElse() {
        assertTrue(MustangWrapper.isX86_64("amd64"));
        assertTrue(MustangWrapper.isX86_64("x86_64"));
        assertFalse(MustangWrapper.isX86_64("aarch64"));
        assertFalse(MustangWrapper.isX86_64("x86"));
        assertFalse(MustangWrapper.isX86_64("i386"));
        assertFalse(MustangWrapper.isX86_64(null));
    }

    @Test
    public void everyPlatformNameMapsToItsOwnBinary() {
        // The whole mapping in one place: each platform with a bundled binary gets its own path,
        // and every other platform gets null, which is what keeps the "could not be located"
        // message and its log line for them. No binary is run. The architecture is 64-bit Intel
        // throughout, the one every bundled binary covers.
        String[][] mapping = {
            {"windows 10", WINDOWS_ANCHOR}, {"Windows 11", WINDOWS_ANCHOR},
            {"mac os x", MAC_ANCHOR}, {"Mac OS X", MAC_ANCHOR}, {"darwin", MAC_ANCHOR},
            {"linux", LINUX_ANCHOR}, {"Linux", LINUX_ANCHOR},
            {"sunos", null}, {"freebsd", null}, {null, null},
        };
        for (String[] row : mapping) {
            assertEquals("os.name " + row[0], row[1], MustangWrapper.mustangAnchor(row[0], AMD64));
        }
        assertFalse(WINDOWS_ANCHOR.equals(LINUX_ANCHOR) || MAC_ANCHOR.equals(LINUX_ANCHOR));
    }

    @Test
    public void unknownPlatformHasNoBundledBinary() {
        assertNull(MustangWrapper.mustangAnchor("sunos", AMD64));
        assertNull(MustangWrapper.mustangAnchor("freebsd", AMD64));
    }

    @Test
    public void nullOsNameIsToleratedRatherThanThrowing() {
        assertNull(MustangWrapper.mustangAnchor(null, AMD64));
    }

    @Test
    public void matchingIsCaseInsensitive() {
        // os.name is lower-cased by the caller today, but the helper must not depend on that.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("Windows 11", AMD64));
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("Mac OS X", "aarch64"));
    }

    @Test
    public void darwinIsRecognisedAsMac() {
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("darwin", "aarch64"));
    }

    // --- needsExecutableBitRestore: the +x call the frozen build depends on ----

    @Test
    public void windowsNeverNeedsTheExecutableBitRestored() {
        assertFalse(MustangWrapper.needsExecutableBitRestore(true, false));
        assertFalse(MustangWrapper.needsExecutableBitRestore(true, true));
    }

    @Test
    public void nonWindowsRestoresWhenTheBitIsMissing() {
        // MEASURED: the copy inside the frozen .app is -rw-r--r--, so this is the live case on
        // every distributed macOS build, not a defensive branch.
        assertTrue(MustangWrapper.needsExecutableBitRestore(false, false));
    }

    @Test
    public void nonWindowsLeavesAnAlreadyExecutableBinaryAlone() {
        assertFalse(MustangWrapper.needsExecutableBitRestore(false, true));
    }
}
