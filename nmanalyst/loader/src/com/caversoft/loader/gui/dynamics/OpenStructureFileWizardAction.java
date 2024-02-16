package com.caversoft.loader.gui.dynamics;

import com.caversoft.loader.LoaderController;
import com.caversoft.loader.StructureFileFormat;
import java.awt.Dialog;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.MessageFormat;
import java.util.Arrays;
import org.openide.DialogDisplayer;
import org.openide.WizardDescriptor;
import org.openide.awt.*;
import org.openide.util.Lookup;

/**
 * Action for triggering the structure opening wizard.
 */
//@ActionID(category = "File", id = "cz.caver.gui.structure.OpenStructureFileWizardAction")
//@ActionRegistration(iconBase = "resources/icons/structure_wizard.png", displayName = "Open Molecular Dynamics...")
//@ActionReferences({
//    @ActionReference(path = "Menu/File", position = 20),
//    @ActionReference(path = "Toolbars/File", position = 20)
//})
public final class OpenStructureFileWizardAction implements ActionListener {

    /**
     * Loader controller. Implements loading logic
     */
    private static LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);

    @Override
    public void actionPerformed(ActionEvent e) {
        showOpenWizard(null);
    }
    
    public static void showOpenWizard(File[] pdbFiles) {
        OpenStructureWizardIterator wizardIterator = new OpenStructureWizardIterator();
        if (pdbFiles != null) {
            // forward to PDB panel
            wizardIterator.nextPanel(StructureFileFormat.PDB);
        }
        
        @SuppressWarnings("unchecked")
        WizardDescriptor wizardDescriptor = new WizardDescriptor(wizardIterator);
        // {0} will be replaced by WizardDescriptor.Panel.getComponent().getName()
        // {1} will be replaced by WizardDescriptor.Iterator.name()
        wizardDescriptor.setTitleFormat(new MessageFormat("{0} ({1})"));
        wizardDescriptor.setTitle("Open Molecular Dynamics");
        //wizardDescriptor.setOptions(options);
        //wizardDescriptor.putProperty(WizardDescriptor., Boolean.FALSE);
        wizardDescriptor.putProperty(OpenStructureWizardPanel.SELECTED_FILES, pdbFiles);
        
        Dialog dialog = DialogDisplayer.getDefault().createDialog(wizardDescriptor);
        dialog.setVisible(true);
        dialog.toFront();
        
        boolean cancelled = wizardDescriptor.getValue() != WizardDescriptor.FINISH_OPTION;
        if (!cancelled) {
            File[] files = (File[]) wizardDescriptor.getProperty(OpenStructureWizardPanel.SELECTED_FILES);
            File topologyFile = files[0];
            File[] trajectoryFiles = Arrays.copyOfRange(files, 1, files.length);
            StructureFileFormat format = (StructureFileFormat) wizardDescriptor.getProperty(OpenStructureWizardPanel.FORMAT);
            Object o = wizardDescriptor.getProperty(OpenStructureWizardPanelPDB.DYNAMICS);
            
            boolean dynamic = true;
            if (o != null) {
                // for PDBs is selected otherwise is null
                dynamic = (Boolean) o;
            }

            if (format == StructureFileFormat.PDB && !dynamic) {
                for (File f : files) {
                    lc.loadStructureFromPDB(f);
                }
            } else if (format == StructureFileFormat.PDB && trajectoryFiles.length == 0) {
                // load dynamics from single PDB
                lc.loadDynamicsFromPDB(topologyFile);
            } else {
                lc.loadDynamics(topologyFile, trajectoryFiles, format);
            }
        }
    }
    
}
