package com.caversoft.loader.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.loader.LoaderController;
import com.caversoft.loader.StructureFileFilter;
import com.caversoft.loader.exception.UnknownStructureFormatException;
import com.caversoft.loader.gui.dynamics.OpenAsDynamicsQuestionDialog;
import com.caversoft.loader.gui.dynamics.OpenStructureFileWizardAction;
import com.caversoft.loader.gui.options.LoaderOptionsPanelController;
import com.caversoft.loader.mol.MOLStructureFileFilter;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.loader.mmcif.MMCIFStructureFileFilter;
import com.caversoft.loader.mol2.MOL2StructureFileFilter;
import com.caversoft.loader.pdbx.PDBXStructureFileFilter;
import com.caversoft.loader.pqr.PQRStructureFileFilter;
import com.caversoft.loader.sdf.SDFStructureFileFilter;
import com.caversoft.loader.util.SwingFileFilterAdapter;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.apache.commons.io.FilenameUtils;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

@ActionID(category = "File", id = "cz.caver.gui.structure.OpenPDBStructureAction")
@ActionRegistration(iconBase = "resources/icons/structure_open.png", displayName = "Open Structure(s)...")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 10),
    @ActionReference(path = "Toolbars/File", position = 10),
    @ActionReference(path = "Shortcuts", name = "D-O")
})
public final class OpenPDBStructureAction implements ActionListener {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    @Override
    public void actionPerformed(ActionEvent e) {
        File[] files;

        String pathToLoadFiles = (String) configuration.getParameter(Configuration.PARAM_LAST_SOURCE_DIRECTORY);
        JFileChooser fc = new JFileChooser((String) (pathToLoadFiles == null ? configuration.getParameter("CAVER_HOME_DIR") : pathToLoadFiles));

        FileFilter pdbFilter = new PDBStructureFileFilter().asChooserFilter();
        fc.addChoosableFileFilter(pdbFilter);
        fc.addChoosableFileFilter(new PDBXStructureFileFilter().asChooserFilter());
        fc.addChoosableFileFilter(new PQRStructureFileFilter().asChooserFilter());
        fc.addChoosableFileFilter(new MOLStructureFileFilter().asChooserFilter());
        fc.addChoosableFileFilter(new MOL2StructureFileFilter().asChooserFilter());
        fc.addChoosableFileFilter(new MMCIFStructureFileFilter().asChooserFilter());
        fc.addChoosableFileFilter(new SDFStructureFileFilter().asChooserFilter());
        fc.setFileFilter(pdbFilter);
        fc.setMultiSelectionEnabled(true);
        fc.setDialogTitle("Open Structure File (s)");

        int returnVal = fc.showOpenDialog(WindowManager.getDefault().getMainWindow());
        if (returnVal == JFileChooser.APPROVE_OPTION) {
            files = fc.getSelectedFiles();
        } else {
            return;
        }
        if (files[0] == null) {
            return;
        }

        // Get selected filter ext
        String filterExtensions[] = new String[]{};
        FileFilter filter = fc.getFileFilter();
        if (filter instanceof FileNameExtensionFilter) {
            FileNameExtensionFilter extFilter = (FileNameExtensionFilter) filter;
            filterExtensions = extFilter.getExtensions();
        } else if (filter instanceof SwingFileFilterAdapter) {
            java.io.FileFilter implFilter = ((SwingFileFilterAdapter) filter).getFileFilter();
            if (implFilter instanceof StructureFileFilter) {
                filterExtensions = ((StructureFileFilter) implFilter).getExtensions();
            }
        }

        // Check whether the file exists and exists only once
        Set<File> foundFiles = new HashSet<>();
        for (File file : files) {
            String fileExt = FilenameUtils.getExtension(file.getName());
            if (fileExt.isEmpty()) {
                int found = 0;
                for (String filterExt : filterExtensions) {
                    File fileWithExt = new File(file.getPath() + "." + filterExt);
                    if (fileWithExt.exists()) {
                        foundFiles.add(fileWithExt);
                        found++;
                    }
                }
                if (found == 0) {
                    Dialogs.fileNotFound(file);
                    return;
                } else if (found > 1) {
                    Dialogs.moreFilesWithDifferentExtsFound(file);
                    return;
                }
            } else {
                if (!file.exists()) {
                    Dialogs.fileNotFound(file);
                    return;
                }
                foundFiles.add(file);
            }
        }

        configuration.setParameter(Configuration.PARAM_LAST_SOURCE_DIRECTORY, fc.getCurrentDirectory().getAbsolutePath());

        if (foundFiles.size() > 4) {
            boolean open = true;
            boolean openDynamics = LoaderOptionsPanelController.getMultipleFilesAsDynamics();
            
            if (LoaderOptionsPanelController.getAskMultipleFiles()) {
                OpenAsDynamicsQuestionDialog dialog = new OpenAsDynamicsQuestionDialog(WindowManager.getDefault().getMainWindow());
                
                dialog.setVisible(true);
                int result = dialog.getReturnStatus();
                if (result != OpenAsDynamicsQuestionDialog.RET_CANCEL) {
                    openDynamics = result == OpenAsDynamicsQuestionDialog.RET_YES;
                    // update ask option
                    LoaderOptionsPanelController.setAskMultipleFiles(dialog.isShowAgain());
                    if (!dialog.isShowAgain()) {
                        LoaderOptionsPanelController.setMultipleFilesAsDynamics(openDynamics);
                    }
                } else {
                    open = false;
                }
            }
            
            if (open) {
                if (openDynamics) {
                    OpenStructureFileWizardAction.showOpenWizard(foundFiles.toArray(new File[] {}));
                } else {
                    openFiles(foundFiles.toArray(new File[]{}));
                }
            }
        } else {
            openFiles(foundFiles.toArray(new File[] {}));
        }
    }

    private void openFiles(File[] files) {
        LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
        
        List<File> unknown = new ArrayList<>();
        for (File f : files) {
            try {
                lc.loadStructure(f);
            } catch (UnknownStructureFormatException ex) {
                unknown.add(f);
            }
        }
        
        // report files with unknown structure file formats
        if (!unknown.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            
            sb.append("Unable to open structure(s) due to unknown file format:\n");
            sb.append("\n");
            for (File f : unknown) {
                sb.append(f.getAbsolutePath()).append("\n");
            }
            
            Dialogs.showErrorMessageDialog(sb.toString(), "Open Structure(s)");
        }
    }

}
