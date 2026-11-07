package cz.caver.nma;

import com.caversoft.log.Log;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The build that made this application (T24), as its build wrote it (NMA/build.xml, target nma-build-info): the
 * version, the commit it was built from, and whether the tree differed from that commit (the changed tracked files'
 * names and a short hash of the difference; never their content). One line, logged when NMA starts, written into the
 * provenance of the exports that write one, and into every saved workspace as an archive entry of its own.
 */
public final class BuildInfo {

    /** The build record the build writes into the module's classes. */
    static final String RESOURCE = "/cz/caver/nma/build-info.properties";
    /** The name of a saved workspace's own entry that records the build that saved it (extra/NMAController/0/). */
    public static final String WORKSPACE_ENTRY = "nmanalyst-build.txt";
    /**
     * The session log's build line: logged under this name, not under cz.caver.nma, whose log a release turns off
     * (log.cz.caver.nma=OFF), so that every session log carries it.
     */
    private static final Log LOG = new Log("NMAnalyst");
    private static volatile String line;

    private BuildInfo() {
    }

    /** The one line naming the build. */
    public static String line() {
        String l = line;
        if (l == null) {
            l = read();
            line = l;
        }
        return l;
    }

    /** Logs the build line (at NMA's start): "Build: " and the line. */
    public static void log() {
        LOG.info("Build: " + line());
    }

    /**
     * Logs the build that saved the workspace being loaded (its own entry), or that the workspace records none (saved
     * before builds were recorded).
     */
    public static void logSavedBy(String record) {
        LOG.info(record != null ? "Workspace saved by " + record
                : "The workspace records no build (it was saved before builds were recorded)");
    }

    private static String read() {
        Properties p = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return "NMAnalyst, build unknown (no build record)";
            }
            p.load(in);
        } catch (IOException e) {
            return "NMAnalyst, build unknown (its build record cannot be read)";
        }
        return format(p.getProperty("version", "unknown"), p.getProperty("commit", "unknown"),
                p.getProperty("changed", "unknown"), p.getProperty("difference", "unknown"));
    }

    /** The line from the record's values. */
    static String format(String version, String commit, String changed, String difference) {
        StringBuilder s = new StringBuilder("NMAnalyst ").append(version).append(", built from ");
        if ("unknown".equals(commit)) {
            return s.append("an unknown commit (no git at build time)").toString();
        }
        s.append(commit);
        List<String> files = new ArrayList<>();
        for (String name : changed.split("\\R")) {
            if (!name.trim().isEmpty()) {
                files.add(name.trim());
            }
        }
        if (files.isEmpty()) {
            return s.append(", as committed").toString();
        }
        return s.append(", the tree differing in ").append(files.size())
                .append(files.size() == 1 ? " tracked file (" : " tracked files (")
                .append(String.join(", ", files)).append("), difference ").append(difference).toString();
    }
}
