package cz.caver.bioprodict;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.gui.BioprodictTopComponent;
import cz.caver.bioprodict.web.Comm3dm;
import com.caversoft.structure.controller.StructureController;
import cz.caver.security.licences.Licence;
import cz.caver.security.licences.LicenceManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.xml.xpath.XPathExpressionException;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class BioprodictHelper {

    public static RequestProcessor RP = new RequestProcessor("interruptible tasks", 1, true);
    public static RequestProcessor.Task TASK = null;
    public static File BIOPRODICT_DIRECTORY = new File(FileUtilities.CAVER_HOME_FOLDER + File.separator + "3DM");
    public static final File BIOPRODICT_LICENCE_FILE = new File(FileUtilities.CAVER_HOME_FOLDER + File.separator + FileUtilities.LICENCES_DIRECTORY_NAME + File.separator + "3dm.anl");
    private static StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static HashMap<SuperFamily3dm, List<Compound3dm>> cachedCompounds = new HashMap<>();

    public static Structure getActiveStructure() {
        return structureController.getFirstActiveStructure();
    }

    /**
     *
     * @return
     */
    public static Licence readLicence() {
        Licence lic = null;
        try {
            lic = LicenceManager.fromFile(BIOPRODICT_LICENCE_FILE);

            if (!LicenceManager.isValidLicence(lic)) {
                LicenceManager.showInvalidValidLicenceDialog();
                lic = null;
            }
            //else if (LicenceManager.isExpired(lic)) {
            //    LicenceManager.showLicenceExpiredDialog(null);
            //}
        } catch (Exception e) {
            lic = null;
        } finally {
//            if (lic == null) {
//                lic = new Licence();
//            }
        }
        return lic;
    }

    /**
     * Stores raw data into 3DM directory.
     *
     * @param rawData
     * @param targetDir
     * @return
     */
    public static List<File> storeStructures(Map<String, List<String>> rawData, File targetDir) {
        if (rawData == null) {
            return null;
        }

        List<File> files = new ArrayList<>();

        if (!targetDir.exists()) {
            targetDir.mkdir();
        }

        for (Entry<String, List<String>> pair : rawData.entrySet()) {
            FileOutputStream fos;
            try {
                File file = new File(targetDir.getAbsolutePath() + File.separator + pair.getKey() + ".pdb");
                fos = new FileOutputStream(file);
                for (String str : pair.getValue()) {
                    fos.write(str.getBytes());
                }
                fos.flush();
                fos.close();
                files.add(file);
            } catch (IOException ex) {
                System.err.println("3DM saving structure error: " + ex.getMessage());
            }
        }

        return files;
    }

    /**
     * Ask the user to select a structure.
     *
     * @return
     */
    public static List<com.caversoft.structure.Structure> selectStructures() {

        List<Structure> cStructures = structureController.getStructures();

        List<com.caversoft.structure.Structure> availableStructures = new ArrayList<>();

        for (Structure cs : cStructures) {
            availableStructures.add(cs);
        }

        JList<com.caversoft.structure.Structure> listStructures = new JList<>(availableStructures.toArray(new com.caversoft.structure.Structure[0]));
        listStructures.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        if (JOptionPane.showConfirmDialog(null, listStructures, "Select a structure", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            return listStructures.getSelectedValuesList();
        }

        return null;
    }

    /**
     * Get a term to be searched in the 3DM database.
     *
     * @return
     */
    public static String getKeywordFromUser() {
        JTextField textField = new JTextField();

        JOptionPane.showMessageDialog(null, textField, "What to search in the 3DM database", JOptionPane.INFORMATION_MESSAGE);

        return textField.getText();
    }

    /**
     * When no input was inserted.
     */
    public static void inputValueMissingError() {
        JLabel label = new JLabel();
        label.setText("You have to input a value!");

        JOptionPane.showMessageDialog(null, label, "Input error", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * When no possibility was selected.
     */
    public static void selectedValueMissingError() {
        JLabel label = new JLabel();
        label.setText("You have to select a value!");

        JOptionPane.showMessageDialog(null, label, "Selection error", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Show generic error message.
     *
     * @param message
     */
    public static void showErrorMessage(String message) {
        JLabel label = new JLabel();
        label.setText(message);

        JOptionPane.showMessageDialog(null, label, "", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Ask user to select a compound.
     *
     * @param compounds
     * @return
     */
    public static Compound3dm selectCompound(List<Compound3dm> compounds) {
        JList<Compound3dm> superFamL = new JList<>(compounds.toArray(new Compound3dm[0]));
        superFamL.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        superFamL.setSelectedIndex(0);
        JScrollPane panel = new JScrollPane(superFamL);

        if (JOptionPane.showConfirmDialog(null, panel, "Select a compound", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            return superFamL.getSelectedValue();
        }

        return null;
    }

    /**
     * Allows the user to select a super family.
     *
     * @return
     */
    public static SuperFamily3dm selectSuperFamily(List<SuperFamily3dm> superFamilies) {
        if (superFamilies == null) {
            return null;
        }

        JList<SuperFamily3dm> superFamL = new JList<>(superFamilies.toArray(new SuperFamily3dm[0]));
        superFamL.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        //JScrollPane scrollPane = new JScrollPane(superFamL);        
        //scrollPane.setPreferredSize(new Dimension(500, 400));

        if (JOptionPane.showConfirmDialog(null, superFamL, "Select a superfamily", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            return superFamL.getSelectedValue();
        }

        return null;
    }

    /**
     *
     * @param sFam
     * @param sompounds
     */
    public static void cacheCompounds(SuperFamily3dm sFam, List<Compound3dm> sompounds) {
        cachedCompounds.put(sFam, sompounds);
    }

    /**
     *
     * @param superFamilyName
     * @return
     */
    public static List<Compound3dm> getCompoundsBySuperfamily(String superFamilyName) {
        for (Map.Entry<SuperFamily3dm, List<Compound3dm>> entry : cachedCompounds.entrySet()) {
            if (entry.getKey().getName().equals(superFamilyName)) {
                return entry.getValue();
            }
        }

        return null;
    }

    /**
     *
     * @param code
     * @return
     */
    public static SuperFamily3dm getSuperFamilyByCompoundCode(String code) {
        for (Map.Entry<SuperFamily3dm, List<Compound3dm>> entry : cachedCompounds.entrySet()) {
            for (Compound3dm compound : entry.getValue()) {
                if (compound.getIdef().toUpperCase().equals(code.toUpperCase())) {
                    return entry.getKey();
                }
            }
        }

        return null;
    }

    /**
     * Finds minimal position from 3dmpositions.
     *
     * @param positions
     * @return
     */
    public static Position3dm getMinPosition(List<Position3dm> positions) {
        if (positions == null || positions.isEmpty()) {
            return null;
        }

        Position3dm minPos = positions.get(0);

        for (Position3dm p : positions) {

            if (p.getValue() < minPos.getValue()) {
                minPos = p;
            }
        }

        return minPos;
    }

    /**
     * Finds maximal position from 3dmpositions.
     *
     * @param positions
     * @return
     */
    public static Position3dm getMaxPosition(List<Position3dm> positions) {
        if (positions == null || positions.isEmpty()) {
            return null;
        }

        Position3dm maxPos = positions.get(0);

        for (Position3dm p : positions) {
            if (p.getValue() > maxPos.getValue()) {
                maxPos = p;
            }
        }

        return maxPos;
    }

    /**
     * Show downloaded data in the GUI panel.
     *
     * @param positions
     * @param residues
     */
    public static void showInPanel(Structure structure, String propName, List<Position3dm> positions, List<Residue> residues) {
        BioprodictTopComponent tc = (BioprodictTopComponent) WindowManager.getDefault().findTopComponent("BioprodictTopComponent");
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();

        tc.addTabPage(structure, propName, positions, residues);
    }

    /**
     *
     * @param structure
     * @param propName
     * @param positions
     * @param residues
     */
    public static void showInPanel(Structure structure, String propName, List<Article3dm> articles) {
        BioprodictTopComponent tc = (BioprodictTopComponent) WindowManager.getDefault().findTopComponent("BioprodictTopComponent");
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();

        tc.addTabPage(structure, propName, articles);
    }

    /**
     *
     * @return
     */
    public static Map<String, List<String>> downloadStructureFrom3dm() {
        try {
            if (!BioprodictHelper.checkLicence()) {
                return new HashMap<>();
            }

            Comm3dm comm = new Comm3dm();
            comm.init();

            // setting to UI
            Map<String, List<String>> rawData = new HashMap<>();

            SuperFamily3dm superFamily = BioprodictHelper.selectSuperFamily(comm.getSuperFamilies());

            if (superFamily == null) {
                return null;
            }

            String keyword = BioprodictHelper.getKeywordFromUser();

            if (keyword == null || keyword.isEmpty()) {
                BioprodictHelper.inputValueMissingError();
                return null;
            }


            List<Compound3dm> compounds = comm.searchCompounds(superFamily, keyword);

            // temporary save for future faster reload
            BioprodictHelper.cacheCompounds(superFamily, compounds);

            // selection of compound
            Compound3dm selectedCompound = BioprodictHelper.selectCompound(compounds);

            if (selectedCompound == null) {
                BioprodictHelper.selectedValueMissingError();
                return null;
            }

            List<Structure3dm> structures = comm.getStructures(superFamily, selectedCompound);

            if (structures == null) {
                BioprodictHelper.showErrorMessage(Comm3dm.ERROR_MESSAGE);
                return null;
            }

            for (Structure3dm struct : structures) {
                if (!rawData.containsKey(struct.getName())) {
                    rawData.put(struct.getName(), new ArrayList<String>());
                }

                rawData.get(struct.getName()).add(struct.getData());
            }

            return rawData;
        } catch (XPathExpressionException ex) {
            Exceptions.printStackTrace(ex);

            return null;
        }
    }

    /**
     *
     * @param positions
     * @return
     */
    public static List<Position3dm> convert(List<LiteraturePosition3dm> positions) {
        List<Position3dm> poss = new ArrayList<>();

        for (LiteraturePosition3dm lp : positions) {
            poss.add(new Position3dm(lp.getSFamId(), lp.getNumber(), lp.getNumber(), lp.getMutations()));
        }

        return poss;
    }

    /**
     *
     * @return
     */
    public static boolean checkLicence() {
        try {
            if (Comm3dm.LICENCE == null) {
                Dialogs.showMessageDialog("Credentials are missing. Set licencing information under 'File/Application Settings/Licences/Bioprodict' tab.", 0);
                return false;
            } else {
                return LicenceManager.isValidLicence(Comm3dm.LICENCE);
            }
        } catch (Exception e) {
            return false;
        }
    }
}
