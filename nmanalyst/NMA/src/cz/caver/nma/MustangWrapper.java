/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openide.NotifyDescriptor;
import org.openide.modules.InstalledFileLocator;
import org.openide.util.Lookup;

/**
 *
 * @author pierrebedoucha
 */
public class MustangWrapper {

    private String[] absolutPathPdbs;

    private File outputFile; // path to output file for alignment results

    private List<String> error = new ArrayList<>(); // error stream from stderr

    private static final Log LOG_NMA = new Log(MustangWrapper.class);

    /**
     * Filename of the bundled Mustang binary (same name on every OS). Update this alongside the shipped
     * binaries in {@code NMA/release/lib/mustang/} when upgrading Mustang.
     */
    private static final String MUSTANG_BINARY = "mustang-3.2.4";

    /** A test's stand-in for the Mustang executable, run in its place; null in the application. */
    static volatile String executableForTest;

    /** Set once the alignment is no longer wanted (B2m): no process starts after it, and the running one is ended. */
    private boolean stopped;
    private String stopReason;
    private Process process;

    /**
     * Stops the run (B2m): a process not yet started never starts; a running one is ended (destroy, then destroyForcibly
     * if it has not ended within two seconds, on a thread of its own so that the caller does not wait).
     */
    public void stopProcess(String reason) {
        Process running;
        synchronized (this) {
            if (stopped) {
                return;
            }
            stopped = true;
            stopReason = reason;
            running = process;
        }
        if (running != null && running.isAlive()) {
            running.destroy();
            Thread forcibly = new Thread(() -> {
                try {
                    if (!running.waitFor(2, TimeUnit.SECONDS)) {
                        running.destroyForcibly();
                    }
                } catch (InterruptedException interrupted) {
                    running.destroyForcibly();
                }
            }, "Mustang stop");
            forcibly.setDaemon(true);
            forcibly.start();
        }
    }

    /** A stopped run ends here, with no dialog: its caller logs its stop line (B2m). */
    private synchronized void stopIfStopped() {
        if (stopped) {
            throw new CancellationException(stopReason != null ? stopReason : "the alignment was stopped");
        }
    }

    private Map<Structure, List<String>> alignmentData; // Map of Structure to alignment data

    private final NMAController nmaController;

    List<Structure> structures;

    public MustangWrapper(String[] inputAbsolutPathPdbs, List<Structure> structures, File outputFile) {
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        this.absolutPathPdbs = inputAbsolutPathPdbs;
        this.outputFile = outputFile;
        this.structures = structures;
    }

    public List<Structure> getStructures() {
        return structures;
    }

    /**
     * Cluster-relative anchor of the Mustang binary for the given platform, or {@code null} when
     * no binary is bundled for it.
     * <p>
     * {@code null} is the "unsupported platform" contract, and it is consulted BEFORE either
     * resolution branch in {@link #constructMustangPath(String)} — the dev fallback selects any
     * file whose name contains {@code mustang}, so a platform gate applied only to the
     * {@code InstalledFileLocator} branch would leak the macOS binary to a Linux developer.
     * <p>
     * Linux has its own {@code linux/} sub-directory, as Windows has {@code windows/}: the top-level
     * file is the macOS Mach-O, which a Linux run must never be handed. The Linux binary is an
     * x86_64 ELF built from the same sources (RELEASING section 4.2), so it is offered to a 64-bit
     * Intel JVM only; every other Linux architecture gets {@code null}.
     *
     * @param osName {@code os.name}, in any case; {@code null} is tolerated
     * @param osArch {@code os.arch}, in any case; {@code null} is tolerated. Consulted on Linux only
     * @return the anchor path, or {@code null} if this platform ships no Mustang
     */
    static String mustangAnchor(String osName, String osArch) {
        if (osName == null) {
            return null;
        }
        String os = osName.toLowerCase();
        // The Windows test below is startsWith("windows"), which is exact: "darwin" contains
        // the substring "win" but does not start with "windows". Testing mac first is now
        // belt-and-braces rather than load-bearing, and is kept because a wrong branch here
        // would also suppress the +x restore below.
        if (os.contains("mac") || os.contains("darwin")) {
            return "lib/mustang/" + MUSTANG_BINARY;
        }
        if (os.startsWith("windows")) {
            return "lib/mustang/windows/" + MUSTANG_BINARY;
        }
        if (os.startsWith("linux")) {
            // The one Linux binary is an x86_64 ELF. Handed to any other architecture (aarch64, 32-bit
            // x86, ...) it fails only at exec time, so those hosts get null here and the "No Mustang
            // binary is bundled" report, which is the true one for a host with no binary.
            return isX86_64(osArch) ? "lib/mustang/linux/" + MUSTANG_BINARY : null;
        }
        return null; // any other platform: no binary is shipped.
    }

    /**
     * Whether {@code os.arch} names the 64-bit Intel architecture. A JVM spells it {@code amd64}
     * (OpenJDK on Linux) or {@code x86_64}; {@code java.nio.Bits} and JNA's {@code Platform} accept
     * both, and so does this.
     *
     * @param osArch {@code os.arch}, in any case; {@code null} is tolerated
     */
    static boolean isX86_64(String osArch) {
        if (osArch == null) {
            return false;
        }
        String arch = osArch.trim().toLowerCase();
        return arch.equals("amd64") || arch.equals("x86_64");
    }

    /**
     * Whether the {@code +x} bit has to be restored before the binary can be executed.
     * <p>
     * Split out from the filesystem call so the DECISION is unit-testable on any platform: a test
     * that actually chmod-ed a file could only be meaningful on the OS it ran on.
     *
     * @param isWindows   whether the host is Windows, where the bit does not apply
     * @param canExecute  {@link java.io.File#canExecute()} for the resolved binary
     * @return {@code true} when {@code setExecutable(true)} must be attempted
     */
    static boolean needsExecutableBitRestore(boolean isWindows, boolean canExecute) {
        return !isWindows && !canExecute;
    }

    /**
     * Resolves the absolute path to the Mustang executable for the given OS.
     * <p>
     * Prefers the copy bundled in the application cluster ({@code NMA/release/lib/mustang} -&gt; cluster)
     * via {@link InstalledFileLocator}, which is working-directory independent and therefore resolves in
     * the frozen/distributed build; falls back to the historical suite-root location
     * ({@code cz.caver.nma/lib/mustang}) for source/dev runs. This mirrors
     * {@link cz.caver.nma.model.NMAs#resolveResiduesDir()}.
     * <p>
     * On Windows the binary, a static program, lives in the {@code windows/} sub-directory beside its
     * licence texts; on macOS it lives at the top level and on Linux in the {@code linux/}
     * sub-directory. Because files shipped through
     * {@code release/} + zip can lose their executable bit, the +x bit is restored on non-Windows
     * platforms before the path is returned. On macOS the path returned is that of the copy in the
     * data folder ({@link MustangDataFolderCopy}), unless no copy can be made.
     *
     * @param osName lower-cased {@code os.name}
     * @return absolute path to the Mustang executable, or {@code null} if it cannot be located
     */
    private String constructMustangPath(String osName) {
        // Platform gate FIRST, ahead of BOTH resolution branches. The dev fallback below picks any
        // file whose name contains "mustang", so without this gate a Linux developer is handed the
        // macOS Mach-O and only fails at exec time — by which point constructCommand() has already
        // rewritten the user's PDB files in place. Failing here leaves the inputs untouched.
        String osArch = System.getProperty("os.arch");
        String anchor = mustangAnchor(osName, osArch);
        if (anchor == null) {
            LOG_NMA.error("No Mustang binary is bundled for this platform (os.name=" + osName
                    + ", os.arch=" + osArch + "); a NEW comparative alignment cannot be computed here."
                    + " Loading a saved alignment is unaffected.");
            return null;
        }
        // Derived from the anchor, not re-tested against os.name, so the layout choice and the
        // +x decision can never disagree (a second osName.contains("win") would call darwin
        // Windows and silently skip the executable-bit restore).
        boolean isWindows = anchor.contains("/windows/");

        // 1) Frozen/distributed build: locate the bundled binary in the app cluster (working-dir independent).
        File located = InstalledFileLocator.getDefault().locate(anchor, "cz.caver.nma", false);

        File mustangBinary;
        if (located != null && located.isFile()) {
            // locate() resolved the exact bundled executable — use it directly.
            mustangBinary = located;
        } else {
            // 2) Source/dev fallback: working-directory-relative suite-root path, then pick the binary.
            //    NOTE: this resolves against the JVM's WORKING DIRECTORY, so the result depends on
            //    where the app was launched from. That is the usual cause of a dev-only resolution
            //    failure, and it is worth checking first when this branch misbehaves.
            File currentDirectory = new File("");
            String myPath = currentDirectory.getAbsolutePath();
            List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
            if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
                myPathList.remove(myPathList.size() - 1);
            }
            myPathList.add("cz.caver.nma");
            myPath = String.join(File.separator, myPathList);
            File base = new File(myPath + File.separator + "lib" + File.separator + "mustang");
            // The anchor's own directory under lib/mustang: the top level for macOS, windows/ or linux/.
            File mustangDir = new File(base, anchor.substring("lib/mustang/".length())).getParentFile();

            // Pick the executable in the resolved directory (the file whose name contains "mustang").
            // On macOS this directory also holds the windows/ and linux/ sub-dirs, which the isFile() test skips.
            File found = null;
            File[] directoryListing = mustangDir.listFiles();
            if (directoryListing != null) {
                for (File child : directoryListing) {
                    if (child.isFile() && child.getName().contains("mustang")) {
                        found = child;
                        break;
                    }
                }
            }
            if (found == null) {
                LOG_NMA.error("Mustang executable not found in " + mustangDir.getAbsolutePath());
                return null;
            }
            mustangBinary = found;
        }

        // macOS runs a copy in the data folder (MustangDataFolderCopy): the bundled binary of a downloaded application
        // carries the quarantine, and Gatekeeper can hold or kill it. The installed binary runs only when no copy can
        // be made.
        if (MustangDataFolderCopy.usesCopy(anchor)) {
            MustangDataFolderCopy.Result copy = MustangDataFolderCopy.prepare(mustangBinary, mustangDataFolder());
            if (copy.getOutcome() != MustangDataFolderCopy.Outcome.FALLBACK) {
                LOG_NMA.info("Mustang runs from the copy in the data folder ("
                        + (copy.getOutcome() == MustangDataFolderCopy.Outcome.REUSED ? "reused" : "made now") + "): "
                        + copy.getBinary().getAbsolutePath());
                return copy.getBinary().getPath();
            }
            LOG_NMA.warn("Mustang runs from the installation, " + mustangBinary.getAbsolutePath()
                    + ": no copy could be made in the data folder (" + copy.getReason() + ")");
        }

        // Restore the executable bit on macOS/Linux when it is missing; no-op on Windows. The macOS bundle ships
        // the binary executable (build.xml, build-mac), so this writes nothing there; it stays for copies that
        // arrive without the bit (a source run, an unpacking that drops the mode). Under App Translocation the
        // write fails.
        if (needsExecutableBitRestore(isWindows, mustangBinary.canExecute())) {
            boolean madeExecutable = mustangBinary.setExecutable(true);
            if (!madeExecutable || !mustangBinary.canExecute()) {
                LOG_NMA.error("Mustang binary is not executable and the +x bit could not be set: "
                        + mustangBinary.getAbsolutePath());
            }
        }

        return mustangBinary.getPath();
    }

    /** The application's data folder (CAVER home), which holds the macOS copy of Mustang; {@code null} if unset. */
    private static File mustangDataFolder() {
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        Object home = cfg == null ? null : cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        return home == null ? null : new File(home.toString());
    }

    /**
     * Copies the caller's input PDBs into a per-run staging area and returns the staged paths in
     * the caller's order. The caller normalises the COPIES; this method only copies, so that the
     * guarantee below is testable without a running platform.
     * <p>
     * Before this existed, {@link #addToPdbFileEndIfNeeded(String)} and
     * {@link #fixPdbFileSpacing(String)} rewrote the user's own structure files IN PLACE on every
     * recompute — appending {@code END}, reformatting columns, and (because
     * {@code Files.write(..., TRUNCATE_EXISTING)} emits {@code System.lineSeparator()}) rewriting
     * every line ending to the platform default even when nothing else changed. For a tool whose
     * outputs may be deposited or cited, an input file that is not the same file after you clicked
     * recompute is a provenance defect, and it applied on every platform.
     * <p>
     * Two constraints shape the layout, both measured rather than assumed:
     * <ul>
     *   <li><b>Per-input sub-directories.</b> Two structures loaded from different directories can
     *       share a basename, and a flat staging area would let the second silently overwrite the
     *       first — turning an alignment of A and B into an alignment of B with itself.</li>
     *   <li><b>Basenames preserved exactly.</b> Mustang writes only the BASENAME into
     *       {@code .afasta} and {@code .rms_rot} (verified on macOS), and
     *       {@link #readAlignmentFromFile(String)} matches structures back by it. Preserving the
     *       basename is what makes the rewriting of any produced artifact unnecessary.</li>
     * </ul>
     * Order is preserved by indexing the caller's array directly: {@code -i} is variadic and
     * position 1 is the alignment's REFERENCE structure, so a staging step that rebuilt the list
     * from a directory listing or a map iteration could silently change which structure that is.
     *
     * @param stagingRoot the per-session directory the outputs already live in
     * @param originals   absolute paths of the user's structures, in caller order
     * @return absolute paths of the staged copies, in the same order
     * @throws IOException if the staging area cannot be created or a copy fails; the caller must
     *                     abandon the run, and the user's files are still untouched
     */
    static List<String> stageInputs(File stagingRoot, String[] originals) throws IOException {
        if (stagingRoot == null) {
            throw new IOException("no staging directory available for Mustang inputs");
        }
        List<String> staged = new ArrayList<>(originals.length);
        for (int i = 0; i < originals.length; i++) {
            File original = new File(originals[i]);
            File dir = new File(new File(stagingRoot, "inputs"), Integer.toString(i));
            if (!dir.isDirectory() && !dir.mkdirs()) {
                throw new IOException("cannot create Mustang staging directory: " + dir.getAbsolutePath());
            }
            // getName() is correct here because these paths come from Structure.getSources() on
            // the running platform, so their separators are always platform-native.
            File copy = new File(dir, original.getName());
            Files.copy(original.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
            staged.add(copy.getAbsolutePath());
        }
        if (staged.size() != originals.length) {
            throw new IOException("staged " + staged.size() + " inputs but was given " + originals.length);
        }
        return staged;
    }

    private List<String> constructCommand(String mustangExecutablePath) throws IOException {
        List<String> command = new ArrayList<>();

        command.add(mustangExecutablePath);
        command.add("-i");
        // Mustang is fed STAGED COPIES; the user's own files are never touched. Normalisation is
        // applied HERE rather than inside stageInputs() so that the staging seam stays free of
        // logging: these two methods call LOG_NMA, which needs a running platform, and that would
        // make the staging guarantees untestable outside the IDE.
        for (String stagedInput : stageInputs(outputFile.getParentFile(), absolutPathPdbs)) {
            addToPdbFileEndIfNeeded(stagedInput);
            fixPdbFileSpacing(stagedInput);
            command.add(stagedInput);
        }
        // RMSD
        command.add("-r");
        command.add("ON");
        // Format
        command.add("-F");
        command.add("fasta");
        // Output
        command.add("-o");
        command.add(outputFile.getAbsolutePath());

        return command;
    }

    private List<String> readProcessStreams(Process process) throws IOException {
        List<String> output = new ArrayList<>();
        BufferedReader stdout = new BufferedReader(new InputStreamReader(process.getInputStream()));
        BufferedReader stderr = new BufferedReader(new InputStreamReader(process.getErrorStream()));
        String line;
        while ((line = stdout.readLine()) != null) {
            output.add(line);
        }
        while ((line = stderr.readLine()) != null) {
            error.add(line);
            LOG_NMA.error("Mustang STDERR: " + line);
        }
        return output;
    }

    /**
     * Wraps a headline plus an optional {@link MustangLaunchDiagnostics} detail (plain text,
     * {@code \n}-separated) into the HTML these dialogs expect. A {@code null} detail yields the
     * headline alone, so an unrecognised cause is never described speculatively.
     */
    private static String htmlMessage(String headline, String detail) {
        StringBuilder sb = new StringBuilder("<html><body>");
        sb.append(headline);
        if (detail != null) {
            sb.append("<br><br>").append(detail.replace("\n", "<br>"));
        }
        return sb.append("</body></html>").toString();
    }

    public Map<Structure, List<String>> runAlignmentReloaded() throws IOException {
        List<String> output = new ArrayList<>();

        String osName = System.getProperty("os.name").toLowerCase();

        // Create Mustang path
        String mustangExecutablePath = executableForTest != null ? executableForTest : constructMustangPath(osName);
        if (mustangExecutablePath == null) {
            LOG_NMA.error("Mustang executable could not be located; cannot compute alignment.");
            Dialogs.showMessageDialog("<html><body>The Mustang executable could not be located.</body></html>",
                    "NMA Mustang Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Find Mustang executable
        // Construct the Mustang command-line. This stages copies of the inputs; if staging fails
        // the run is abandoned, and the user's own structure files are still untouched.
        List<String> command;
        try {
            command = constructCommand(mustangExecutablePath);
        } catch (IOException e) {
            LOG_NMA.error("Failed to stage Mustang input copies", e);
            Dialogs.showMessageDialog(htmlMessage("Could not prepare the Mustang input files.",
                    "The alignment was not started, and your structure files were not modified.\n\n"
                    + e.getMessage()),
                    "NMA Mustang Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Create a ProcessBuilder object to run Mustang as a subprocess
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        Process process;
        try {
            // started only while the run is wanted, and kept so that a stop ends it (B2m)
            synchronized (this) {
                stopIfStopped();
                process = processBuilder.start();
                this.process = process;
            }
        } catch (IOException e) {
            // os.arch is the JVM's, which is what decides whether the child can run at all.
            String osArch = System.getProperty("os.arch");
            String detail = MustangLaunchDiagnostics.describeStartFailure(
                    osName, osArch, mustangExecutablePath, e.getMessage());
            LOG_NMA.error("Failed to start Mustang process (os.name=" + osName
                    + ", os.arch=" + osArch + ", binary=" + mustangExecutablePath + ")"
                    + (detail == null ? "" : " -- " + detail), e);
            Dialogs.showMessageDialog(htmlMessage("Failed to start Mustang process.", detail),
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Read Mustang output and error streams
        try {
            output = readProcessStreams(process);
        } catch (IOException e) {
            stopIfStopped();
            LOG_NMA.error("Failed to read Mustang output", e);
            Dialogs.showMessageDialog("<html><body>Failed to read Mustang output.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Wait for the subprocess to complete and check exit status
        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException e) {
            stopIfStopped();
            LOG_NMA.error("Mustang process was interrupted", e);
            Dialogs.showMessageDialog("<html><body>Mustang process was interrupted.</body></html>",
                    "NMA Mustang Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // a process ended by a stop is no failure: no dialog (B2m)
        stopIfStopped();
        if (exitCode != 0) {
            LOG_NMA.error("Mustang alignment failed with exit code " + exitCode);
            if (!error.isEmpty()) {
                StringBuilder messageBuilder = new StringBuilder("<html><body>");
                messageBuilder.append("Mustang alignment failed.<br><br>");

                // Iterate over each error message and append it to the messageBuilder
                for (String errorMessage : error) {
                    // Directly append the errorMessage including the empty ones for visual spacing
                    messageBuilder.append(errorMessage).append("<br>");
                }

                messageBuilder.append("</body></html>");

                Dialogs.showMessageDialog(messageBuilder.toString(),
                        "NMA Mustang Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } else {
                // Nothing on stderr AND nothing on stdout: on macOS that is the measured
                // Gatekeeper-kill signature (exit 137), which is otherwise indistinguishable
                // from a generic failure because the kill is entirely silent.
                String detail = MustangLaunchDiagnostics.describeExitFailure(
                        osName, exitCode, output.isEmpty());
                if (detail != null) {
                    LOG_NMA.error(detail);
                }
                Dialogs.showMessageDialog(
                        htmlMessage("Mustang alignment failed (exit code " + exitCode + ").", detail),
                        "NMA Mustang Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            }
            return null;
        } else {
            LOG_NMA.info("Mustang alignment completed successfully.");
            Dialogs.showMessageDialog("<html><body>Mustang alignment completed: " + mustangNumbers(outputFile.getAbsolutePath()) + ".</body></html>",
                    "NMA Mustang Computation",
                    NotifyDescriptor.INFORMATION_MESSAGE);
        }

        // Post-process the alignment file to add UUIDs
        String alignmentFilePath = outputFile.getAbsolutePath() + ".afasta";

        // Read the alignment results from the modified output file
        Map<Structure, List<String>> alignment = readAlignmentFromFile(alignmentFilePath);

        return alignment;
    }

    /** Mustang's own numbers: the .afasta's columns where the first two structures both have a residue, and the .rms_rot's RMSD of the two. */
    static String mustangNumbers(String base) {
        try {
            String[] fa = new String(Files.readAllBytes(Paths.get(base + ".afasta"))).split(">[^\\n]*\\n");
            String a = fa[1].replaceAll("\\s", ""), b = fa[2].replaceAll("\\s", "");
            int pairs = 0;
            for (int c = 0; c < Math.min(a.length(), b.length()); c++) pairs += a.charAt(c) != '-' && b.charAt(c) != '-' ? 1 : 0;
            Matcher m = Pattern.compile("\\n\\s*1\\|\\s+---\\s+(\\S+)").matcher(new String(Files.readAllBytes(Paths.get(base + ".rms_rot"))));
            return pairs + " residue pairs, RMSD " + (m.find() ? m.group(1) : "?") + " A" + (fa.length > 3 ? " between the first two structures" : "");
        } catch (IOException | RuntimeException e) {
            return "its numbers could not be read";
        }
    }

    public static void fixPdbFileSpacing(String inputFilePath) {
        Path path = Paths.get(inputFilePath);
        List<String> outputLines = new ArrayList<>();
        Pattern pattern = Pattern.compile("^ATOM\\s+(\\d+)\\s+(\\w+)"); // Regular expression to match ATOM lines

        try {
            List<String> lines = Files.readAllLines(path);

            String atomFormat = "";
            for (String line : lines) {
                if (line.startsWith("ATOM")) {
                    atomFormat = line.substring(67, 77);

                    Matcher matcher = pattern.matcher(line);

                    if (matcher.find()) {
                        // A name of one to three characters of a one-letter element written from column 13 ("CA  ") moves
                        // one place right inside its own field (" CA "), where the format puts it; no other character moves.
                        // Two-letter elements (FE, calcium's CA), four-character names and lines without an element stay.
                        if (line.length() >= 78 && line.substring(76, 78).trim().length() == 1 && line.charAt(12) != ' '
                                && line.charAt(15) == ' ') {
                            line = line.substring(0, 12) + " " + line.substring(12, 15) + line.substring(16);
                        }
                    }

                    outputLines.add(line);
                } else if (line.startsWith("HETATM")) {
                    String hetatmFormat = line.substring(67, 77);
                    if (!hetatmFormat.equals(atomFormat)) {
                        String prefix = line.substring(0, 54);
                        String occupancy = line.substring(54, 60)/*.trim()*/;
                        String tempFactor = line.substring(60, 66)/*.trim()*/;
                        String extraChain = line.substring(72, 73)/*.trim()*/;
                        String elementSymbol = line.substring(76, 78)/*.trim()*/;
                        String chargeOnAtom = line.substring(78, 80)/*.trim()*/;
                        line = String.format("%s%s%s      %s    %s%s", prefix, occupancy, tempFactor, extraChain, elementSymbol, chargeOnAtom);
                    }
                    outputLines.add(line);
                } else {
                    outputLines.add(line);
                }
            }

            Files.write(path, outputLines, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void addToPdbFileEndIfNeeded(String filePath) {
        Path path = Paths.get(filePath);
        try {
            List<String> lines = Files.readAllLines(path);
            if (lines.isEmpty()) {
                LOG_NMA.info("The file is empty.");
                return;
            }

            String lastLine = lines.get(lines.size() - 1).trim();
            if (!lastLine.equalsIgnoreCase("END")) {
                try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw")) {
                    long fileLength = raf.length();
                    raf.seek(fileLength);

                    // Check if the last character is a newline character
                    if (fileLength > 0) {
                        raf.seek(fileLength - 1);
                        int lastChar = raf.read();
                        if (lastChar != '\n' && lastChar != '\r') {
                            raf.writeBytes(System.lineSeparator());
                        }
                    }

                    raf.writeBytes("END");
                } catch (IOException e) {
                    LOG_NMA.error("Error writing to the file: " + e.getMessage());
                }
                LOG_NMA.info("Added 'END' to the file.");
            } else {
                LOG_NMA.info(String.format("The file %s already ends with 'END'.", filePath));
            }
        } catch (IOException e) {
            LOG_NMA.error("Error reading the file: " + e.getMessage());
        }
    }

    // In MustangWrapper.java - Enhanced version that preserves order
    /**
     * Reads the alignment data from a file and maps it to the corresponding
     * structures. CRITICAL: This method now returns alignment data in the EXACT
     * order from the file, which is essential for correct transformation
     * application.
     *
     * @param filepath Path to the alignment file (.afasta format)
     * @return Map of structures to their alignment data
     * @throws IOException If there's an error reading the file
     */
    public Map<Structure, List<String>> readAlignmentFromFile(String filepath) throws IOException {
        Map<Structure, List<String>> alignmentMap = new LinkedHashMap<>(); // Use LinkedHashMap to preserve order

        // When loading from workspace, we need to match structures based on the order in the file
        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        LOG_NMA.info("Reading alignment file: " + filepath + " (from workspace: " + isFromWorkspace + ")");
        LOG_NMA.info("Available structures for matching: " + getStructures().size());

        // Build comprehensive mapping for structure matching
        Map<String, Structure> pathToStructureMap = createStructurePathMap();

        // Also track the order of structures as they appear in the file
        List<Structure> orderedStructures = new ArrayList<>();
        List<String> pathsInOrder = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
            String line;
            Structure currentStructure = null;
            List<String> currentAlignment = new ArrayList<>();

            while ((line = reader.readLine()) != null) {
                if (line.startsWith(">")) {
                    // Save previous alignment if exists
                    if (currentStructure != null && !currentAlignment.isEmpty()) {
                        alignmentMap.put(currentStructure, new ArrayList<>(currentAlignment));
                    }

                    // Reset for new structure
                    currentAlignment = new ArrayList<>();

                    // Extract path and find matching structure
                    String structurePath = line.substring(1).trim();
                    pathsInOrder.add(structurePath);
                    LOG_NMA.info("Processing alignment entry " + pathsInOrder.size() + ": " + structurePath);

                    // Find matching structure
                    currentStructure = findStructureByPath(structurePath, pathToStructureMap);
                    if (currentStructure == null) {
                        currentStructure = findStructureByFlexibleMatching(structurePath);
                    }

                    if (currentStructure != null) {
                        orderedStructures.add(currentStructure);
                        LOG_NMA.info("  -> Matched to structure: " + currentStructure.getName());

                        // Verify this is the expected structure if loading from workspace
                        if (isFromWorkspace && pathsInOrder.size() == 1) {
                            LOG_NMA.info("  -> This is the REFERENCE structure (first in alignment)");
                        }
                    } else {
                        LOG_NMA.warn("  -> No match found for: " + structurePath);
                        // Still track the position for order preservation
                        orderedStructures.add(null);
                    }

                } else if (!line.trim().isEmpty() && currentStructure != null) {
                    // Alignment sequence data
                    currentAlignment.add(line.trim());
                }
            }

            // Add the last alignment
            if (currentStructure != null && !currentAlignment.isEmpty()) {
                alignmentMap.put(currentStructure, currentAlignment);
            }
        }

        // Log summary of alignment order
        LOG_NMA.info("=== Alignment Order Summary ===");
        LOG_NMA.info("Total entries in file: " + pathsInOrder.size());
        LOG_NMA.info("Successfully matched: " + alignmentMap.size());
        for (int i = 0; i < orderedStructures.size(); i++) {
            Structure s = orderedStructures.get(i);
            String path = pathsInOrder.get(i);
            if (s != null) {
                LOG_NMA.info("  Position " + (i + 1) + ": " + s.getName()
                        + (i == 0 ? " [REFERENCE]" : "") + " <- " + path);
            } else {
                LOG_NMA.info("  Position " + (i + 1) + ": <not found> <- " + path);
            }
        }
        LOG_NMA.info("==============================");

        return alignmentMap;
    }

    /**
     * Enhanced structure path mapping that handles more variations. This is
     * critical for matching structures when paths differ between save and load.
     */
    /**
     * Enhanced structure path mapping that handles cross-platform scenarios.
     * Creates multiple key variations to ensure structures can be found
     * regardless of the operating system that saved the alignment.
     */
    private Map<String, Structure> createStructurePathMap() {
        Map<String, Structure> pathMap = new HashMap<>();

        for (Structure structure : getStructures()) {
            if (structure == null) {
                continue;
            }

            String structName = structure.getName();

            // Add structure name variations
            pathMap.put(structName, structure);
            pathMap.put(structName.toLowerCase(), structure);
            pathMap.put(structName.toUpperCase(), structure);

            // Add normalized structure name
            pathMap.put(normalizeForMatching(structName), structure);

            if (!structure.getSources().isEmpty()) {
                File sourceFile = structure.getSources().get(0);
                String fullPath = sourceFile.getAbsolutePath();
                String filename = sourceFile.getName();
                String filenameNoExt = filename.replaceFirst("[.][^.]+$", "");

                // Add current platform full path
                pathMap.put(fullPath, structure);

                // Add normalized path (forward slashes)
                pathMap.put(fullPath.replace('\\', '/'), structure);

                // Add filename variations
                pathMap.put(filename, structure);
                pathMap.put(filename.toLowerCase(), structure);
                pathMap.put(filename.toUpperCase(), structure);

                // Add filename without extension
                pathMap.put(filenameNoExt, structure);
                pathMap.put(filenameNoExt.toLowerCase(), structure);
                pathMap.put(filenameNoExt.toUpperCase(), structure);

                // Add normalized filename
                pathMap.put(normalizeForMatching(filename), structure);
                pathMap.put(normalizeForMatching(filenameNoExt), structure);

                // Extract and add PDB code variations
                String pdbCode = extractPdbCodeFromFilename(filenameNoExt);
                if (pdbCode != null && !pdbCode.equals(filenameNoExt)) {
                    pathMap.put(pdbCode, structure);
                    pathMap.put(pdbCode.toLowerCase(), structure);
                    pathMap.put(pdbCode.toUpperCase(), structure);
                }

                // Add partial path patterns for cross-platform matching
                // This helps match "C:\...\import\20250615035109\1z8o_A.pdb" with "/Users/.../import/20250615142553/1z8o_A.pdb"
                if (fullPath.contains("import")) {
                    int importIndex = fullPath.lastIndexOf("import");
                    if (importIndex >= 0) {
                        String partialPath = fullPath.substring(importIndex);
                        // Extract just the filename part after import/timestamp/
                        String[] pathParts = partialPath.split("[/\\\\]");
                        if (pathParts.length >= 3) {
                            String importFilename = pathParts[pathParts.length - 1];
                            pathMap.put(importFilename, structure);
                            pathMap.put(importFilename.toLowerCase(), structure);
                        }
                    }
                }
            }
        }

        LOG_NMA.debug("Created path map with " + pathMap.size() + " entries for " + getStructures().size() + " structures");

        // Log some entries for debugging
        int count = 0;
        for (Map.Entry<String, Structure> entry : pathMap.entrySet()) {
            if (count++ < 5) {
                LOG_NMA.debug("  Sample mapping: " + entry.getKey() + " -> " + entry.getValue().getName());
            }
        }

        return pathMap;
    }

    /**
     * Flexible structure matching that tries multiple strategies. This handles
     * cases where paths might not match exactly.
     *
     * @param structurePath The path from the alignment file
     * @return The matched Structure or null if not found
     */
    /**
     * Enhanced flexible structure matching for cross-platform compatibility.
     * This handles cases where paths from different operating systems need to
     * match.
     *
     * @param structurePath The path from the alignment file (may be from
     * different OS)
     * @return The matched Structure or null if not found
     */
    private Structure findStructureByFlexibleMatching(String structurePath) {
        // Extract filename from path (handles both Windows and Unix paths)
        String filename = extractFilenameFromPath(structurePath);
        String filenameNoExt = filename.replaceFirst("[.][^.]+$", "");
        String pdbCode = extractPdbCodeFromFilename(filenameNoExt);

        LOG_NMA.debug("Flexible matching for: " + structurePath);
        LOG_NMA.debug("  Extracted filename: " + filename);
        LOG_NMA.debug("  Filename without extension: " + filenameNoExt);
        LOG_NMA.debug("  PDB code: " + pdbCode);

        // Try each available structure with multiple strategies
        for (Structure s : getStructures()) {
            if (s == null) {
                continue;
            }

            // Strategy 1: Match by structure name (case insensitive)
            if (s.getName().equalsIgnoreCase(pdbCode)
                    || s.getName().equalsIgnoreCase(filenameNoExt)) {
                LOG_NMA.debug("  Matched by structure name: " + s.getName());
                return s;
            }

            // Strategy 2: Match by source file
            if (!s.getSources().isEmpty()) {
                File sourceFile = s.getSources().get(0);
                String sourcePath = sourceFile.getAbsolutePath();
                String sourceFilename = sourceFile.getName();
                String sourceFilenameNoExt = sourceFilename.replaceFirst("[.][^.]+$", "");

                // Check exact filename match (case insensitive)
                if (sourceFilename.equalsIgnoreCase(filename)) {
                    LOG_NMA.debug("  Matched by exact filename: " + sourceFilename);
                    return s;
                }

                // Check filename without extension
                if (sourceFilenameNoExt.equalsIgnoreCase(filenameNoExt)) {
                    LOG_NMA.debug("  Matched by filename without extension: " + sourceFilenameNoExt);
                    return s;
                }

                // Check PDB code match
                String sourcePdbCode = extractPdbCodeFromFilename(sourceFilenameNoExt);
                if (sourcePdbCode != null && sourcePdbCode.equalsIgnoreCase(pdbCode)) {
                    LOG_NMA.debug("  Matched by PDB code: " + sourcePdbCode);
                    return s;
                }

                // Strategy 3: Fuzzy matching - normalize and compare
                String normalizedSearch = normalizeForMatching(filenameNoExt);
                String normalizedSource = normalizeForMatching(sourceFilenameNoExt);

                if (normalizedSearch.equals(normalizedSource)) {
                    LOG_NMA.debug("  Matched by normalized comparison: " + normalizedSource);
                    return s;
                }
            }
        }

        LOG_NMA.debug("  No match found after trying all strategies");
        return null;
    }

    /**
     * Extract filename from path, handling both Windows and Unix separators
     */
    private String extractFilenameFromPath(String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }

        // Handle both types of separators
        int lastSlash = path.lastIndexOf('/');
        int lastBackslash = path.lastIndexOf('\\');
        int lastSeparator = Math.max(lastSlash, lastBackslash);

        if (lastSeparator >= 0 && lastSeparator < path.length() - 1) {
            return path.substring(lastSeparator + 1);
        }

        return path;
    }

    /**
     * Extract PDB code from filename
     */
    private String extractPdbCodeFromFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return filename;
        }

        // Split by underscore or hyphen
        String[] parts = filename.split("[_\\-]");
        if (parts.length > 0) {
            String firstPart = parts[0];
            // Check if it looks like a PDB code (4 characters, starts with digit)
            if (firstPart.length() == 4 && Character.isDigit(firstPart.charAt(0))) {
                return firstPart.toUpperCase();
            }
            return firstPart; // Return first part even if not standard PDB code
        }

        return filename;
    }

    /**
     * Normalize string for fuzzy matching
     */
    private String normalizeForMatching(String str) {
        if (str == null) {
            return "";
        }

        // Convert to lowercase and remove underscores, hyphens, spaces
        return str.toLowerCase()
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "")
                .trim();
    }

    /**
     * Gets the primary file path for a structure.
     *
     * @param structure The structure
     * @return The file path, or null if not available
     */
    private String getStructurePath(Structure structure) {
        if (structure != null && !structure.getSources().isEmpty()) {
            return structure.getSources().get(0).getAbsolutePath();
        }
        return null;
    }

    /**
     * Finds a structure by its path using multiple matching strategies.
     *
     * @param path The path to search for
     * @param structurePathMap Map of paths to structures
     * @return The matching structure, or null if not found
     */
    /**
     * Enhanced structure finding that handles cross-platform paths. Tries
     * multiple strategies to find the correct structure.
     *
     * @param path The path to search for (may be from different OS)
     * @param structurePathMap Map of paths to structures
     * @return The matching structure, or null if not found
     */
    private Structure findStructureByPath(String path, Map<String, Structure> structurePathMap) {
        if (path == null || path.isEmpty()) {
            return null;
        }

        // Strategy 1: Try exact match
        if (structurePathMap.containsKey(path)) {
            return structurePathMap.get(path);
        }

        // Strategy 2: Extract and try just the filename
        String filename = extractFilenameFromPath(path);
        if (structurePathMap.containsKey(filename)) {
            LOG_NMA.debug("Found structure by filename: " + filename);
            return structurePathMap.get(filename);
        }

        // Strategy 3: Try case variations of filename
        if (structurePathMap.containsKey(filename.toLowerCase())) {
            LOG_NMA.debug("Found structure by lowercase filename: " + filename.toLowerCase());
            return structurePathMap.get(filename.toLowerCase());
        }

        if (structurePathMap.containsKey(filename.toUpperCase())) {
            LOG_NMA.debug("Found structure by uppercase filename: " + filename.toUpperCase());
            return structurePathMap.get(filename.toUpperCase());
        }

        // Strategy 4: Try without extension
        String filenameNoExt = filename.replaceFirst("[.][^.]+$", "");
        if (structurePathMap.containsKey(filenameNoExt)) {
            LOG_NMA.debug("Found structure by filename without extension: " + filenameNoExt);
            return structurePathMap.get(filenameNoExt);
        }

        // Strategy 5: Try PDB code
        String pdbCode = extractPdbCodeFromFilename(filenameNoExt);
        if (pdbCode != null && structurePathMap.containsKey(pdbCode.toUpperCase())) {
            LOG_NMA.debug("Found structure by PDB code: " + pdbCode.toUpperCase());
            return structurePathMap.get(pdbCode.toUpperCase());
        }

        // Strategy 6: Normalized matching
        String normalized = normalizeForMatching(filenameNoExt);
        if (structurePathMap.containsKey(normalized)) {
            LOG_NMA.debug("Found structure by normalized name: " + normalized);
            return structurePathMap.get(normalized);
        }

        // Strategy 7: Partial path matching (last resort)
        // This handles cases where the path structure is similar but not exact
        for (Map.Entry<String, Structure> entry : structurePathMap.entrySet()) {
            String key = entry.getKey();

            // Check if the key ends with our filename
            if (key.endsWith(filename) || key.endsWith(filenameNoExt)) {
                LOG_NMA.debug("Found structure by partial path match: " + key);
                return entry.getValue();
            }

            // Check normalized match
            if (normalizeForMatching(key).equals(normalized)) {
                LOG_NMA.debug("Found structure by normalized key match: " + key);
                return entry.getValue();
            }
        }

        LOG_NMA.debug("No match found for path: " + path);
        return null;
    }

    /**
     * Split of testMustang.pdb file containing all results as chains
     */
    public void splitMustangResultPdb(String outputPrefix, String inputFile) throws FileNotFoundException, IOException {
        int numChunks = absolutPathPdbs.length;

        Pattern pattern = Pattern.compile("^TER");
        BufferedReader reader = new BufferedReader(new FileReader(inputFile));
        String line = reader.readLine();
        int chunkNumber = 0;
        BufferedWriter writer = null;

        while (line != null) {
            if (chunkNumber == numChunks) {
                if (writer != null) {
                    writer.write(line);
                    writer.newLine();
                }
                break;
            }
            if (writer == null) {
                File directory = new File(outputPrefix);
                if (!directory.exists()) {
                    directory.mkdirs();
                }
                File splitFile = directory.toPath().resolve(String.format("%02d", chunkNumber)).toFile();
                writer = new BufferedWriter(new FileWriter(splitFile));
            }

            writer.write(line);
            writer.newLine();

            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                writer.close();
                writer = null;
                chunkNumber++;
            }
            line = reader.readLine();
        }

        reader.close();
    }

    /**
     * This code reads in a PDB file (identifier + ".pdb") and replaces any line
     * starting with "TER" with that line followed by "END". The output file is
     * named "identifier_END_sep.pdb".
     *
     * @throws IOException
     */
    public void replaceEndSeparator(String identifier) throws IOException {
        // input files from previous steps
        File dir = new File(identifier);
        File[] directoryListing = dir.listFiles();

        if (directoryListing != null) {
            for (File subChild : directoryListing) {
                if (!subChild.getName().contains("_END_sep.pdb")) {
                    String outputFileWithEnd = identifier + File.separator + subChild.getName() + "_END_sep.pdb";

                    BufferedReader reader = new BufferedReader(new FileReader(subChild));
                    BufferedWriter writer = new BufferedWriter(new FileWriter(outputFileWithEnd));

                    String line = reader.readLine();
                    while (line != null) {
                        if (line.startsWith("TER")) {
                            writer.write(line);
                            writer.newLine();
                            writer.write("END");
                            writer.newLine();
                        } else {
                            writer.write(line);
                            writer.newLine();
                        }
                        line = reader.readLine();
                    }

                    reader.close();
                    writer.close();
                }
            }
        }
    }

    /**
     * filename = outputFile name default: testMustang+".rms_rot" pdbs= absolute
     * path list for all the pdbs
     */
    public static void rmsdCluster(String filename, String[] pdbs) throws IOException {
        List<String> pdbList = new ArrayList<>(Arrays.asList(pdbs));
        pdbList.replaceAll(p -> p.endsWith(".ent") || p.endsWith(".pdb") || p.endsWith(".cif") ? p.substring(0, p.length() - 4) : p);

        List<List<Double>> matData = new ArrayList<>();
        BufferedReader br = new BufferedReader(new FileReader(filename));
        String line;
        int numPdbs = pdbList.size();
        for (int i = 0; i < numPdbs; i++) {
            line = br.readLine();
            String[] matString = line.substring(4).split(" ");
            List<Double> row = new ArrayList<>();
            for (String s : matString) {
                if (s.equals("---")) {
                    row.add(.0);
                } else {
                    row.add(Double.parseDouble(s));
                }
            }
            matData.add(row);
        }
        br.close();

        double[][] matArray = new double[numPdbs][numPdbs];
        for (int i = 0; i < numPdbs; i++) {
            List<Double> row = matData.get(i);
            for (int j = 0; j < numPdbs; j++) {
                matArray[i][j] = row.get(j);
            }
        }

        // Create a HierarchicalClustering instance
        AgglomerativeHierarchicalClustering hc = new AgglomerativeHierarchicalClustering(matArray);
        // Cluster the structures
        hc.cluster();
        // Get the sorted indices of the structures after clustering
        int[] sortedIndices = hc.getSortedIndices();

        List<String> reorderedPdbs = new ArrayList<>();
        for (int i = 0; i < numPdbs; i++) {
            reorderedPdbs.add(pdbList.get(sortedIndices[i]));
        }

        try (FileWriter writer = new FileWriter("rmsd_clustered.txt")) {
            writer.write(String.join("\t", reorderedPdbs) + "\n");
            for (int i = 0; i < numPdbs; i++) {
                List<Double> row = matData.get(sortedIndices[i]);
                writer.write(row.get(sortedIndices[0]).toString());
                for (int j = 1; j < numPdbs; j++) {
                    writer.write("\t" + row.get(sortedIndices[j]).toString());
                }
                writer.write("\n");
            }
        }
    }

    public File getOutputFile() {
        return outputFile;
    }

    public void setOutputFile(File outputFile) {
        this.outputFile = outputFile;
    }

}
