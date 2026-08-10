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
    private static final String UNIX_ANCHOR = "lib/mustang/mustang-3.2.4";

    // --- mustangAnchor: which binary, if any, is bundled for this platform -----

    @Test
    public void windowsResolvesToTheWindowsSubdirectory() {
        // The cygwin DLLs live beside the binary there, so the sub-directory is load-bearing.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("windows 10"));
    }

    @Test
    public void macResolvesToTheTopLevel() {
        assertEquals(UNIX_ANCHOR, MustangWrapper.mustangAnchor("mac os x"));
    }

    @Test
    public void linuxHasNoBundledBinary() {
        // No native ELF is shipped. Returning null here is what stops the resolver handing a
        // Linux developer the macOS Mach-O, which used to fail only at exec time — after the
        // user's PDB files had already been rewritten in place.
        assertNull(MustangWrapper.mustangAnchor("linux"));
    }

    @Test
    public void unknownPlatformHasNoBundledBinary() {
        assertNull(MustangWrapper.mustangAnchor("sunos"));
        assertNull(MustangWrapper.mustangAnchor("freebsd"));
    }

    @Test
    public void nullOsNameIsToleratedRatherThanThrowing() {
        assertNull(MustangWrapper.mustangAnchor(null));
    }

    @Test
    public void matchingIsCaseInsensitive() {
        // os.name is lower-cased by the caller today, but the helper must not depend on that.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("Windows 11"));
        assertEquals(UNIX_ANCHOR, MustangWrapper.mustangAnchor("Mac OS X"));
    }

    @Test
    public void darwinIsRecognisedAsMac() {
        assertEquals(UNIX_ANCHOR, MustangWrapper.mustangAnchor("darwin"));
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
