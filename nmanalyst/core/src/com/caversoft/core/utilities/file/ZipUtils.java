package com.caversoft.core.utilities.file;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;

/**
 * ZIP utilities that employ {@link ZipInputStream} and {@link ZipOutputStream}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class ZipUtils {

    /**
     * Archives folder to a ZIP and includes all files in directory specified.
     * The files will be compressed.
     * 
     * @param zip
     * @param folder
     * 
     * @throws IOException 
     */
    public static void zipFolder(File zip, File folder) throws IOException {
        zipFolder(zip, folder, Collections.<File>emptySet());
    }
    
    /**
     * Archives folder to a ZIP and includes all files in directory specified.
     * 
     * @param zip
     * @param folder
     * @param compressed 
     * 
     * @throws IOException 
     */
    public static void zipFolder(File zip, File folder, boolean compressed) throws IOException {
        zipFolder(zip, folder, Collections.<File>emptySet(), compressed);
    }
    
    /**
     * Archives folder to a ZIP and includes only files in the directories
     * specified by {@code folderFilter}. The files will be compressed.
     * 
     * @param zip
     * @param folder
     * @param folderFilter include only those subfulders. Must not be null.
     * 
     * @throws IOException 
     */
    public static void zipFolder(File zip, File folder, Set<File> folderFilter)
            throws IOException {
        
        zipFolder(zip, folder, folderFilter, true);
    }
    
    /**
     * Archives folder to a ZIP and includes only files in the directories
     * specified by {@code folderFilter}.
     * 
     * @param zip
     * @param folder
     * @param folderFilter include only those subfulders. Must not be null.
     * @param compressed whether compression will be used
     * 
     * @throws IOException 
     */
    public static void zipFolder(File zip, File folder, Set<File> folderFilter, boolean compressed)
            throws IOException {
        
        Set<File> files = new HashSet<>();
        
        if (!folderFilter.isEmpty()) {
            for (File subFolder : folderFilter) {
                Collection<File> subFiles = FileUtils.listFiles(subFolder, null, true);
                files.addAll(subFiles);
            }
        } else {
            Collection<File> subFiles = FileUtils.listFiles(folder, null, true);
            files.addAll(subFiles);
        }
        
        zipFiles(zip, folder, files);
    }
    
    /**
     * Archives files to ZIP. Files can be absolute or relative. The files will
     * be compressed.
     * 
     * @param zip
     * @param folder
     * @param files
     * 
     * @throws IOException if archiving fails
     */
    public static void zipFiles(File zip, File folder, Set<File> files)
            throws IOException {
        
        zipFiles(zip, folder, files, true);
    }
    
    /**
     * Archives files to ZIP. Files can be absolute or relative.
     * 
     * @param zip
     * @param folder
     * @param files
     * @param compressed
     * 
     * @throws IOException if archiving fails
     */
    public static void zipFiles(File zip, File folder, Set<File> files, boolean compressed)
            throws IOException {
        
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip))) {
            // archive files one by one
            Path folderPath = folder.toPath();
            
            for (File file : files) {
                Path relative = file.toPath();
                if (relative.isAbsolute()) {
                    relative = folderPath.relativize(file.toPath());
                }
                // create ZIP entry
                ZipEntry ze = new ZipEntry(relative.toString());
                ze.setMethod(compressed ? ZipEntry.DEFLATED : ZipEntry.STORED);
                zos.putNextEntry(ze);
                File absolute = new File(folder, relative.toString());
                // copy content of file
                FileUtils.copyFile(absolute, zos);
            }
            
            // write close ZIP entry
            zos.closeEntry();
        }
    }

    /**
     * Unzip it.
     *
     * @param zipFile input zip file
     * @param output zip file output folder
     */
    public static void unzip(File zip, File folder) throws IOException {
        // Create output directory is not exists
        if (!folder.exists()) {
            folder.mkdir();
        }
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry ze = zis.getNextEntry();
            // Unzip all entries
            while (ze != null) {
                File newFile = new File(folder, ze.getName());
                // Create all non existing folders else you will hit
                // FileNotFoundException for compressed folder
                new File(newFile.getParent()).mkdirs();
                try (FileOutputStream fos = new FileOutputStream(newFile)) {
                    IOUtils.copy(zis, fos);
                }
                ze = zis.getNextEntry();
            }
            zis.closeEntry();
        }
    }
    
    /**
     * Traverse a directory and get path for all files. Filter if needed.
     *
     * @param root root directory
     * @param file file or directory
     * @param folderFilter
     */
    @Deprecated
    public static Set<Path> getIncludedFilePaths(Path root, File file, Set<String> folderFilter) {
        return getIncludedFilePaths(root, file, folderFilter, 0);
    }
    
    @Deprecated
    private static Set<Path> getIncludedFilePaths(Path root, File file, Set<String> folderFilter, int depth) {
        Set<Path> paths = new HashSet<>();
        // Add file only
        if (file.isFile() && depth != 1) {
            Path relative = root.relativize(file.toPath());
            paths.add(relative);
        } else if (file.isDirectory() && (folderFilter == null || folderFilter.contains(file.getPath()) || depth != 1)) {
            for (String childFileName : file.list()) {
                Set<Path> included = getIncludedFilePaths(root, new File(file, childFileName), folderFilter, depth + 1);
                paths.addAll(included);
            }
        }
        return paths;
    }
    
}
