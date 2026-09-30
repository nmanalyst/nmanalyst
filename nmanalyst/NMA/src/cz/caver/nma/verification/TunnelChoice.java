package cz.caver.nma.verification;

import java.util.regex.Pattern;

/**
 * A tunnel the session works on, named by its result's output folder and its own name, never by its name alone: every
 * tunnel set of the study holds a tunnel named tun_cl_025_1 (round BZ apply 14). A workspace load resolves a result's
 * folder to the original one when it exists, and otherwise to the newest copy {@code <folder>_<14 digits>} a load made
 * (Caver3OutputDirResolver), so that copy matches too.
 */
final class TunnelChoice {

    private static final Pattern LOAD_COPY_SUFFIX = Pattern.compile("_\\d{14}");

    final String folder;
    final String name;

    TunnelChoice(String folder, String name) {
        this.folder = folder;
        this.name = name;
    }

    /** @return whether a tunnel of this name, in a result whose output folder has this name, is the chosen one */
    boolean matches(String resultFolderName, String tunnelName) {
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
        return name + " of " + folder;
    }
}
