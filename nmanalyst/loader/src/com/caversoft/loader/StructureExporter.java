package com.caversoft.loader;

import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.structure.Structure;
import java.io.File;

/**
 * Exports structure to a file/files of specific format. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface StructureExporter {

    /**
     * Exports the structure to a file.
     *
     * @param structure structure to export
     * @param file file, into which the strcture is going to be exported
     */
    void exportStructure(Structure structure, File outputFile) throws StructureExportException;
    
     /**
     * Exports the specified structure to a file.
     *
     * @param structure structure to export
     * @param file file, into which the strcture is going to be exported
     */
    void exportStructure(Structure structure, int snapId, File outputFile) throws StructureExportException;
}
