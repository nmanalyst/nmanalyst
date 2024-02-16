package com.caversoft.loader.gui.dynamics;

import com.caversoft.loader.DynamicsConverter;
import com.caversoft.loader.StructureFileFormat;
import com.caversoft.loader.amber.AmberStructureLoader;
import com.caversoft.loader.charmm.CHARMMStructureLoader;
import com.caversoft.loader.gromacs.GromacsStructureLoader;
import java.awt.Dialog;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.HashSet;
import javax.swing.JFileChooser;
import org.openide.DialogDisplayer;
import org.openide.WizardDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

//@ActionID(category = "File", id = "com.caversoft.loader.gui.ConvertDynamicsAction")
//@ActionRegistration(iconBase = "resources/icons/structure_export_dynamics.png", displayName = "Convert Dynamics...")
//@ActionReferences({
//    @ActionReference(path = "Menu/File", position = 36, separatorAfter = 37),
//    @ActionReference(path = "Toolbars/File", position = 34)
//})
public final class ConvertDynamicsAction implements ActionListener {

    /**
     * Maximum number of loaded snapshots; set to -1 for unlimited.
     */
    private DynamicsConverter exporter;

    @Override
    public void actionPerformed(ActionEvent e) {
        @SuppressWarnings("unchecked")
        WizardDescriptor wizardDescriptor = new WizardDescriptor(new OpenStructureWizardIterator(new HashSet<>(Arrays.asList("pdb"))));
        // {0} will be replaced by WizardDescriptor.Panel.getComponent().getName()
        // {1} will be replaced by WizardDescriptor.Iterator.name()
        wizardDescriptor.setTitleFormat(new MessageFormat("{0} ({1})"));
        wizardDescriptor.setTitle("Convert Molecular Dynamics to PDBs");
        //wizardDescriptor.setOptions(options);
        //wizardDescriptor.putProperty(WizardDescriptor., Boolean.FALSE);
        
        Dialog dialog = DialogDisplayer.getDefault().createDialog(wizardDescriptor);
        dialog.setVisible(true);
        dialog.toFront();
        
        boolean cancelled = wizardDescriptor.getValue() != WizardDescriptor.FINISH_OPTION;
        if (!cancelled) {
            File[] files = (File[]) wizardDescriptor.getProperty("selectedFiles");
            File topology = files[0];
            File[] trajectoryFiles = Arrays.copyOfRange(files, 1, files.length);
            StructureFileFormat format = (StructureFileFormat) wizardDescriptor.getProperty("format");
            
            //Object o = wizardDescriptor.getProperty("dynamic");
            //boolean dynamic; //for PDBs is selected otherwise is null
            //if (o != null) { //
            //    dynamic = (Boolean) o;
            //} else {
            //    dynamic = false;
            //}

            if (format == StructureFileFormat.PDB) {
                throw new UnsupportedOperationException("Exporting dynamics in PDB to PDB not supported");
            }
            
            switch (format) {
                case AMBER:                    
                    exporter = new AmberStructureLoader();
                    break;
                case GROMACS:
                    exporter = new GromacsStructureLoader();
                    break;
                case CHARMM:
                    exporter = new CHARMMStructureLoader();
                    break;
            }
            
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

            int result = chooser.showDialog(null, "OK");
            if (result == JFileChooser.APPROVE_OPTION) {
                File exportDir = chooser.getSelectedFile();
                exporter.convertDynamicsToPDBSequence(topology, trajectoryFiles, exportDir);
            }
        }
    }
}
