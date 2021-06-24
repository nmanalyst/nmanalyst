package cz.caver.nma.compnma.api;


import com.caversoft.configuration.Configuration;
import caver.ui.SettingsException;
import caver.util.FileOperations;
import chemistry.AtomRange;
import chemistry.ResidueStringRange;
import com.caversoft.caverapi.caver3.api.Caver3;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.util.Set;
import java.util.stream.Collectors;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CompnmaSettingsBuilder {

    public static void write(File file, CompnmaParams params) throws FileNotFoundException, IOException {
        OutputStream out = new BufferedOutputStream(new FileOutputStream(file));
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        String CAVER_3_HOME_FOLDER = (String) configuration.getParameter("CAVER_HOME_DIR") + System.getProperty("file.separator") + "caver3";
        
        // load current parameters (could be modified from outside)
        File homeDir = new File(CAVER_3_HOME_FOLDER);
        File configFile = new File(homeDir.getAbsolutePath() + File.separator + Caver3.CONFIG_FILE);
        CompnmaSettings cs = CompnmaSettingsBuilder.initCompnmaSettings(homeDir, null, configFile);
        cs.readFile();

        write(out, convert(params, cs));

        out.close();
    }

    public static void write(File file, CompnmaSettings settings) throws FileNotFoundException, IOException {
        OutputStream out = new BufferedOutputStream(new FileOutputStream(file));

        write(out, settings);

        out.close();
    }

    public static void write(OutputStream out, CompnmaSettings settings) throws IOException {
        String data = getConfigData(settings);

        for (int i = 0; i < data.length(); i++) {
            out.write((byte) data.charAt(i));
        }
    }

    /**
     * Initialization of Calculation settings object for Caver3 computation.
     *
     * @return
     */
    public static CompnmaSettings initCompnmaSettings(File caverDir, File outputDir, File config) {
        CompnmaSettings cs = new CompnmaSettings();

        if (caverDir != null) {
            cs.getDirs().setBin(FileOperations.safeSub(caverDir, "bin")); // must contain Caver data files
        }

        if (outputDir != null) {
//            if(compOutputDIR.exists()) {
//                FileUtilities.delete(compOutputDIR, true);
//            }

            cs.getDirs().setOutputDirectory(outputDir);
            cs.getDirs().setPdbDir(FileOperations.safeSub(outputDir, "pdb")); // needed for exports
        }

        cs.getDirs().setConfigFiles(config, new File(config.getAbsoluteFile() + ".adv"));

        return cs;
    }

    public static CompnmaParams convert(CompnmaSettings settings) {
        CompnmaParams params = new CompnmaParams();
//        params.setApproximationNumber(settings.getNumberOfSpheres());
//        params.setClusteringThreshold(settings.getClusteringThreshold());
//        params.setMinProbeRadius(settings.getProbeRadius());
//        params.setDesiredRadius(settings.getDesiredRadius());
//        params.setStartFrame(settings.getFirstFrame());
//        params.setEndFrame(settings.getLastFrame());
//        params.setMaxDistance(settings.getMaxDistance());
//        params.setShellDepth(settings.getShellDepth());
//        params.setShellRadius(settings.getShellRadius());

        return params;
    }

    public static CompnmaSettings read(String data) {
        CompnmaSettings settings = new CompnmaSettings();
        try {
            settings.read(data);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        } catch (SettingsException ex) {
            Exceptions.printStackTrace(ex);
        }
        return settings;
    }

    public static CompnmaSettings convert(CompnmaParams params, File caverDIR, File compOutputDIR, File configTXT) {
        CompnmaSettings cs = initCompnmaSettings(caverDIR, compOutputDIR, configTXT);

        return convert(params, cs);
    }

    public static CompnmaSettings convert(CompnmaParams params, CompnmaSettings cs) {
//        cs.setNumberOfSpheres(params.getApproximationNumber());
//        cs.setClusteringThreshold(params.getClusteringThreshold());
//        cs.setDesiredRadius(params.getDesiredRadius());
//        cs.setFirstFrame(params.getStartFrame());
//        cs.setLastFrame(params.getEndFrame());
//        cs.setTimeSparsity(params.getSparsity());
//        //params.getIncludedItems();
//        cs.setMaxDistance(params.getMaxDistance());
//        cs.setProbeRadius(params.getMinProbeRadius());
//        cs.setProfileTunnelSamplingStep(params.getTunnelSamplingStep());
//        // explicitly forced from GUI, otherwise use from config.txt
//        if (params.getLastComputationDir() == null) {
//            cs.setLoadClusterTree(false);
//            cs.setLoadTunnels(false);
//        } else if (params.getReloadResults()) {
//            cs.setLoadClusterTree(true);
//            cs.setLoadTunnels(true);
//        }
//        cs.setShellDepth(params.getShellDepth());
//        cs.setShellRadius(params.getShellRadius());

        // residues types: ALA, PHY, ...
        if (params.getIncludedResidueTypes() != null && !params.getIncludedResidueTypes().isEmpty()) {
            // xjurc: this should not be needed
//            cs.setIsOtherIncludePresent(true);

//            Set<String> residues = params.getIncludedResidueTypes().stream()
//                    .map(Caver3CompnmaSettingsBuilder::residueName)
//                    .collect(Collectors.toSet());
//            
//            cs.setIncludeResiduesNamed(residues);
        }
//
//        if (params.getExcludedResidueTypes() != null && !params.getExcludedResidueTypes().isEmpty()) {
//            Set<String> residues = params.getExcludedResidueTypes().stream()
//                    .map(Caver3CompnmaSettingsBuilder::residueName)
//                    .collect(Collectors.toSet());
//            
//            cs.setExcludeResiduesNamed(residues);
//        }

        // enumerated residues: A:117, B:26, ...
        if (params.getExcludedResidues() != null && !params.getExcludedResidues().isEmpty()) {
//            int i;
//            for (i = 0; i < arr.length; i += 2) {
//                cs.getExcludeResiduesIded().add(new ResidueStringRange(arr[i], arr[i + 1]));
//            }

            Set<ResidueStringRange> residueIds = params.getExcludedResidues().stream()
                    .map(ResidueStringRange::new)
                    .collect(Collectors.toSet());
            
////            cs.setExcludeResiduesIded(residueIds);
        }

        // atoms ids: 34, 45, ...
        if (params.getExcludedAtoms() != null && !params.getExcludedAtoms().isEmpty()) {
//            int i;
//            for (i = 0; i < arr.length; i += 2) {
//                cs.getExcludeAtomsNumbered().add(new AtomRange(arr[i], arr[i + 1]));
//            }

            Set<AtomRange> atomNumbers = params.getExcludedAtoms().stream()
                    .map(AtomRange::new)
                    .collect(Collectors.toSet());
            
////            cs.setExcludeAtomsNumbered(atomNumbers);
        }

//        Site bs = params.getSite();
//
//        if (bs != null) {
//            cs.setStartingAtoms(bs.getAtomsSerialNumbers());
//            cs.setStartingResidues(bs.getResiduesSequenceIdefs());
//
//            if (cs.getStartingAtoms().isEmpty() && cs.getStartingResidues().isEmpty()) {
//                Vector3f p = bs.getPosition();
//                cs.setStartingPoint(new Point(p.x, p.y, p.z));
//            } else {
//                cs.setStartingPoint(null);
//            }
//        }

        return cs;
    }

    private static String residueName(String residueType) {
        String rt = residueType.toUpperCase();
        if (rt.equals("AA")) {
            return "20_AA";
            //return "ALL_AA";
        } else {
            return rt;
        }
    }
    
    public static String getConfigData(CompnmaSettings cs) {
        StringBuilder sb = new StringBuilder();

        sb.append("#*****************************\n");
        sb.append("# CALCULATION SETUP\n");
        sb.append("#*****************************\n");
        sb.append(String.format("load_tunnels %s\n", export(cs.loadNMAs())));
//        sb.append(String.format("load_cluster_tree %s\n", export(cs.loadClusteringTree())));
        sb.append(String.format("stop_after %s\n", "never"));
        sb.append("\n");
        sb.append("#*****************************\n");
        sb.append("# INPUT DATA\n");
        sb.append("#*****************************\n");
//        sb.append(String.format("time_sparsity %s\n", export(cs.getTimeSparsity())));
//        sb.append(String.format("first_frame %s\n", export(cs.getFirstFrame())));
//        sb.append(String.format("last_frame %s\n", export(cs.getLastFrame())));
        sb.append("\n");
        sb.append("#*****************************\n");
        sb.append("# TUNNEL CALCULATION\n");
        sb.append("#*****************************\n");
//        if (cs.getStartingAtoms().isEmpty() && cs.getStartingResidues().isEmpty() && cs.getStartingPoint() != null) {
//            sb.append(String.format("starting_point_coordinates %s %s %s\n", export(cs.getStartingPoint().getX()),
//                    export(cs.getStartingPoint().getY()),
//                    export(cs.getStartingPoint().getZ())));
//        } else {
//            if (cs.getStartingAtoms().size() > 0) {
//                sb.append(String.format("starting_point_atom %s\n", exportIntSet(cs.getStartingAtoms())));
//            }
//            if (cs.getStartingResidues().size() > 0) {
//                sb.append(String.format("starting_point_residue %s\n", exportStringSet(cs.getStartingResidues())));
//            }
//        }
        sb.append("\n");
//        if (cs.isIncludeAll()) {
//            sb.append("include *\n");
//        } else if (cs.isOtherIncludePresent()) {
//            sb.append(exportAtomRanges("include_atom_numbers", cs.getIncludeAtomsNumbered()));
//            sb.append(exportResidueRanges("include_residue_ids", cs.getIncludeResiduesIded()));
//            sb.append(exportStringSet("include_residue_names", cs.getIncludeResiduesNamed()));
//        }
//        sb.append(exportAtomRanges("exclude_atom_numbers", cs.getExcludeAtomsNumbered()));
//        sb.append(exportResidueRanges("exclude_residue_ids", cs.getExcludeResiduesIded()));
//        sb.append(exportStringSet("exclude_residue_names", cs.getExcludeResiduesNamed()));
        sb.append("\n");
//        sb.append(String.format("probe_radius %s\n", export(cs.getProbeRadius())));
//        sb.append(String.format("shell_radius %s\n", export(cs.getShellRadius())));
//        sb.append(String.format("shell_depth %s\n", export(cs.getShellDepth())));
        sb.append("\n");
        sb.append("#*****************************\n");
        sb.append("# TUNNEL CLUSTERING\n");
        sb.append("#*****************************\n");
//        sb.append(String.format("clustering %s\n", export(cs.getClusteringMethod().toString().toLowerCase())));
//        sb.append(String.format("weighting_coefficient %s\n", export(cs.getGlobalLayersSettings().getWeightingCoefficient())));
//        sb.append(String.format("clustering_threshold %s\n", export(cs.getClusteringThreshold())));
        sb.append("\n");
//        sb.append(String.format("exclude_start_zone %s\n", export(cs.getGlobalLayersSettings().getExcludeStartZone())));
//        sb.append(String.format("exclude_end_zone %s\n", export(cs.getGlobalLayersSettings().getExcludeEndZone())));
//        sb.append(String.format("min_middle_zone %s\n", export(cs.getGlobalLayersSettings().getMinMiddleZone())));
//        sb.append(String.format("save_zones %s\n", export(cs.getSaveZones())));
        sb.append("\n");
        sb.append("#*****************************\n");
        sb.append("# GENERATION OF OUTPUTS\n");
        sb.append("#*****************************\n");
//        sb.append(String.format("one_tunnel_in_snapshot %s\n", (cs.isCheapestTunnelInSnapshot() ? (cs.isRandomTunnelInSnapshot() ? "random" : "cheapest") : "no")));
//        sb.append(String.format("max_output_clusters %s\n", export(cs.getMaxOutputClusters())));
//        sb.append(String.format("save_dynamics_visualization %s\n", export(cs.saveDynamicsVisualization())));
        sb.append("\n");
//        sb.append(String.format("generate_summary %s\n", export(cs.generateSummary())));
//        sb.append(String.format("generate_tunnel_characteristics %s\n", export(cs.generateTunnelCharacteristics())));
//        sb.append(String.format("generate_tunnel_profiles %s\n", export(cs.generateTunnelProfiles())));
        sb.append("\n");
//        sb.append(String.format("generate_histograms %s\n", export(cs.generateHistrograms())));
//        sb.append(String.format("bottleneck_histogram %s %s %s\n", export(cs.getBottleneckHistogram().getLeft()),
//                export(cs.getBottleneckHistogram().getRight()),
//                export(cs.getBottleneckHistogram().getN())));
//        sb.append(String.format("throughput_histogram %s %s %s\n", export(cs.getThroughputHistogram().getLeft()),
//                export(cs.getThroughputHistogram().getRight()),
//                export(cs.getThroughputHistogram().getN())));
        sb.append("\n");
//        sb.append(String.format("generate_bottleneck_heat_map %s\n", export(cs.generateBottleneckHeatMap())));
//        sb.append(String.format("bottleneck_heat_map_range %s %s\n", export(cs.getBottleneckHeatMapLow()),
//                export(cs.getBottleneckHeatMapHigh())));
//        sb.append(String.format("bottleneck_heat_map_element_size %s %s\n", export(cs.getBottleneckZoomX()),
//                export(cs.getBottleneckZoomY())));
        sb.append("\n");
//        sb.append(String.format("generate_profile_heat_map %s\n", export(cs.generateProfileHeatMaps())));
//        if (cs.getProfileHeatMapResolution() != null) {
//            sb.append(String.format("profile_heat_map_resolution %s\n", export(cs.getProfileHeatMapResolution())));
//        }
//        sb.append(String.format("profile_heat_map_range %s %s\n", export(cs.getHeatMapLow()),
//                export(cs.getHeatMapHigh())));
//        sb.append(String.format("profile_heat_map_element_size %s %s\n", export(cs.getZoomX()),
//                export(cs.getZoomY())));
        sb.append("\n");
//        sb.append(String.format("compute_tunnel_residues %s\n", export(cs.computeTunnelResidues())));
//        sb.append(String.format("residue_contact_distance %s\n", export(cs.getContactDistance())));
        sb.append("\n");
//        sb.append(String.format("compute_bottleneck_residues %s\n", export(cs.computeBottleneckResidues())));
//        sb.append(String.format("bottleneck_contact_distance %s\n", export(cs.getBottleneckContactDistance())));
        sb.append("\n");
        sb.append("#*****************************\n");
        sb.append("# ADVANCED SETTINGS\n");
        sb.append("#*****************************\n");
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Starting point optimization\n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("max_distance %s\n", export(cs.getMaxDistance())));
//        sb.append(String.format("desired_radius %s\n", export(cs.getDesiredRadius())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Advanced tunnel calculation \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("number_of_approximating_balls %s\n", export(cs.getNumberOfSpheres())));
//        sb.append(String.format("add_central_sphere %s\n", export(cs.addCentralSphere())));
//        sb.append("\n");
//        sb.append(String.format("max_number_of_tunnels %s\n", export(cs.getMaxNumberOfTunnels())));
//        sb.append(String.format("max_limiting_radius %s\n", export(cs.getMaxLimitingRadius())));
//        sb.append("\n");
//        sb.append(String.format("cost_function_exponent %s\n", export(cs.getCostFunctionExponent())));
//        sb.append("\n");
//        sb.append(String.format("automatic_shell_radius %s\n", export(cs.automaticShellRadius())));
//        sb.append(String.format("automatic_shell_radius_bottleneck_multiplier %s\n", export(cs.getBottleneckMultiplier())));
//        sb.append(String.format("starting_point_protection_radius %s\n", export(cs.getOriginProtectionRadius())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Redundant tunnels removal \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("frame_clustering %s\n", export(cs.doFrameClustering())));
//        sb.append(String.format("frame_weighting_coefficient %s\n", export(cs.getFrameLayersSettings().getWeightingCoefficient())));
//        sb.append(String.format("frame_clustering_threshold %s\n", export(cs.getFrameClusteringThreshold())));
//        sb.append("\n");
//        sb.append(String.format("frame_exclude_start_zone %s\n", export(cs.getFrameLayersSettings().getExcludeStartZone())));
//        sb.append(String.format("frame_exclude_end_zone %s\n", export(cs.getFrameLayersSettings().getExcludeEndZone())));
//        sb.append(String.format("frame_min_middle_zone %s\n", export(cs.getFrameLayersSettings().getMinMiddleZone())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Averaging of tunnel ends  \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("average_surface_frame %s\n", export(cs.doAverageSurfaceFrame())));
//        sb.append(String.format("average_surface_global %s\n", export(cs.doAverageSurfaceGlobal())));
//        sb.append("\n");
//        sb.append(String.format("average_surface_smoothness_angle %s\n", export(cs.getSurfaceSmoothness())));
//        sb.append(String.format("average_surface_point_min_angle %s\n", export(cs.getSurfacePointMaxDist())));
//        sb.append(String.format("average_surface_tunnel_sampling_step %s\n", export(cs.getAverageSurfaceTunnelSamplingStep())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Approximate clustering \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("do_approximate_clustering %s\n", export(cs.doApproximateClustering())));
//        sb.append(String.format("cluster_by_hierarchical_clustering %s\n", export(cs.getExactClusteringLimit())));
//        sb.append(String.format("max_training_clusters %s\n", export(cs.getMaxTrainingClusters())));
//        sb.append(String.format("generate_unclassified_cluster %s\n", export(cs.generateUnclassifiedCluster())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Outputs \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("profile_tunnel_sampling_step %s\n", export(cs.getProfileTunnelSamplingStep())));
//        sb.append(String.format("visualization_tunnel_sampling_step %s\n", export(cs.getVisualizationTunnelSamplingStep())));
//        sb.append("\n");
//        sb.append(String.format("visualize_tunnels_per_cluster %s\n", export(cs.getMaxVisualizableTunnelsPerCluster())));
//        sb.append(String.format("visualization_subsampling %s\n", export(cs.getVisualizationSubsampling().toString().toLowerCase())));
//        sb.append("\n");
//        sb.append(String.format("compute_errors %s\n", export(cs.computeErrors())));
//        sb.append(String.format("save_error_profiles %s\n", export(cs.saveErrorProfiles())));
//        sb.append("\n");
//        sb.append(String.format("path_to_vmd %s\n", export(cs.getVmdPath())));
//        sb.append(String.format("generate_trajectory %s\n", export(cs.generateTrajectory())));
        sb.append("\n");
        sb.append("#-----------------------------\n");
        sb.append("# Others \n");
        sb.append("#-----------------------------\n");
//        sb.append(String.format("swap %s\n", export(cs.swap())));
//        if (cs.getSeed() != null) {
//            sb.append(String.format("seed %s #no default, if missing, the seed is random\n", export(cs.getSeed())));
//        }

        return sb.toString();
    }

    private static String exportAtomRanges(String param, Set<AtomRange> ranges) {
        StringBuilder sb = new StringBuilder();
        if (!ranges.isEmpty()) {
            sb.append(param).append(" ");

            for (AtomRange range : ranges) {
                sb.append(range.getA()).append(" ");

                if (range.getA() != range.getB()) {
                    sb.append(range.getB()).append(" ");
                }
            }
        }

        if (sb.length() > 0) {
            sb.append("\n");
        }

        return sb.toString();
    }

    private static String exportResidueRanges(String param, Set<ResidueStringRange> ranges) {
        StringBuilder sb = new StringBuilder();
        if (!ranges.isEmpty()) {
            sb.append(param).append(" ");

            for (ResidueStringRange range : ranges) {
                sb.append(range.getA()).append(" ");

                if (!range.getA().equals(range.getB())) {
                    sb.append(range.getB()).append(" ");
                }
            }
        }

        if (sb.length() > 0) {
            sb.append("\n");
        }

        return sb.toString();
    }

    private static String exportStringSet(String param, Set<String> values) {
        StringBuilder sb = new StringBuilder();
        if (!values.isEmpty()) {
            sb.append(param).append(" ");

            for (String value : values) {
                sb.append(value.toUpperCase()).append(" ");
            }
        }

        if (sb.length() > 0) {
            sb.append("\n");
        }

        return sb.toString();
    }

    private static String export(String value) {
        return value;
    }

    private static String export(int value) {
        return Integer.toString(value);
    }

    public static String exportIntSet(Set<Integer> set) {
        StringBuilder sb = new StringBuilder();
        for (Integer i : set) {
            sb.append(i).append(" ");
        }
        return sb.toString();
    }

    private static String exportStringSet(Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String s : set) {
            sb.append(s).append(" ");
        }
        return sb.toString();
    }

    private static String export(double value) {
        return new DecimalFormat("#.###").format(value);
    }

    private static String export(boolean value) {
        if (value) {
            return "yes";
        } else {
            return "no";
        }
    }
    
}

