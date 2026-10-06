package com.caversoft.sites;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.log.Log;
import com.caversoft.sites.settings.StructureSettings;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.settings.SiteOptionsPanelController;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import one.util.streamex.EntryStream;
import org.apache.commons.lang3.concurrent.ConcurrentUtils;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * Stores and controls sites loaded for structures.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = SiteController.class)
@WorkspaceMember(uuid = "474bd871-801f-4a5c-a0f7-faed7c1e41a5", dependecies = {"com.caversoft.loader.LoaderController"})
public class SiteController implements StructureListener, WorkspaceListener {

    private final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    
    private static final String LIBRARIES_DIR = "libraries";
    private static final String CSA_DIR_PATH = LIBRARIES_DIR + File.separator + "csa";
    private static final String LIGASITE_DIR_PATH = LIBRARIES_DIR + File.separator + "ligasite";
    
    public static final String DEFAULT_CSA_NAME = "CSA_2_0_121113.dat"; // should be synced with resources.csa/...dat file
    public static final String DEFAULT_LIGASITE_NAME = "ligasite_9-7.csv"; // should be synced with resources.ligasite/...csv file
    
    private final Log log = new Log(SiteController.class);
    
    /**
     * Stores sites for currently loaded structures.
     * TODO it might be necessary to split sites into loadedSites and addedSites
     */
    private final Map<Structure, Set<Site>> sites = new HashMap<>();
    /**
     * Whether sites were loaded for structures.
     */
    private final Map<Structure, Boolean> sitesLoaded = new HashMap<>();
    /**
     * Last used sites for all loaded structures.
     * TODO rename to currentSites
     */
    private final Map<Structure, Site> lastUsedSites = new HashMap<>();
    /**
     * Currently used site. TODO remove
     */
    private Site currentSite = null;
    /**
     * Active binding site visibility flag.
     */
    private boolean currentSiteVisibile = false;
    /**
     * Registered listeners for structure events.
     */
    private final List<SiteListener> siteListeners = new ArrayList<>();
    /**
     * Additional site providers.
     */
    private final List<SiteProvider> providers = new ArrayList<>();
    /**
     * Last generated site IDs for structures.
     */
    private final Map<Structure, Integer> sitesIds = new HashMap<>();

    public SiteController() {
        init();
    }

    private void init() {
        structureController.addStructureListener(this);
    }
    
    /**
     * Generates a structure unique site ID.
     * 
     * @param structure
     * 
     * @return 
     */
    public int generateSiteId(Structure structure) {
        if (structure == null) {
            throw new IllegalArgumentException("structure is null");
        }
        
        if (!sitesIds.containsKey(structure)) {
            sitesIds.put(structure, 0);
        }
        
        int id = sitesIds.get(structure) + 1;
        sitesIds.put(structure, id);
        
        return id;
    }

    /**
     * Returns all known binding sites for the structure. Binding sites are
     * <b>not</b> loaded. Instead, it is supposed that the sites were loaded
     * before.
     * 
     * @param structure
     * 
     * @return list of all known binding sites for the structure
     */
    public List<Site> getSites(Structure structure) {
        Set<Site> structureSites = sites.get(structure);
        if (structureSites == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(structureSites);
    }
    
    public boolean hasSites(Structure structure) {
        return !getSites(structure).isEmpty();
    }
    
    /**
     * Returns all known binding sites for the structure. Binding sites are
     * loaded from local files (CSA, LigASite) and also from Internet (UniProt).
     * Loaded sites are cached.
     * 
     * @param structure
     * 
     * @return list of all known binding sites for the structure
     */
    public Future<List<Site>> getOrLoadSites(Structure structure) {
        return getOrLoadSites(structure, null);
    }
    
    /**
     * Returns all known binding sites for the structure. Binding sites are
     * loaded from local files (CSA, LigASite) and also from Internet (UniProt).
     * Loaded sites are cached.
     * 
     * @param structure
     * @param l listener, the event {@link SiteLoadListener#sitesLoadFailed()}
     * is never fired
     * 
     * @return list of all known binding sites for the structure as
     * <b>non-cancelable</b> future.
     */
    public Future<List<Site>> getOrLoadSites(Structure structure, SiteLoadListener l) {
        if (wereSitesLoaded(structure)) {
            List<Site> structureSites = new ArrayList<>(sites.get(structure));
            // notify the listener
            if (l != null) {
                l.sitesLoaded(structureSites);
            }
            return ConcurrentUtils.constantFuture(structureSites);
        }
        
        // load sites
        Set<Site> oldStructureSites = sites.get(structure);
        if (oldStructureSites == null) {
            oldStructureSites = Collections.emptySet();
        }
        Set<Site> structureSites = new TreeSet<>(oldStructureSites);
        sites.put(structure, structureSites);
        sitesLoaded.put(structure, true);

        // load from HDD
        if (structure.getPDBId() != null) {
            List<Site> localSites = new ArrayList<>();
            localSites.addAll(loadCSASites(structure));
            localSites.addAll(loadLigASiteSites(structure));
            structureSites.addAll(localSites);          
            // let listeners know about new sites
            for (Site site : localSites) {
                fireSiteAdded(site);
            }
        } else {
            log.info("PDB ID not found for structure " + structure.getName());
        }

        // load from Internet
        Future<List<Site>> futureSites = loadSites(structure, new SiteLoadListener() {
            @Override
            public void sitesLoaded(List<Site> sites) {
                structureSites.addAll(sites);
                if (l != null) {
                    l.sitesLoaded(new ArrayList<>(structureSites));
                }
                // let listeners know about new sites
                for (Site site : sites) {
                    fireSiteAdded(site);
                }
            }

            @Override
            public void sitesLoadFailed() {
                log.warn("Failed to load UniProt sites.");
                if (l != null) {
                    l.sitesLoaded(new ArrayList<>(structureSites));
                }
            }
        });

        return new SitesFuture(structureSites, futureSites);
    }
    
    public boolean wereSitesLoaded(Structure structure) {
        return sitesLoaded.get(structure);
    }
    
    private static class SitesFuture implements Future<List<Site>> {

        List<Site> sites = new ArrayList<>();
        Future<List<Site>> futureSites;

        public SitesFuture(Set<Site> sites, Future<List<Site>> futureSites) {
            this.sites.addAll(sites);
            this.futureSites = futureSites;
        }
        
        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            throw new UnsupportedOperationException("Operation can not be cancelled.");
        }

        @Override
        public boolean isCancelled() {
            throw new UnsupportedOperationException("Operation can not be cancelled.");
        }

        @Override
        public boolean isDone() {
            return futureSites.isDone();
        }

        @Override
        public List<Site> get() throws InterruptedException, ExecutionException {
            sites.addAll(futureSites.get());
            Collections.sort(sites);
            return sites;
        }

        @Override
        public List<Site> get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
            sites.addAll(futureSites.get(timeout, unit));
            Collections.sort(sites);
            return sites;
        }
        
    }
    
    /**
     * Adds a new site for the structure. TODO Sites (CSA, LigASite, UniProt)
     * <b>will not</b> be loaded if they were not loaded before.
     *
     * @param structure
     * @param site
     * @param l
     * 
     * @return <b>non-cancelable</b> future.
     */
    public Future<Void> addSite(Structure structure, Site site, SiteLoadListener l) {
        return addSite(structure, site, false, l);
    }

    /**
     * Adds a new site for the structure. TODO Sites (CSA, LigASite, UniProt)
     * <b>will not</b> be loaded if they were not loaded before.
     *
     * @param structure
     * @param site
     */
    public void addSite(Structure structure, Site site) {
        // future is not necessary since sites will not be loaded
        addSite(structure, site, false, null);
    }
    
    /**
     * Adds a new site for the structure. The method is used also while loading
     * workspace.
     *
     * @param structure
     * @param site
     * @param loadSites whether to load sites from if there were no sites added
     * for the structure
     * 
     * @return <b>non-cancelable</b> future.
     */
    private Future<Void> addSite(Structure structure, Site site, boolean loadSites, SiteLoadListener l) {
        Set<Site> structureSites = sites.get(structure);
        
        if (structureSites == null) {
            if (loadSites) {
                CountDownLatch added = new CountDownLatch(1);

                // CSA and LigASite sites are loaded immediately
                Future<?> loaded = getOrLoadSites(structure, new SiteLoadListener() {
                    @Override
                    public void sitesLoaded(List<Site> sites) {
                        if (l != null) {
                            l.sitesLoaded(sites);
                        }
                        added.countDown();
                    }

                    @Override
                    public void sitesLoadFailed() {
                        // never happens
                    }
                });
                
                structureSites = sites.get(structure);
                structureSites.add(site);

                return new AddedFuture(loaded, added);
            } else {
                // create empty sites
                structureSites = new TreeSet<>();
                sites.put(structure, structureSites);
            }
        }
        
        if (l != null) {
            l.sitesLoaded(Collections.<Site>emptyList());
        }
        
        structureSites.add(site);
        fireSiteAdded(site);
        
        return ConcurrentUtils.constantFuture(null);
    }
    
    private static class AddedFuture implements Future<Void> {
        
        Future<?> sites;
        CountDownLatch added;
        boolean done = false;

        public AddedFuture(Future<?> sites, CountDownLatch added) {
            this.sites = sites;
            this.added = added;
        }
        
        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            throw new UnsupportedOperationException("Operation can not be cancelled.");
        }

        @Override
        public boolean isCancelled() {
            throw new UnsupportedOperationException("Operation can not be cancelled.");
        }

        @Override
        public boolean isDone() {
            return done;
        }

        @Override
        public Void get() throws InterruptedException, ExecutionException {
            added.await();
            done = true;
            return null;
        }

        @Override
        public Void get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
            added.await(timeout, unit);
            done = true;
            if (sites.isDone()) {
                return null;
            } else {
                throw new TimeoutException();
            }
        }
        
    }

    /**
     * Removes sites for given structure, typically used when removing the
     * structure.
     *
     * @param structure removed structure
     */
    public void removeSites(Structure structure) {
        sites.remove(structure);
    }

    /**
     * Removes sites for given structure and source.
     *
     * @param structure removed structure
     * @param source sites source
     */
    public void removeSites(Structure structure, SiteSource source) {
        Set<Site> ss = sites.get(structure);
        if (ss == null) {
            return;
        }
        removeSites(ss, source);
    }

    /**
     * Removes all sites that were loaded from CSA databases. Custom sites are
     * retained.
     */
    public void removeAllCSASites() {
        sites.values().forEach(ss -> {
            removeSites(ss, SiteSource.CSA);
        });
    }
    
    private void removeSites(Set<Site> site, SiteSource source) {
        site.removeIf(s -> s.getSource() == source);
    }

    public void removeAllSites() {
        sites.clear();
    }

    public void setLastUsedSite(Structure structure, Site site) {
        lastUsedSites.put(structure, site);
    }

    public Site getLastUsedSite(Structure structure) {
        return lastUsedSites.get(structure);
    }

//    public void setActiveBindingSite(BindingSite bindingSite) {
//        // creates a copy of given binding site
//        BindingSite bs = new BindingSite(bindingSite);
//        activeBindingSite = bs;
//        recalculateBindingSitePosition();
//    }
    
    /**
     * Gets currently active binding site.
     *
     * @return
     */
    public Site getCurrentSite() {
        return currentSite;
    }
    
    /**
     * Sets given binding site as current (currently used).
     *
     * @param site
     */
    public void setCurrentSite(Site site) {
        currentSite = site;
        recalculateCurrentSitePosition();
    }

    public boolean isCurrentSiteVisible() {
        return currentSiteVisibile;
    }

    public void setCurrentSiteVisible(boolean visible) {
        this.currentSiteVisibile = visible;
    }

    public void setCurrentSiteAbsolutePosition(Vector3f position) {
        if (currentSite != null) {
            currentSite.removeItems();
            currentSite.setPosition(position);
            fireCurrentSiteChanged(currentSite);
        }
    }

    /**
     * Forces binding site position recalculation. The position is calculated
     * regarding the current snapshot in case of MD.
     */
    public void recalculateCurrentSitePosition() {
        if (currentSite != null) {
            currentSite.calculatePosition();
            fireCurrentSiteChanged(currentSite);
        }
    }

    /**
     * Converts a site record into a site.
     *
     * @param siteRecord site record
     * @param externalSiteId id of the site.
     * @param structure structure, to which the site belongs
     * @return site for structure
     */
    public Site convertToSite(SiteRecord siteRecord, int externalSiteId, Structure structure) {
        Site bs = new Site(structure, siteRecord.getSource());
        bs.setExternalId(externalSiteId);
        for (ResidueRecord residueRecord : siteRecord.getResidueRecords()) {
            // finds the residue in the structure, adds the residue to the site
            for (Chain m : structure.getChains()) {
                if (m.getIdentifier().equals(residueRecord.getChainIdentifier())) {
                    for (Residue r : m.getResidues()) {
                        if (r.getSequenceNumber() == residueRecord.getSequenceNumber()) {
                            bs.addResidue(r);
                        }
                    }
                }
            }
        }
        if (bs.isEmpty()) {
            log.error("Site " + bs + " for structure " + structure.getName() + " is empty: " + bs.getDescription());
        }
        return bs;
    }

    public static File getCSADir() {
        Configuration c = Lookup.getDefault().lookup(Configuration.class);
        
        File caverDir = new File((String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR));
        return new File(caverDir, CSA_DIR_PATH);
    }
    
    public static File getLigASiteDir() {
        Configuration c = Lookup.getDefault().lookup(Configuration.class);
        
        File caverDir = new File((String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR));
        return new File(caverDir, LIGASITE_DIR_PATH);
    }
    
    /**
     * Get stream of selected CSA database.
     *
     * @return
     * @throws FileNotFoundException
     */
    private InputStream getCSAStream() throws FileNotFoundException, Exception {
        String selectedCSALib = SiteOptionsPanelController.getSelectedCSALibrary();

        // default database is set
        if (selectedCSALib.toLowerCase().equals("default")) {
            return SiteController.class.getResourceAsStream("/resources/csa/" + DEFAULT_CSA_NAME);
        } else {
            File csaDir = getCSADir();
            
            if (!csaDir.exists()) {
                throw new FileNotFoundException(String.format("The directory '%s' hasn't been found!", csaDir.getAbsolutePath()));
            }

            // try looking for a selected database
            for (File file : csaDir.listFiles()) {
                if (file.isFile()) {
                    if (file.getName().contains(selectedCSALib)) {
                        return new FileInputStream(file);
                    }
                }
            }
        }

        throw new Exception(String.format("Couldn't read '%s' CSA library!", selectedCSALib));
    }

    /**
     * Get stream of selected LigASite database.
     *
     * @return
     * @throws FileNotFoundException
     */
    private InputStream getLigASiteStream() throws FileNotFoundException, Exception {
        String selectedLigASiteLib = "ligasite_9-7.csv"; // (String) configuration.getParameter(Configuration.PARAM_SELECTED_LIGASITE_LIBRARY);

        // default database is set
        if (selectedLigASiteLib.toLowerCase().equals("default")) {
            return SiteController.class.getResourceAsStream("/resources/csa/" + DEFAULT_LIGASITE_NAME);
        } else {
            File lasDir = getLigASiteDir();
            
            if (!lasDir.exists()) {
                throw new FileNotFoundException(String.format("The directory '%s' hasn't been found!", lasDir.getAbsolutePath()));
            }

            // try looking for a selected database
            for (File file : lasDir.listFiles()) {
                if (file.isFile()) {
                    if (file.getName().contains(selectedLigASiteLib)) {
                        return new FileInputStream(file);
                    }
                }
            }
        }

        throw new Exception(String.format("Couldn't read '%s' LigASite library!", selectedLigASiteLib));
    }

    /**
     *
     * @param forceRewrite
     */
    public void restoreCSADatabase(boolean forceRewrite) {
        File csaDir = getCSADir();

        if (!csaDir.exists()) {
            csaDir.mkdirs();
        }

        File csaFile = new File(csaDir, DEFAULT_CSA_NAME);
        if (!csaFile.exists() || forceRewrite) {
            ResourceUtils.saveResourceAs(SiteController.class, "/resources/csa/" + DEFAULT_CSA_NAME, csaFile);
        }
    }

    /**
     *
     * @param forceRewrite
     */
    public void restoreLigASiteDatabase(boolean forceRewrite) {
        File lasDir = getLigASiteDir();

        if (!lasDir.exists()) {
            lasDir.mkdirs();
        }

        File lasFile = new File(lasDir, DEFAULT_LIGASITE_NAME);
        if (!lasFile.exists() || forceRewrite) {
            ResourceUtils.saveResourceAs(SiteController.class, "/resources/ligasite/" + DEFAULT_LIGASITE_NAME, lasFile);
        }
    }
    
    /**
     * Finds known binding sites based on the given structure's PDB code.
     *
     * @param structure
     * @return set of known binding sites
     */
    private List<Site> loadCSASites(Structure structure) {
        if (!SiteOptionsPanelController.isCSALibraryUsed()
                || structure.getPDBId() == null) {
            return Collections.emptyList();
        }
        
        // reads the local file with all the binding sites for all known proteins
        InputStream is;
        try {
            is = getCSAStream();
        } catch (Exception ex) {
            Dialogs.csaLibraryNotFound();
            return reloadDefaultCSA(structure);
        }
        
        List<Site> bindingSites = new ArrayList<>();
        Site bindingSite = null;
        String line = "";
        int lineCounter = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            // skip header, because it just describes the meaning of symbols in next lines
            reader.readLine();
            
            // each line contains the information about one residue of some binding site
            int[] commas = new int[5];
            while (null != (line = reader.readLine())) {
                lineCounter++;

                // array of parsed values of each line - 5 interesting values divided by ","
                // we are interested only in first 5 commas from 7 total
                int idx = 0;
                int count = 0;
                while (count < 5) { // && i < line.length(), we need 5 commas anyway
                    if (line.charAt(idx) == ',') {
                        commas[count] = idx;
                        count++;
                    }
                    idx++;
                }
                
                // column 0 contains the PDB ID of the protein
                String pdbCode = line.substring(0, commas[0]);
                if (!pdbCode.toLowerCase().equals(structure.getPDBId().toLowerCase())) {
                    continue;
                }
                // column 1 contains the number of the binding site inside protein (can have more)
                int siteNumber = Integer.valueOf(line.substring(commas[0] + 1, commas[1]));
                // column 4 contains the PDB sequence number of the residue
                int sequenceNumber = Integer.valueOf(line.substring(commas[3] + 1, commas[4]));
                // column 3 contains the ID of chain (molecule) of the residue
                String chainIdentifier = line.substring(commas[2] + 1, commas[3]);

                if (bindingSite == null || bindingSite.getExternalId() != siteNumber) {
                    if (bindingSite != null && !bindingSite.isEmpty()) {
                        bindingSites.add(bindingSite);
                    }
                    
                    // create a new active site                    
                    bindingSite = new Site(structure, SiteSource.CSA);
                    bindingSite.setExternalId(siteNumber);
                }
                // adds the residue sequence number into the Binding Site object
                Residue r = structure.findResidue(chainIdentifier + ":" + sequenceNumber);

                if (r == null) {
                    log.warn(String.format("Could not find residue %d in chain %s.", sequenceNumber, chainIdentifier));
                } else {
                    bindingSite.addResidue(r);
                }
            }
            if (bindingSite != null) {
                if (!bindingSite.isEmpty()) {
                    // adds the new binding site into the set of all binding sites of the structure
                    bindingSites.add(bindingSite);
                } else {
                    log.warn("Skipped binding site #" + bindingSite.getExternalId() + " since it was empty.");
                }
            }
        } catch (IOException ex) {
            log.error("Error reading CSA database", ex);
            return Collections.emptyList();
        } catch (RuntimeException ex) { // including NumberFormatException
            log.error("Error finding CSA binding sites", ex);
            Dialogs.csaLibraryParsingFailed("error at line " + lineCounter + ": " + line);
            restoreCSADatabase(true);
            return reloadDefaultCSA(structure);
        }
        
        // returns the set of binding sites for the given structure
        return bindingSites;
    }

    private List<Site> reloadDefaultCSA(Structure structure) {
        // if error happens then try loading the default library
        SiteOptionsPanelController.setSelectedCSALibrary(StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY_DEFAULT_VALUE);

        return loadCSASites(structure);
    }

    /**
     * Finds known binding sites based on the given structure's PDB code.
     *
     * @param structure
     * @return set of known binding sites
     */
    private List<Site> loadLigASiteSites(Structure structure) {
        if (!SiteOptionsPanelController.isLigASiteLibraryUsed()
                || structure.getPDBId() == null) {
            return Collections.emptyList();
        }
        
        // reads the local file with all the binding sites for all known proteins
        InputStream is;
        try {
            is = getLigASiteStream();
        } catch (Exception ex) {
            Dialogs.ligasiteLibraryNotFound();
            return Collections.emptyList(); /*reloadDefaultCSA(structure)*/
        }

        List<Site> bindingSites = new ArrayList<>();
        Site bindingSite = null;
        String line = "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            // skip header, because it just describes the meaning of symbols in next lines
            reader.readLine();
            // each line contains the information about one residue of some binding site
            while (null != (line = reader.readLine())) {
                // array of parsed values of each line - 5 interesting values divided by ","
                String[] data = line.split(",", 6);
                // data[0] contains the PDB ID of the apo-protein
                String pdbCode = data[0].trim();
                if (!pdbCode.toLowerCase().equals(structure.getPDBId().toLowerCase())) {
                    continue;
                }

                int siteNumber = bindingSites.size() + 1; // generateSiteId(structure);

                // data[1] contains the PDB 3 letters name + sequence number of the residue
                int sequenceNumber = Integer.valueOf(data[1].substring(3));

                if (bindingSite == null || bindingSite.getExternalId() != siteNumber) {                    
                    if(bindingSite != null && !bindingSite.isEmpty()) {
                        bindingSites.add(bindingSite);
                    }
                    // create a new active site                    
                    bindingSite = new Site(structure, SiteSource.LIGASITE);
                    bindingSite.setExternalId(siteNumber);                                                        
                }
                // adds the residue sequence number into the Binding Site object
                Residue r = structure.findResidue(structure.getChains().get(0).getIdentifier() + ":" + Integer.toString(sequenceNumber));

                if (r == null) {
                    throw new RuntimeException(String.format("Could not find residue '%s'! Switching to default.", sequenceNumber));
                } else {
                    bindingSite.addResidue(r);
                }
            }
            if (bindingSite != null) {
                // adds the new binding site into the set of all binding sites of the structure
                bindingSites.add(bindingSite);
            }
        } catch (IOException ex) {
            log.error("Error reading LigASite database", ex);
            return Collections.emptyList();
        } catch (RuntimeException ex) { // including NumberFormatException
            log.error("Error finding LigASite binding sites", ex);
            Dialogs.ligasiteLibraryParsingError(ex);
            return bindingSites; /*reloadDefaultCSA(structure)*/
        }
        
        // returns the set of binding sites for the given structure
        return bindingSites;
    }

    private Future<List<Site>> loadSites(Structure structure, SiteLoadListener l) {
        // AJ: Disabled in version 2.0
//        if (!SiteOptionsPanelController.isUniprotLibraryUsed()) {
            return ConcurrentUtils.constantFuture(Collections.<Site>emptyList());
//        }
        
//        Callable<List<Site>> c = new Callable<List<Site>>() {
//            @Override
//            public List<Site> call() throws Exception {
//                List<SiteRecord> records = new ArrayList<>();
//                for (SiteProvider provider : providers) {
//                    records.addAll(provider.getSites(structure));
//                }
//                
//                List<Site> sites = new ArrayList<>();
//                for (SiteRecord record : records) {            
//                    Site site = new Site(structure, SiteSource.UNIPROT); 
//                    site.setExternalId(records.indexOf(record) + 1);
//                    for (ResidueRecord rr : record.getResidueRecords()) {
//                        String rname = rr.getChainIdentifier() + ":" + rr.getSequenceNumber();
//                        Residue r = structure.findResidue(rname);
//                        if (r != null) {
//                            site.addResidue(r);
//                        } else {
//                            log.warn("UniProt residue " + rname + " not found in structure "
//                                    + structure.getName());
//                        }
//                    }
//
//                    if (!site.isEmpty()) {
//                        sites.add(site);
//                    }
//                }
//                
//                return sites;
//            }
//        };
//        
//        FutureTask<List<Site>> future = new FutureTask<>(c);
//        
//        RequestProcessor rp = new RequestProcessor("CA-UniProt", 1, true);
//        RequestProcessor.Task task = rp.create(future);
//        
//        task.addTaskListener(t -> {
//            // fire events on EDT
//            WindowManager.getDefault().invokeWhenUIReady(() -> {
//                try {
//                    l.sitesLoaded(future.get());
//                } catch (InterruptedException ex) {
//                    // never happens, cancellation is not supported
//                } catch (ExecutionException ex) {
//                    l.sitesLoadFailed();
//                }
//            });
//        });
//        task.schedule(0);
//
//        return future;
    }

    @Override
    public void structureAdded(StructureEvent e) {
        sitesLoaded.put(e.getStructure(), false);
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        sites.remove(e.getStructure());
        sitesLoaded.remove(e.getStructure());
        lastUsedSites.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableSites storableSitesData = new StorableSites();
        
        // set last binding site
        if (currentSite != null) {
            setLastUsedSite(currentSite.getStructure(), currentSite);
        }
        
        // save all binding sites
        storableSitesData.sites = new HashMap<>();
        sites.forEach((s, sSites) -> {
            // get storable structure previously saved by LoaderController
            StorableStructure storableStructure = context.getStorable(s, StorableStructure.class);
            if (storableStructure == null) {
                // the workspace does not hold this structure (it was removed): nothing is written for it
                log.info("Sites not saved. Structure missing " + nameOf(s));
                return;
            }
            List<StorableSite> storableSites = sSites.stream()
                    .map(StorableSite::new)
                    .collect(Collectors.toList());
            
            storableSitesData.sites.put(storableStructure, storableSites);
            
            // AJ: not used, add storable site to the save context
            //context.addStorable(site, storableSite);
        });
        
        // save last used sites
        storableSitesData.lastUsedSites = new HashMap<>();
        lastUsedSites.forEach((s, site) -> {
            // get storable structure previously saved by LoaderController
            StorableStructure structure = context.getStorable(s, StorableStructure.class);
            if (structure == null) {
                // the workspace does not hold this structure (it was removed): nothing is written for it
                log.info("Last used site not saved. Structure missing " + nameOf(s));
                return;
            }
            storableSitesData.lastUsedSites.put(structure, new StorableSite(site));
        });
        
        // save sites loaded flags
        storableSitesData.sitesLoaded = EntryStream.of(sitesLoaded)
                // no flag for a structure the workspace does not hold
                .filterKeys(s -> {
                    boolean held = context.getStorable(s, StorableStructure.class) != null;
                    if (!held) {
                        log.info("Sites loaded flag not saved. Structure missing " + nameOf(s));
                    }
                    return held;
                })
                .mapKeys(s -> context.getStorable(s, StorableStructure.class))
                .toMap();
        
        return storableSitesData;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableSites storableSitesObj = (StorableSites) data;
        
        EventQueueUtils.invokeAndWait(() -> {
            // remove previous sites
            removeAllSites();
            // reset site IDs
            sitesIds.clear();
            // reset sites loaded flags, structures are already loaded
            sitesLoaded.entrySet().forEach(sl -> sl.setValue(false));
            
            // load all sites
            Map<StorableStructure, List<StorableSite>> storableSites = storableSitesObj.sites;
            if (storableSites != null) {
                // it would not make sense to load sites when there would be not structure
                storableSites.forEach((storableStructure, storableStructureSites) -> {
                    // get structure previously loaded by LoaderController
                    Structure structure = context.getObject(storableStructure, Structure.class);
                    if (structure == null) {
                        // structure may not have been loaded, missing sources or error
                        log.info("Sites not loaded. Structure missing " + nameOf(storableStructure));
                        return;
                    }
                    
                    Map<StorableSite, Site> structureSites = new HashMap<>();
                    for (StorableSite storableSite : storableStructureSites) {
                        // restore site for each storable site associated with the structure
                        Site site = new Site(/*generateSiteId(structure), */structure, storableSite.source);
                        site.setExternalId(storableSite.externalId);
                        site.setAtoms(storableSite.getAtoms(structure));
                        site.setResidues(storableSite.getResidues(structure));
                        site.setPosition(storableSite.position);
                        structureSites.put(storableSite, site);
                        // add site to controller
                        addSite(structure, site);
                        // add site to the load context
                        //context.addObject(storableSite, site);
                    }
                    
                    if (storableStructureSites.isEmpty()) {
                        // init empty sites if no there were no sites
                        sites.put(structure, new TreeSet<>());
                    }
                });
            }
            
            // load last used sites
            Map<StorableStructure, StorableSite> bindingSites = storableSitesObj.lastUsedSites;
            if (bindingSites != null) {
                for (Map.Entry<StorableStructure, StorableSite> lastUsedSite : bindingSites.entrySet()) {
                    // get structure previously loaded by LoaderController
                    Structure structure = context.getObject(lastUsedSite.getKey(), Structure.class);
                    if (structure == null) {
                        // structure may not have been loaded, missing sources or error
                        log.info("Last used sites not loaded. Structure missing " + nameOf(lastUsedSite.getKey()));
                        continue;
                    }
                    
                    StorableSite loadedSite = lastUsedSite.getValue();
                    if (!loadedSite.atomIdefs.isEmpty() || !loadedSite.residueIdefs.isEmpty()) {
                        Site site = new Site(/*generateSiteId(structure), */structure, loadedSite.source);
                        site.setExternalId(loadedSite.externalId);
                        site.setAtoms(loadedSite.getAtoms(structure));
                        site.setResidues(loadedSite.getResidues(structure));
                        site.setPosition(loadedSite.position);
                        setLastUsedSite(structure, site);
                    }
                }
            }
            
            // load sites loaded flags
            if (!storableSitesObj.sitesLoaded.isEmpty()) {
                storableSitesObj.sitesLoaded.forEach((ss, loaded) -> {
                    // get structure previously loaded by LoaderController
                    Structure structure = context.getObject(ss, Structure.class);
                    if (structure == null) {
                        // structure may not have been loaded, missing sources or error
                        log.info("Sites loaded flag not loaded. Structure missing " + nameOf(ss));
                        return;
                    }
                    sitesLoaded.put(structure, loaded);
                });
            }
        });
    }
    
    /**
     * The name of the structure a saved entry belongs to, for the log. A file saved after a structure was removed may
     * hold an entry with no structure at all.
     */
    private static String nameOf(StorableStructure storableStructure) {
        return storableStructure == null ? "(entry saved without a structure)" : storableStructure.name;
    }

    /** The name of the structure an entry held in memory belongs to, for the log of a save. */
    private static String nameOf(Structure structure) {
        return structure == null ? "(entry held without a structure)" : structure.getName();
    }

    public void addSiteProvider(SiteProvider provider) {
        providers.add(provider);
    }
    
    public void removeSiteProvider(SiteProvider provider) {
        providers.remove(provider);
    }
    
    /* Event Handling *********************************************************/
    /**
     * Adds a site event listener to the collection of listeners.
     *
     * @param listener given structure event listener to be added
     */
    public void addSiteListener(SiteListener listener) {
        siteListeners.add(listener);
    }

    public void removeSiteListener(SiteListener listener) {
        siteListeners.remove(listener);
    }
    
    private void fireSiteAdded(Site site) {
        for (SiteListener listener : siteListeners) {
            listener.siteAdded(site);
        }
    }
    
    private void fireSiteRemoved(Site site) {
        for (SiteListener listener : siteListeners) {
            listener.siteRemoved(site);
        }
    }
    
    /**
     * Lets all the registered listeners know, that currently used site has been
     * changed.
     *
     * @param site current site
     */
    private void fireCurrentSiteChanged(Site site) {
        for (SiteListener listener : siteListeners) {
            listener.currentSiteChanged(site);
        }
    }
    
}
