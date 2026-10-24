package cz.caver.nma;

/**
 * Turns a Mustang launch or exit failure into an actionable explanation.
 * <p>
 * Without this, every one of the failures below surfaces to the user as the same sentence
 * ("Failed to start Mustang process."), which says nothing about the cause and nothing about the
 * remedy — a real problem when the application is handed to reviewers who cannot be debugged over
 * the shoulder.
 * <p>
 * Every signature recognised here was MEASURED rather than taken from documentation:
 * <ul>
 *   <li>the Gatekeeper kill is exit 137 with <em>no</em> stdout and <em>no</em> stderr, with macOS
 *       posting a separate GUI panel per attempt, so from the caller's side it looks like a silent
 *       no-op;</li>
 *   <li>the quarantine flag propagates from a downloaded ZIP into the bundled binary itself, so a
 *       downloaded install carries a Mustang that fails this way even though the application
 *       launched normally;</li>
 *   <li>the exec-format failure was observed by running the Windows PE binary on macOS.</li>
 * </ul>
 * <p>
 * Pure and dependency-free (no platform, Swing or NetBeans types) so it is unit-testable without a
 * running application. {@link MustangWrapper} owns all logging and dialog presentation; this class
 * returns plain text with {@code \n} line breaks and never returns a speculative message —
 * {@code null} means "no specific cause identified", and the caller falls back to its generic text.
 *
 * @see MustangWrapper#runAlignmentReloaded()
 */
public final class MustangLaunchDiagnostics {

    /**
     * Exit status the JVM reports for a child terminated by SIGKILL (128 + 9). On macOS this is
     * what a Gatekeeper kill looks like.
     */
    public static final int SIGKILL_EXIT = 137;

    private MustangLaunchDiagnostics() {
    }

    /**
     * Describes why {@code ProcessBuilder.start()} threw, if the cause is one we recognise.
     *
     * @param osName    lower-cased {@code os.name}
     * @param osArch    {@code os.arch} of the running JVM — the architecture that matters, since
     *                  the child inherits the parent's translation state
     * @param binaryPath the resolved Mustang path, so the message can name the offending file
     * @param ioMessage the {@link java.io.IOException} message; may be {@code null}
     * @return actionable plain text, or {@code null} if the cause is not recognised
     */
    public static String describeStartFailure(String osName, String osArch, String binaryPath,
            String ioMessage) {
        if (ioMessage == null) {
            return null;
        }
        String lower = ioMessage.toLowerCase();

        // Architecture mismatch. Checked FIRST because "error=86," starts with "error=8".
        if (lower.contains("bad cpu type") || lower.contains("error=86")) {
            return "The bundled Mustang binary does not match this machine's processor architecture"
                    + " (this Java runtime is " + osArch + ").\n"
                    + "\n"
                    + "Install Apple's translation layer, then retry the alignment:\n"
                    + "    softwareupdate --install-rosetta --agree-to-license\n"
                    + "\n"
                    + "Binary: " + binaryPath;
        }

        // The file is not an executable of this system. MustangWrapper.mustangAnchor() returns null
        // for every platform without a binary (any Linux that is not x86_64 among them), so this is
        // reached only when the resolved file itself is of the wrong kind.
        if (lower.contains("exec format error") || lower.contains("error=8,")) {
            return "The bundled Mustang binary was not built for this operating system (" + osName
                    + "), so a NEW comparative alignment cannot be computed here.\n"
                    + "\n"
                    + "Loading a previously saved alignment is unaffected and still works.\n"
                    + "\n"
                    + "Binary: " + binaryPath;
        }

        // Executable bit missing and MustangWrapper's setExecutable() could not restore it.
        if (lower.contains("permission denied") || lower.contains("error=13")) {
            return "The bundled Mustang binary is not executable, and the permission could not be"
                    + " restored automatically.\n"
                    + "\n"
                    + "Make it executable, then retry the alignment:\n"
                    + "    chmod +x " + binaryPath;
        }

        return null;
    }

    /**
     * Describes a non-zero exit that produced no diagnostic output of its own.
     *
     * @param osName    lower-cased {@code os.name}
     * @param exitCode  the child's exit status
     * @param noOutput  {@code true} when the child wrote nothing to stdout or stderr. Gatekeeper
     *                  kills are entirely silent, so output means some other failure and this
     *                  method must not claim otherwise.
     * @return actionable plain text, or {@code null} if the cause is not recognised
     */
    public static String describeExitFailure(String osName, int exitCode, boolean noOutput) {
        if (exitCode == SIGKILL_EXIT && noOutput && isMac(osName)) {
            return "Mustang was killed immediately by macOS Gatekeeper. It produces no error output"
                    + " of its own in this case; macOS instead shows a separate panel reading"
                    + " \"Apple could not verify 'mustang-3.2.4' is free of malware\".\n"
                    + "\n"
                    + "This happens when the application was DOWNLOADED rather than built locally:"
                    + " the quarantine flag propagates from the archive into the bundled binary.\n"
                    + "\n"
                    + "Clear it on the whole application, then retry the alignment:\n"
                    + "    xattr -dr com.apple.quarantine /path/to/nmanalyst.app";
        }
        return null;
    }

    private static boolean isMac(String osName) {
        return osName != null && osName.toLowerCase().contains("mac");
    }
}
