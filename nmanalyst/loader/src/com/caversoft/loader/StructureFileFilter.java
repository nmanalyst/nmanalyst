package com.caversoft.loader;

import com.caversoft.loader.util.SwingFileFilterAdapter;
import java.io.File;
import java.io.FileFilter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class StructureFileFilter implements FileFilter {
    
    /**
     * Set of allowed file extensions.
     */
    protected Set<String> allowedExtensions;
    /**
     * Whether .gz and .zip files are allowed.
     */
    protected boolean compressionAllowed;
    protected String description;
    
    protected StructureFileFilter(String description, String ... extensions) {
        this(description, false, extensions);
    }
    
    protected StructureFileFilter(String description, boolean compressed, String ... extensions) {
        allowedExtensions = new HashSet<>(Arrays.asList(extensions));
        compressionAllowed = compressed;
        
        StringBuilder sb = new StringBuilder();
        sb.append(description);
        sb.append(" (");
        for (String ext : extensions) {
            sb.append("*.");
            sb.append(ext);
            sb.append(", ");
        }
        int length = sb.length();
        sb.delete(length - 2, length);
        sb.append(")");
        
        this.description = sb.toString();
    }
    
    /**
     * Factory method to get file filter that can be used with Swing code.
     * 
     * @return 
     */
    public javax.swing.filechooser.FileFilter asChooserFilter() {
        return new SwingFileFilterAdapter(this);
    }
    
    public String[] getExtensions() {
        int extensionCount = (compressionAllowed ? 3 : 1) * allowedExtensions.size();
        String[] extensions = new String[extensionCount];
        
        int i = 0;
        for (String ext : allowedExtensions) {
            extensions[i++] = ext;
            if (compressionAllowed) {
                extensions[i++] = ext + ".gz";
                extensions[i++] = ext + ".zip";
            }
        }
        
        return extensions;
    }
    
    public String getDescription() {
        return description;
    }

    /**
     * Checks if given file is a directory or if the file has an extension (text
     * after last dot in file name) and if the extension is allowed.
     *
     * @param file file for its extension to be checked
     * @return {@code true} if the file name has an extension and the extension
     * is amongst allowed extensions or if the file is directory, {@code false}
     * otherwise
     */
    @Override
    public boolean accept(File file) {
        if (file.isDirectory()) {
            return true;
        }

        String fileName = file.getName();
        int start = fileName.lastIndexOf(".");

        if (start != -1) {
            String fileExtension = fileName.substring(start + 1, fileName.length()).toLowerCase();

            if (allowedExtensions.contains(fileExtension)) {
                return true;
            }

            if (compressionAllowed && fileExtension.equals("gz")) {
                for (String ext : allowedExtensions) {
                    if (fileName.endsWith(ext + ".gz")) {
                        return true;
                    }
                }
            }
            
            if (compressionAllowed && fileExtension.equals("zip")) {
                for (String ext : allowedExtensions) {
                    if (fileName.endsWith(ext + ".zip")) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
    
}
