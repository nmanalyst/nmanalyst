package cz.caver.nma.verification;

import java.util.regex.Pattern;

/**
 * A tunnel the session works on, named by its result and its own name, never by its name alone: every tunnel set of
 * the study holds a tunnel named tun_cl_025_1 (round BZ apply 14). A result is named by its output folder when it has
 * one: a workspace load resolves it to the original folder when it exists, and otherwise to the newest copy
 * {@code <folder>_<14 digits>} a load made (Caver3OutputDirResolver), so that copy matches too. A set of separated
 * tunnels loaded from a PDB has no output folder (round BZ apply 15); it is named as that separated set.
 */
final class TunnelChoice {

    private static final Pattern LOAD_COPY_SUFFIX = Pattern.compile("_\\d{14}");

    /** The result's output folder, or null for a separated set (no computation directory). */
    final String folder;
    final String name;

    TunnelChoice(String folder, String name) {
        this.folder = folder;
        this.name = name;
    }

    /** A tunnel of the set of separated tunnels (loaded from a PDB), whose result has no computation directory. */
    static TunnelChoice separated(String name) {
        return new TunnelChoice(null, name);
    }

    /** @return whether a tunnel of this name, in a result whose output folder has this name, is the chosen one */
    boolean matches(String resultFolderName, String tunnelName) {
        if (folder == null) {
            return name.equals(tunnelName) && resultFolderName == null;
        }
        return name.equals(tunnelName) && folderMatches(resultFolderName);
    }

    private boolean folderMatches(String resultFolderName) {
        if (resultFolderName == null) {
            return false;
        }
        if (resultFolderName.equals(folder)) {
            return true;
        }
        return resultFolderName.startsWith(folder)
                && LOAD_COPY_SUFFIX.matcher(resultFolderName.substring(folder.length())).matches();
    }

    @Override
    public String toString() {
        return name + " of " + (folder == null ? "the separated set" : folder);
    }
}
