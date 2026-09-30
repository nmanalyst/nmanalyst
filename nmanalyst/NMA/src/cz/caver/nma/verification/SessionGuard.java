package cz.caver.nma.verification;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The verification session's rule for saves: a workspace may be saved only inside the session's output folder, under a
 * name that carries {@link #SAVE_MARK}, and never over one of the original study workspaces. The session asks this
 * guard before every save and skips the save, with a FAIL line, when it refuses.
 */
public final class SessionGuard {

    /** Every workspace the session saves carries this in its file name. */
    public static final String SAVE_MARK = "_BZ12";

    private final Path outputFolder;
    private final Set<Path> originals = new LinkedHashSet<>();

    /**
     * @param outputFolder the session's output folder (the value of the start-up property)
     * @param originals    the original study workspaces, which must never be written
     */
    public SessionGuard(File outputFolder, Collection<File> originals) {
        this.outputFolder = canonical(outputFolder);
        for (File original : originals) {
            this.originals.add(canonical(original));
        }
    }

    /**
     * Returns why a save to the given file is refused, or null when it is allowed.
     *
     * @param target the file the workspace would be written to
     * @return the reason for the refusal, or null
     */
    public String refusalFor(File target) {
        if (target == null) {
            return "no file";
        }
        Path path = canonical(target);
        if (originals.contains(path)) {
            return "it is an original study workspace";
        }
        if (!path.startsWith(outputFolder) || path.equals(outputFolder)) {
            return "it is outside the output folder " + outputFolder;
        }
        if (!path.getFileName().toString().contains(SAVE_MARK)) {
            return "its name does not carry " + SAVE_MARK;
        }
        return null;
    }

    /** @return true when a save to the given file is allowed */
    public boolean allowsSave(File target) {
        return refusalFor(target) == null;
    }

    /**
     * The absolute, normalised path of a file, with symbolic links of its existing part resolved, so that a path
     * written two ways is recognised as the same file.
     */
    static Path canonical(File file) {
        Path path = file.toPath().toAbsolutePath().normalize();
        Path existing = path;
        Path rest = null;
        while (existing != null && !Files.exists(existing)) {
            rest = rest == null ? existing.getFileName() : existing.getFileName().resolve(rest);
            existing = existing.getParent();
        }
        if (existing == null) {
            return path;
        }
        try {
            Path real = existing.toRealPath();
            return rest == null ? real : real.resolve(rest).normalize();
        } catch (IOException ex) {
            return path;
        }
    }

    /**
     * The sha256 of a file as lower-case hex, or "absent" when it does not exist.
     *
     * @param file the file
     * @return the digest
     * @throws IOException when the file cannot be read
     */
    public static String sha256(File file) throws IOException {
        if (!file.isFile()) {
            return "absent";
        }
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IOException(ex);
        }
        byte[] buffer = new byte[1 << 16];
        try (InputStream in = Files.newInputStream(file.toPath())) {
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
