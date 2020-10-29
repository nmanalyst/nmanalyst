package com.caversoft.loader;

import com.caversoft.loader.io.RandomAccessFileInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LoaderUtils {

    public static BufferedReader determineInputReader(File file) throws IOException {
        BufferedReader in;

        if (file.getAbsolutePath().toLowerCase().endsWith(".gz")) {
            GZIPInputStream gzip = new GZIPInputStream(new FileInputStream(file));
            in = new BufferedReader(new InputStreamReader(gzip));
        } else if (file.getAbsolutePath().toLowerCase().endsWith(".zip")) {
            ZipFile zipFile = new ZipFile(file);
            if (zipFile.entries().hasMoreElements()) {
                ZipEntry entry = zipFile.entries().nextElement();
                in = new BufferedReader(new InputStreamReader(zipFile.getInputStream(entry)));
            } else {
                return null;
            }
        } else {
            in = new BufferedReader(new InputStreamReader(new FileInputStream(file)));
        }

        return in;
    }

    public static InputStream determineInputStream(File file) throws IOException {
        if (file.getAbsolutePath().toLowerCase().endsWith(".gz")) {
            // it is GZ, we need GZipInputStream
            return new GZIPInputStream(new FileInputStream(file));
        } else if (file.getAbsolutePath().toLowerCase().endsWith(".zip")) {
            // it is ZIP, we need ZipInputStream
            ZipFile zipFile = new ZipFile(file);
            if (zipFile.entries().hasMoreElements()) {
                ZipEntry entry = zipFile.entries().nextElement();
                return zipFile.getInputStream(entry);
            } else {
                throw new IOException("ZIP file does not have any element");
            }
        } else {
            return new RandomAccessFileInputStream(file);
        }
    }
    
    /**
     * 
     * @param sources
     * @return 
     */
    public static List<File> getTrajectoryFiles(List<File> sources) {
        List<File> trajectories = new ArrayList<>();
        
        for (File s : sources) {
            // pattern is e.g. "C:/../../file.traj[21]"
            String name = s.getPath();
            if (!name.endsWith("[0]")) {
                continue;
            }
            
            name = name.substring(0, name.length() - 3);
            trajectories.add(new File(name));
        }
        
        return trajectories;
    }
    
}
