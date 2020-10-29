package com.caversoft.loader.gui;

import com.caversoft.loader.LoaderTasks;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.MessageFormat;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import org.openide.DialogDisplayer;
import org.openide.WizardDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;

@ActionID(category = "File", id = "cz.caver.gui.structure.DownloadPDBStructureAction")
@ActionRegistration(iconBase = "resources/icons/structure_download.png", displayName = "Download Structure...")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 30, separatorAfter = 35),
    @ActionReference(path = "Toolbars/File", position = 30)})
public final class DownloadPDBStructureAction implements ActionListener {
  
    private WizardDescriptor.Panel<WizardDescriptor>[] panels;

    @Override
    public void actionPerformed(ActionEvent e) {
        @SuppressWarnings("unchecked")
        WizardDescriptor wizardDescriptor = new WizardDescriptor(getPanels());
        // {0} will be replaced by WizardDesriptor.Panel.getComponent().getName()
        wizardDescriptor.setTitleFormat(new MessageFormat("{0}"));
        wizardDescriptor.setTitle("Download PDB Structure File");
        Dialog dialog = DialogDisplayer.getDefault().createDialog(wizardDescriptor);
        dialog.setVisible(true);
        dialog.toFront();
        boolean cancelled = wizardDescriptor.getValue() != WizardDescriptor.FINISH_OPTION;
        
        boolean overwrite = Boolean.TRUE.equals(wizardDescriptor.getProperty("overwritefiles"));
        boolean exists = false;
                
        String destination = (String) wizardDescriptor.getProperty("destination");        
        String code = (String) wizardDescriptor.getProperty("code");
        String filename = (String) wizardDescriptor.getProperty("code");
                
        // check if there is already an existing file with the code; but only if overwriting of files in enabled
        if (!overwrite) {
            File f = new File(destination + System.getProperty("file.separator") + code + ".pdb");
            if (f.exists() && !f.isDirectory()) {
                exists = true;
            }
        }

        // if file exists, ask whether to select a new name for file or overwrite the file
        if (exists) {            
            Object[] options = { "Rename the new file", "Overwrite the file" };
            int result = JOptionPane.showOptionDialog(null,
                    "Do you want to rename the new file or overwrite the existing file?", 
                    "File already exists!",                     
                    JOptionPane.DEFAULT_OPTION, 
                    JOptionPane.QUESTION_MESSAGE, 
                    null, 
                    options, 
                    options[0]);
            if (result == 0) {
                filename = JOptionPane.showInputDialog("Input a name for the new file");
            }
        }
        
        if (!cancelled) {
            boolean load = Boolean.FALSE.equals(wizardDescriptor.getProperty("downloadonly"));
            boolean obsolete = Boolean.TRUE.equals(wizardDescriptor.getProperty("includeobsolete"));
            LoaderTasks.downloadStructure(code, obsolete, load, new File(destination));
        }
    }

    /**
     * Initialize panels representing individual wizard's steps and sets various
     * properties for them influencing wizard appearance.
     */
    @SuppressWarnings("unchecked")
    private WizardDescriptor.Panel<WizardDescriptor>[] getPanels() {
        if (panels == null) {
            panels = (WizardDescriptor.Panel<WizardDescriptor>[]) new WizardDescriptor.Panel<?>[] {
                new DownloadPDBStructureWizardPanel()
            };

            //String[] steps = new String[panels.length];
            for (int i = 0; i < panels.length; i++) {
                Component c = panels[i].getComponent();
                // Default step name to component name of panel. Mainly useful
                // for getting the name of the target chooser to appear in the
                // list of steps.
                // steps[i] = c.getName();
                if (c instanceof JComponent) { // assume Swing components
                    JComponent jc = (JComponent) c;
                    // Sets step number of a component
                    // if using org.openide.dialogs >= 7.8, can use WizardDescriptor.PROP_*:
                    jc.putClientProperty("WizardPanel_contentSelectedIndex", new Integer(i));
                    // Sets steps names for a panel
                    //jc.putClientProperty("WizardPanel_contentData", steps);
                    // Turn on subtitle creation on each step
                    jc.putClientProperty("WizardPanel_autoWizardStyle", Boolean.TRUE);
                    // Show steps on the left side with the image on the background
                    jc.putClientProperty("WizardPanel_contentDisplayed", Boolean.TRUE);
                    // Turn on numbering of all steps
                    //jc.putClientProperty("WizardPanel_contentNumbered", Boolean.TRUE);
                    // Custom background image is set
                    jc.putClientProperty(WizardDescriptor.PROP_IMAGE, ImageUtilities.loadImage("resources/wizard_background.png", true));
                }
            }
        }
        return panels;
    }
    
}
