package cz.caver.nma.util;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableCorrelations;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Permission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The search for a structure's correlation file looks only where NMAnalyst writes correlation files: its home folder
 * (the CAVER home, by default nmanalyst in the user's home), which holds every computation's folder and receives the
 * data of a loaded workspace, and the folder a workspace being loaded is extracted into; never in the home's Desktop,
 * Documents, Downloads, Pictures or Library (round BZ apply 40b; the path settings' base folders, apply 40c).
 *
 * <p>Real files in a home of the test's own (user.home set to it and the CAVER home to its nmanalyst folder, both put
 * back after): NMAnalyst's copy of the correlation file where a workspace load puts it, and a file of the same name
 * in each of those five folders, at the places the search used to look (the workspace's relative path under
 * Library/Application Support/nmanalyst and Documents/nmanalyst, the folder itself, a folder named after the
 * structure, an "out_" folder). The workspace recorded the computation folder of another machine's home, as W1 of
 * round BZ apply 40 did. While the search runs, a security manager of the test's own, which allows everything,
 * records every file check.</p>
 */
public class CorrelationSearchStaysInNMAnalystPlacesTest {

    private static final String NAME = "outp";
    private static final String RECORDED_RELATIVE = "caver3/outp_20261016223315";
    private static final File RECORDED = new File("/Users/apply40b-author/nmanalyst/" + RECORDED_RELATIVE);
    private static final String[] PERSONAL = {"Desktop", "Documents", "Downloads", "Pictures", "Library"};

    private String userHome;
    private Object caverHome;
    private File home;
    private File nmanalystsCopy;

    @Before
    public void aHomeWithTheCopyAndFiveDecoys() throws Exception {
        MockServices.setServices(Configuration.class, WorkspaceControllerImpl.class);
        userHome = System.getProperty("user.home");
        home = Files.createTempDirectory(new File(userHome).toPath(), "correlation-search").toFile();
        System.setProperty("user.home", home.getAbsolutePath());
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        caverHome = cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        cfg.setParameter(Configuration.PARAM_CAVER_HOME_DIR, new File(home, "nmanalyst").getAbsolutePath());

        nmanalystsCopy = file("nmanalyst/caver3/outp_20261017150001/outp_corr.dat");
        file("Library/Application Support/nmanalyst/" + RECORDED_RELATIVE + "/outp_corr.dat");
        file("Documents/nmanalyst/" + RECORDED_RELATIVE + "/outp_corr.dat");
        file("Documents/outp_corr.dat");
        file("Desktop/outp/outp_corr.dat");
        file("Downloads/out_shared/outp_corr.dat");
        file("Pictures/outp_old/outp_corr.dat");
    }

    @After
    public void putBackTheHome() {
        System.setProperty("user.home", userHome);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR, caverHome);
    }

    @Test
    public void theResolverFindsNMAnalystsCopyAndReadsNoPersonalFolder() throws Exception {
        CrossPlatformPathResolver resolver = new CrossPlatformPathResolver(new DefaultPathConfigurationProvider());
        Reads reads = new Reads();
        Optional<File> found;
        System.setSecurityManager(reads);
        try {
            found = resolver.resolveFilePath(new File(RECORDED, NAME + "_corr.dat"), RECORDED_RELATIVE, "corr", NAME);
        } finally {
            System.setSecurityManager(null);
        }
        assertEquals("the resolver did not give NMAnalyst's copy of the correlation file", Optional.of(nmanalystsCopy), found);
        assertNoPersonalFolderRead(reads);
    }

    @Test
    public void theControllersCandidateSearchFindsOnlyNMAnalystsCopyAndReadsNoPersonalFolder() throws Exception {
        NMAController nma = (NMAController) unsafe().allocateInstance(NMAController.class);
        Method search = NMAController.class.getDeclaredMethod("findPotentialCorrelationFiles", Structure.class, StorableCorrelations.class);
        search.setAccessible(true);
        Structure structure = new Structure();
        structure.setName(NAME);
        StorableCorrelations recorded = new StorableCorrelations();
        recorded.computationDirectory = RECORDED;
        recorded.relativeComputationPath = RECORDED_RELATIVE;

        Reads reads = new Reads();
        List<?> candidates;
        System.setSecurityManager(reads);
        try {
            candidates = (List<?>) search.invoke(nma, structure, recorded);
        } finally {
            System.setSecurityManager(null);
        }
        assertFalse("the controller's search found no correlation file", candidates.isEmpty());
        for (Object candidate : candidates) {
            assertEquals("the controller's search offered another file than NMAnalyst's copy", nmanalystsCopy, candidate);
        }
        assertNoPersonalFolderRead(reads);
    }

    /**
     * The path settings the search's places come from list base folders outside NMAnalyst's places: the default one in
     * the home's Documents (as the defaults the loader writes at start-up do) and one a user chose (the missing-file
     * dialog of a normal-mode file adds the picked file's folder). Both are kept as the settings give them, so a later
     * save writes them back, and neither is looked at when the settings are read (round BZ apply 40c).
     */
    @Test
    public void settingsBaseFoldersOutsideNMAnalystsPlacesAreKeptUnreadAndSavedBack() throws Exception {
        File own = new File(home, "nmanalyst");
        File documents = new File(home, "Documents/nmanalyst");
        File chosen = new File(home, "Downloads/out_shared");
        assertTrue("the case needs the three folders", own.isDirectory() && documents.isDirectory() && chosen.isDirectory());
        File settings = new File(home, "nmanalyst_path_mappings.properties");
        // written as the provider writes it, through Properties: a raw "key=C:\Users\..." line would lose its
        // backslashes on reading, since a backslash is an escape character in a properties file
        Properties given = new Properties();
        given.setProperty("base_dir.macos.1", own.getAbsolutePath());
        given.setProperty("base_dir.macos.2", documents.getAbsolutePath());
        given.setProperty("base_dir.macos.3", chosen.getAbsolutePath());
        try (OutputStream out = new FileOutputStream(settings)) {
            given.store(out, null);
        }

        Reads reads = new Reads();
        DefaultPathConfigurationProvider provider;
        System.setSecurityManager(reads);
        try {
            provider = new DefaultPathConfigurationProvider();
        } finally {
            System.setSecurityManager(null);
        }
        assertNoPersonalFolderRead(reads);

        provider.saveConfiguration();
        Properties saved = new Properties();
        try (InputStream in = new FileInputStream(settings)) {
            saved.load(in);
        }
        assertEquals("the base folders written back by a save",
                new TreeSet<>(Arrays.asList(own.getAbsolutePath(), documents.getAbsolutePath(), chosen.getAbsolutePath())),
                new TreeSet<>(saved.stringPropertyNames().stream().filter(k -> k.startsWith("base_dir."))
                        .map(saved::getProperty).collect(Collectors.toList())));
    }

    private void assertNoPersonalFolderRead(Reads reads) {
        List<String> personal = new ArrayList<>();
        for (String read : reads.paths) {
            Path path = new File(read).toPath().toAbsolutePath().normalize();
            for (String folder : PERSONAL) {
                if (path.startsWith(new File(home, folder).toPath().toAbsolutePath().normalize())) {
                    personal.add(read);
                }
            }
        }
        assertTrue("the search read " + personal.size() + " place(s) in the home's personal folders, the first ones: "
                + personal.subList(0, Math.min(5, personal.size())), personal.isEmpty());
    }

    private File file(String relative) throws Exception {
        File f = new File(home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        Files.write(f.toPath(), ("correlations at " + relative + "\n").getBytes(StandardCharsets.US_ASCII));
        return f;
    }

    /** Records the path of every file check and allows everything. */
    private static final class Reads extends SecurityManager {

        final List<String> paths = new CopyOnWriteArrayList<>();

        @Override
        public void checkPermission(Permission perm) {
        }

        @Override
        public void checkPermission(Permission perm, Object context) {
        }

        @Override
        public void checkRead(String file) {
            paths.add(file);
        }

        @Override
        public void checkRead(String file, Object context) {
            paths.add(file);
        }
    }

    private static sun.misc.Unsafe unsafe() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (sun.misc.Unsafe) f.get(null);
    }
}
