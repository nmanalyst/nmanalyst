/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.compnma.api;

import algorithms.clustering.Clusters;
import caver.CalculationSettings;
import caver.Printer;
import caver.api.MovingAtomsFromMemory;
import caver.api.Resources;
import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMAResult;
import caver.ui.CalculationException;
import caver.util.FileOperations;
import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.caverapi.caver3.api.MultipleFrameProvider;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.caversoft.configuration.Configuration;
import javax.swing.JFileChooser;
import org.openide.util.Lookup;
import com.caversoft.log.Log;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.NMAController;

/**
 *
 * @author Guest
 */
public class Compnma {
   private static Log log = new Log(Compnma.class);
    
    private static Map<NMAResult, MovingAtomsFromMemory> mTRtoMA = new HashMap<>();
    private static Map<NMAResult, CalculationSettings> mNRtoCS = new HashMap<>();
    private static Map<NMAResult, Clusters> mTRtoCT = new HashMap<>();
    private static Map<NMAResult, MultipleFrameProvider> mTRtoMFP = new HashMap<>();
    
    /**
     * Important files for STATISTICS visualization.
     */
    public static final String CAVER_3_DIR = "caver3";
    public static final String COMPNMA_DIR = "compnma";
    public static final String BIN_DIR = "bin";
    public static final String ANALYSIS_DIR = "analysis";
    public static final String SUMMARY_FILE = "summary.txt";
    public static final String CONFIG_FILE = "config.txt";
    public static final String LOG_FILE = "log.txt";
    public static final String DATA_DIR = "data";
    /**
     * Parameter names for configuration.
     */
    public static final String PARAM_COMPNMA_HOME_DIR = "COMPNMA_HOME_DIR";
    public static final String PARAM_COMPNMA_DOWNLOAD_DIR = "COMPNMA_DOWNLOAD_DIR";
    public static final String PARAM_COMPNMA_CONFIG_FILE = "COMPNMA_CONFIG_FILE";

    // Example of output (or input?) file
    public static final String NMA_CHARACTERISTICS = "nma_characteristics.csv";


//    public VoronoiDiagram computeVoronoi(MovingAtoms ma, SnapId snap, CalculationSettings cs) {
//        MolecularSystem ms = ma.getMolecularSystem(snap);
//
//        List<Sphere> spheres = ms.getSpheres();
//
//        Launcher l = new Launcher(cs, true);
//        //l.shatterUpdate(spheres);
//
//        VoronoiDiagram vd = l.constructVoronoiDiagram(spheres);
//
//        return vd;
//    }

    /**
     * Initilizes CAVER 3 module, .e.g., creates own directory structure,
     * installs config.txt and other resources.
     */
    public static void init() {
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

        File homeDir = new File((String) configuration.getParameter(PARAM_COMPNMA_HOME_DIR));
        if (!homeDir.exists() || !homeDir.isDirectory()) {
            return;
        }

        File compnmaDir = new File(homeDir, COMPNMA_DIR);
        if (!compnmaDir.exists()) {
            compnmaDir.mkdirs();
        }
        
        File binDir = new File(compnmaDir, BIN_DIR);
        if (!binDir.exists()) {
            binDir.mkdir();
        }

//        if (!new File(compnmaDir, CONFIG_FILE).exists()
//                || NMAOptionsPanelController.getRestoreConfigOnStart()) {
//            Compnma.restoreConfig();
//        }

        List<String> resources = new ArrayList<>();
//        resources.add(Resources.ATOM_RADII_CSV);
//        resources.add(Resources.BOTTLENECK_PALLETTE_PNG);
//        resources.add(Resources.BOTTLENECK_UNKNOWN_PNG);
//        resources.add(Resources.CAVER_PY);
//        resources.add(Resources.CITATION_TXT);
//        resources.add(Resources.PALLETTE_PNG);
//        resources.add(Resources.RADII_TCL);
//        resources.add(Resources.RGB_PY);
//        resources.add(Resources.SUMMARY_COMMENTS_TXT);
//        resources.add(Resources.TEXTS_PROPERTIES);
//        resources.add(Resources.UNKNOWN_PNG);
//        resources.add(Resources.VIEW_PY);
//        resources.add(Resources.VIEW_TCL);
//        resources.add(Resources.VIEW_PLUGIN_PY);
//        resources.add(Resources.VIEW_TIMELESS_PY);
//        resources.add(Resources.VIEW_TIMELESS_TCL);
//        resources.add(Resources.VMD_BAT);
//        resources.add(Resources.VMD_SH);
//        resources.add(Resources.VMD_LOAD_STRUCTURE_TCL);
//        resources.add(Resources.VMD_LOAD_STRUCTURES_TCL);
//        resources.add(Resources.VMD_TIMELESS_BAT);
//        resources.add(Resources.VMD_TIMELESS_SH);
//        resources.add(Resources.VOID_TEMPLATE_PY);
//        resources.add(Resources.ZONES_PY);

        for (String r : resources) {
            // must be called with some class in CAVER3 module or the resources has to be moved
            ResourceUtils.saveResourceAs(
                    CalculationSettings.class,
                    Resources.getBinResource(r),
                    new File(binDir, r));
        }
    }

    /**
     * Parse the directory name. Should be able to handle multi-platform paths.
     *
     * @param dir
     * @return
     */
    public static String getSafeName(File dir) {
        String dirName = dir.getName();

        if (dirName.contains(":")) {
            dirName = dirName.replace("\\", "/");

            if (dirName.contains("/")) {
                dirName = dirName.substring(dirName.lastIndexOf("/") + 1);
            }
        }

        return dirName;
    }

    /**
     *
     * @param result
     */
    public static void removeNMAResultFromStorage(NMAResult result) {
        mNRtoCS.remove(result);
            mTRtoCT.remove(result);
            mTRtoMA.remove(result);
        }

    /**
     * Check if a proper Compnma output directory has been chosen.
     *
     * @param dir directory
     * 
     * @return {@code true} if valid CAVER 3 output directory, {@code false}
     *   otherwise
     */
    public static boolean isValidCompnmaOutputDirectory(File dir) {

        File log = new File(dir, Compnma.LOG_FILE);
        if (!log.exists()) {
            return false;
        }

        File summary = new File(dir, Compnma.SUMMARY_FILE);
        if (!summary.exists()) {
            return false;
        }

        File data = new File(dir, Compnma.DATA_DIR);
        if (!data.exists()) {
            return false;
        }

        return true;
    }

    /**
     * Restores the factory default settings.
     */
    public static void restoreConfig() {
        InputStream in = Compnma.class.getResourceAsStream("/resources/data/viewer/config.txt");

        Compnma.loadConfig(in);
    }

    public static void loadConfig(File file) throws FileNotFoundException, IOException {
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            loadConfig(in);
        }
    }

    /**
     *
     * @param in
     */
    public static void loadConfig(InputStream in) {
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        File caverDir = new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
        
        try {
            Files.copy(in,
                    new File(caverDir, CONFIG_FILE).toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            System.err.println("caver3 restore config error");
        }
    }

    /**
     *
     * @param data
     * @param filepath
     */
    public static void saveTextDataToFile(String data, String filepath) {
        FileOutputStream fos;
        try {
            fos = new FileOutputStream(new File(filepath));
            fos.write(data.getBytes());
            fos.flush();
            fos.close();
        } catch (IOException ex) {
            System.err.println("compnma save config error");
        }
    }

    private static File getConfigFile() {
        Configuration c = Lookup.getDefault().lookup(Configuration.class);
        
        File caverDir = new File(
                (String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR),
                CAVER_3_DIR);
        
        return new File(caverDir, CONFIG_FILE);
    }

    /**
     * Updates the config.txt with provided data.
     *
     * @param data
     */
    public static void saveConfig(String data) {
        Compnma.saveTextDataToFile(data, getConfigFile().getAbsolutePath());
    }

    /**
     * Gets the current content of the config.txt
     *
     * @return content of config.txt
     */
    public static String getConfigData() {
        return Compnma.getFileContent(getConfigFile());
    }

    /**
     *
     * @param file
     * @return
     */
    public static String getFileContent(File file) {
        StringBuilder fileData = new StringBuilder();

        String line;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while ((line = reader.readLine()) != null) {
                fileData.append(line).append("\n");
            }
        } catch (FileNotFoundException ex) {
            Logger.getLogger(Compnma.class.getName()).log(Level.SEVERE, null, ex);
        } catch (IOException ex) {
            Logger.getLogger(Compnma.class.getName()).log(Level.SEVERE, null, ex);
        }

        return fileData.toString();
    }

    /**
     *
     * @param tr
     * @return
     */
    public static boolean isResultStoredInHelperObjects(NMAResult tr) {
        return mNRtoCS.containsKey(tr);
    }

    /**
     *
     * @param nmaResult
     * @param structure
     * 
     * @throws CalculationException
     */
    public static void fillHelperObjects(NMAResult nmaResult, Structure structure) throws CalculationException {
        Map<Integer, String> filenames = nmaResult.getFilenames();

        List<Integer> snapIDs = new ArrayList<>();

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        
        for (String file : filenames.values()) {
            snapIDs.add(structure.getSourceFileIndex(new File(file)));
        }
        
        File caverDir = new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);

        File outputDir = nmaResult.getComputationDirectory();
        File analysisDir = new File(outputDir, ANALYSIS_DIR);

        // copy current config.txt to the target directory
        File config = FileOperations.safeSub(outputDir, CONFIG_FILE);

        // read curret content from disk - could be modified from outside
        CompnmaSettings cs = CompnmaSettingsBuilder.initCompnmaSettings(caverDir, outputDir, new File(outputDir, CONFIG_FILE));
        cs.getDirs().setConfigFiles(config, new File(config, ".adv"));

        try {
            cs.readFile();
//            cs.setLoadClusterTree(true);
//            cs.setLoadTrajectory(true);
//            cs.setLoadNMAs(true);
//
//            // AVOID TO OVERRIDE OLD COMPUTED RESULT FILES BY LOADING!!!!!
//            cs.setGenerateSummary(false);
//            cs.setGenerateNMACharacteristics(false);
//            cs.setSaveErrorProfiles(false);
//            cs.setComputeErrors(false);
//            cs.setGenerateBottleneckHeatMap(false);
//            cs.setGenerateProfileHeatMaps(false);
//            cs.setGenerateTrajectory(false);
//            cs.setGenerateNMAProfiles(false);
//            cs.setGenerateHistograms(false);
//            cs.setSaveZones(false);
////            cs.setSaveCaverResults(false);
//            cs.setSaveTimes(false);
//            cs.setSaveClustersTimeless(false);
//            cs.setSaveIdsAndClusters(false);
//            cs.setSaveVisualization(false);
//            cs.setSaveWholeCustering(false);
//
//            // DO NOT START CLUSTERING AGAIN!
//            cs.setReturnLoadedNMAsOnly(true);
//
//            // atoms to exclude from computation, e.g. waters
//            //Set<Integer> removeAtoms = new TreeSet<Integer>();
//            //removeAtoms.add(100); // PDB atom serial number
//            //cs.setAtomsForSimpleRemoval(removeAtoms);
//
//            Launcher launcher = new Launcher(cs, true);
//
//            if (cs.getDirs().getLogFile().exists()) {
//                cs.getDirs().getLogFile().delete();
//            }
//            Printer.setFile(cs.getDirs().getLogFile());
//            launcher.initializeLogging();
//
//            List<File> sources = new ArrayList<>(
//                    NMAController.getSnapshotSources(structure, snapIDs).values());
//            
//            // replace by your own class
//            //MovingAtomsProvider rmd = new MultipleFrameProvider(structure.getSources(), structure.getAllAtoms(), snapIDs, cs);
//            MultipleFrameProvider rmd = new MultipleFrameProvider(sources, structure.getAllAtoms(), snapIDs, cs);
//
//            MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
//
//
//            // runs the computation
//            launcher.run(ma);
//
//            //ClustersOfNMAs clusters =
//            launcher.getClusters();
//
//            List<NMA> allNMAs = launcher.getLoadedNMAs();
//
//            if (allNMAs.isEmpty()) {
//                return;
//            }
//
//            File idsAndClusters = new File(analysisDir, IDS_AND_CLUSTERS);
//            Map<Integer, ClusterIdPriorityEntry> clusterIdsMapping = CompnmaParser.parseIdsAndClusters(idsAndClusters);
//
//            // nacist nma_characteristics.csv
//            File nmaCharacteristicsFile = new File(analysisDir, TUNNEL_CHARACTERISTICS);
//            List<NMACharacteristicsEntry> characteristics = StatisticsParser.parseNMACharacteristicsData(structure, nmaCharacteristicsFile, null);
//            Map<Integer, List<Integer>> nmaIndexes = getNMAPriorities(characteristics);
//
//            Clusters clusters = reconstructClusters(allNMAs, clusterIdsMapping, nmaIndexes);
//
//            mTRtoCS.put(nmaResult, cs);
//            mTRtoMA.put(nmaResult, ma);
//            mTRtoMFP.put(nmaResult, rmd);
//
//            //SortedSet<ClusterOfNMAs> clustersByPriorities = clusters.computePriorities();
//            mTRtoCT.put(nmaResult, clusters);
//            
        } catch (IOException ex) {
            log.error(ex);
        } catch (Exception ex) {
            log.error(ex);
            throw ex;
        } catch (Throwable t) {
            log.error(t.getLocalizedMessage());
            log.error(t);
        } finally {
            System.gc();
        }
    }

//    /**
//     * Run the Compnma computation process.
//     *
//     * @param nmaResult
//     * @param filenames
//     * @param atoms
//     * @param snapshots
//     * @param structureName
//     * @param params
//     * 
//     * @throws CalculationException
//     * @throws IOException
//     */
//    public void compute(NMAResult nmaResult,
//            List<File> filenames, // TODO change parameter to Map so that it is obvious that filenames correspond 1:1 to snapIDs
//            List<Atom> atoms,
//            List<Integer> snapshots,
//            CompnmaParams params,
//            String structureName) throws CalculationException, IOException, Exception {
//
//        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
//        File caverDir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
//        
//        File outputDir;
//        if (params.getPreferredTargetDir() != null && !params.getPreferredTargetDir().equals(caverDir)) {
//            outputDir = FileOperations.safeSub(params.getPreferredTargetDir(), getUniqueOutDirName(structureName));
//        } else {
//            outputDir = FileOperations.safeSub(caverDir, getUniqueOutDirName(structureName));
//        }
//
//        // copy current config.txt to the target directory
//        File config = FileOperations.safeSub(outputDir, CONFIG_FILE);
//
//        // read curret content from disk - could be modified from outside
//        CalculationSettings cs = CompnmaSettingsBuilder.initCalculationSettings(
//                caverDir, outputDir, new File(caverDir, CONFIG_FILE));
//        cs.readFile();
//
//        // set the destination to current config.txt file
//        cs.getDirs().setConfigFiles(config, new File(config.getAbsoluteFile() + ".adv"));
//
//        // update current values from ChannelComputationTopComponent
//        cs = CompnmaSettingsBuilder.convert(params, cs);
//
//        // if reload of last computed data is performed
//        if (cs.loadNMAs() || cs.loadClusteringTree()) {
//            if (params.getLastComputationDir() != null) {
//                // have to copy the "data" folder from previous result folder
//                File sourceDataDir = new File(params.getLastComputationDir(), "data");
//                File targetDataDir = new File(outputDir, "data");
//
//                // xjurc: changed
////                FileOperations.copyDirs(sourceDataDir, targetDataDir);
//                FileUtils.copyDirectory(sourceDataDir, targetDataDir);
//            }
//        }
//
//        // stores the current root directory for further work
//        params.setLastComputationDir(outputDir);
//
//        // stores the config into result folder
//        CompnmaSettingsBuilder.write(config, cs);
//
//        String data = CompnmaSettingsBuilder.getConfigData(cs);
//        nmaResult.setCompnmaConfigData(data);
//        nmaResult.setComputationDirectory(outputDir);
//
//        // updates the global config file !!!WITHOUT any starting point definition
//        data = updateConfigDataByRemoving(data, "starting_point_coordinates");
//        data = updateConfigDataByRemoving(data, "starting_point_atom");
//        data = updateConfigDataByRemoving(data, "starting_point_residue");
//        data = updateConfigDataByRemoving(data, "exclude_residue_names");
//        data = updateConfigDataByRemoving(data, "include_residue_names");
//        data = updateConfigDataByRemoving(data, "exclude_residue_ids");
//        data = updateConfigDataByRemoving(data, "include_residue_ids");
//        data = updateConfigDataByRemoving(data, "exclude_atom_numbers");
//        data = updateConfigDataByRemoving(data, "include_atom_numbers");
//        Compnma.saveConfig(data);
//
//        try {
//            cs.readFile();
//            
//            cs.setSaveVisualization(false); // AJ: this is only Java option, not stored
//            cs.setSaveWholeCustering(false); // AJ: this is only Java option, not stored
//
////            for (int i = cs.getFirstFrame(); i < cs.getLastFrame() + 1; i++) {
////                nmaResult.getLoadedFrames().add(i - 1);
////            }
//
//            // atoms to exclude from computation, e.g. waters
//            //Set<Integer> removeAtoms = new TreeSet<Integer>();
//            //removeAtoms.add(100); // PDB atom serial number
//            //cs.setAtomsForSimpleRemoval(removeAtoms);
//
//            Launcher launcher = new Launcher(cs, true);
//
//            if (cs.getDirs().getLogFile().exists()) {
//                cs.getDirs().getLogFile().delete();
//            }
//            Printer.setFile(cs.getDirs().getLogFile());
//            launcher.initializeLogging();
//
//            // replace by your own class
//            MultipleFrameProvider rmd = new MultipleFrameProvider(filenames, atoms, snapshots, cs);
//
//            MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
//
//            // runs the computation
//            launcher.run(ma);
//
//            Clusters clusters = launcher.getClusters();
//
//            File analysisDir = new File(outputDir, ANALYSIS_DIR);
//            File idsAndClusters = new File(analysisDir, IDS_AND_CLUSTERS);
//            Map<Integer, ClusterIdPriorityEntry> clusterIdsMapping = CompnmaParser.parseIdsAndClusters(idsAndClusters);
//
//            // obtains result from launcher the object
//            fillResultFromLauncher(clusters, ma, rmd, nmaResult, cs, clusterIdsMapping, false);
//
//        } catch (CalculationException ex) {
//            throw ex;
//        } catch (IOException ex) {
//            log.error(ex);
//        } catch (Exception ex) {
//            log.error(ex);
//            throw ex;
//        } catch (Throwable t) {
//            log.error(t.getLocalizedMessage());
//            if (t instanceof OutOfMemoryError) {
//                throw (OutOfMemoryError) t;
//            }
//        } finally {
//            System.gc();
//        }
//    }
//    
//    public static String getUniqueOutDirName(String structureName) {
//        String strDate = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
//        return "out_" + strDate + "_" + structureName;
//    }
//    
//    /**
//     *
//     * @param launcher
//     * @param nmaResult
//     */
//    private void fillResultFromLauncher(Clusters clusters,
//            MovingAtomsFromMemory ma,
//            MultipleFrameProvider mfp,
//            NMAResult nmaResult,
//            CalculationSettings cs,
//            Map<Integer, ClusterIdPriorityEntry> clusterIds,
//            boolean append) {
//        
//        // storing for later NMA Detail computation
//        mTRtoCS.put(nmaResult, cs);
//        mTRtoMA.put(nmaResult, ma);
//        mTRtoMFP.put(nmaResult, mfp);
//
//        mTRtoCT.put(nmaResult, clusters);
//        Set<SnapId> snapshots = ma.getSnapshots();
//
//        // get all contact atoms of the given nma
//        if (clusters == null) {
//            System.out.println("no nmas found");
//            return;
//        } else {
//            System.out.println("Compnma found " + clusters.size() + " nmas.");
//        }
//
//        List<Integer> knownPriorities = new ArrayList<>();
//        for (Cluster c : clusters.getClusters()) {
//            if (!clusterIds.containsKey(c.getId().get())) {
//                continue;
//            }
//            int priority = clusterIds.get(c.getId().get()).getPriority();
//
//            if (!knownPriorities.contains(priority)) {
//                knownPriorities.add(priority);
//            }
//        }
//        Collections.sort(knownPriorities);
//
//        // each cluster will be the ResultingGroup
//        for (Cluster c : clusters.getClusters()) {
//            //cz.caver.model.nma.NMA cvNMA = new cz.caver.model.nma.NMA(cot.getId().get());
//            cz.caver.nma.model.NMA cvNMA;
//            if (append) {
//                cvNMA = nmaResult.getNMAById(c.getId().get());
//            } else {
//                if (!clusterIds.containsKey(c.getId().get())) {
//                    continue;
//                }
//
//                int priority = clusterIds.get(c.getId().get()).getPriority();
//
//                cvNMA = new cz.caver.nma.model.NMA(c.getId().get());
//                cvNMA.setPriority(priority);
//                
//                // coloring of nmas - green is with the highest priority
//                // TODO remove, colors are obtained according to coloring
////                cvNMA.setColor(ColorUtils.interpolateColor(Color.GREEN, Color.RED, (float) (knownPriorities.indexOf(priority) + 1) / knownPriorities.size())); // clusterIds.size()));
//
//                NMAColorController tcc = Lookup.getDefault().lookup(NMAColorController.class);
//                ColoringStrategy defaultStrategy = tcc.getDefaultColoringStrategy(NMAColorController.getDefault().UNIFORM_COLORING_TYPE);
//                ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
//                ColorScheme scheme = csm.getDefaultColorScheme(defaultStrategy);
//                // FIXME use color controller and color profile
////                cvNMA.setColor(scheme.getColors().get(priority));
//
//                if (cs != null) {
//                    cvNMA.setIncludedResiduesTypes(cs.getIncludeResiduesNamed());
//                }
//
//                cvNMA.setName(String.format("tun_cl_%03d_1", priority));
//                cvNMA.setNMAResult(nmaResult);
//            }
//
//            // get all tunnesl presented in a cluster sorted according to the snapshot number
//            //Map<FrameId, List<cz.caver.caver3.caver.nmas.NMA>> nmas = cot.getAllNMAsBySnapshots();
//            int snapId = cs.getFirstFrame() - 1;
//
//            for (SnapId s : snapshots) {
//                //if (!cvNMA.getNMAResult().getLoadedFrames().contains(snapId)) {
//                    List<caver.nmas.NMA> nmas = c.getNMAs(s);
//
//                    for (NMA t : nmas) {
//                        // converts C3 nma to CaverViewer
//                        // FrameId can start with arbitrary value!
//                        NMASnapshot ts = CompnmaToViewerConvertor.convert(snapId, s, t); // e.getKey().getNumber() - 1, t);
//                        //ts.setName(e.getKey().toString());
//                        ts.setName(s.toString());
//
//                        cvNMA.addNMASnapshot(ts);
//                    }
//                    
//                    cvNMA.getNMAResult().getLoadedFrames().add(snapId);
//                //}
//
//                snapId += cs.getTimeSparsity();
//                
//                if (snapId >= cs.getLastFrame()) { // CAVER starts from 1
//                    break;
//                }
//            }
//
//            // add the nma into the result
//            if (!append) {
//                nmaResult.addNMA(cvNMA);
//            }
//        }
//
//        nmaResult.sortByNMAId();
//
//        // runs the contact atoms computation async
//        //this.runContactAtomsComputationAsync(nmaResult, clustersByPriority, frames, cs, statistics, frameToMolSystem, sortedAtoms);
//    }
//
//    /**
//     * TODO comment
//     *
//     * @param result
//     * @param atoms
//     * @param clusterId
//     * @param nmaId
//     * @param snapshot
//     * 
//     * @return contact atoms
//     */
//    public List<Set<Atom>> runContactAtomsComputation(NMAResult result, List<Atom> atoms, int clusterId, int nmaId, int snapshot) {
//
//        CalculationSettings cs = mTRtoCS.get(result);
//        Statistics statistics = new Statistics(cs);
//        MovingAtomsFromMemory ma = mTRtoMA.get(result);
////        SnapId frame = ma.getSnapshots().get(snapshot); // not yet
//        Clusters clusters = mTRtoCT.get(result);
//        MultipleFrameProvider mfp = mTRtoMFP.get(result);
//        SnapId snapId = mfp.getSnapshotIdBySnapshot(snapshot);
//
//        mfp.setAtoms(new HashSet<>(atoms));
//
//        Map<Integer, Atom> sortedAtoms = new TreeMap<>();
//
//        for (Atom a : atoms) {
//            sortedAtoms.put(a.getSerialNumber(), a);
//        }
//
//        // obtain cluster object from CAVER 3 and Analyst
//        Cluster c3c = clusters.getCluster(ClusterId.create(clusterId));
//
//        if (c3c == null) {
//            return null;
//        }
//
//        //com.caversoft.nma.model.NMA cvCot = result.getNMAById(clusterId);
//
//        // obtain nmas objects from CAVER 3 and Analyst according to the snapshot
//        NMA t = c3c.getNMAs(snapId).stream()
//                .filter(c3t -> c3t.getPriority() == nmaId)
//                .findAny().get();
//
//        List<Set<chemistry.Atom>> c3contactAtoms = statistics.computeContactAtoms(t, ma.getMolecularSystem(snapId));
//
//        List<Set<Atom>> contactAtoms = new ArrayList<>();
//        for (Set<chemistry.Atom> set : c3contactAtoms) {
//            Set<Atom> sphereAtoms = new HashSet<>();
//            for (chemistry.Atom atom : set) {
//                Atom a = sortedAtoms.get(atom.getSerialNumber());
//
//                if (a != null) {
//                    sphereAtoms.add(a);
//                }
//            }
//            contactAtoms.add(sphereAtoms);
//        }
//
//        return contactAtoms;
//    }
//
//    /**
//     * TODO comment
//     * 
//     * @param structure
//     * @param c3OutputDir
//     * 
//     * @throws IOException
//     * @throws CalculationException
//     * @throws Exception
//     */
//    public void computeSurroundingResiduesFile(Structure structure, File c3OutputDir)
//            throws IOException, CalculationException, Exception {
//        
//        Configuration c = Lookup.getDefault().lookup(Configuration.class);
//        
//        File caverDir = new File((String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
//        File config = FileOperations.safeSub(c3OutputDir, CONFIG_FILE);
//
//        CalculationSettings cs = CompnmaSettingsBuilder.initCalculationSettings(caverDir, c3OutputDir, config);
//        cs.readFile();
//
//        cs.setComputeNMAResidues(true);
//        cs.setComputeBottleneckResidues(false);
//
//        recompute(cs, structure, "log_residues.txt", true);
//    }
//
//    /**
//     * Runs additional calculation of {@code bottlenecks.csv} CAVER statistics
//     * file. It is expected that CAVER {@code config.txt} is located within
//     * {@code outputDir}.
//     * 
//     * @param structure structure
//     * @param outputDir CAVER output directory
//     * 
//     * @throws IncompleteDataException
//     * @throws IOException
//     * @throws CalculationException
//     * @throws Exception
//     */
//    public void computeBottlenecksFile(Structure structure, File outputDir)
//            throws IncompleteDataException, CalculationException, IOException, Exception {
//        
//        computeBottlenecksFileImpl(structure, outputDir, null);
//    }
//    
//    /**
//     * Runs additional calculation of {@code bottlenecks.csv} CAVER statistics
//     * file.
//     * 
//     * @param structure structure
//     * @param outputDir CAVER output directory
//     * @param config CAVER config file
//     * 
//     * @throws IncompleteDataException
//     * @throws CalculationException
//     * @throws IOException
//     * @throws Exception
//     */
//    public void computeBottlenecksFile(Structure structure, File outputDir, File config)
//            throws IncompleteDataException, CalculationException, IOException, Exception {
//        
//        CodeUtils.checkNull(config, "config");
//        
//        computeBottlenecksFileImpl(structure, outputDir, config);
//    }
//    
//    private void computeBottlenecksFileImpl(Structure structure, File outputDir, File config)
//            throws IncompleteDataException, CalculationException, IOException, Exception {
//        
//        Configuration c = Lookup.getDefault().lookup(Configuration.class);
//        
//        File caverDir = new File((String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
//        File analysisDir = new File(outputDir, ANALYSIS_DIR);
//        if (config == null) {
//            config = FileOperations.safeSub(outputDir, CONFIG_FILE);
//        }
//
//        CalculationSettings cs = CompnmaSettingsBuilder.initCalculationSettings(caverDir, outputDir, config);
//        cs.readFile();
//        
//        // compute residues if not exist - necessary for bottleneck interaction
//        File residues = new File(analysisDir, Compnma.RESIDUES_FILE);
//        cs.setComputeNMAResidues(!residues.exists());
//
//        File bottlenecks = new File(analysisDir, Compnma.BOTTLENECKS_FILE);
//        cs.setComputeBottleneckResidues(!bottlenecks.exists());
//        
//        recompute(cs, structure, "log_bottlenecks.txt", true);
//    }

    public void reload(Structure structure, File modesFile, NMAResult result)
        throws IOException, CalculationException, Exception {
        
        reload(structure, modesFile, result, false);
    }
    /**
     * TODO comment
     * 
     * @param structure
     * @param c3OutputDir
     * 
     * @throws IOException
     * @throws CalculationException
     * @throws Exception
     */
    public void reload(Structure structure, File modesFile, NMAResult result, boolean append)
            throws IOException, CalculationException, Exception {
        
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        
        File caverDir = new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
        File analysisDir = new File(modesFile.getParentFile(), ANALYSIS_DIR);
        File config = FileOperations.safeSub(modesFile.getParentFile(), CONFIG_FILE);

        if (config == null || !config.exists()) {
            config = result.getExternalConfigFile();
        }

        if (config == null || !config.exists()) {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setSelectedFile(modesFile.getParentFile());
            fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
            int dlgRes = fileChooser.showDialog(null, "Select a config.txt");
            if (dlgRes == JFileChooser.APPROVE_OPTION) {
                config = fileChooser.getSelectedFile();
                result.setExternalConfigFile(config);
            } else {
                return;
            }
        }

        CompnmaSettings cs = CompnmaSettingsBuilder.initCompnmaSettings(caverDir, modesFile.getParentFile(), config);
        cs.readFile();

//        cs.setLoadClusterTree(true);
//        cs.setLoadTrajectory(true);
        cs.setLoadNMAs(true);
//
//        // AVOID TO OVERRIDE OLD COMPUTED RESULT FILES BY LOADING!!!!!
//        cs.setGenerateSummary(false);
//        cs.setGenerateNMACharacteristics(false);
//        cs.setSaveErrorProfiles(false);
//        cs.setComputeErrors(false);
//        cs.setGenerateBottleneckHeatMap(false);
//        cs.setGenerateProfileHeatMaps(false);
//        cs.setGenerateTrajectory(false);
//        cs.setGenerateNMAProfiles(false);
//        cs.setGenerateHistograms(false);
//        cs.setSaveZones(false);
////        cs.setSaveCaverResults(false);
//        cs.setSaveTimes(false);
//        cs.setSaveClustersTimeless(false);
//        cs.setSaveIdsAndClusters(false);
//        cs.setSaveVisualization(false);
//
//        // DO NOT START CLUSTERING AGAIN!
//        cs.setReturnLoadedNMAsOnly(true);
//
//        if (startFrame > 0 && frameCount > 0) {
//            cs.setFirstFrame(startFrame); // Compnma config need '1' for start
//            int to = Math.min(structure.getSnapshotCount(), startFrame + frameCount);
//            cs.setLastFrame(to);
//
//            //for (int i = startFrame; i < to + 1; i++) {
//            //    result.getLoadedFrames().add(i - 1);
//            //}
//        }
//
//        // AJ: will be ignored since returnLoadedNMAsOnly == true
//        File residues = new File(analysisDir, Compnma.RESIDUES_FILE);
//        cs.setComputeNMAResidues(!residues.exists());
//
//        // AJ: will be ignored since returnLoadedNMAsOnly == true
//        File bottlenecks = new File(analysisDir, Compnma.BOTTLENECKS_FILE);
//        cs.setComputeBottleneckResidues(!bottlenecks.exists());
//
//        // creation of starting point
//        List<StructureElement> startingPointItems = new ArrayList<>();
//        for (int sa : cs.getStartingAtoms()) {
//            Atom atom = structure.getAtomBySerialNumber(sa);
//            if (atom != null) {
//                startingPointItems.add(atom);
//            }
//        }
//
//        for (String sr : cs.getStartingResidues()) {
//            Residue residue = structure.findResidue(sr);
//            if (residue != null) {
//                startingPointItems.add(residue);
//            }
//        }
//
//        if (!startingPointItems.isEmpty()) {
//            result.getBindingSite().addItems(startingPointItems);
//        } else {
//            Point p = cs.getStartingPoint();
//            if (p == null) {
//                p = new Point(0f, 0f, 0f);
//            }
//            Vector3f position = new Vector3f((float) p.getX(), (float) p.getY(), (float) p.getZ());
//            result.getBindingSite().setPosition(position);
//        }
//
//        // sets all included residue types
//        Set<String> aa20 = new HashSet<>(CalculationSettings.SHORT_NAMES);
//        for (String type : cs.getIncludeResiduesNamed()) {
//            if (aa20.contains(type)) {
//                aa20.remove(type);
//            }
//        }
//
//        for (String type : cs.getIncludeResiduesNamed()) {
//            if (aa20.isEmpty() && CalculationSettings.SHORT_NAMES.contains(type)) {
//                result.getIncludedItems().add("20_AA");
//            } else {
//                result.getIncludedItems().add(type.replace("20_AA", "AA"));
//            }
//        }
//
        // starts recomputation routine
        CompnmaLauncher launcher = recompute(cs, structure, "log_loading.txt", false);
//
//        //List<String> filenames = new ArrayList<>();
//        for (int i = 0; i < structure.getSources().size(); i++) {
//            File file = structure.getSources().get(i);
//            String filename = file.getName().replaceFirst("^0+(?!$)", "");
//            //filenames.add(filename);
//            result.addFilename(i, filename);
//        }
//
//        List<Atom> atoms = structure.getAllAtoms();
//
//        // get included snapshots
//        List<Integer> snapIDs = getIncludedSnapshots(cs, structure);
//        
//        // get sources for included snapshots
//        List<File> sources = new ArrayList<>(
//                NMAController.getSnapshotSources(structure, snapIDs).values());
//
//        MultipleFrameProvider rmd = new MultipleFrameProvider(sources, atoms, snapIDs, cs);
//
//        MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
//
        // load all nmas
//        launcher.getClusters();
//        List<NMA> allNMAs = launcher.getLoadedNMAs();
//
//        if (allNMAs.isEmpty()) {
//            return;
//        }
//
//        File idsAndClusters = new File(analysisDir, IDS_AND_CLUSTERS);
//        Map<Integer, ClusterIdPriorityEntry> clusterIdsMapping = CompnmaParser.parseIdsAndClusters(idsAndClusters);
//
//        // nacist nma_characteristics.csv
//        File nmaCharacteristicsFile = new File(analysisDir, TUNNEL_CHARACTERISTICS);
//        List<NMACharacteristicsEntry> characteristics = StatisticsParser.parseNMACharacteristicsData(structure, nmaCharacteristicsFile, null);
//        Map<Integer, List<Integer>> nmaIndexes = getNMAPriorities(characteristics);
//
//        Clusters clusters = reconstructClusters(allNMAs, clusterIdsMapping, nmaIndexes);
//
//        fillResultFromLauncher(clusters, ma, rmd, result, cs, clusterIdsMapping, append);
//
//        // ---- merged nmas
//        List<NMACharacteristicsEntry> mergedEntries = StatisticsMergedNMAsHelper.getMergedCharacteristicsEntries(result, characteristics);
//
//        StatisticsMergedNMAsHelper.safeAddCharacteristicsEntries(characteristics, mergedEntries);
//        // ---- /merged nmas
    }

//    private static Clusters reconstructClusters(List<NMA> allNMAs, Map<Integer, ClusterIdPriorityEntry> mapping, Map<Integer, List<Integer>> nmaIndexes) {
//        Clusters cs = new Clusters(null);
//
//        Map<Integer, NMA> nmasByIds = new HashMap<>();
//
//        for (NMA t : allNMAs) {
//            nmasByIds.put(t.getInternalId(), t);
//        }
//
//        for (Map.Entry<Integer, ClusterIdPriorityEntry> entry : mapping.entrySet()) {
//            Cluster c = new Cluster(ClusterId.create(entry.getKey()), null);
//            c.setPriority(entry.getValue().getPriority());
//
//            for (Integer nmaId : entry.getValue().getNMAIds()) {
//                if (nmasByIds.containsKey(nmaId)) {
//                    NMA nma = nmasByIds.get(nmaId);
//
//                    int nmaIdIndex = entry.getValue().getNMAIds().indexOf(nma.getInternalId());
//
//                    if (nmaIdIndex < 0) {
//                        System.err.println("UNEXPECTED ERROR!");
//                        continue;
//                    }
//
//                    // now have to sed proper id according to the index in "nma_characteristics" file
//                    int nmaPriority = nmaIndexes.get(c.getPriority()).get(nmaIdIndex);
//                    //getNMAPriorityAt(characteristicsEntries, cot.getPriority(), nmaIdIndex);
//                    nma.setSnapshotPriority(nmaPriority);
//
//                    c.addNMA(nma, false);
//                }
//            }
//
//            cs.addCluster(c);
//        }
//        return cs;
//    }
//
//    private static Map<Integer, List<Integer>> getNMAPriorities(List<NMACharacteristicsEntry> entries) {
//        Map<Integer, List<Integer>> result = new HashMap<>();
//
//        for (NMACharacteristicsEntry entry : entries) {
//            if (!result.containsKey(entry.getPriority())) {
//                result.put(entry.getPriority(), new ArrayList<>());
//            }
//
//            result.get(entry.getPriority()).add(entry.getNMAId());
//        }
//
//        return result;
//    }
//
    /**
     *
     * @param cs calculation settings
     * @param structure structure
     * @param logFile log file name
     * @param forceDataComplete forces computation to be run on complete data only
     * 
     * @return 
     * 
     * @throws IncompleteDataException
     * @throws CalculationException
     * @throws IOException
     * @throws Exception
     */
    private CompnmaLauncher recompute(CompnmaSettings cs, Structure structure, String logFile, boolean forceDataComplete)
            throws IncompleteDataException, CalculationException, IOException, Exception {
        
//        if (forceDataComplete) {
//            // check all original input snapshots/nmas are available for recomputation
//            if (cs.getLastFrame() > structure.getSnapshotCount()) {
//                throw new IncompleteDataException();
//            }
//        }
        
        try {
//            cs.setLoadClusterTree(true);
//            cs.setLoadTrajectory(true);
            cs.setLoadNMAs(true);

//            // AVOID TO OVERRIDE OLD COMPUTED RESULT FILES BY LOADING!!!!!
//            cs.setGenerateSummary(false);
//            cs.setGenerateNMACharacteristics(false);
//            cs.setSaveErrorProfiles(false);
//            cs.setComputeErrors(false);
//            cs.setGenerateBottleneckHeatMap(false);
//            cs.setGenerateProfileHeatMaps(false);
//            cs.setGenerateTrajectory(false);
//            cs.setGenerateNMAProfiles(false);
//            cs.setGenerateHistograms(false);
//            cs.setSaveZones(false);
////            cs.setSaveCaverResults(false); // removed
//            cs.setSaveTimes(false);
//            cs.setSaveClustersTimeless(false);
//            cs.setSaveIdsAndClusters(false);
//            cs.setSaveVisualization(false);
//            cs.setSaveWholeCustering(false);
//
//            // DO NOT START CLUSTERING AGAIN!
//            // AJ: removed, since this prevented statistics computations
////            cs.setReturnLoadedNMAsOnly(true);
//
//            // determines all snapshots
            List<Integer> snapIds = getIncludedSnapshots(cs, structure);
            List<File> sources = new ArrayList<>(
                    NMAController.getSnapshotSources(structure, snapIds).values());

            // initiate the launcher
            CompnmaLauncher launcher = new CompnmaLauncher(cs);

            // creates additional logging
            Printer.setFile(new File(cs.getDirs().getLogFile().getParent(), logFile));
            launcher.initializeLogging(); // otherwise, we get NPE from Launcher.run

            // gets all atoms from the current structure
            List<Atom> atoms;
//            if (cs.getIncludeResiduesNamed().isEmpty()) {
//                atoms = getIncludedAtoms(structure, new HashSet<>(Arrays.asList("AA")));
//            } else {
            atoms = structure.getAtoms();
//            }

            // replace by your own class
//            MovingAtomsProvider rmd = new MultipleFrameProvider(sources, atoms, snapIds, cs);
//
//            MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
//
//            launcher.run(ma);

            return launcher;
            
//        } catch (IOException ex) {
//            log.error(ex);
        } catch (Exception ex) {
            log.error(ex);
            throw ex;
        } catch (Throwable t) {
            log.error(t.getLocalizedMessage());
            log.error(t);
        } finally {
            System.gc();
        }

        return null;
    }
//
    public static List<Integer> getIncludedSnapshots(CompnmaSettings cs, Structure structure) {
        List<Integer> snapIds = new ArrayList<>();
        
        int first = cs.getFirstFrame() - 1; // CAVER starts from 1
        int last = Math.min(cs.getLastFrame(), structure.getSnapshotCount());
        for (int i = first; i < last; i += cs.getTimeSparsity()) {
            snapIds.add(i);
        }
        
        return snapIds;
    }
//    
//    /**
//     * Get UI string describing a residue according to its type.
//     *
//     * @param r
//     * @return
//     */
//    public static String getResidueUILabel(Residue r) {
//        ResidueType rt = r.getType();
//
//        String idef = "UNK";
//
//        if (rt == null /*|| CalculationSettings.ALL_SHORT_NAMES.contains(r.getIdentifier().toUpperCase())*/ // xjurc: FIXME
//                && !CalculationSettings.SHORT_NAMES.contains(r.getIdentifier().toUpperCase())) {
//            idef = r.getIdentifier();
//        } else if (rt != null) {
//            idef = rt.getShortcut();
//        }
//
//        return String.format("%s:%s%d", r.getChain().getIdentifier(), idef, r.getSequenceNumber());
//    }
//
//    private String updateConfigDataByRemoving(String data, String idef) {
//        if (data.contains(idef)) {
//            int index = data.indexOf(idef);
//            int start = index;
//            if (index > 0) {
//                if (data.charAt(index - 1) == '#') {
//                    start = index - 1;
//                }
//            }
//
//            int endLine = data.indexOf('\n', start) + 1;
//            String line = data.substring(start, endLine);
//            data = data.replace(line, "");
//        }
//
//        return data;
//    }
//
//    /**
//     * Eliminates atoms of structure given by active binding site and according
//     * to items included into computation. THIS SHOULD BE THE SAME AS IN
//     * TUNNELCONTROLLER!
//     *
//     * @return eliminated list of atoms
//     */
//    private List<Atom> getIncludedAtoms(Structure structure, Set<String> residueTypes) {
//        List<Atom> atoms = new ArrayList<>();
//        
//        for (Residue residue : structure.getResidues()) {
//            for (String item : residueTypes) {
//                if (item.equals("AA")) {
//                    if (!residue.isSolvent()) {
//                        if (Chemistry.verifyResidue(residue.getIdentifier())) {
//                            atoms.addAll(residue.getAtoms());
//                        }
//                    }
//                } else if (item.equals("HOH")) {
//                    if (residue.isSolvent()) {
//                        atoms.addAll(residue.getAtoms());
//                    }
//                } else if (residue.getIdentifier().equals(item)) {
//                    atoms.addAll(residue.getAtoms());
//                }
//            }
//        }
//        
//        return atoms;
//    }
    
}

