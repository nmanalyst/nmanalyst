package com.caversoft.core.utilities.file;

import java.awt.Component;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * File utilities.
 */
public final class FileUtilities {

    public static final String CAVER_HOME_FOLDER = System.getProperty("user.home") + System.getProperty("file.separator") + "caver";
    /**
     * File name extension filter for CWS files.
     */
    public static final FileNameExtensionFilter CWSFileNameExtensionFilter = new FileNameExtensionFilter("CWS - Caver Workspace (*.cws)", "cws");
    public static final String LICENCES_DIRECTORY_NAME = "licences";
    public static final String EXTERNAL_LIBS_FOLDER_NAME = "external_libraries";

    // Todo move to core module installer
    /**
     * Checks, whether ~/.caver/structures folder exists and creates it if
     * necessary. This code is performed whenever some class uses FileUtilities.
     */


    public static File getSafeFile(String directory, String proposedName) {
        File targetDir = new File(directory);
        File targetFile = new File(targetDir.getAbsolutePath() + File.separator + proposedName);

        int counter = 1;
        while (targetFile.exists()) {
            String fileName;

            if (proposedName.contains(".")) {
                fileName = proposedName.substring(0, proposedName.indexOf(".")) + counter + proposedName.substring(proposedName.indexOf("."));
            } else {
                fileName = proposedName + counter;
            }

            targetFile = new File(targetDir.getAbsolutePath() + File.separator + fileName);

            counter++;
        }

        return targetFile;
    }

    /**
     * Returns name of given file without extension and dot.
     *
     * @param fileName Name of file
     * @return name of file without extension
     */
    public static String getFileName(String fileName) {
        String name;
        int i = fileName.lastIndexOf('.');
        if (i > 0 && i < fileName.length() - 1) {
            name = fileName.substring(0, i).toLowerCase();
        } else {
            name = fileName;
        }
        return name;
    }

    /**
     * Returns name of given file without extension and dot and also without
     * <c>gz</c> or <c>zip</c> extension if present.
     *
     * @param fileName Name of file
     * @return name of file without extension
     */
    public static String getFileNameZip(String fileName) {
        String ext = getFileExtension(fileName);
        if ("gz".equals(ext) || "zip".equals(ext)) {
            // remove gz or zip extension if present
            fileName = getFileName(fileName);
        }
        return getFileName(fileName);
    }

    /**
     * Returns extension from given file name.
     *
     * @param fileName Name of file
     * @return extension of file
     */
    public static String getFileExtension(String filename) {
        return getFileExtension(filename, null);
    }

    public static String getFileExtension(String filename, String defaultExtension) {
        String ext = defaultExtension;
        int i = filename.lastIndexOf('.');
        if (i > 0 && i < filename.length() - 1) {
            ext = filename.substring(i + 1).toLowerCase();
        }
        return ext;
    }

    /**
     * If a file with provided path exists, prompt user for file rewriting.
     *
     * @param file
     * @return
     */
    public static boolean rewriteFileConfirm(File file, Component parent) {
        if (!file.exists()) {
            return true;
        } else if (file.exists() && JOptionPane.showConfirmDialog(parent, String.format("The file '%s' already exists! Do you want to overwrite it?", file.getAbsolutePath()),
                "Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
            return true;
        }

        return false;
    }

    public static boolean rewriteFileConfirm(File file) {
        return rewriteFileConfirm(file, null);
    }

    public static boolean canWrite(File file) {
        File sample = new File(file.getParent(), "empty.txt");
        try {
            /*
             * Create and delete a dummy file in order to check file permissions. Maybe
             * there is a safer way for this check.
             */
            sample.createNewFile();
            sample.delete();
        } catch (IOException e) {
            //Dialogs.cannotWriteFile(file);
            //Error message shown to user. Operation is aborted
            return false;
        }
        return true;
    }

    /**
     * Checks if the filepath contains an extension. If not
     *
     * @param file
     * @param extension
     * @return
     */
    public static File checkExtensionIfExists(File file, String extension) {
        if (!file.getName().contains(".")) {
            file = new File(file.getAbsolutePath() + (extension.startsWith(".") ? extension : "." + extension));
        }

        return file;
    }

    /**
     * Ensures whether the file ends with provided extension. If not,
     * concatenate the extension to is name.
     *
     * @param file
     * @param extension
     * @return
     */
    public static File ensureExtension(File file, String extension) {
        if (file.getName().endsWith(extension)) {
            return file;
        } else {
            return new File(file.getAbsolutePath() + (extension.startsWith(".") ? extension : "." + extension));
        }
    }

    /**
     * Deletes a file or directory, allowing recursive directory deletion. This
     * is an improved version of File.delete() method.
     */
    public static boolean delete(File file, boolean recursive) {
        if (!file.exists()) {
            return true;
        }

        if (!recursive || !file.isDirectory()) {
            return file.delete();
        }

        String[] list = file.list();
        for (int i = 0; i < list.length; i++) {
            if (!delete(new File(file.getAbsolutePath() + File.separator + list[i]), recursive)) {
                return false;
            }
        }

        return file.delete();
    }

    /**
     * Gets the whole content of a file
     *
     * @param file
     * @return
     */
    public static String getFileContent(File file) {
        StringBuilder fileData = new StringBuilder();

        String line;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while ((line = reader.readLine()) != null) {
                fileData.append(line).append("\n");
            }
        } catch (FileNotFoundException ex) {
            Logger.getLogger(FileUtilities.class.getName()).log(Level.SEVERE, null, ex);
        } catch (IOException ex) {
            Logger.getLogger(FileUtilities.class.getName()).log(Level.SEVERE, null, ex);
        }

        return fileData.toString();
    }

    public static List<String> getFileLines(InputStream is) {
        if (is == null) {
            return null;
        }

        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is));

            List<String> lines = new ArrayList<>();

            String line;

            while ((line = br.readLine()) != null) {
                lines.add(line);
            }

            return lines;
        } catch (IOException ex) {
            return null;
        }
    }

    public static Set<File> existingInFiles(File... files) {
        Set<File> result = new HashSet<>();
        for (File file : files) {
            if (file.exists()) {
                result.add(file);
            }
        }
        return result;
    }
}
