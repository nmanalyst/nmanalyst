package com.caversoft.loader;

import java.io.File;
import net.tascalate.concurrent.Promise;

/**
 * Represent a structure downloader for a single data format.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface StructureDownloader {

    /**
     * Downloads a structure file from remote server to specified directory.
     *
     * @param structureId code representing the structure to be downloaded
     * @param destinationFile destination file for saving downloaded structure
     * 
     * @return future file
     */
    Promise<File> downloadStructure(String structureId, File destinationFile);
    
}
