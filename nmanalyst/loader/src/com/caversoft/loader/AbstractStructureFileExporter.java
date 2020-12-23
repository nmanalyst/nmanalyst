package com.caversoft.loader;

import com.caversoft.structure.Structure;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;

/**
 * Abstract structure exporter.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public abstract class AbstractStructureFileExporter implements StructureExporter {

//    protected File file;
    protected FileOutputStream output;
    protected BufferedWriter writer;
    protected String ERROR_MESSAGE;
    protected String name;
    
    private StructureFileFilter fileFilter = null;
    
    public AbstractStructureFileExporter(String name) {
        this.name = name;
    }
    
    public AbstractStructureFileExporter(String name, StructureFileFilter filter) {
        this(name);
        
        fileFilter = filter;
    }
    
    public StructureFileFilter getFileFilter() {
        return fileFilter;
    }
    
    public String getName() {
        return this.name;
    }
    
    public File createTargetFile(File rootDir, Structure structure) {
        // TODO:
        return rootDir;
    }
    
    public String getDefaultExtension() {
        return fileFilter.getExtensions()[0];
    }

//    /**
//     * Creates new structure exporter with given output file.
//     *
//     * @param file file, into which the strcture is going to be exported
//     */
//    public AbstractStructureFileExporter(File file) {
//        this.file = file;
//        ERROR_MESSAGE = "Export to file " + file.getName() + " failed.";
//    }
}
