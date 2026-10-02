package cz.caver.nma;

import java.io.File;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
 * The release registers no development window; a development build keeps them all (round BZ apply 22, Pierre's
 * requirement: while the work is being finished everything may be available, in the release nothing
 * development-related is registered or findable).
 * <p>
 * The six windows stay in the code and in the module jars' layers. What differs is the system filesystem: the release
 * targets of the suite's build.xml, build-zip and build-mac, copy {@code release-config/} into the application
 * cluster's {@code config/} directory, and each empty {@code NAME_hidden} file there hides its entry. The platform
 * reads a cluster's {@code config/} directory as a layer above the module layers (SystemFileSystem.create and
 * createInstallHomeSystem), and its Quick Search lists actions by walking the {@code Actions} folder of that
 * filesystem (options.keymap's LayersBridge.getActions), so a masked entry is not registered and not findable.
 * {@code build/cluster}, which a development build runs from, never receives the masks.
 * <p>
 * The test reads what is built rather than running it: every module jar of the cluster (the layer its manifest
 * names and its generated layer) and the files of the {@code config/} directory, with the platform's rule that
 * {@code NAME_hidden} in any layer hides {@code NAME}, a folder with its content. Round BZ apply 22 checked that rule
 * against the platform's own SessionManager on this cluster: the same 17 entries present without the masks, absent
 * with them. By default the release is the built cluster with {@code release-config/} laid over it, as the two
 * targets lay it out; with {@code -Dnma.release.cluster=<dir>} (RELEASE_CLUSTER in build-nma.sh) it is a packaged
 * artifact's own cluster, which is the gate of RELEASING.md 3.5.
 */
public class ReleaseSystemFilesystemTest {

    /** The development windows, each by the name its registrations carry. */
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

    @Test
    public void releaseRegistersNoDevelopmentWindow() throws Exception {
        String artifact = System.getProperty("nma.release.cluster");
        File cluster = artifact != null ? new File(artifact) : builtCluster();
        File overlay = artifact != null ? null : new File(suiteRoot(), RELEASE_CONFIG);
        String what = artifact != null ? "the artifact's cluster " + cluster
                : cluster + " with " + RELEASE_CONFIG + "/ laid over its config/";
        SystemFilesystem release = SystemFilesystem.read(cluster, overlay);

        assertTrue("no NMA window in " + what + ": this is not a built cluster",
                release.registered(NMA_WINDOW));
        List<String> registered = new ArrayList<>();
        for (String window : DEVELOPMENT_WINDOWS) {
            assertFalse(window + " is declared by no module layer of " + cluster
                    + ": the window list is out of date", release.declaredEntriesNaming(window).isEmpty());
            for (String entry : release.registeredEntriesNaming(window)) {
                registered.add(window + " at " + entry);
            }
        }
        assertTrue("development windows registered in " + what + ":\n  " + join(registered), registered.isEmpty());
    }

    @Test
    public void developmentBuildKeepsEveryDevelopmentWindow() throws Exception {
        SystemFilesystem development = SystemFilesystem.read(builtCluster(), null);
        List<String> missing = new ArrayList<>();
        for (String window : DEVELOPMENT_WINDOWS) {
            boolean action = false;
            for (String entry : development.registeredEntriesNaming(window)) {
                action |= entry.startsWith("Actions/");
            }
            if (!action) {
                missing.add(window);
            }
        }
        assertTrue("not registered under Actions in the development build " + builtCluster() + ": " + missing,
                missing.isEmpty());
    }

    @Test
    public void everyMaskHidesARegistration() throws Exception {
        File dir = new File(suiteRoot(), RELEASE_CONFIG);
        List<String> files = new ArrayList<>();
        list(dir, "", files);
        assertFalse(dir + " holds no mask", files.isEmpty());
        SystemFilesystem development = SystemFilesystem.read(builtCluster(), null);
        List<String> stale = new ArrayList<>();
        for (String file : files) {
            if (!file.endsWith(MASK)
                    || !development.entries.containsKey(file.substring(0, file.length() - MASK.length()))) {
                stale.add(file);
            }
        }
        assertTrue("files of " + dir + " that hide no entry of the built cluster:\n  " + join(stale), stale.isEmpty());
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

    // --- reading -----------------------------------------------------------------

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

    /** The layers of one cluster, flattened: every declared entry, and every mask. */
    private static final class SystemFilesystem {

        /** Path of each declared file or folder, with the text of its attributes. */
        final Map<String, String> entries = new TreeMap<>();
        /** Path each {@code NAME_hidden} entry hides. */
        final Set<String> masks = new TreeSet<>();

        static SystemFilesystem read(File cluster, File overlay) throws Exception {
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
            for (File dir : new File[] {new File(cluster, "config"), overlay}) {
                List<String> files = new ArrayList<>();
                if (dir != null) {
                    list(dir, "", files);
                }
                for (String file : files) {
                    fs.declare(file, "");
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

        private void declare(String path, String attributes) {
            if (path.endsWith(MASK)) {
                masks.add(path.substring(0, path.length() - MASK.length()));
            } else {
                String before = entries.get(path);
                entries.put(path, before == null ? attributes : before + attributes);
            }
        }

        private static String attributes(Element entry) {
            StringBuilder sb = new StringBuilder();
            NodeList children = entry.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                if (children.item(i) instanceof Element && ((Element) children.item(i)).getTagName().equals("attr")) {
                    NamedNodeMap values = children.item(i).getAttributes();
                    for (int j = 0; j < values.getLength(); j++) {
                        sb.append(values.item(j).getNodeValue()).append(' ');
                    }
                }
            }
            return sb.toString();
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

        /** Every entry of a registration folder whose name or attributes carry the window's name. */
        List<String> declaredEntriesNaming(String window) {
            List<String> found = new ArrayList<>();
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                boolean inFolder = false;
                for (String folder : REGISTRATION_FOLDERS) {
                    inFolder |= entry.getKey().startsWith(folder);
                }
                if (inFolder && (entry.getKey().contains(window) || entry.getValue().contains(window))) {
                    found.add(entry.getKey());
                }
            }
            return found;
        }

        List<String> registeredEntriesNaming(String window) {
            List<String> found = new ArrayList<>();
            for (String path : declaredEntriesNaming(window)) {
                if (registered(path)) {
                    found.add(path);
                }
            }
            return found;
        }
    }
}
