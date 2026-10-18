package cz.caver.nma.util;

import com.caversoft.configuration.Configuration;
import cz.caver.workspace.WorkspaceController;
import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Lookup;

/**
 * The places where NMAnalyst writes the files of its computations (normal modes, correlations, single and combined
 * mode charts), the only places the lookups for those files may look: its home folder (the configuration's CAVER home,
 * whose caver3 folder holds every computation's folder and receives the data of a loaded workspace) with the default
 * nmanalyst folder of the user's home, and the folder a workspace being loaded is extracted into. The decision is
 * made from the paths alone, so a place outside them is never read, not even to see whether it exists.
 */
public final class NMAnalystPlaces {

    private NMAnalystPlaces() {
    }

    /** The folders, as absolute normalized paths. */
    private static List<Path> roots() {
        List<Path> roots = new ArrayList<>();
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        Object caverHome = cfg == null ? null : cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHome instanceof String && !((String) caverHome).isEmpty()) {
            roots.add(normalized(new File((String) caverHome)));
        }
        roots.add(normalized(new File(System.getProperty("user.home"), "nmanalyst")));
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        File extracted = wc == null ? null : wc.getTempFolder();
        if (extracted != null) {
            roots.add(normalized(extracted));
        }
        return roots;
    }

    private static Path normalized(File file) {
        return file.toPath().toAbsolutePath().normalize();
    }

    /**
     * @return whether the file or folder is one of the places or lies inside one
     */
    public static boolean contains(File place) {
        if (place == null) {
            return false;
        }
        Path path;
        try {
            path = normalized(place);
        } catch (InvalidPathException ex) {
            // a path recorded on another system that names no place here
            return false;
        }
        for (Path root : roots()) {
            if (path.startsWith(root)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the given places that are or lie inside one of NMAnalyst's places, in their order
     */
    public static List<File> only(List<File> places) {
        List<File> kept = new ArrayList<>();
        for (File place : places) {
            if (contains(place)) {
                kept.add(place);
            }
        }
        return kept;
    }
}
