package com.caversoft.tunnel.util;

import java.io.File;
import java.util.regex.Pattern;

/**
 * Names the folder from which a workspace load reads a CAVER run the workspace records: this load's own copy of it.
 * <p>
 * A workspace bundles each computation folder under the {@code data} archive; a load extracts it to
 * {@code <caver3Dir>/<name>_<14-digit-timestamp>}, the name without the timestamps of earlier loads (see
 * {@code WorkspaceControllerImpl.transferStructureData}). The stored {@code computationDirectory} of a tunnel is an
 * absolute path from the saving machine; a load never reads or writes it, so the only handle it uses is the folder
 * name.
 */
public final class Caver3OutputDirResolver {

    /** The time suffixes, '_' and 14 digits, that workspace loads give the folders they extract. */
    private static final Pattern TIME_SUFFIXES = Pattern.compile("(_\\d{14})+$");

    private Caver3OutputDirResolver() {
    }

    /**
     * The folder from which a workspace load reads a CAVER run the workspace records: this load's own copy, extracted
     * from the workspace's data to {@code <caver3Dir>/<name>_<this load's time suffix>}, the name without the time
     * suffixes of earlier loads (as {@code WorkspaceControllerImpl.permanentFolderName} names it). The folder the
     * workspace recorded is never read or written by a load, on any machine, so it stays as its computation left it.
     * The copy is missing when the workspace was saved without the run; the tunnels then come from the workspace's
     * stored state.
     *
     * @param caver3Dir  the local caver3 base directory
     * @param storedDir  the computation directory stored in the workspace (an absolute path from the saving machine,
     *                   with either separator; may be {@code null})
     * @param loadSuffix the time suffix of this load's copies (may be {@code null})
     *
     * @return this load's copy of the run's folder, existing or not, or {@code null} if there is none to name
     */
    public static File loadCopy(File caver3Dir, File storedDir, String loadSuffix) {
        if (caver3Dir == null || storedDir == null || loadSuffix == null) {
            return null;
        }
        // the last name of the stored path, whichever system's separator it was saved with
        String path = storedDir.getPath();
        String name = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            return null;
        }
        return new File(caver3Dir, baseName(name) + "_" + loadSuffix);
    }

    /** A folder name without the time suffixes that workspace loads gave it. */
    static String baseName(String name) {
        return TIME_SUFFIXES.matcher(name).replaceFirst("");
    }
}
