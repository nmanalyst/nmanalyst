package cz.caver.nma;

import java.io.InputStream;
import java.util.Properties;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The build that made the application (T24): the build writes its record into the module (NMA/build.xml, target
 * nma-build-info), and BuildInfo makes one line of it.
 */
public class BuildInfoTest {

    @Test
    public void theBuildWritesItsRecordIntoTheModule() throws Exception {
        Properties p = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream(BuildInfo.RESOURCE)) {
            assertNotNull("the build wrote its record", in);
            p.load(in);
        }
        String commit = p.getProperty("commit");
        System.out.println("BUILDINFO|record: version " + p.getProperty("version") + ", commit " + commit
                + ", changed files " + (p.getProperty("changed", "").trim().isEmpty() ? 0
                : p.getProperty("changed").trim().split("\\R").length) + ", difference " + p.getProperty("difference"));
        System.out.println("BUILDINFO|line: " + BuildInfo.line());
        assertNotNull("its version", p.getProperty("version"));
        assertTrue("its commit, or unknown without git: " + commit, commit.matches("[0-9a-f]{9}") || "unknown".equals(commit));
        assertNotNull("whether the tree differed", p.getProperty("changed"));
        String difference = p.getProperty("difference");
        assertTrue("the difference: none, unknown or a short hash: " + difference,
                difference.matches("none|unknown|[0-9a-f]{12}"));
        assertEquals("none exactly when no tracked file changed", p.getProperty("changed").trim().isEmpty(),
                "none".equals(difference));
        assertTrue("the line names the build: " + BuildInfo.line(),
                BuildInfo.line().startsWith("NMAnalyst " + p.getProperty("version") + ", built from "));
    }

    @Test
    public void theLineSaysWhetherTheTreeDiffered() {
        assertEquals("NMAnalyst 1.5, built from 2d7867ab3, as committed",
                BuildInfo.format("1.5", "2d7867ab3", "", "none"));
        assertEquals("NMAnalyst 1.5, built from 2d7867ab3, the tree differing in 1 tracked file (a/b.java), difference"
                + " 0123456789ab", BuildInfo.format("1.5", "2d7867ab3", "a/b.java\n", "0123456789ab"));
        assertEquals("NMAnalyst 1.5, built from 2d7867ab3, the tree differing in 2 tracked files (a, b), difference"
                + " 0123456789ab", BuildInfo.format("1.5", "2d7867ab3", "a\nb", "0123456789ab"));
        assertEquals("NMAnalyst 1.5, built from an unknown commit (no git at build time)",
                BuildInfo.format("1.5", "unknown", "unknown", "unknown"));
    }
}
