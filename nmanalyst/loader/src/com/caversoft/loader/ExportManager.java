package com.caversoft.loader;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.util.SwingFileFilterAdapter;
import com.caversoft.structure.Structure;
import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JFileChooser;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ExportManager {
    
    public static void export(AbstractStructureFileExporter exporter, Set<Structure> structures, int snapshot) throws StructureExportException {
         Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        if (exporter == null) {
            return;
        }

        final JFileChooser chooser = new JFileChooser((String)configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR));   
        chooser.setFileFilter(new SwingFileFilterAdapter(exporter.getFileFilter()));
        chooser.setMultiSelectionEnabled(false);
        chooser.setDialogTitle(String.format("Export Structure to %s File...", exporter.getName()));

        if (structures.size() > 1) {
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        } else {
            chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        }

        //Selection of file, and exporting
        int returnVal = chooser.showDialog(null, "Export");
        if (returnVal == JFileChooser.CANCEL_OPTION) {
            return;
        }

        File file;
        if (structures.size() > 1) {
            file = chooser.getSelectedFile();
        } else {
            file = FileUtilities.ensureExtension(chooser.getSelectedFile(), exporter.getDefaultExtension());
        }

        for(Structure struct : structures) {
            File targetFile = exporter.createTargetFile(file, struct);
            
            exporter.exportStructure(struct, snapshot, targetFile);
        }
    }
    
    public static void export(AbstractStructureFileExporter exporter, Structure structure) throws StructureExportException {
        export(exporter, new HashSet<>(Arrays.asList(structure)), 0);
    }

    public static void export(AbstractStructureFileExporter exporter, Structure structure, int snapshot) throws StructureExportException {
        export(exporter, new HashSet<>(Arrays.asList(structure)), snapshot);
    }

    public static void export(AbstractStructureFileExporter exporter, Set<Structure> structures) {
        export(exporter, structures);
    }
}
