package com.caversoft.tunnel.util;

import java.io.File;
import java.util.regex.Pattern;

/**
 * Resolves the on-disk CAVER3 output directory for a tunnel result loaded from a
 * workspace, tolerating the timestamped relocation applied at load time.
 * <p>
 * A workspace bundles each computation folder under the {@code data} archive; on
 * load it is restored to {@code <caver3Dir>/<name>_<14-digit-timestamp>}, the name
 * without the timestamps of earlier loads (see
 * {@code WorkspaceControllerImpl.transferStructureData}). The stored
 * {@code computationDirectory} of a tunnel is an absolute path from the saving
 * machine, so on another machine (or after the original folder is gone) the only
 * portable handle is the folder name. This resolver maps that name to the actual
 * directory present locally.
 */
public final class Caver3OutputDirResolver {

    /** The time suffixes, '_' and 14 digits, that workspace loads give the folders they extract. */
    private static final Pattern TIME_SUFFIXES = Pattern.compile("(_\\d{14})+$");
    private static final int SUFFIX_DIGITS = 14;

    private Caver3OutputDirResolver() {
    }

    /**
     * Locates the CAVER3 output directory to reload from.
     *
     * @param caver3Dir the local caver3 base directory
     * @param storedDir the computation directory stored in the workspace (may be an
     *                  absolute path from another machine; may be {@code null})
     *
     * @return an existing directory to reload from, or {@code null} if none can be found
     */
    public static File resolve(File caver3Dir, File storedDir) {
        if (storedDir == null) {
            return null;
        }
        // 1) the stored path itself still exists (same machine, original location)
        if (storedDir.isDirectory()) {
            return storedDir;
        }
        if (caver3Dir == null) {
            return null;
        }
        String name = storedDir.getName();
        if (name.equals(".") || name.equals("..")) {
            return null;
        }
        // 2) original name directly under the local caver3 directory
        File local = new File(caver3Dir, name);
        if (local.isDirectory()) {
            return local;
        }
        // 3) timestamped relocation created on workspace load: the name without the time suffixes
        //    '_<14 digits>' of earlier loads, then one or more suffixes (one since each load keeps
        //    one, several from earlier loads); the newest last suffix wins.
        final String base = baseName(name);
        File[] candidates = caver3Dir.listFiles(f -> f.isDirectory()
                && f.getName().length() > base.length()
                && baseName(f.getName()).equals(base));
        File newest = null;
        if (candidates != null) {
            for (File c : candidates) {
                int order = newest == null ? 1 : lastSuffix(c.getName()).compareTo(lastSuffix(newest.getName()));
                if (order > 0 || (order == 0 && c.getName().compareTo(newest.getName()) < 0)) {
                    newest = c;
                }
            }
        }
        return newest;
    }

    /** A folder name without the time suffixes that workspace loads gave it. */
    static String baseName(String name) {
        return TIME_SUFFIXES.matcher(name).replaceFirst("");
    }

    private static String lastSuffix(String name) {
        return name.substring(name.length() - SUFFIX_DIGITS);
    }
}
