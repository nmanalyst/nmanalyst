package com.caversoft.loader.pdb;

import com.caversoft.core.utilities.ftp.FTPClient;
import com.caversoft.core.utilities.ftp.FTPConnectException;
import com.caversoft.core.utilities.ftp.FTPDecompressException;
import com.caversoft.core.utilities.ftp.FTPInterface;
import com.caversoft.core.utilities.ftp.FTPLoginException;
import com.caversoft.loader.AbstractStructureDownloader;
import com.caversoft.loader.exception.StructureDownloadException;
import com.caversoft.loader.exception.StructureIdException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

/**
 * Downloads structure files from the PDB database.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class PDBStructureDownloader extends AbstractStructureDownloader {

    private static final String 
          host = "ftp.wwpdb.org", // the IP address or the reachable domain
          username = "", // the username for login, empty string for anonymous
          password = "", // the password for login, empty string for anonymous
          BASE = "/pub/pdb/data/structures/", 
          ALL_DIR = BASE + "all/pdb";
    
    private static final boolean COMPRESSED = true;
    
    private final boolean includeObsoleteFiles;
    
    public PDBStructureDownloader() {
        this(false);
    }
    
    public PDBStructureDownloader(boolean includeObsoleteFiles) {
        this.includeObsoleteFiles = includeObsoleteFiles;
    }
    
    /**
     * Performs the PDB file download from PDB database.
     *
     * @param structureCode structure 4-character code
     * @param file destination file path
     * 
     * @return downloaded file
     * 
     * @throws StructureDownloadException when the connection could not be 
     * established or the file could not be downloaded or decompressed
     * @throws StructureIdException when the structure could not be found
     */
    @Override
    protected File downloadStructureImpl(String structureCode, File file) 
            throws StructureDownloadException, StructureIdException, InterruptedException {
        // create the set of directories where the PDB file will be searched for
        String[] dirs;
        if (includeObsoleteFiles && structureCode.length() >= 4) {
            String obsoleteDir = BASE + "obsolete/pdb/" + structureCode.substring(1, 3);
            dirs = new String[] { ALL_DIR, obsoleteDir };
        } else {
            dirs = new String[] { ALL_DIR };
        }
        
        // name of PDB file to download
        String filename = "pdb" + structureCode + ".ent.gz";

        InputStream stream = null;
        FileOutputStream structureFile = null;
        BufferedReader reader = null;
        BufferedWriter writer = null;

        // FTP connection is established
        FTPClient client = new FTPClient(FTPClient.Implementation.JAKARTA);
        try {
            client.connect(host);
            client.login(username, password);
            client.setMode(FTPInterface.Mode.PASSIVE);
            client.setTransferType(FTPInterface.TransferType.BINARY);
            
            // lookup the structure in the sequence of directories, get a stream
            StructureIdException fileNotFound = null;
            for (String dir: dirs) {
                try {
                    client.chdir(dir);
                    stream = getFileAsStream(client, filename);
                    if (stream != null) {
                      fileNotFound = null;
                      break;
                    }
                } catch (NullPointerException | IOException ex) {
                    fileNotFound = new StructureIdException(structureCode, ex);
                }
            }
            if (fileNotFound != null) {
                throw fileNotFound;
            }
        } catch (FTPConnectException | FTPLoginException | FTPDecompressException | IOException ex) {
            log.error(ex.getMessage());
            throw new StructureDownloadException(ex.getMessage(), ex.getCause());
        }

        if (stream == null) {
            throw new StructureIdException(structureCode);
        }
        
        try {
            // stream is initialized
            structureFile = new FileOutputStream(file);
            reader = new BufferedReader(new InputStreamReader(stream));
            writer = new BufferedWriter(new OutputStreamWriter(structureFile));
            String line = "";

            while (null != (line = reader.readLine())) {
                // cancellation support
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                writer.write(line);
                writer.newLine();
            }
        } catch (IOException ex) {
            throw new StructureDownloadException(ex);
        } finally {
            try {
                if (writer != null) {
                    writer.close();
                }
                if (reader != null) {
                    reader.close();
                } else {
                    stream.close();
                }
                if (structureFile != null) {
                    structureFile.close();
                }
            } catch (IOException ex) {
                // close quitely
            }
        }
        
        return file;
    }
    
    private static InputStream getFileAsStream(FTPClient client, String filename) 
            throws IOException, FTPDecompressException {
        
        return COMPRESSED ? client.getDecompressedStream(filename) 
                          : client.getStream(filename);
    }
    
}
