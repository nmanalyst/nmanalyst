/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.workspace.impl;

/**
 *
 * @author Pierre
 */

import java.io.File;
import java.util.Map;

/**
 * Service interface for registering the locations of structure-specific
 * data directories loaded from a workspace. Implementations (like
 * CrossPlatformWorkspaceManager) use this information for path resolution.
 */
public interface StructureDirectoryRegistry {

    /**
     * Registers the mapping between structure names and their corresponding
     * permanent, timestamped directories created during workspace load.
     *
     * @param structureDirs A map where keys are structure names (e.g., "1bn6")
     *                      and values are the File objects representing the
     *                      permanent timestamped directories
     *                      (e.g., .../caver3/1bn6_20250501063028).
     * @param timestamp     The timestamp string used for creating the directories.
     */
    void registerStructureDirectories(Map<String, File> structureDirs, String timestamp);
}
