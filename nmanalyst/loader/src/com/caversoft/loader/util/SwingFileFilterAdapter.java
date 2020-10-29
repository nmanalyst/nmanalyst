package com.caversoft.loader.util;

import com.caversoft.loader.StructureFileFilter;
import java.io.File;
import javax.swing.filechooser.FileFilter;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SwingFileFilterAdapter extends FileFilter {

    private java.io.FileFilter fileFilter;
    private String description;

    public SwingFileFilterAdapter(java.io.FileFilter fileFilter) {
        this(fileFilter, "");
        
        if(fileFilter instanceof StructureFileFilter) {
            description = ((StructureFileFilter)fileFilter).getDescription();
        }
    }

    public SwingFileFilterAdapter(java.io.FileFilter fileFilter, String description) {
        this.fileFilter = fileFilter;
        this.description = description;
    }

    @Override
    public boolean accept(File f) {
        return fileFilter.accept(f);
    }

    @Override
    public String getDescription() {
        return description;
    }
    
    public java.io.FileFilter getFileFilter() {
        return fileFilter;
    }
    
}
