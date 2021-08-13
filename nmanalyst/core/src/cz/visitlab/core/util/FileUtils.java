package cz.visitlab.core.util;

import com.caversoft.core.utilities.file.FileUtilities;
import java.io.File;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * This class consists of static utility methods for working with files.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class FileUtils {

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Returns all files withing a specified directory that have a specified filename extension.
     *
     * @param dir       The directory that is supposed to contain the requested files.
     * @param extension The required file extension.
     *
     * @return The list of files.
     */
    public static ArrayList<File> getFilesWithExtension(File dir, String extension) {
        if (!dir.isDirectory()) {
            Logger.getLogger(FileUtils.class.getName()).log(Level.SEVERE, "The provided file is not a directory.");
        }

        ArrayList<File> files = new ArrayList<File>();
        for (File file : dir.listFiles()) {

            if (FileUtils.getFileExtension(file).equals("pdb")) {
                files.add(file);
            }
        }

        return files;
    }

    /**
     * Returns a filename extension for the specified file.
     *
     * @param file the file
     *
     * @return the file extension
     */
    public static String getFileExtension(File file) {
        return getFileExtension(file.getName(), null);
    }

    /**
     * Returns a filename extension for the specified file.
     *
     * @param filename the name of the file
     *
     * @return the file extension
     */
    public static String getFileExtension(String filename) {
        return getFileExtension(filename, null);
    }

    /**
     * Returns a filename extension for the specified file.If the file does not have an extension a default extension is
     * used.
     *
     * @param filename         the name of the file
     * @param defaultExtension the default extension that will be used if the file does not have any
     *
     * @return the file extension
     */
    public static String getFileExtension(String filename, String defaultExtension) {
        String ext = defaultExtension;
        int i = filename.lastIndexOf('.');
        if (i > 0 && i < filename.length() - 1) {
            ext = filename.substring(i + 1).toLowerCase();
        }
        return ext;
    }

}
