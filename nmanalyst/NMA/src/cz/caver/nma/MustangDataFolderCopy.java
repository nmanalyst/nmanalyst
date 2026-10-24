package cz.caver.nma;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The copy of the bundled Mustang binary that macOS runs, kept in the application's data folder at
 * {@code <data folder>/mustang/<first 16 hex digits of the binary's sha256>/<binary name>}.
 * <p>
 * WHY. A downloaded application carries the quarantine on every file, the bundled Mustang included, and Gatekeeper
 * can hold or kill that binary at an alignment, silently from the application's side: it was seen held, behind a
 * panel naming the application, while the application itself was not approved. A copy the application writes itself,
 * byte for byte, carries no quarantine, and its ad hoc signature stays valid. The application folder may also be read
 * only (App Translocation), so the copy is made outside it. One folder per checksum: a different binary never reuses an
 * old copy.
 * <p>
 * The copy is reused while its checksum equals the installed binary's; otherwise a fresh copy is written to a
 * temporary file beside it, made executable, checked, and renamed onto it. When no copy can be made, the installed
 * binary is the one to run, as before.
 * <p>
 * Pure and dependency-free (no platform, Swing or NetBeans types), as {@link MustangLaunchDiagnostics} is, so it is
 * unit-testable without a running application. {@link MustangWrapper} owns the logging.
 */
public final class MustangDataFolderCopy {

    /** The sub-folder of the data folder that holds the copies. */
    static final String FOLDER = "mustang";

    /** How many hex digits of the sha256 name a copy's folder. */
    static final int CHECKSUM_DIGITS = 16;

    /** What {@link #prepare(File, File)} did. */
    public enum Outcome {
        /** The existing copy has the installed binary's checksum and is run. */
        REUSED,
        /** A fresh copy was written and is run. */
        MADE,
        /** No copy could be made; the installed binary is run. */
        FALLBACK
    }

    /** The binary to run, what was done, and, for {@link Outcome#FALLBACK}, why. */
    public static final class Result {

        private final File binary;
        private final Outcome outcome;
        private final String reason;

        Result(File binary, Outcome outcome, String reason) {
            this.binary = binary;
            this.outcome = outcome;
            this.reason = reason;
        }

        public File getBinary() {
            return binary;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        /** Why no copy could be made; {@code null} unless the outcome is {@link Outcome#FALLBACK}. */
        public String getReason() {
            return reason;
        }
    }

    private MustangDataFolderCopy() {
    }

    /**
     * Whether the platform of this anchor runs the copy: macOS only, whose binary sits at the top level of
     * {@code lib/mustang/}. Windows keeps its binary beside the cygwin DLLs it loads from its own folder, and Linux
     * has no quarantine.
     *
     * @param anchor {@link MustangWrapper#mustangAnchor(String, String)}'s result; {@code null} is tolerated
     */
    static boolean usesCopy(String anchor) {
        String top = "lib/mustang/";
        return anchor != null && anchor.startsWith(top) && anchor.indexOf('/', top.length()) < 0;
    }

    /**
     * Where the copy of a binary with this checksum lives.
     *
     * @param dataFolder the application's data folder
     * @param sha256 the binary's sha256, lower-case hex
     * @param name the binary's file name
     */
    static File copyLocation(File dataFolder, String sha256, String name) {
        return new File(new File(new File(dataFolder, FOLDER), sha256.substring(0, CHECKSUM_DIGITS)), name);
    }

    /**
     * The binary to run: the copy in the data folder, reused or made now, or the installed binary when no copy can
     * be made.
     *
     * @param installed the bundled binary
     * @param dataFolder the application's data folder; {@code null} gives the installed binary
     */
    public static Result prepare(File installed, File dataFolder) {
        if (dataFolder == null) {
            return new Result(installed, Outcome.FALLBACK, "no data folder is configured");
        }
        File tmp = null;
        try {
            String checksum = sha256(installed);
            File copy = copyLocation(dataFolder, checksum, installed.getName());
            if (copy.isFile() && checksum.equals(sha256(copy)) && (copy.canExecute() || copy.setExecutable(true, true))) {
                return new Result(copy, Outcome.REUSED, null);
            }
            File dir = copy.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) {
                throw new IOException("cannot create " + dir.getAbsolutePath());
            }
            // The bytes only, through streams: no extended attribute of the installed binary, its quarantine
            // included, reaches the copy.
            tmp = File.createTempFile(installed.getName() + ".", ".tmp", dir);
            try (InputStream in = new FileInputStream(installed); OutputStream out = new FileOutputStream(tmp)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    out.write(buffer, 0, n);
                }
            }
            if (!tmp.setExecutable(true, true)) {
                throw new IOException("cannot make " + tmp.getAbsolutePath() + " executable");
            }
            if (!checksum.equals(sha256(tmp))) {
                throw new IOException("the copy's checksum differs from the installed binary's");
            }
            Files.move(tmp.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            tmp = null;
            return new Result(copy, Outcome.MADE, null);
        } catch (IOException | RuntimeException e) {
            return new Result(installed, Outcome.FALLBACK, String.valueOf(e.getMessage()));
        } finally {
            if (tmp != null && tmp.exists()) {
                tmp.delete();
            }
        }
    }

    /** A file's sha256, lower-case hex. */
    static String sha256(File file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) > 0) {
                digest.update(buffer, 0, n);
            }
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }
}
