package com.caversoft.loader.util;

import java.io.File;
import java.util.List;

/**
 * Interface for providing path configuration settings. This allows for
 * customizable path mappings between operating systems.
 */
public interface PathConfigurationProvider {

    /**
     * Gets the list of standard base directories to search for files.
     *
     * @return List of base directories
     */
    List<File> getStandardBaseDirectories();

    /**
     * Gets the list of macOS root directories for path mapping.
     *
     * @return List of macOS root directories
     */
    List<String> getMacOSRootDirectories();

    /**
     * Gets the list of Windows root directories for path mapping.
     *
     * @return List of Windows root directories
     */
    List<String> getWindowsRootDirectories();

    /**
     * Maps a Windows path to a macOS path.
     *
     * @param windowsPath The Windows path to map
     * @return The equivalent macOS path, or null if no mapping is available
     */
    String mapWindowsPathToMacOS(String windowsPath);

    /**
     * Maps a macOS path to a Windows path.
     *
     * @param macOSPath The macOS path to map
     * @return The equivalent Windows path, or null if no mapping is available
     */
    String mapMacOSPathToWindows(String macOSPath);

    /**
     * Gets the application data directory.
     *
     * @return The application data directory
     */
    File getApplicationDataDirectory();

    /**
     * Gets the user's home directory.
     *
     * @return The user's home directory
     */
    File getUserHomeDirectory();
}
