package cz.caver.nma;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * The release registers no development action or window; a development build keeps them all (rounds BZ apply 22 and
 * 23, Pierre's requirement: while the work is being finished everything may be available, in the release nothing
 * development-related is registered or findable).
 * <p>
 * What is development follows a rule, computed here and not listed, so that a development action added later is
 * caught without editing this test. In the development composition, that is what the module jars of the cluster
 * declare, an {@code Actions} entry is development when
 * <ol>
 * <li>it has menu shadows and every one of them is under {@code Menu/Development} or {@code Menu/3DM}, or</li>
 * <li>it has no menu shadow at all and its instance class sits in a package named {@code devel},
 * {@code pdbdbtester} or {@code bioprodict}, the 3DM vendor's, or</li>
 * <li>its instance class sits in a package named {@code batch}, whatever menu it is on: the batch tools, the
 * "Phase scan batch" entries of the NMA menu, are kept for work on the application and are not shipped (Pierre's
 * decision of 3 October 2026).</li>
 * </ol>
 * The six windows of round BZ apply 22 are development by name, whatever the rule says about them. With each
 * selected entry go its shadows, the separators its registration put beside them, and the {@code Windows2}
 * entries of the window it opens.
 * <p>
 * All of them stay in the code and in the module jars' layers. What differs is the system filesystem: the release
 * targets of the suite's build.xml, build-zip and build-mac, copy {@code release-config/} into the application
 * cluster's {@code config/} directory, and each empty {@code NAME_hidden} file there hides its entry. The platform
 * reads a cluster's {@code config/} directory as a layer above the module layers (SystemFileSystem.create and
 * createInstallHomeSystem), and its Quick Search lists actions by walking the {@code Actions} folder of that
 * filesystem (options.keymap's LayersBridge.getActions), so a masked entry is not registered and not findable.
 * {@code build/cluster}, which a development build runs from, never receives the masks.
 * <p>
 * The test reads what is built rather than running it: every module jar of the cluster (the layer its manifest
 * names and its generated layer) and the files of the {@code config/} directory, with the platform's rule that
 * {@code NAME_hidden} in any layer hides {@code NAME}, a folder with its content. Rounds BZ apply 22 and 23 checked
 * that rule against the platform's own SessionManager on the packaged clusters. By default the release is the built
 * cluster with {@code release-config/} laid over it, as the two targets lay it out; with
 * {@code -Dnma.release.cluster=<dir>} (RELEASE_CLUSTER in build-nma.sh) it is a packaged artifact's own cluster,
 * which is the gate of RELEASING.md 3.5.
 * <p>
 * The release also registers no update centre, its own or NetBeans', and never checks for updates: it is a zip
 * download, and no update server stands behind it.
 */
public class ReleaseSystemFilesystemTest {

    /** Menus that hold development entries only. */
    private static final String[] DEVELOPMENT_MENUS = {"Menu/Development/", "Menu/3DM/"};

    /** Packages that hold development classes only; bioprodict is the 3DM vendor's. */
    private static final List<String> DEVELOPMENT_PACKAGES = Arrays.asList("devel", "pdbdbtester", "bioprodict");

    /** Packages whose actions are development whatever menu they are on: the batch tools. */
    private static final List<String> BATCH_PACKAGES = Arrays.asList("batch");

    /** What {@code @ActionReference(separatorBefore/separatorAfter)} names the separator it puts beside a shadow. */
    private static final String[] SEPARATOR_SUFFIXES = {"-separatorBefore.instance", "-separatorAfter.instance"};

    /** Development by name, whatever the rule says: the six windows of round BZ apply 22. */
    private static final String[] DEVELOPMENT_WINDOWS = {
        "Caver2TopComponent",
        "DevelTestTopComponent",
        "NWidestEdgesTest",
        "ResidueChannelTest",
        "PoreDetectionTopComponent",
        "ConstrainedDynamicTunnelTopComponent"
    };

    /** Where a window or an action is registered, and every folder a route to it reads. */
    private static final String[] REGISTRATION_FOLDERS = {
        "Actions/", "Menu/", "Toolbars/", "Shortcuts/", "Keymaps/", "Windows2/"
    };

    /** A window of the release itself: a reader that does not find it is not reading a cluster. */
    private static final String NMA_WINDOW = "Windows2/Components/NMATopComponent.settings";

    private static final String MASK = "_hidden";
    private static final String RELEASE_CONFIG = "release-config";

    /** Where an update centre is registered. */
    private static final String UPDATE_CENTRES = "Services/AutoupdateType/";
    /** The platform module that registers NetBeans' own update centres. */
    private static final String UPDATE_CENTRES_MODULE = "org.netbeans.modules.updatecenters";
    /** The launcher option that sets how often the platform checks for updates. */
    private static final String CHECK_INTERVAL = "-J-Dplugin.manager.check.interval=";

    @Test
    public void releaseRegistersNoDevelopmentEntry() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        File cluster = artifact != null ? new File(artifact) : builtCluster();
        File overlay = artifact != null ? null : new File(suiteRoot(), RELEASE_CONFIG);
        String what = artifact != null ? "the artifact's cluster " + cluster
                : cluster + " with " + RELEASE_CONFIG + "/ laid over its config/";
        SystemFilesystem development = SystemFilesystem.modules(cluster);
        SystemFilesystem release = SystemFilesystem.packaged(cluster, overlay);

        assertTrue("no NMA window in " + what + ": this is not a built cluster", release.registered(NMA_WINDOW));
        Map<String, String> selected = development.developmentEntries();
        for (String window : DEVELOPMENT_WINDOWS) {
            boolean found = false;
            for (String entry : selected.keySet()) {
                found |= entry.contains(window);
            }
            assertTrue(window + " is declared by no module layer of " + cluster
                    + ": the list of the six is out of date", found);
        }
        List<String> shown = new ArrayList<>();
        for (Map.Entry<String, String> entry : selected.entrySet()) {
            for (String path : development.exposureOf(entry.getKey())) {
                if (release.registered(path)) {
                    shown.add(path + "    [" + entry.getValue() + "]");
                }
            }
        }
        assertTrue(shown.size() + " development entries registered in " + what + ":\n  " + join(shown),
                shown.isEmpty());
    }

    @Test
    public void developmentBuildKeepsEveryDevelopmentWindow() throws Exception {
        File cluster = builtCluster();
        SystemFilesystem declared = SystemFilesystem.modules(cluster);
        SystemFilesystem development = SystemFilesystem.packaged(cluster, null);
        List<String> missing = new ArrayList<>();
        for (String entry : declared.developmentEntries().keySet()) {
            if (!development.registered(entry)) {
                missing.add(entry);
            }
        }
        assertTrue("not registered in the development build " + cluster + ":\n  " + join(missing), missing.isEmpty());
    }

    @Test
    public void everyMaskHidesARegistration() throws Exception {
        File dir = new File(suiteRoot(), RELEASE_CONFIG);
        List<String> files = new ArrayList<>();
        list(dir, "", files);
        assertFalse(dir + " holds no mask", files.isEmpty());
        SystemFilesystem development = SystemFilesystem.modules(builtCluster());
        Set<String> exposure = new TreeSet<>();
        for (String entry : development.developmentEntries().keySet()) {
            exposure.addAll(development.exposureOf(entry));
        }
        List<String> stale = new ArrayList<>();
        List<String> notDevelopment = new ArrayList<>();
        for (String file : files) {
            String hidden = file.endsWith(MASK) ? file.substring(0, file.length() - MASK.length()) : null;
            if (hidden == null || !development.entries.containsKey(hidden)) {
                stale.add(file);
            } else if (!exposure.contains(hidden)) {
                notDevelopment.add(file);
            }
        }
        assertTrue("files of " + dir + " that hide no entry of the built cluster:\n  " + join(stale), stale.isEmpty());
        assertTrue("masks of " + dir + " for entries the rule does not select:\n  " + join(notDevelopment),
                notDevelopment.isEmpty());
    }

    @Test
    public void bothReleaseTargetsShipTheMasks() throws Exception {
        File buildXml = new File(suiteRoot(), "build.xml");
        Document doc = parse(new InputSource(buildXml.toURI().toString()));
        String property = null;
        Map<String, Element> targets = new TreeMap<>();
        NodeList children = doc.getDocumentElement().getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (!(children.item(i) instanceof Element)) {
                continue;
            }
            Element e = (Element) children.item(i);
            if (e.getTagName().equals("property") && e.getAttribute("name").equals("release.config.dir")) {
                property = e.getAttribute("value");
            } else if (e.getTagName().equals("target")) {
                targets.put(e.getAttribute("name"), e);
            }
        }
        assertNotNull(buildXml + " defines no release.config.dir", property);
        assertTrue("release.config.dir is " + property, property.endsWith("/" + RELEASE_CONFIG));
        for (String name : new String[] {"build-zip", "build-mac"}) {
            Element target = targets.get(name);
            assertNotNull(buildXml + " has no target " + name, target);
            assertTrue("target " + name + " of " + buildXml + " does not copy ${release.config.dir} into the"
                    + " cluster's config directory", copiesTheMasks(target));
        }
    }

    /**
     * No module's build folder keeps a moved shadow (round BZ apply 23's case). NetBeans' annotation processor merges
     * into the {@code META-INF/generated-layer.xml} a module's build folder already holds, so after an
     * {@code @ActionReference} changes its path an incremental build keeps the old shadow beside the new one, and the
     * rule above then reads both. Which annotation a class carries now cannot be read from the build: the registration
     * annotations are not kept in the compiled classes. What can be read is the trace the move leaves, one action
     * shadowed from two folders of the menus, or of the toolbars, in the same module's generated layer; no
     * registration of the suite does that. The message names both entries, one of which is stale, and the module to
     * clean-build.
     */
    @Test
    public void noModuleBuildFolderKeepsAMovedShadow() throws Exception {
        File root = suiteRoot();
        File[] modules = root.listFiles(File::isDirectory);
        assertNotNull(root + " cannot be listed", modules);
        Arrays.sort(modules);
        List<String> found = new ArrayList<>();
        for (File module : modules) {
            File layer = new File(module, "build/classes/META-INF/generated-layer.xml");
            if (!layer.isFile()) {
                continue;
            }
            SystemFilesystem generated = new SystemFilesystem();
            generated.declare(parse(new InputSource(layer.toURI().toString())).getDocumentElement(), "");
            Map<String, Map<String, Set<String>>> shadows = new TreeMap<>();
            for (Map.Entry<String, Map<String, String>> e : generated.entries.entrySet()) {
                String path = e.getKey();
                String target = e.getValue().get("originalFile");
                int slash = path.indexOf('/');
                if (!path.endsWith(".shadow") || target == null || slash < 0) {
                    continue;
                }
                shadows.computeIfAbsent(target, t -> new TreeMap<>())
                        .computeIfAbsent(path.substring(0, slash), top -> new TreeSet<>()).add(path);
            }
            for (Map.Entry<String, Map<String, Set<String>>> target : shadows.entrySet()) {
                for (String top : new String[] {"Menu", "Toolbars"}) {
                    Set<String> paths = target.getValue().getOrDefault(top, Collections.<String>emptySet());
                    Set<String> folders = new TreeSet<>();
                    for (String path : paths) {
                        folders.add(path.substring(0, path.lastIndexOf('/')));
                    }
                    if (folders.size() > 1) {
                        found.add(module.getName() + ": " + target.getKey() + " shadowed from " + paths);
                    }
                }
            }
        }
        assertTrue(found.size() + " actions shadowed from two folders of the menus or of the toolbars in one module's"
                + " generated layer, which an incremental build leaves when an @ActionReference moves; one entry of"
                + " each is stale. Clean-build each module named (MODULE=<module> bash build-nma.sh clean, then bash"
                + " build-nma.sh):\n  " + join(found), found.isEmpty());
    }

    /** The release registers no update centre of its own. */
    @Test
    public void releaseRegistersNoUpdateCentre() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        File cluster = artifact != null ? new File(artifact) : builtCluster();
        File overlay = artifact != null ? null : new File(suiteRoot(), RELEASE_CONFIG);
        SystemFilesystem release = SystemFilesystem.packaged(cluster, overlay);

        List<String> centres = new ArrayList<>();
        for (String path : release.entries.keySet()) {
            if (path.startsWith(UPDATE_CENTRES) && release.registered(path)) {
                centres.add(path);
            }
        }
        assertTrue(centres.size() + " update centres registered in " + cluster + ":\n  " + join(centres),
                centres.isEmpty());
    }

    /** The release never checks for updates: the interval its launcher configuration passes is NEVER. */
    @Test
    public void releaseNeverChecksForUpdates() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        String options;
        String what;
        if (artifact != null) {
            File conf = new File(new File(artifact).getParentFile(), "etc/nmanalyst.conf");
            options = new String(Files.readAllBytes(conf.toPath()), StandardCharsets.UTF_8);
            what = conf.toString();
        } else {
            options = properties(new File(suiteRoot(), "nbproject/project.properties")).getProperty("java.properties", "");
            what = "java.properties of nbproject/project.properties, which build-zip and build-mac write into"
                    + " etc/nmanalyst.conf";
        }
        assertTrue(what + " does not set " + CHECK_INTERVAL + "NEVER: " + options,
                options.contains(CHECK_INTERVAL + "NEVER"));
        assertFalse(what + " sets another update check interval: " + options,
                options.replace(CHECK_INTERVAL + "NEVER", "").contains(CHECK_INTERVAL));
    }

    /** NetBeans' own update centres, the platform's updatecenters module, are left out of the release. */
    @Test
    public void releaseLeavesOutNetBeansUpdateCentres() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        if (artifact != null) {
            File nb = new File(new File(artifact).getParentFile(), "nb");
            File jar = new File(nb, "modules/org-netbeans-modules-updatecenters.jar");
            File status = new File(nb, "config/Modules/org-netbeans-modules-updatecenters.xml");
            boolean disabled = status.isFile() && new String(Files.readAllBytes(status.toPath()), StandardCharsets.UTF_8)
                    .contains("<param name=\"enabled\">false</param>");
            assertTrue(jar + " is shipped and enabled", !jar.isFile() || disabled);
        } else {
            String modules = properties(new File(suiteRoot(), "nbproject/platform.properties"))
                    .getProperty("disabled.modules", "");
            assertTrue("nbproject/platform.properties does not leave out " + UPDATE_CENTRES_MODULE + ": " + modules,
                    Arrays.asList(modules.trim().split("\\s*,\\s*")).contains(UPDATE_CENTRES_MODULE));
        }
    }

    /**
     * build-mac makes the macOS Mustang binary executable in the bundle, as it does nbexec: the module's
     * {@code release/} copy reaches the cluster without its exec bit, and {@code zip -yrq} stores the mode it finds.
     */
    @Test
    public void buildMacMakesMustangExecutable() throws Exception {
        File buildXml = new File(suiteRoot(), "build.xml");
        Document doc = parse(new InputSource(buildXml.toURI().toString()));
        NodeList targets = doc.getDocumentElement().getElementsByTagName("target");
        boolean found = false;
        for (int i = 0; i < targets.getLength(); i++) {
            Element target = (Element) targets.item(i);
            if (!target.getAttribute("name").equals("build-mac")) {
                continue;
            }
            NodeList chmods = target.getElementsByTagName("chmod");
            for (int j = 0; j < chmods.getLength(); j++) {
                Element chmod = (Element) chmods.item(j);
                found |= chmod.getAttribute("perm").equals("755")
                        && chmod.getAttribute("includes").endsWith("/lib/mustang/mustang-*");
            }
        }
        assertTrue("target build-mac of " + buildXml + " has no chmod 755 of lib/mustang/mustang-*", found);
    }

    /** In a macOS bundle the Mustang binary and both launchers are executable as packaged. */
    @Test
    public void macBundleShipsMustangAndTheLaunchersExecutable() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        if (artifact == null || !artifact.replace('\\', '/').contains(".app/Contents/Resources/")) {
            return;
        }
        File cluster = new File(artifact);
        File[] mustang = new File(cluster, "lib/mustang").listFiles((dir, name) -> name.startsWith("mustang-"));
        assertTrue("no Mustang binary in " + cluster, mustang != null && mustang.length > 0);
        List<File> files = new ArrayList<>(Arrays.asList(mustang));
        files.add(new File(cluster.getParentFile(), "bin/nmanalyst"));
        files.add(new File(cluster.getParentFile().getParentFile().getParentFile(), "MacOS/nmanalyst"));
        List<String> notExecutable = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile() || !Files.isExecutable(f.toPath())) {
                notExecutable.add(f.getPath());
            }
        }
        assertTrue("not executable as packaged:\n  " + join(notExecutable), notExecutable.isEmpty());
    }

    /**
     * build-zip stores the macOS and Linux Mustang binaries executable: the cluster's own set, which stores every
     * file 644, leaves them out, and a set of the same folder and prefix adds them with filemode 755.
     */
    @Test
    public void buildZipStoresTheMacOsAndLinuxMustangExecutable() throws Exception {
        File buildXml = new File(suiteRoot(), "build.xml");
        Document doc = parse(new InputSource(buildXml.toURI().toString()));
        NodeList targets = doc.getDocumentElement().getElementsByTagName("target");
        List<String> mustang = Arrays.asList("lib/mustang/mustang-*", "lib/mustang/linux/mustang-*");
        boolean excluded = false;
        boolean stored755 = false;
        for (int i = 0; i < targets.getLength(); i++) {
            Element target = (Element) targets.item(i);
            if (!target.getAttribute("name").equals("build-zip")) {
                continue;
            }
            NodeList sets = target.getElementsByTagName("zipfileset");
            for (int j = 0; j < sets.getLength(); j++) {
                Element set = (Element) sets.item(j);
                if (!set.getAttribute("dir").equals("${cluster}")
                        || !set.getAttribute("prefix").equals("${app.name}/${app.name}")) {
                    continue;
                }
                if (set.getAttribute("filemode").isEmpty()) {
                    List<String> excludes = new ArrayList<>();
                    NodeList ex = set.getElementsByTagName("exclude");
                    for (int k = 0; k < ex.getLength(); k++) {
                        excludes.add(((Element) ex.item(k)).getAttribute("name"));
                    }
                    excluded |= excludes.containsAll(mustang);
                } else if (set.getAttribute("filemode").equals("755")) {
                    stored755 |= Arrays.asList(set.getAttribute("includes").split("\\s*,\\s*")).containsAll(mustang);
                }
            }
        }
        assertTrue("target build-zip of " + buildXml + " does not leave " + mustang + " out of the cluster's set",
                excluded);
        assertTrue("target build-zip of " + buildXml + " does not store " + mustang + " with filemode 755", stored755);
    }

    /** In an unpacked generic zip the macOS and Linux Mustang binaries and the launcher are executable. */
    @Test
    public void genericZipShipsTheMacOsAndLinuxMustangExecutable() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        if (artifact == null || artifact.replace('\\', '/').contains(".app/Contents/Resources/")) {
            return;
        }
        File cluster = new File(artifact);
        List<File> files = Arrays.asList(new File(cluster, "lib/mustang/mustang-3.2.4"),
                new File(cluster, "lib/mustang/linux/mustang-3.2.4"), new File(cluster.getParentFile(), "bin/nmanalyst"));
        List<String> notExecutable = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile() || !Files.isExecutable(f.toPath())) {
                notExecutable.add(f.getPath());
            }
        }
        assertTrue("not executable as packaged:\n  " + join(notExecutable), notExecutable.isEmpty());
    }

    /**
     * A packaged artifact, the generic zip or the macOS bundle, ships no 32-bit Windows launcher: NMAnalyst needs a
     * 64-bit Java 8, so bin/ holds nmanalyst64.exe and the unix launcher only (build-zip leaves nmanalyst.exe out,
     * build-mac takes it out of the bundle).
     */
    @Test
    public void packagedArtifactShipsNo32BitLauncher() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        if (artifact == null) {
            return;
        }
        File bin = new File(new File(artifact).getParentFile(), "bin");
        assertTrue("no bin/ beside the packaged cluster " + artifact, bin.isDirectory());
        assertFalse("the 32-bit launcher bin/nmanalyst.exe is still packaged in " + bin,
                new File(bin, "nmanalyst.exe").exists());
        assertTrue("bin/nmanalyst64.exe is missing from " + bin, new File(bin, "nmanalyst64.exe").isFile());
        assertTrue("bin/nmanalyst is missing from " + bin, new File(bin, "nmanalyst").isFile());
    }

    // --- reading -----------------------------------------------------------------

    private static Properties properties(File file) throws Exception {
        Properties properties = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            properties.load(in);
        }
        return properties;
    }

    /** Whether an element under the target takes release.config.dir as its source and ends in config. */
    private static boolean copiesTheMasks(Element target) {
        NodeList all = target.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if (!e.getAttribute("dir").equals("${release.config.dir}")) {
                continue;
            }
            Element destination = e.getTagName().equals("zipfileset") ? e : (Element) e.getParentNode();
            String to = destination.getAttribute(e.getTagName().equals("zipfileset") ? "prefix" : "todir");
            if (to.endsWith("/${app.name}/config")) {
                return true;
            }
        }
        return false;
    }

    /** The cluster this suite was built into, found from a layer on the class path, with no class loaded. */
    private static File builtCluster() throws Exception {
        URL layer = ReleaseSystemFilesystemTest.class.getClassLoader().getResource("cz/caver/gui/layer.xml");
        assertNotNull("the GUI module's layer is not on the class path", layer);
        String url = layer.toString();
        assertTrue("the GUI module's layer is not in a jar: " + url, url.startsWith("jar:file:") && url.contains("!/"));
        File jar = new File(new URI(url.substring("jar:".length(), url.indexOf("!/"))));
        return jar.getParentFile().getParentFile();
    }

    /** The suite root: the cluster is build/cluster under it. */
    private static File suiteRoot() throws Exception {
        return builtCluster().getParentFile().getParentFile();
    }

    private static void list(File dir, String prefix, List<String> into) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children);
        for (File child : children) {
            if (child.isDirectory()) {
                list(child, prefix + child.getName() + "/", into);
            } else {
                into.add(prefix + child.getName());
            }
        }
    }

    private static Document parse(InputSource source) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setValidating(false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        // A layer names its DTD by an http URL: never fetched.
        builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        return builder.parse(source);
    }

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(sb.length() == 0 ? "" : "\n  ").append(line);
        }
        return sb.toString();
    }

    private static boolean inRegistrationFolder(String path) {
        for (String folder : REGISTRATION_FOLDERS) {
            if (path.startsWith(folder)) {
                return true;
            }
        }
        return false;
    }

    /** The layers of one cluster, flattened: every declared entry with its attributes, and every mask. */
    private static final class SystemFilesystem {

        /** Path of each declared file or folder, with its attributes by name. */
        final Map<String, Map<String, String>> entries = new TreeMap<>();
        /** Path each {@code NAME_hidden} entry hides. */
        final Set<String> masks = new TreeSet<>();

        /** The development composition: what the module jars of the cluster declare, and nothing else. */
        static SystemFilesystem modules(File cluster) throws Exception {
            SystemFilesystem fs = new SystemFilesystem();
            File[] jars = new File(cluster, "modules").listFiles((dir, name) -> name.endsWith(".jar"));
            assertTrue(cluster + " has no modules directory", jars != null && jars.length > 0);
            Arrays.sort(jars);
            for (File jar : jars) {
                try (JarFile jf = new JarFile(jar)) {
                    Manifest manifest = jf.getManifest();
                    String layer = manifest == null ? null
                            : manifest.getMainAttributes().getValue("OpenIDE-Module-Layer");
                    for (String name : new String[] {layer, "META-INF/generated-layer.xml"}) {
                        ZipEntry entry = name == null ? null : jf.getEntry(name);
                        if (entry != null) {
                            try (InputStream in = jf.getInputStream(entry)) {
                                fs.declare(parse(new InputSource(in)).getDocumentElement(), "");
                            }
                        }
                    }
                }
            }
            return fs;
        }

        /** A cluster as it runs: the module layers under its config directory, and under an overlay if given. */
        static SystemFilesystem packaged(File cluster, File overlay) throws Exception {
            SystemFilesystem fs = modules(cluster);
            for (File dir : new File[] {new File(cluster, "config"), overlay}) {
                List<String> files = new ArrayList<>();
                if (dir != null) {
                    list(dir, "", files);
                }
                for (String file : files) {
                    fs.declare(file, new TreeMap<String, String>());
                }
            }
            return fs;
        }

        private void declare(Element parent, String prefix) {
            NodeList children = parent.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if (!(node instanceof Element)) {
                    continue;
                }
                Element e = (Element) node;
                boolean folder = e.getTagName().equals("folder");
                if (!folder && !e.getTagName().equals("file")) {
                    continue;
                }
                String path = prefix + e.getAttribute("name");
                declare(path, attributes(e));
                if (folder && !path.endsWith(MASK)) {
                    declare(e, path + "/");
                }
            }
        }

        private void declare(String path, Map<String, String> attributes) {
            if (path.endsWith(MASK)) {
                masks.add(path.substring(0, path.length() - MASK.length()));
            } else if (entries.containsKey(path)) {
                entries.get(path).putAll(attributes);
            } else {
                entries.put(path, attributes);
            }
        }

        /** The attributes of an entry: name to value, whichever value attribute the layer uses. */
        private static Map<String, String> attributes(Element entry) {
            Map<String, String> found = new TreeMap<>();
            NodeList children = entry.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                if (children.item(i) instanceof Element && ((Element) children.item(i)).getTagName().equals("attr")) {
                    NamedNodeMap values = children.item(i).getAttributes();
                    String name = ((Element) children.item(i)).getAttribute("name");
                    for (int j = 0; j < values.getLength(); j++) {
                        if (!values.item(j).getNodeName().equals("name")) {
                            found.put(name, values.item(j).getNodeValue());
                        }
                    }
                }
            }
            return found;
        }

        /** Declared, and neither it nor a folder above it is hidden. */
        boolean registered(String path) {
            if (!entries.containsKey(path)) {
                return false;
            }
            for (int end = path.length(); end > 0; end = path.lastIndexOf('/', end - 1)) {
                if (masks.contains(path.substring(0, end))) {
                    return false;
                }
            }
            return true;
        }

        /** The shadows of an entry under a folder, by their originalFile attribute. */
        private List<String> shadowsOf(String entry, String folder) {
            List<String> found = new ArrayList<>();
            for (Map.Entry<String, Map<String, String>> e : entries.entrySet()) {
                if (e.getKey().startsWith(folder) && e.getKey().endsWith(".shadow")
                        && entry.equals(e.getValue().get("originalFile"))) {
                    found.add(e.getKey());
                }
            }
            return found;
        }

        /** Whether the entry's name or an attribute of it names a class of one of the packages. */
        private boolean inPackage(String entry, List<String> packages) {
            List<String> names = new ArrayList<>(entries.get(entry).values());
            String file = entry.substring(entry.lastIndexOf('/') + 1);
            names.add(file.replace(".instance", "").replace('-', '.'));
            for (String name : names) {
                for (String token : name.split("[^A-Za-z0-9_.]+")) {
                    String[] segments = token.split("\\.");
                    for (int i = 0; i < segments.length - 1; i++) {
                        if (packages.contains(segments[i])) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        private boolean names(String entry, String window) {
            if (entry.contains(window)) {
                return true;
            }
            for (String value : entries.get(entry).values()) {
                if (value.contains(window)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * The rule: every registered Actions entry that is development, with the reason. An entry of a registration
         * folder that carries the name of one of the six is development too.
         */
        Map<String, String> developmentEntries() {
            Map<String, String> selected = new TreeMap<>();
            for (String entry : entries.keySet()) {
                if (!inRegistrationFolder(entry) || !registered(entry)) {
                    continue;
                }
                String reason = null;
                if (entry.startsWith("Actions/") && entry.endsWith(".instance")) {
                    List<String> menu = shadowsOf(entry, "Menu/");
                    boolean onlyDevelopmentMenus = !menu.isEmpty();
                    for (String shadow : menu) {
                        boolean development = false;
                        for (String folder : DEVELOPMENT_MENUS) {
                            development |= shadow.startsWith(folder);
                        }
                        onlyDevelopmentMenus &= development;
                    }
                    if (onlyDevelopmentMenus) {
                        reason = "its only menu shadow is under a development menu";
                    } else if (menu.isEmpty() && inPackage(entry, DEVELOPMENT_PACKAGES)) {
                        reason = "no menu shadow, and a class of a development package";
                    } else if (inPackage(entry, BATCH_PACKAGES)) {
                        reason = "a class of a batch package, development whatever its menu";
                    }
                }
                if (reason == null) {
                    for (String window : DEVELOPMENT_WINDOWS) {
                        if (names(entry, window)) {
                            reason = "one of the six, by name";
                        }
                    }
                }
                if (reason != null) {
                    selected.put(entry, reason);
                }
            }
            return selected;
        }

        /**
         * What a selected entry exposes: itself, its shadows, the separators its registration put beside them, and
         * the Windows2 entries of the window it opens.
         */
        Set<String> exposureOf(String entry) {
            Set<String> exposure = new TreeSet<>();
            exposure.add(entry);
            for (String folder : REGISTRATION_FOLDERS) {
                for (String shadow : shadowsOf(entry, folder)) {
                    exposure.add(shadow);
                    String stem = shadow.substring(0, shadow.length() - ".shadow".length());
                    for (String suffix : SEPARATOR_SUFFIXES) {
                        if (entries.containsKey(stem + suffix)) {
                            exposure.add(stem + suffix);
                        }
                    }
                }
            }
            String window = entries.get(entry).get("preferredID");
            if (window != null) {
                for (String path : entries.keySet()) {
                    if (path.startsWith("Windows2/")
                            && (path.endsWith("/" + window + ".settings") || path.endsWith("/" + window + ".wstcref"))) {
                        exposure.add(path);
                    }
                }
            }
            return exposure;
        }
    }
}
