package com.caversoft.statistics.gui;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.caverapi.caver2.importexport.CSVExporter;
import com.caversoft.caverapi.caver2.importexport.Exporter;
import com.caversoft.caverapi.caver2.importexport.TXTExporter;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.statistics.StatisticsCalculator;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.RenderingRefresher;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableModel;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 * TODO JavaDoc
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad </a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StatisticsHelper {

    private static Comparator<Residue> residueComparator = null;
    private static GlobalSelection selection = null;
    private static SelectionController selectionController = null;
    private static Tunnel lastSelectedTunnel = null;

    // JB; TODO: this is also defined directly in Residue - i.e. this is necessary ans perhaps should be removed when the compare method is redesigned
    static {
        residueComparator = new Comparator<Residue>() {
            @Override
            public int compare(Residue r1, Residue r2) {
                return Integer.compare(r1.getId(), r2.getId());
            }
        };

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
    }

    /**
     *
     * @return
     */
    public static GlobalSelection getSelection() {
        return selection;
    }

    /**
     *
     * @param sel
     */
    public static void setSelection(GlobalSelection sel) {
        selection = sel;
    }

    /**
     * Computes contact atoms for a given tunnel snapshot.
     *
     * @param structure the structure
     * @param result the tunnel result (used only for caver3 computation)
     * @param snapshot the tunnel snapshot
     * @param clusterId the cluster ID (used only for caver3 computation)
     * @param tunnelId the tunnel ID (used only for caver3 computation)
     * @param customComputation if {@code true} the custom contact atoms
     * computation is executed; otherwise the caver3 computation is executed
     */
    public static void computeContactAtoms(Structure structure, TunnelResult result,
            TunnelSnapshot snapshot, int clusterId, int tunnelId, boolean customComputation) {
        
        if (snapshot.getContactAtoms() == null) {
            try {
                List<Set<Atom>> contacts;

                if (customComputation) {
                    contacts = StatisticsCalculator.getContactAtoms(snapshot, structure.getAtoms());
                } else {
                    contacts = new Caver3().runContactAtomsComputation(result, structure.getAtoms(), clusterId, tunnelId, snapshot.getSnapshotId());
                }

                snapshot.setContactAtoms(contacts);
            } catch (Exception ex) {
                Exceptions.printStackTrace(ex);
            }
        }
    }

    /**
     *
     * @param structure
     * @param snapshot
     * @return
     */
    public static List<Set<Residue>> getSurroundingResiduesInSnapshot(TunnelSnapshot snapshot) {
        // gets all residues based on atoms' IDs
        List<Set<Atom>> atoms = snapshot.getContactAtoms();
        List<Set<Residue>> residues = new ArrayList<>();

        if (atoms != null) {
            for (Set<Atom> set : atoms) {
                Set<Residue> spheresResids = new TreeSet<>(residueComparator);
                for (Atom a : set) {
                    spheresResids.add(a.getResidue());
                }
                residues.add(spheresResids);
            }
        }

        return residues;
    }

    /**
     *
     * @param structure
     * @param tunnel
     * @return
     */
    public static Set<Residue> getTunnelSurroundingResidues(Tunnel tunnel) {

        // gets all atoms' IDs
        Set<Residue> residues = new TreeSet<>(residueComparator);
        for (TunnelSnapshot ts : tunnel.getTunnelSnapshots()) {
            if (ts.getContactAtoms() != null) {
                List<Set<Residue>> snapResids = StatisticsHelper.getSurroundingResiduesInSnapshot(ts);

                for (Set<Residue> set : snapResids) {
                    residues.addAll(set);
                }
            }
        }

        return residues;
    }

    /**
     *
     * @param model
     */
    public static void saveData(String[] header, Object[][] data, List<String> metadata) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");
        fileChooser.addChoosableFileFilter(txtFilter);

        FileNameExtensionFilter csvFilter = new FileNameExtensionFilter("CSV - comma separated values (*.csv)", "csv");
        fileChooser.addChoosableFileFilter(csvFilter);
        fileChooser.setFileFilter(csvFilter);

        int code = fileChooser.showDialog(null, "Select File");
        if (code == JFileChooser.APPROVE_OPTION) {
            File selectedFile = fileChooser.getSelectedFile();

            if (fileChooser.getSelectedFile().getName().contains(".csv") || fileChooser.getFileFilter().equals(csvFilter)) {
                selectedFile = FileUtilities.ensureExtension(selectedFile, ".csv");
            } else {
                selectedFile = FileUtilities.ensureExtension(selectedFile, ".txt");
            }

            if (FileUtilities.canWrite(selectedFile) && FileUtilities.rewriteFileConfirm(selectedFile)) {
                Exporter exporter = null;
                try {
                    if (fileChooser.getSelectedFile().getName().contains(".csv")) {
                        if (!selectedFile.getName().contains((".csv"))) {
                            selectedFile = new File(selectedFile.getAbsolutePath() + ".csv");
                        }

                        exporter = new CSVExporter(selectedFile);
                        if (metadata != null) {
                            exporter.writeLines(metadata);
                        }
                        ((CSVExporter) exporter).exportRawData(header, data);
                    } else {
                        //if (fileChooser.getSelectedFile().getName().contains(".txt") || fileChooser.getFileFilter().equals(txtFilter)) {
                        if (!selectedFile.getName().contains(".txt")) {
                            selectedFile = new File(selectedFile.getAbsolutePath() + ".txt");
                        }

                        exporter = new TXTExporter(selectedFile);
                        if (metadata != null) {
                            exporter.writeLines(metadata);
                        }
                        ((TXTExporter) exporter).exportRawData(header, data, "\t");
                    }

                    if (exporter != null) {
                        exporter.close();
                    }
                } catch (FileNotFoundException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }

    public static void saveData(TableModel model, List<String> metadata) {
        String[] header = Exporter.getModelHeader(model);
        Object[][] data = Exporter.getModelData(model);

        StatisticsHelper.saveData(header, data, metadata);
    }

    public static void saveData(TableModel model) {
        StatisticsHelper.saveData(model, null);
    }

    /**
     * Highlight residues from the structure. Atoms are found within the
     * structure according to Residue identification [can be "int", "char:int"].
     *
     * @param tunnelID
     * @param snapshotID
     * @param sphereID
     */
    public static void highlightResidues(Set<Residue> residues) {
        if (residues.isEmpty()) {
            return;
        }

        Set<GlobalSelection> activeSelections = new HashSet<>();

        if (selection == null || !selectionController.getActiveSelections().contains(selection)) {
            if (selectionController.getActiveSelections().isEmpty()) {
                selection = new GlobalSelection(selectionController.generateSelectionId(), null);
                activeSelections.add(selection);
            } else {
                activeSelections.addAll(selectionController.getActiveSelections());
            }
        } else {
            selection.clear();
            activeSelections.add(selection);
        }

        for (GlobalSelection s : activeSelections) {
            selectionController.setProgrammaticSelection();
            s.select(new HashSet<StructureElement>(residues));

            if (!selectionController.getActiveSelections().contains(selection)) {
                selectionController.addSelection(null, s);
            }
        }
//        for (Residue r : residues) {
//            selectionController.setProgrammaticSelection();
//            selection.select(r);
//        }

        selectionController.setSelectionsChanged();

        RenderingRefresher.requestRefresh();
    }

    /**
     * Highlight residues from the structure.
     *
     * @param structure
     * @param residues
     */
    public static void highlightResidues(Tunnel tunnel, Set<Residue> residues) {
        // if residues from another tunnel are selected
        if (tunnel != lastSelectedTunnel) {
            selectionController.clearActiveSelections();
            lastSelectedTunnel = tunnel;
        }

        selectionController.clear();
        // add residues into selection
        for (Residue r : residues) {
            selectionController.setProgrammaticSelection();
            selectionController.select(r);
        }

        RenderingRefresher.requestRefresh();
    }

    public static void removeResiduesFromSelection(Set<Residue> residues) {
        if (residues == null) {
            return;
        }

        if (selection != null) {
            for (Residue r : residues) {
                selectionController.setProgrammaticSelection();
                selection.deselect(r);
            }

            RenderingRefresher.requestRefresh();
        }
    }

    public static void clearSelection() {
        selectionController.clear();

        if (lastSelectedTunnel != null) {
            lastSelectedTunnel.setHighlightedSpheres(null);
            lastSelectedTunnel.setHighlightedSphereColors(null);
        }

        RenderingRefresher.requestRefresh();
    }

    /**
     * Highlight atoms from the structure.
     *
     * @param structure
     * @param atoms
     */
    public static void highlightAtoms(Set<Atom> atoms) {
        int selectionId = selectionController.getSelections().size();
        //String selectionName = "Residues " + idef.toString();

        if (atoms.size() > 0) {
            if (selection == null) {
                selection = new GlobalSelection(selectionId, null);
                selectionController.addSelection(null, selection);
            } else {
                selection.clear();
            }

            for (Atom a : atoms) {
                selectionController.setProgrammaticSelection();
                selection.select(a);
            }

            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Highlight spheres of tunnels using TunnelHighlightStrategy.
     */
    public static void highlightSpheres(Tunnel tunnel, List<Vector4f> spheres) {
        if (tunnel == null) {
            tunnel = lastSelectedTunnel;
        }

        if (tunnel != null) {
            if (lastSelectedTunnel != null) {
                lastSelectedTunnel.setHighlightedSphereColors(null);
                lastSelectedTunnel.setHighlightedSpheres(null);
            }

            lastSelectedTunnel = tunnel;
            tunnel.setHighlightedSpheres(spheres);
        }
    }
}
