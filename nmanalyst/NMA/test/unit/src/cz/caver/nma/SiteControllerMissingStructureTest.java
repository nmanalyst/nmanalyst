package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.sites.StorableSite;
import com.caversoft.sites.StorableSites;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The Sites module's part of a workspace, when a structure is missing: a save writes an entry only for a structure
 * the workspace holds, and a load skips an entry whose structure is missing and restores the others.
 *
 * <p>Before, a save made after the structure of the current site was removed wrote that structure's last used site
 * under no structure at all, and loading such a file failed with a NullPointerException that ended the whole
 * workspace load, so that nothing saved after the sites was loaded either. The real controller, with the real save
 * and load contexts; the Sites module is another module of the suite, reached here as the loader is by
 * {@link LoaderPlaceholderPriorityTest}.</p>
 *
 * <p>Each entry that is skipped ends by itself: the entries of the structures still present are written and
 * restored whatever the order in which the maps are visited, and a save names in the log each structure it writes
 * nothing for, as a load does.</p>
 */
public class SiteControllerMissingStructureTest {

    private SiteController sites;
    /** Structures are equal when their ids are; an id of its own keeps a structure apart from every other test's. */
    private static int nextStructureId = 34_000_000;

    @Before
    public void aSiteControllerOfItsOwn() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                SiteController.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        File home = Files.createTempDirectory("sites-missing-structure-test").toFile();
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        // a site asks the lookup's controller for its number when it is made; the controller under test is one of
        // this test's own, since the lookup hands every test the same one with what earlier tests left in it
        assertNotNull("SiteController did not install", Lookup.getDefault().lookup(SiteController.class));
        sites = new SiteController();
    }

    @Test
    public void aSaveAfterTheCurrentSitesStructureWasRemovedWritesNoEntryWithoutAStructure() throws Exception {
        Structure kept = structure();
        Structure removed = structure();
        SaveContext context = new SaveContext();
        StorableStructure keptStorable = new StorableStructure();
        // the loader gives the save context a storable for each structure the workspace holds
        context.addStorable(kept, keptStorable);
        sites.structureAdded(new StructureEvent(this, kept));
        sites.structureAdded(new StructureEvent(this, removed));
        sites.setLastUsedSite(kept, siteOf(kept));
        sites.setCurrentSite(new Site(removed, SiteSource.CUSTOM));
        OnScreen.run(() -> sites.structureRemoved(new StructureEvent(this, removed)));

        StorableSites saved = (StorableSites) sites.save(context);

        assertFalse("a last used site was written without a structure", saved.lastUsedSites.containsKey(null));
        assertEquals("structures with a last used site", Collections.singleton(keptStorable), saved.lastUsedSites.keySet());
        assertEquals("structures with a sites-loaded flag", Collections.singleton(keptStorable), saved.sitesLoaded.keySet());
    }

    @Test
    public void aSaveWritesNoSitesAndNoFlagForAStructureTheWorkspaceDoesNotHold() throws Exception {
        Structure kept = structure();
        Structure notHeld = structure();
        SaveContext context = new SaveContext();
        StorableStructure keptStorable = new StorableStructure();
        context.addStorable(kept, keptStorable);
        sites.structureAdded(new StructureEvent(this, kept));
        sites.structureAdded(new StructureEvent(this, notHeld));
        sites.addSite(kept, siteOf(kept));
        // sites that arrive for a structure the workspace does not hold, as a late answer for a removed one does
        sites.addSite(notHeld, siteOf(notHeld));

        StorableSites saved = (StorableSites) sites.save(context);

        assertFalse("sites were written without a structure", saved.sites.containsKey(null));
        assertEquals("structures with sites", Collections.singleton(keptStorable), saved.sites.keySet());
        assertEquals("sites of the structure the workspace holds", 1, saved.sites.get(keptStorable).size());
        assertFalse("a sites-loaded flag was written without a structure", saved.sitesLoaded.containsKey(null));
        assertEquals("structures with a sites-loaded flag", Collections.singleton(keptStorable), saved.sitesLoaded.keySet());
    }

    @Test
    public void aSavedStateWithALastUsedSiteWithoutAStructureLoadsAndRestoresThePresentStructuresEntries() throws Exception {
        Structure present = structure();
        StorableStructure presentStorable = new StorableStructure();
        LoadContext context = new LoadContext();
        context.addObject(presentStorable, present);
        StorableSites state = new StorableSites();
        state.sites = new HashMap<>();
        state.sites.put(presentStorable, Collections.singletonList(new StorableSite(siteOf(present))));
        state.lastUsedSites = new HashMap<>();
        // what a save made after the current site's structure was removed left in the file
        state.lastUsedSites.put(null, new StorableSite(new Site(structure(), SiteSource.CUSTOM)));
        state.lastUsedSites.put(presentStorable, new StorableSite(siteOf(present)));
        state.sitesLoaded = new HashMap<>();
        state.sitesLoaded.put(presentStorable, Boolean.TRUE);
        sites.structureAdded(new StructureEvent(this, present));

        sites.load(state, context);

        assertEquals("sites of the present structure", 1, sites.getSites(present).size());
        Site lastUsed = sites.getLastUsedSite(present);
        assertNotNull("last used site of the present structure", lastUsed);
        assertEquals("atoms of that site", present.getAtoms(), lastUsed.getAtoms());
        assertTrue("sites-loaded flag of the present structure", sites.wereSitesLoaded(present));
        assertFalse("a last used site entered the map without a structure", map("lastUsedSites").containsKey(null));
    }

    @Test
    public void aSavedStateWithSitesWithoutAStructureLoadsAndRestoresThePresentStructuresSites() throws Exception {
        Structure present = structure();
        StorableStructure presentStorable = new StorableStructure();
        LoadContext context = new LoadContext();
        context.addObject(presentStorable, present);
        StorableSites state = new StorableSites();
        state.sites = new HashMap<>();
        state.sites.put(null, Collections.singletonList(new StorableSite(new Site(structure(), SiteSource.CUSTOM))));
        state.sites.put(presentStorable, Collections.singletonList(new StorableSite(siteOf(present))));
        state.lastUsedSites = new HashMap<>();
        state.sitesLoaded = new HashMap<>();
        state.sitesLoaded.put(presentStorable, Boolean.TRUE);
        sites.structureAdded(new StructureEvent(this, present));

        sites.load(state, context);

        assertEquals("sites of the present structure", 1, sites.getSites(present).size());
        assertFalse("sites entered the map without a structure", map("sites").containsKey(null));
    }

    @Test
    public void aSitesLoadedFlagWithoutAStructureDoesNotEnterTheMapInMemory() throws Exception {
        Structure present = structure();
        StorableStructure presentStorable = new StorableStructure();
        LoadContext context = new LoadContext();
        context.addObject(presentStorable, present);
        StorableSites state = new StorableSites();
        state.sites = new HashMap<>();
        state.lastUsedSites = new HashMap<>();
        state.sitesLoaded = new HashMap<>();
        state.sitesLoaded.put(null, Boolean.TRUE);
        state.sitesLoaded.put(presentStorable, Boolean.TRUE);
        sites.structureAdded(new StructureEvent(this, present));

        sites.load(state, context);

        assertFalse("a sites-loaded flag entered the map without a structure", map("sitesLoaded").containsKey(null));
        assertEquals("structures with a sites-loaded flag", new HashSet<>(Collections.singletonList(present)), map("sitesLoaded").keySet());
        assertTrue("sites-loaded flag of the present structure", sites.wereSitesLoaded(present));
    }

    @Test
    public void aSaveWritesEveryEntryOfTwoPresentStructuresAndNoneOfTheOneNoLongerHeldThoughItIsVisitedFirst() throws Exception {
        List<Structure> three = threeStructuresWithAnEntryInEachMap();
        Structure removed = firstVisitedInEveryMap();
        List<Structure> present = new ArrayList<>(three);
        present.remove(removed);
        flags().put(present.get(0), Boolean.TRUE);
        flags().put(present.get(1), Boolean.FALSE);
        SaveContext context = new SaveContext();
        StorableStructure first = storableOf(present.get(0), context);
        StorableStructure second = storableOf(present.get(1), context);

        StorableSites saved = (StorableSites) sites.save(context);

        assertEquals("structures with sites", new HashSet<>(Arrays.asList(first, second)), saved.sites.keySet());
        assertEquals("sites of the first present structure", 1, saved.sites.get(first).size());
        assertEquals("sites of the second present structure", 1, saved.sites.get(second).size());
        assertEquals("structures with a last used site", new HashSet<>(Arrays.asList(first, second)), saved.lastUsedSites.keySet());
        Map<StorableStructure, Boolean> expectedFlags = new HashMap<>();
        expectedFlags.put(first, Boolean.TRUE);
        expectedFlags.put(second, Boolean.FALSE);
        assertEquals("the sites-loaded flags", expectedFlags, saved.sitesLoaded);
    }

    @Test
    public void aSaveNamesInTheLogTheStructureItWritesNothingForOnceForEachMap() throws Exception {
        List<Structure> three = threeStructuresWithAnEntryInEachMap();
        Structure removed = firstVisitedInEveryMap();
        SaveContext context = new SaveContext();
        for (Structure structure : three) {
            if (structure != removed) {
                storableOf(structure, context);
            }
        }
        List<String> logged = theControllersLogLines();

        sites.save(context);

        List<String> naming = new ArrayList<>();
        for (String line : logged) {
            if (line.contains(removed.getName())) {
                naming.add(line);
            }
        }
        assertEquals("log lines that name the structure nothing was written for: " + logged, 3, naming.size());
        assertEquals("log lines of the save: " + logged, 3, logged.size());
    }

    @Test
    public void aLoadOfFlagsWithAnEntryWithoutAStructureVisitedFirstRestoresTheFlagsOfBothPresentStructures() throws Exception {
        Structure first = structure();
        Structure second = structure();
        StorableStructure firstStorable = new StorableStructure();
        StorableStructure secondStorable = new StorableStructure();
        LoadContext context = new LoadContext();
        context.addObject(firstStorable, first);
        context.addObject(secondStorable, second);
        StorableSites state = new StorableSites();
        state.sites = new HashMap<>();
        state.lastUsedSites = new HashMap<>();
        state.sitesLoaded = new HashMap<>();
        state.sitesLoaded.put(null, Boolean.TRUE);
        state.sitesLoaded.put(firstStorable, Boolean.TRUE);
        state.sitesLoaded.put(secondStorable, Boolean.TRUE);
        assertNull("the fixture: the entry without a structure is the one visited first",
                state.sitesLoaded.keySet().iterator().next());
        // a structure gets its flag, not yet loaded, when it is added; the load then puts the file's
        sites.structureAdded(new StructureEvent(this, first));
        sites.structureAdded(new StructureEvent(this, second));

        sites.load(state, context);

        assertTrue("sites-loaded flag of the first present structure", sites.wereSitesLoaded(first));
        assertTrue("sites-loaded flag of the second present structure", sites.wereSitesLoaded(second));
        assertEquals("structures with a sites-loaded flag", new HashSet<>(Arrays.asList(first, second)), map("sitesLoaded").keySet());
    }

    /** Three structures, each with sites, a last used site and a flag in the controller's maps. */
    private List<Structure> threeStructuresWithAnEntryInEachMap() {
        List<Structure> three = Arrays.asList(structure(), structure(), structure());
        for (Structure structure : three) {
            structure.setName("structure-" + structure.getId());
            sites.structureAdded(new StructureEvent(this, structure));
            sites.addSite(structure, siteOf(structure));
            sites.setLastUsedSite(structure, siteOf(structure));
        }
        return three;
    }

    /** The structure each of the three maps visits first; the test takes it for the one the workspace no longer holds. */
    private Structure firstVisitedInEveryMap() throws ReflectiveOperationException {
        Structure first = (Structure) map("sites").keySet().iterator().next();
        assertSame("the fixture: the map of the last used sites is visited from the same structure on",
                first, map("lastUsedSites").keySet().iterator().next());
        assertSame("the fixture: the map of the flags is visited from the same structure on",
                first, map("sitesLoaded").keySet().iterator().next());
        return first;
    }

    /** The storable the loader gives the save context for a structure the workspace holds. */
    private static StorableStructure storableOf(Structure structure, SaveContext context) {
        StorableStructure storable = new StorableStructure();
        storable.name = structure.getName();
        context.addStorable(structure, storable);
        return storable;
    }

    @SuppressWarnings("unchecked")
    private Map<Structure, Boolean> flags() throws ReflectiveOperationException {
        return (Map<Structure, Boolean>) map("sitesLoaded");
    }

    /** The lines the controller logs from here on, read in place of its log. */
    private List<String> theControllersLogLines() throws ReflectiveOperationException {
        List<String> lines = new ArrayList<>();
        Field field = SiteController.class.getDeclaredField("log");
        field.setAccessible(true);
        field.set(sites, new Log(SiteController.class) {
            @Override
            public void info(String msg) {
                lines.add(msg);
            }
        });
        return lines;
    }

    /** One of the controller's three maps, read as it is in memory. */
    private Map<?, ?> map(String name) throws ReflectiveOperationException {
        Field field = SiteController.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<?, ?>) field.get(sites);
    }

    /** A site of the structure's one atom, which a save writes with that atom and a load finds again. */
    private static Site siteOf(Structure structure) {
        Site site = new Site(structure, SiteSource.CUSTOM);
        List<Atom> atoms = new ArrayList<>(structure.getAtoms());
        site.setAtoms(atoms);
        return site;
    }

    /** A structure of one isoleucine with one atom, with an id of its own. */
    private static Structure structure() {
        Structure structure = new Structure();
        structure.setId(++nextStructureId);
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        Residue residue = new Residue();
        residue.setSequenceNumber(1);
        residue.setIdentifier("ILE");
        residue.setChain(chain);
        chain.addResidue(residue);
        structure.addResidue(residue);
        Atom atom = new Atom();
        atom.setName("CA");
        atom.setElement((byte) 6);
        atom.setSerialNumber(1);
        residue.addAtom(atom);
        return structure;
    }
}
