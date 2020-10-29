package com.caversoft.loader.mmcif;

import com.caversoft.loader.AbstractStructureDownloader;
import com.caversoft.loader.exception.StructureDownloadException;
import com.caversoft.loader.exception.StructureIdException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * MMCIF structure downloader which downloads files from RCSB PDB database.
 * See <a href="https://www.rcsb.org/pdb/static.do?p=download/http/index.html">
 * https://www.rcsb.org/pdb/static.do?p=download/http/index.html</a>.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class MMCIFStructureDownloader extends AbstractStructureDownloader {

    private static final String SERVICE_URL = "https://files.rcsb.org/download/";
    private static final String MMCIF_EXT = ".cif.gz";

    @Override
    protected File downloadStructureImpl(String structureId, File file)
            throws StructureIdException, StructureDownloadException, InterruptedException {
        
        String url = SERVICE_URL + structureId.toLowerCase() + MMCIF_EXT;
        
        // download
        try (InputStream in = new URL(url).openStream();
                OutputStream out = new FileOutputStream(file)) {
            
            InputStream unzipped = new GZIPInputStream(in);
            
            // copy interruptibely
            byte[] buf = new byte[4096];
            int read;
            while ((read = unzipped.read(buf)) > -1) {
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                out.write(buf, 0, read);
            }
            
            return file;
        } catch (IOException ex) {
            throw new StructureDownloadException(ex);
        }
    }
    
}
