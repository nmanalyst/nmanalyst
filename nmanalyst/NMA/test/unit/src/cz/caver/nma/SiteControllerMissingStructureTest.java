package cz.caver.nma;

import com.caversoft.configuration.Configuration;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
        sites.structureRemoved(new StructureEvent(this, removed));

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
