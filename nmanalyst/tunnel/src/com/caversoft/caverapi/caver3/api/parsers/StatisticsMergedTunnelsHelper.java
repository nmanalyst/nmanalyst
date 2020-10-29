package com.caversoft.caverapi.caver3.api.parsers;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import caver.api.io.BottleneckEntry;
import caver.api.io.ResidueEntry;
import caver.api.io.SummaryEntry;
import caver.api.io.TunnelCharacteristicsEntry;
import caver.api.io.TunnelProfileEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsMergedTunnelsHelper {

    public static List<SummaryEntry> getMergedSummaryEntries(TunnelResult result, List<SummaryEntry> entries) {
        List<SummaryEntry> mergedEntries = new ArrayList<>();

        for (Tunnel tunnel : result.getTunnels()) {
            if (tunnel.isMerged()) {
                List<SummaryEntry> tunnelEntries = new ArrayList<>();

                for (int i = 0; i < tunnel.getMergedTunnelsPriorities().size(); i++) {
                    Tunnel t = tunnel.getTunnelResult().getTunnelByPriority(tunnel.getMergedTunnelsPriorities().get(i));
                    if (t == null) {
                        continue;
                    }

                    SummaryEntry te = findSummaryEntry(entries, t.getPriority());

                    if (te != null) {
                        tunnelEntries.add(te);
                    }
                }

                SummaryEntry mergedEntry = mergeSummaryEntries(tunnel, tunnelEntries);

                if (mergedEntry != null) {
                    mergedEntries.add(mergedEntry);
                }
            }
        }

        return mergedEntries;
    }

    private static SummaryEntry mergeSummaryEntries(Tunnel tunnel, List<SummaryEntry> entries) {
        float avgBR = 0;
        float sd = 0;
        float maxBR = 0;
        float avgL = 0;
        float sd2 = 0;
        float avgC = 0;
        float sd3 = 0;
        float priority = Float.MAX_VALUE;
        float avgT = 0;
        float sd4 = 0;

        for (SummaryEntry entry : entries) {
            avgBR += entry.getAvg_br();
            sd += entry.getSd();
            maxBR = Math.max(maxBR, entry.getMax_br());
            avgL += entry.getAvg_l();
            sd2 += entry.getSd2();
            avgC += entry.getAvg_c();
            sd3 += entry.getSd3();
            priority = Math.min(priority, entry.getPriority());
            if(entry.getAvg_throughput() instanceof Float)
                avgT += (float)entry.getAvg_throughput();
            
            if(entry.getSd4() instanceof Float)
                sd4 += (float)entry.getSd4();
        }

        avgBR /= entries.size();
        sd /= entries.size();
        sd2 /= entries.size();
        avgC /= entries.size();
        sd3 /= entries.size();
        avgT /= entries.size();
        sd4 /= entries.size();

        SummaryEntry result = new SummaryEntry();
        result.setId(tunnel.getId());
        result.setNo(tunnel.getTunnelsCount());
        result.setNo_snaps(tunnel.getNumberOfUniqueSnapshots());
        result.setAvg_br(avgBR);
        result.setSd(sd);
        result.setMax_br(maxBR);
        result.setAvg_l(avgL);
        result.setSd2(sd2);
        result.setAvg_c(avgC);
        result.setSd3(sd3);
        result.setPriority(priority);
        result.setAvg_throughput(avgT);
        result.setSd4(sd4);

        return result;
    }

    private static SummaryEntry findSummaryEntry(List<SummaryEntry> entries, int tunnelId) {
        for (SummaryEntry entry : entries) {
            if (entry.getId() == tunnelId) {
                return entry;
            }
        }

        return null;
    }

    public static void safeAddMergedSummaryEntries(List<SummaryEntry> allEntries, List<SummaryEntry> mergedEntries) {
        // TODO:
        allEntries.addAll(mergedEntries);
    }

    public static void mergeResidueEntries(TunnelResult result, Set<ResidueEntry> entries) {
        for (Tunnel tunnel : result.getTunnels()) {
            if (tunnel.isMerged()) {
                for (ResidueEntry entry : entries) {
                    for (Integer mergeSource : tunnel.getMergedTunnelsPriorities()) {
                        if (entry.getClusterIds().contains(mergeSource)) {
                            int index = entry.getClusterIds().indexOf(mergeSource);

                            entry.getN().add(entry.getN().get(index));
                            entry.getSideN().add(entry.getSideN().get(index));
                            entry.addNoSnap(entry.getNoSnap(entry.getClusterIds().get(index)));
                            entry.getClusterIds().add(tunnel.getPriority());

                            break;
                        }
                    }
                }
            }
        }
    }

    public static void safeAddMergedResidueEntries(List<ResidueEntry> allEntries, List<ResidueEntry> mergedEntries) {
        // TODO: check for similarity etc.
        allEntries.addAll(mergedEntries);
    }

    public static List<BottleneckEntry> getMergedBottlenecksEntries(TunnelResult result, List<BottleneckEntry> entries) {
        List<BottleneckEntry> mergedEntries = new ArrayList<>();

        for (Tunnel tunnel : result.getTunnels()) {
            if (tunnel.isMerged()) {
                List<BottleneckEntry> entriesToMerge = new ArrayList<>();

                for (Integer i : tunnel.getMergedTunnelsPriorities()) {
                    BottleneckEntry entry = findBottleneckEntry(entries, i);

                    if (entry != null) {
                        entriesToMerge.add(entry);
                    }
                }

                mergedEntries.add(mergeBottleneckEntries(tunnel, entriesToMerge));
            }
        }

        return mergedEntries;
    }

    private static BottleneckEntry findBottleneckEntry(List<BottleneckEntry> entries, int tunnelPriority) {
        for (BottleneckEntry entry : entries) {
            if (entry.getClusterId() == tunnelPriority) {
                return entry;
            }
        }

        return null;
    }

    private static BottleneckEntry mergeBottleneckEntries(Tunnel tunnel, List<BottleneckEntry> entries) {
        BottleneckEntry entry = new BottleneckEntry();
        entry.setTunnelId(tunnel.getId());
        entry.setClusterId(tunnel.getPriority());

        int bottleneckIndex = 0;
        float bottleneck = Float.MAX_VALUE;
        for (int i = 0; i < entries.size(); i++) {
            BottleneckEntry e = entries.get(i);
            
            if(e.getBottleneckR() < bottleneck) {
                bottleneck = e.getBottleneckR();
                bottleneckIndex = i;
            }
            
            entry.setSnapshot(e.getSnapshot());
            
            if (entry.getBottleneckResidues() == null) {
                entry.setBottleneckResidues(new ArrayList<ResidueEntry>());
            }

            for (ResidueEntry re : e.getBottleneckResidues()) {
                if (!entry.getBottleneckResidues().contains(re)) {
                    entry.getBottleneckResidues().add(re);
                }
            }
        }
        
        entry.setBottleneckX(entries.get(bottleneckIndex).getBottleneckX());
        entry.setBottleneckY(entries.get(bottleneckIndex).getBottleneckY());
        entry.setBottleneckZ(entries.get(bottleneckIndex).getBottleneckZ());

        return entry;
    }

    public static void safeAddMergedBottlenecksEntries(List<BottleneckEntry> allEntries, List<BottleneckEntry> mergedEntries) {
        // TODO: check for similarity etc.
        allEntries.addAll(mergedEntries);
    }

    public static List<TunnelProfileEntry> getMergedTunnelProfilesEntries(TunnelResult result, List<TunnelProfileEntry> entries) {
        List<TunnelProfileEntry> mergedEntries = new ArrayList<>();

        for (Tunnel t : result.getTunnels()) {
            if (t.isMerged()) {
                List<TunnelProfileEntry> entriesToMerge = new ArrayList<>();

                for (Integer i : t.getMergedTunnelsPriorities()) {
                    TunnelProfileEntry e = findTunnelProfilesEntry(i, result.getTunnelByPriority(i).getId(), entries);

                    if (e != null) {
                        entriesToMerge.add(e);
                    }
                }

                mergedEntries.add(mergeTunnelProfiles(t, entriesToMerge));
            }
        }

        return mergedEntries;
    }

    private static TunnelProfileEntry findTunnelProfilesEntry(int tunnelPriority, int tunnelId, List<TunnelProfileEntry> entries) {
        for (TunnelProfileEntry e : entries) {
            if (e.getClusterId() == tunnelPriority && e.getTunnelId() == tunnelId) {
                return e;
            }
        }

        return null;
    }
     
    private static TunnelProfileEntry mergeTunnelProfiles(Tunnel tunnel, List<TunnelProfileEntry> entries) {
        TunnelProfileEntry entry = new TunnelProfileEntry();

        float cost = Float.MAX_VALUE;
        float curvature = 0;
        float bottleneck = Float.MAX_VALUE;
        float length = 0;
        float throughput = Float.MAX_VALUE;
        String snapshot = null;
        for (TunnelProfileEntry e : entries) {            
            snapshot = e.getSnapshot();
            cost = Math.min(cost, e.getCost());
            curvature = Math.max(curvature, e.getCurvature());
            bottleneck = Math.min(bottleneck, e.getBottleneck());
            length += e.getLength();
            throughput = Math.min(throughput, e.getThroughput());
        }

        entry.setTunnelId(tunnel.getId());
        entry.setClusterId(tunnel.getPriority());
        entry.setSnapshot(snapshot);
        entry.setBottleneck(bottleneck);
        entry.setCost(cost);
        entry.setCurvature(curvature);
        entry.setLength(length);
        entry.setThroughput(throughput);

        // TODO: another properties

        return entry;
    }
    
    public static void safeAddMergedTunnelProfilesEntries(List<TunnelProfileEntry> allEntries, List<TunnelProfileEntry> mergedEntries) {
        // TODO: check for similarity etc.
        allEntries.addAll(mergedEntries);
    }

    public static List<TunnelCharacteristicsEntry> getMergedCharacteristicsEntries(TunnelResult result, List<TunnelCharacteristicsEntry> entries) {
        List<TunnelCharacteristicsEntry> mergedEntries = new ArrayList<>();

        for (Tunnel t : result.getTunnels()) {
            if (t.isMerged()) {
                List<TunnelCharacteristicsEntry> entriesToMerge = new ArrayList<>();

                for (Integer i : t.getMergedTunnelsPriorities()) {
                    TunnelCharacteristicsEntry e = findTunnelCharasteristicsEntry(i, entries);

                    if (e != null) {
                        entriesToMerge.add(e);
                    }
                }

                mergedEntries.add(mergeTunnelCharacteristics(t, entriesToMerge));
            }
        }


        return mergedEntries;
    }

    private static TunnelCharacteristicsEntry findTunnelCharasteristicsEntry(int tunnelPriority, List<TunnelCharacteristicsEntry> entries) {
        for (TunnelCharacteristicsEntry e : entries) {
            if (e.getPriority() == tunnelPriority) {
                return e;
            }
        }

        return null;
    }

    private static TunnelCharacteristicsEntry mergeTunnelCharacteristics(Tunnel tunnel, List<TunnelCharacteristicsEntry> entries) {
        TunnelCharacteristicsEntry entry = new TunnelCharacteristicsEntry();

        float cost = Float.MAX_VALUE;
        float curvature = 0;
        float bottleneck = Float.MAX_VALUE;
        float length = 0;
        float throughput = Float.MAX_VALUE;
        String snapshot = null;
        int snapshotId = 0;
        for (TunnelCharacteristicsEntry e : entries) {
            snapshot = e.getSnapshot();
            cost = Math.min(cost, e.getCost());
            curvature = Math.max(curvature, e.getCurvature());
            bottleneck = Math.min(bottleneck, e.getBottleneck());
            length += e.getLength();
            throughput = Math.min(throughput, e.getThroughput());
            snapshotId = e.getSnapshotId();
        }

        entry.setTunnelId(tunnel.getId());
        entry.setClusterId(tunnel.getPriority());
        entry.setSnapshot(snapshot);
        entry.setBottleneck(bottleneck);
        entry.setCost(cost);
        entry.setCurvature(curvature);
        entry.setLength(length);
        entry.setThroughput(throughput);
        entry.setSnapshotId(snapshotId);

        // TODO: another properties

        return entry;
    }

    public static void safeAddCharacteristicsEntries(List<TunnelCharacteristicsEntry> allEntries, List<TunnelCharacteristicsEntry> mergedEntries) {
        // TODO: check for similarity etc.
        allEntries.addAll(mergedEntries);
    }
}
