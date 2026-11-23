package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import java.awt.Dialog;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * A workspace keeps its sites of every source through a save and an open: one site of each SiteSource value, added to a
 * structure with a PDB ID as a user or a computation adds one (no site database read), the CSA site the last used one,
 * the structure's sites never loaded from the databases. After the save, the emptied session and the open, the structure
 * holds six sites, one per source, each with its external id, atoms, residues and position; the last used site is the
 * CSA one; the sites are still not loaded; no dialog was shown and nothing was written under the home's libraries
 * folder. The second test does the same with a tunnel set whose starting site is the CSA site, as the workspaces of
 * 1CQE and 1CQW saved from June to August 2026 hold it.
 * <p>
 * The workspace controller has the loader, the site controller and the tunnel controller as its members, registered as
 * the application registers them (TestWorkspace.registerAsTheApplicationDoes), so the save writes and the open reads the
 * stored types and the source names as the application does. The site controller hears the session's structures being
 * added and removed, as it does in the application.
 */
public class SiteSourcesRoundTripTest {

    /** Records every message a dialog would show; none is expected. */
    public static final class RecordingDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public Dialog createDialog(DialogDescriptor descriptor) {
            MESSAGES.add("a dialog was created: " + descriptor.getTitle());
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    /** What a site holds, as written into it and as expected back. */
    private static final class Expected {

        final SiteSource source;
        final int externalId;
        final List<String> atoms;
        final List<String> residues;
        final Vector3f position;

        Expected(SiteSource source, int externalId, List<String> atoms, List<String> residues, Vector3f position) {
            this.source = source;
            this.externalId = externalId;
            this.atoms = atoms;
            this.residues = residues;
            this.position = position;
        }
    }

    private static SiteController sites;
    private static TunnelController tunnels;
    private static List<Object> members;

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install(SiteController.class, TunnelController.class, RecordingDialogs.class);
        sites = Lookup.getDefault().lookup(SiteController.class);
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        assertNotNull("SiteController did not install", sites);
        assertNotNull("TunnelController did not install", tunnels);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                SiteController.class, TunnelController.class);
    }

    @AfterClass
    public static void putBack() {
        RoundTrip.uninstall();
    }

    @Before
    public void noMessages() {
        RecordingDialogs.MESSAGES.clear();
    }

    @After
    public void emptyTheSession() throws Exception {
        forgetTheTunnels();
        clearSession();
    }

    @Test
    public void aSiteOfEachSourceKeepsItsFieldsThroughASaveAndAnOpen() throws Exception {
        Structure structure = open("9sit");
        Map<SiteSource, Expected> expected = sixSites(structure);
        File cws = new File(RoundTrip.folder("saved"), "sites.cws");
        assertTrue("the save failed", save(cws));

        Structure reopened = load(cws, "9sit");
        assertSites(reopened, expected);
        assertNothingElse();
    }

    @Test
    public void aTunnelSetStartingAtTheCsaSiteKeepsItThroughASaveAndAnOpen() throws Exception {
        Structure structure = open("9tun");
        Map<SiteSource, Expected> expected = sixSites(structure);
        Site start = sites.getLastUsedSite(structure);
        TunnelResult set = new TunnelResult(1, start, new HashSet<String>());
        set.setName("Tunnels 1");
        Tunnel tunnel = new Tunnel(1);
        tunnel.setName("Tunnel 1");
        set.addTunnel(tunnel);
        tunnels.addTunnelResult(structure, set);
        File cws = new File(RoundTrip.folder("saved"), "tunnel.cws");
        assertTrue("the save failed", save(cws));

        Structure reopened = load(cws, "9tun");
        assertSites(reopened, expected);
        List<TunnelResult> sets = tunnels.getTunnelResults(reopened);
        assertNotNull("no tunnel set was opened", sets);
        assertEquals("tunnel sets after the open", 1, sets.size());
        // the open rebuilds a tunnel set's starting site from its source, atoms, residues and position (its external id
        // is stored but not read back, at 4178d27b7 as before)
        Site opened = sets.get(0).getBindingSite();
        Expected csa = expected.get(SiteSource.CSA);
        assertEquals("the starting site's source", SiteSource.CSA, opened.getSource());
        assertEquals("the starting site's atoms", csa.atoms, atoms(opened));
        assertEquals("the starting site's residues", csa.residues, residues(opened));
        assertEquals("the starting site's position", csa.position, opened.getPosition());
        assertNothingElse();
    }

    // ---- the sites ----

    /**
     * Adds one site of each source to the structure, with its own external id, atoms, residues and position, and makes
     * the CSA site the last used one; returns what each holds.
     */
    private static Map<SiteSource, Expected> sixSites(Structure structure) {
        assertNotNull("the structure has no PDB ID", structure.getPDBId());
        assertFalse("the structure's sites count as loaded before the test", sites.wereSitesLoaded(structure));
        Map<SiteSource, Expected> expected = new EnumMap<>(SiteSource.class);
        SiteSource[] sources = SiteSource.values();
        assertEquals("the site sources", Arrays.asList("PDB", "CSA", "LIGASITE", "UNIPROT", "CUSTOM", "FPOCKET"),
                Arrays.stream(sources).map(Enum::name).collect(Collectors.toList()));
        for (int i = 0; i < sources.length; i++) {
            List<String> atomIdefs = i % 2 == 0 ? Arrays.asList("A:" + (i + 1)) : Arrays.asList("A:" + (i + 1), "A:" + (i + 7));
            List<String> residueIdefs = i % 2 == 0 ? Arrays.asList("A:180") : Arrays.asList("A:181", "A:182");
            Vector3f position = new Vector3f(10.25f + i, 5.5f - i, -2.125f + 0.5f * i);
            Site site = new Site(structure, sources[i]);
            site.setExternalId(11 + i);
            site.setAtoms(atomIdefs.stream().map(id -> {
                Atom atom = structure.findAtom(id);
                assertNotNull("no atom " + id, atom);
                return atom;
            }).collect(Collectors.toList()));
            site.setResidues(residueIdefs.stream().map(id -> {
                Residue residue = structure.findResidue(id);
                assertNotNull("no residue " + id, residue);
                return residue;
            }).collect(Collectors.toList()));
            site.setPosition(new Vector3f(position));
            sites.addSite(structure, site);
            if (sources[i] == SiteSource.CSA) {
                sites.setLastUsedSite(structure, site);
            }
            expected.put(sources[i], new Expected(sources[i], 11 + i, atomIdefs, residueIdefs, position));
        }
        assertEquals("sites added", sources.length, sites.getSites(structure).size());
        assertFalse("adding the sites loaded the databases", sites.wereSitesLoaded(structure));
        return expected;
    }

    /** The opened structure holds the six sites as written, the CSA one last used, its sites still not loaded. */
    private static void assertSites(Structure reopened, Map<SiteSource, Expected> expected) {
        List<Site> opened = sites.getSites(reopened);
        Map<SiteSource, List<Site>> bySource = opened.stream().collect(Collectors.groupingBy(Site::getSource));
        assertEquals("one site per source after the open: " + bySource.keySet(), expected.keySet(), bySource.keySet());
        for (Expected e : expected.values()) {
            List<Site> found = bySource.get(e.source);
            assertEquals("sites of source " + e.source, 1, found.size());
            Site site = found.get(0);
            assertEquals(e.source + " external id", e.externalId, site.getExternalId());
            assertEquals(e.source + " atoms", e.atoms, atoms(site));
            assertEquals(e.source + " residues", e.residues, residues(site));
            assertEquals(e.source + " position", e.position, site.getPosition());
        }
        Site last = sites.getLastUsedSite(reopened);
        assertNotNull("no last used site after the open", last);
        assertEquals("the last used site's source", SiteSource.CSA, last.getSource());
        assertEquals("the last used site's external id", expected.get(SiteSource.CSA).externalId, last.getExternalId());
        assertFalse("the open marked the structure's sites as loaded", sites.wereSitesLoaded(reopened));
    }

    /** No dialog was shown and no site database was copied into the home. */
    private static void assertNothingElse() {
        assertEquals("messages shown", new ArrayList<String>(), new ArrayList<>(RecordingDialogs.MESSAGES));
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            assertFalse("a dialog shows: " + w, w instanceof Dialog && w.isShowing());
        }
        for (String database : new String[]{"csa", "ligasite"}) {
            assertFalse("libraries/" + database + " was made in the test's home",
                    new File(new File(RoundTrip.home, "libraries"), database).exists());
        }
    }

    private static List<String> atoms(Site site) {
        return site.getAtoms().stream().map(a -> a.getChain().getIdentifier() + ":" + a.getSerialNumber())
                .collect(Collectors.toList());
    }

    private static List<String> residues(Site site) {
        return site.getResidues().stream().map(Residue::getChainSequenceIdef).collect(Collectors.toList());
    }

    // ---- the session ----

    /**
     * Reads a test structure into the session, the site controller hearing it added as in the application (which leaves
     * its sites marked not loaded).
     */
    private static Structure open(String name) throws Exception {
        File pdb = RoundTrip.writePdb(new File(RoundTrip.folder("structures/" + name), name + ".pdb"), false, 0);
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(sites);
        try {
            List<Structure> loaded = RoundTrip.loader.loadStructureFromPDB(pdb).get();
            assertTrue("the loader read no structure from " + pdb, loaded != null && loaded.size() == 1);
            Structure s = loaded.get(0);
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.renameStructure(s, name));
            return s;
        } finally {
            RoundTrip.structures.removeStructureListener(sites);
        }
    }

    /** Runs the step with the application's members registered, then puts the loader back as the other tests have it. */
    private interface Step {

        boolean run() throws Exception;
    }

    @SuppressWarnings("unchecked")
    private static boolean withMembers(Step step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<?>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners")).clear();
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(sites);
        try {
            return step.run();
        } finally {
            RoundTrip.structures.removeStructureListener(sites);
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    private static boolean save(File cws) throws Exception {
        return withMembers(() -> RoundTrip.workspace.save(cws, false, true));
    }

    /** Opens the workspace into an emptied session and returns its structure of that name. */
    private static Structure load(File cws, String name) throws Exception {
        forgetTheTunnels();
        clearSession();
        assertTrue("the open failed:\n" + RoundTrip.linesWith("ERROR|"), withMembers(() -> RoundTrip.workspace.load(cws)));
        Structure s = RoundTrip.structure(name);
        assertNotNull("the open read no structure " + name, s);
        return s;
    }

    /** Empties the session, as opening another workspace does, the site controller hearing the removals. */
    private static void clearSession() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(sites);
        try {
            SwingUtilities.invokeAndWait(RoundTrip.structures::clearStructures);
        } finally {
            RoundTrip.structures.removeStructureListener(sites);
        }
    }

    /** The tunnel controller forgets the session's tunnel sets, as the removal of their structures makes it do. */
    @SuppressWarnings("unchecked")
    private static void forgetTheTunnels() throws Exception {
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
    }
}
