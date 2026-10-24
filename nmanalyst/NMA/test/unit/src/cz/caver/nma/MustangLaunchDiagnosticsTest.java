package cz.caver.nma;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for {@link MustangLaunchDiagnostics}.
 * <p>
 * Every signature asserted here was MEASURED on the target platform rather than taken from
 * documentation: the Gatekeeper kill was observed as exit 137 with no stdout and no stderr, and
 * the exec-format failure was observed by running the Windows PE binary on macOS. The tests
 * therefore pin behaviour to reality, not to a guess.
 * <p>
 * Pure logic only — no process is started and no dialog is shown, so this runs without a platform.
 */
public class MustangLaunchDiagnosticsTest {

    private static final String MAC = "mac os x";
    private static final String LINUX = "linux";
    private static final String WINDOWS = "windows 10";
    private static final String BIN = "/Applications/nmanalyst.app/Contents/Resources/"
            + "nmanalyst/nmanalyst/lib/mustang/mustang-3.2.4";

    // --- start failures -------------------------------------------------------

    @Test
    public void badCpuTypeNamesTheArchitectureAndTheRemedy() {
        String msg = MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN,
                "Cannot run program \"" + BIN + "\": error=86, Bad CPU type in executable");
        assertNotNull("error=86 must be recognised", msg);
        assertTrue("must name the JVM architecture", msg.contains("aarch64"));
        assertTrue("must give the one-command remedy",
                msg.contains("softwareupdate --install-rosetta"));
    }

    @Test
    public void badCpuTypeIsRecognisedFromTheTextAloneWithoutTheErrnoNumber() {
        String msg = MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN,
                "Cannot run program: Bad CPU type in executable");
        assertNotNull(msg);
        assertTrue(msg.contains("softwareupdate --install-rosetta"));
    }

    @Test
    public void execFormatErrorSaysRecomputeIsUnsupportedButLoadingStillWorks() {
        String msg = MustangLaunchDiagnostics.describeStartFailure(LINUX, "amd64", BIN,
                "Cannot run program \"" + BIN + "\": error=8, Exec format error");
        assertNotNull("error=8 must be recognised", msg);
        assertTrue("must reassure that saved alignments still load",
                msg.toLowerCase().contains("saved alignment"));
    }

    @Test
    public void errno86IsNotMistakenForErrno8() {
        // "error=86," contains "error=8" as a prefix; the two must not collide.
        String msg = MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN,
                "Cannot run program \"" + BIN + "\": error=86, Bad CPU type in executable");
        assertTrue("must be the architecture message, not the platform message",
                msg.contains("softwareupdate --install-rosetta"));
    }

    @Test
    public void permissionDeniedNamesTheBinary() {
        String msg = MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN,
                "Cannot run program \"" + BIN + "\": error=13, Permission denied");
        assertNotNull(msg);
        assertTrue("must name the binary the user has to fix", msg.contains(BIN));
    }

    @Test
    public void unrecognisedStartFailureFallsBackToTheGenericMessage() {
        assertNull("an unknown cause must not be described speculatively",
                MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN,
                        "Cannot run program: something entirely unexpected"));
    }

    @Test
    public void nullExceptionMessageIsHandled() {
        assertNull(MustangLaunchDiagnostics.describeStartFailure(MAC, "aarch64", BIN, null));
    }

    // --- exit failures --------------------------------------------------------

    @Test
    public void silentExit137OnMacIsReportedAsAGatekeeperKill() {
        String msg = MustangLaunchDiagnostics.describeExitFailure(MAC, 137, true);
        assertNotNull("exit 137 with no output is the measured Gatekeeper signature", msg);
        assertTrue("must give the clearing command", msg.contains("xattr -dr com.apple.quarantine"));
        assertTrue("must connect the silent failure to the GUI panel the user sees",
                msg.toLowerCase().contains("could not verify"));
    }

    @Test
    public void theQuarantineAdviceNamesTheBundleAsItIsCalled() {
        String msg = MustangLaunchDiagnostics.describeExitFailure(MAC, 137, true);
        assertTrue("the bundle is nmanalyst.app, which matters on a case-sensitive disk: " + msg,
                msg.contains("/path/to/nmanalyst.app"));
        assertTrue("no other spelling of the bundle: " + msg, !msg.contains("NMAnalyst.app"));
    }

    @Test
    public void exit137ThatProducedOutputIsNotAGatekeeperKill() {
        // Gatekeeper produces NO output at all; anything that spoke is a different failure.
        assertNull(MustangLaunchDiagnostics.describeExitFailure(MAC, 137, false));
    }

    @Test
    public void exit137OnNonMacIsNotAGatekeeperKill() {
        assertNull(MustangLaunchDiagnostics.describeExitFailure(WINDOWS, 137, true));
        assertNull(MustangLaunchDiagnostics.describeExitFailure(LINUX, 137, true));
    }

    @Test
    public void ordinaryNonZeroExitIsNotDescribed() {
        assertNull("a real Mustang error must fall through to its own stderr",
                MustangLaunchDiagnostics.describeExitFailure(MAC, 1, true));
    }

    @Test
    public void nullOsNameIsHandled() {
        assertNull(MustangLaunchDiagnostics.describeExitFailure(null, 137, true));
    }
}
