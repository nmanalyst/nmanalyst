package com.caversoft.caverapi.caver3.api.parsers;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.caverapi.caver3.api.Caver3;
import caver.api.io.BottleneckEntry;
import caver.api.io.ResidueEntry;
import caver.api.io.SummaryEntry;
import caver.api.io.TunnelCharacteristicsEntry;
import caver.api.io.TunnelProfileEntry;
import caver.api.io.TunnelProfileEntrySphere;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * TODO re-factor, move to CAVER API, comment
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsParser {

//    public static int clusterIDSummaryIndex = 0; // summary.txt
//    public static int tunnelIDCharacteristicsIndex = 1;  // tunnel_characteristics.csv, odpovida Tunnel cluster
//    public static int clusterIDCharacteristicsIndex = 1;
//    public static int snapIDCharacteristicsIndex = 0;
//    public static int snapIDProfilesIndex = 0; // tunnel_profiles.csv
//    public static int tunnelIDProfilesIndex = 1; // odpovida Tunnel cluster
    private static float tryReadFloat(String value) {
        try {
            return Float.parseFloat(value);
        } catch (Exception ex) {
            return Float.NaN;
        }
    }

    /**
     *
     * @param file
     * @return
     */
    public static boolean resultsContainsTunnels(File file) throws IOException {
        if (file == null || !file.exists() || file.isDirectory()) {
            return false;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            String line;
            boolean foundTable = false;
            while ((line = reader.readLine()) != null) {
                if (line.contains(" ID ")) {
                    foundTable = true;
                } else if (foundTable && line.length() < 1) {
                    foundTable = false;
                }

                line = line.trim();

                if (foundTable) {
                    if (line.startsWith("ID ")) { // header row
                        //splitted = new ArrayList<>(Arrays.asList(line.split("\\s+")));
                        //splitted.subList(13, 18).clear(); // ERRORs columns 
                        //header.addAll(splitted);
                    } else { // data row                             
                        String[] splitted = line.split("\\s+");

                        int id = Integer.parseInt(splitted[0]);

                        return id > 0;
                    }
                }
            }
        }

        return false;
    }

    /**
     *
     * @param file
     * @param header
     * @param data
     * @param tunnelID
     */
    public static List<TunnelProfileEntry> parseTunnelProfilesData(File file, TunnelResult result) throws FileNotFoundException, IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            String line;
            boolean foundHeader = false;

            List<TunnelProfileEntry> entries = new ArrayList<>();

            // data table
            int startOfValuesIndex = 13;
            int counter = 0;

            String lastSnap = "";
            TunnelProfileEntry entry = null;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (!foundHeader) {
                } else {
                    String[] splitted = line.split(", ");

                    String key = splitted[0] + splitted[1] + splitted[2];

                    // have to create a new entry
                    if (!key.equals(lastSnap)) {
                        entry = new TunnelProfileEntry();
                        entries.add(entry);

                        int i = 0;
                        entry.setSnapshot(splitted[i++]);
                        entry.setClusterId(Integer.parseInt(splitted[i++]));
                        entry.setTunnelId(Integer.parseInt(splitted[i++]));
                        entry.setThroughput(Float.parseFloat(splitted[i++]));
                        entry.setCost(tryReadFloat(splitted[i++]));
                        entry.setBottleneck(tryReadFloat(splitted[i++]));
                        entry.setAverageRErrorBound(tryReadFloat(splitted[i++]));
                        entry.setMaxRErrorBound(tryReadFloat(splitted[i++]));
                        entry.setBottleneckRErrorBound(tryReadFloat(splitted[i++]));
                        entry.setCurvature(tryReadFloat(splitted[i++]));
                        entry.setLength(tryReadFloat(splitted[i++]));

                        // init spheres
                        for (i = 0; i < splitted.length - startOfValuesIndex; i++) {
                            entry.addSphere(new TunnelProfileEntrySphere());
                        }

                        lastSnap = key;
                    }

                    if (entry != null) {
                        for (int row = 0; row < splitted.length - startOfValuesIndex; row++) {
                            TunnelProfileEntrySphere sphere = entry.getSphere(row);
                            int column = startOfValuesIndex + row;

                            switch (counter % 7) {
                                case 0:
                                    sphere.setX(tryReadFloat(splitted[column]));
                                    break;
                                case 1:
                                    sphere.setY(tryReadFloat(splitted[column]));
                                    break;
                                case 2:
                                    sphere.setZ(tryReadFloat(splitted[column]));
                                    break;
                                case 3:
                                    sphere.setDistance(tryReadFloat(splitted[column]));
                                    break;
                                case 4:
                                    sphere.setLength(tryReadFloat(splitted[column]));
                                    break;
                                case 5:
                                    sphere.setR(tryReadFloat(splitted[column]));
                                    break;
                                case 6:
                                    sphere.setUpperLimitOfROverestimation(tryReadFloat(splitted[column]));
                                    break;
                            }
                        }
                    }

                    counter++;
                }

                foundHeader = true;
            }

            // ----- merged TUNNELS
            List<TunnelProfileEntry> mergedEntries = StatisticsMergedTunnelsHelper.getMergedTunnelProfilesEntries(result, entries);

            StatisticsMergedTunnelsHelper.safeAddMergedTunnelProfilesEntries(entries, mergedEntries);
            // ----- /merged TUNNELS 

            return entries;
        }
    }

    /**
     *
     * @param file
     * @param header
     * @param data
     * @throws FileNotFoundException
     * @throws IOException
     */
    public static List<TunnelCharacteristicsEntry> parseTunnelCharacteristicsData(Structure structure, File file, TunnelResult result) throws FileNotFoundException, IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            List<TunnelCharacteristicsEntry> entries = new ArrayList<>();

            String line;
            boolean foundHeader = false;

            List<String> snapsNames = new ArrayList<>();
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (!foundHeader) {
                } else {
                    String[] splitted = line.split(", ");

                    TunnelCharacteristicsEntry entry = new TunnelCharacteristicsEntry();
                    int i = 0;

                    String snapName = splitted[i++];
                    entry.setSnapshot(snapName);
                    entry.setClusterId(Integer.parseInt(splitted[i++]));
                    entry.setTunnelId(Integer.parseInt(splitted[i++]));
                    entry.setThroughput(tryReadFloat(splitted[i++]));
                    entry.setCost(tryReadFloat(splitted[i++]));
                    entry.setBottleneck(tryReadFloat(splitted[i++]));
                    entry.setBottleneckRErrorBound(tryReadFloat(splitted[i++]));
                    entry.setLength(tryReadFloat(splitted[i++]));
                    entry.setCurvature(tryReadFloat(splitted[i++]));

                    if (!snapsNames.contains(snapName)) {
                        snapsNames.add(snapName);
                    }

                    entries.add(entry);
                }

                foundHeader = true;
            }

            //Collections.sort(snapsNames);
            for (TunnelCharacteristicsEntry entry : entries) {
                File snapFile = structure.getSourceFileByName(entry.getSnapshot());

                if (snapFile == null) {
                    snapFile = structure.getSources().get(0);
                }

                entry.setSnapshotId(structure.getSourceFileIndex(snapFile) + 1); // FrameId.create(snapFile).getNumber());//  snapsNames.indexOf(entry.getSnapshot()) + 1);
            }

            // ----- merged TUNNELS
            if (result != null) {
                List<TunnelCharacteristicsEntry> mergedEntries = StatisticsMergedTunnelsHelper.getMergedCharacteristicsEntries(result, entries);

                StatisticsMergedTunnelsHelper.safeAddCharacteristicsEntries(entries, mergedEntries);
            }
            // ----- /merged TUNNELS

            return entries;
        }
    }

    /**
     *
     * @param file
     * @param header
     * @param data
     * @throws FileNotFoundException
     * @throws IOException
     */
    public static List<SummaryEntry> parseSummaryTxtData(File file, TunnelResult result) throws IOException {
        List<SummaryEntry> entries = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            String line;
            boolean foundTable = false;
            while ((line = reader.readLine()) != null) {
                if (line.contains(" ID ")) {
                    foundTable = true;
                } else if (foundTable && line.length() < 1) {
                    foundTable = false;
                }

                line = line.trim();

                if (foundTable) {
                    if (line.startsWith("ID ")) { // header row
                        //splitted = new ArrayList<>(Arrays.asList(line.split("\\s+")));
                        //splitted.subList(13, 18).clear(); // ERRORs columns 
                        //header.addAll(splitted);
                    } else { // data row                             
                        String[] splitted = line.split("\\s+");

                        SummaryEntry entry = new SummaryEntry();
                        int i = 0;
                        entry.setId(Integer.parseInt(splitted[i++]));
                        entry.setNo(Integer.parseInt(splitted[i++]));
                        entry.setNo_snaps(Integer.parseInt(splitted[i++]));
                        entry.setAvg_br(Float.parseFloat(splitted[i++]));
                        entry.setSd(Float.parseFloat(splitted[i++]));
                        entry.setMax_br(Float.parseFloat(splitted[i++]));
                        entry.setAvg_l(Float.parseFloat(splitted[i++]));
                        entry.setSd2(Float.parseFloat(splitted[i++]));
                        entry.setAvg_c(Float.parseFloat(splitted[i++]));
                        entry.setSd3(Float.parseFloat(splitted[i++]));
                        entry.setPriority(Float.parseFloat(splitted[i++]));
                        entry.setAvg_throughput(Float.parseFloat(splitted[i++]));
                        entry.setSd4(Float.parseFloat(splitted[i++]));
                        entry.setAvg_up_e_br(tryReadFloat(splitted[i++]));
                        entry.setSd5(tryReadFloat(splitted[i++]));
                        entry.setMax_up_e_br(tryReadFloat(splitted[i++]));
                        entry.setAvg_up_e_tr(tryReadFloat(splitted[i++]));
                        entry.setMax_up_e_tr(tryReadFloat(splitted[i++]));

//                        String value = splitted[i++];
//                        if (!value.equals("-")) {
//                            entry.setAvg_up_e_br(Float.parseFloat(value));
//                        }
//                        value = splitted[i++];
//                        if (!value.equals("-")) {
//                            entry.setSd5(Float.parseFloat(value));
//                        }
//                        value = splitted[i++];
//                        if (!value.equals("-")) {
//                            entry.setMax_up_e_br(Float.parseFloat(value));
//                        }
//                        value = splitted[i++];
//                        if (!value.equals("-")) {
//                            entry.setAvg_up_e_tr(Float.parseFloat(value));
//                        }
//                        value = splitted[i++];
//                        if (!value.equals("-")) {
//                            entry.setMax_up_e_tr(Float.parseFloat(value));
//                        }
                        entries.add(entry);
                    }
                }
            }
        }

        // ----- merged tunnels
        List<SummaryEntry> mergedEntries = StatisticsMergedTunnelsHelper.getMergedSummaryEntries(result, entries);

        StatisticsMergedTunnelsHelper.safeAddMergedSummaryEntries(entries, mergedEntries);
        // ----- /merged tunnels

        return entries;
    }

    public static List<ResidueEntry> parseResidueEntries(File outputDir, TunnelResult result) {
        File analysisDir = new File(outputDir, Caver3.ANALYSIS_DIR);
        
        File residuesTXT = new File(analysisDir, Caver3.RESIDUES_FILE);
        File summaryTXT = new File(outputDir, Caver3.SUMMARY_FILE);

        // checking of files is done BEFORE
//            if (!residuesTXT.exists()) {
//                JOptionPane.showMessageDialog(this, String.format("The file '%s' doesn't exist!", residuesTXT.getAbsolutePath()));
//                return;
//            }
//
//            if (!summaryTXT.exists()) {
//                JOptionPane.showMessageDialog(this, String.format("The file '%s' doesn't exist!", summaryTXT.getAbsolutePath()));
//                return;
//            }
        try {

            // parse residues
            Set<ResidueEntry> entries = StatisticsParser.parseResiduesTxtData(residuesTXT);

            for (ResidueEntry re : entries) {
                if (re.getId() == 22) {
                    int a = 10;
                }
            }

            // get numbers of snapshots in each cluster
            Map<Integer, Integer> numbers = StatisticsParser.readSnapshotsNumbersFromSummary(summaryTXT);

            for (ResidueEntry sr : entries) {
                for (int clusterId : sr.getClusterIds()) {
                    sr.addNoSnap(numbers.get(clusterId));
                }
            }

            // ---- merged tunnels
            StatisticsMergedTunnelsHelper.mergeResidueEntries(result, entries);
            // ---- /merged tunnels

            return new ArrayList<>(entries);

        } catch (Exception exc) {
            System.err.println("Error loading residues.txt!\n" + exc.toString());
            return null;
        }
    }

    /**
     *
     * @param atoms
     * @return
     */
    private static String createAtomsHTMLToolTip(String atoms) {
        StringBuilder sb = new StringBuilder();

        sb.append("<html><body>");
        sb.append("<b>tunnel-lining atoms</b><br />");
        String[] split = atoms.split("\\s+");
        for (String str : split) {
            String noSnaps = str.substring(0, str.indexOf(":"));
            str = str.substring(str.indexOf(":") + 1).replace("_", ":");

            sb.append(str).append(String.format(" in %s snapshot(s)", noSnaps)).append("<br />");
        }

        sb.append("</body></html>");

        return sb.toString();
    }

    /**
     *
     * @param file
     * @param header
     * @param data
     */
    public static Set<ResidueEntry> parseResiduesTxtData(File file) throws IOException {
        Set<ResidueEntry> residues = new HashSet<>();

        Map<String, ResidueEntry> knownResidues;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            knownResidues = new HashMap<>();
            String line;
            int clusterCounter = 0;
            int currCluster = 0;
            boolean haveClusterStart = false;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (line.startsWith("==")) {
                    currCluster = ++clusterCounter;
                    line = reader.readLine();  // skip the very next line
                    haveClusterStart = true;
                } else if (haveClusterStart) {
                    String[] splitted = line.split("\\s+");

                    String chain = splitted[0];
                    int resId = Integer.parseInt(splitted[1]);
                    String resIdef = splitted[2];
                    int n = Integer.parseInt(splitted[3]);
                    int sideN = Integer.parseInt(splitted[4]);
                    String atoms = createAtomsHTMLToolTip(line.substring(line.indexOf(splitted[5]))); // TODO: concat to the end

                    String key = chain + ":" + Integer.toString(resId) + ":" + resIdef;
                    ResidueEntry residueEntry;
                    if (!knownResidues.containsKey(key)) {
                        Map<Integer, String> atomss = new HashMap<>();
                        atomss.put(currCluster, atoms);
                        residueEntry = new ResidueEntry(chain, resId, resIdef, atomss);
                        knownResidues.put(key, residueEntry);
                    } else {
                        residueEntry = knownResidues.get(key);
                        residueEntry.getAtoms().put(currCluster, atoms);
                    }

                    //if (!sr.getClusterIds().contains(currClusterId)) {
                    residueEntry.addClusterId(currCluster);
                    // }

                    //if (!sr.getN().contains(n)) {
                    residueEntry.addN(n);
                    //}

                    //if (!sr.getSideN().contains(sideN)) {
                    residueEntry.addSideN(sideN);
                    //}

                }
            }
        }

        residues.addAll(knownResidues.values());

        return residues;
    }

    /**
     *
     * @param file
     * @return
     */
    public static Map<Integer, Integer> readSnapshotsNumbersFromSummary(File file) throws FileNotFoundException, IOException {
        Map<Integer, Integer> numbers;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {
            numbers = new HashMap<>();
            String line;
            boolean foundHeader = false;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (line.startsWith("ID ")) {
                    foundHeader = true;
                } else if (foundHeader) {
                    if (line.length() == 0) {
                        break;
                    }

                    String[] splitted = line.split("\\s+");

                    numbers.put(Integer.parseInt(splitted[0]), Integer.parseInt(splitted[2]));
                }
            }
        }

        return numbers;
    }

    /**
     *
     * @param file
     * @return
     */
    public static List<BottleneckEntry> parseBottlenecksFile(File file, List<ResidueEntry> entries, TunnelResult result) throws IOException {
        List<BottleneckEntry> bottlenecks = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)))) {

            String line;
            boolean foundStart = false;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (foundStart) {
                    String[] splitted = line.split(",");

                    BottleneckEntry entry = new BottleneckEntry();
                    int i = 0;
                    //SnapId snapId = null;
                    entry.setSnapshot(splitted[i++]);
                    entry.setClusterId(Integer.parseInt(splitted[i++]));
                    entry.setTunnelId(Integer.parseInt(splitted[i++]));
                    entry.setThroughput(tryReadFloat(splitted[i++]));
                    entry.setCost(tryReadFloat(splitted[i++]));
                    entry.setBottleneckX(tryReadFloat(splitted[i++]));
                    entry.setBottleneckY(tryReadFloat(splitted[i++]));
                    entry.setBottleneckZ(tryReadFloat(splitted[i++]));
                    entry.setBottleneckR(tryReadFloat(splitted[i++]));

                    List<ResidueEntry> brResidues = new ArrayList<>();
                    for (int j = i; j < splitted.length; j++) {
                        for (ResidueEntry rEntry : entries) {
                            if (rEntry.getResChainIdef().equals(splitted[j])) {
                                brResidues.add(rEntry);
                                break;
                            }
                        }
                    }
                    entry.setBottleneckResidues(brResidues);

                    bottlenecks.add(entry);
                } else if (StringUtils.startsWithIgnoreCase(line, "snapshot")) {
                    foundStart = true;
                }
            }
        }

        // ----- merged TUNNELS
        List<BottleneckEntry> mergedEntries = StatisticsMergedTunnelsHelper.getMergedBottlenecksEntries(result, bottlenecks);

        StatisticsMergedTunnelsHelper.safeAddMergedBottlenecksEntries(bottlenecks, mergedEntries);
        // ----- /merged TUNNELS

        return bottlenecks;
    }
}
