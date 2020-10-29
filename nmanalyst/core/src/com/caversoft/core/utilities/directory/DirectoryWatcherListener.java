package com.caversoft.core.utilities.directory;

/**
 * Interface representing a component which is able to listen and react to
 * controllable structure activity events.
 */
public interface DirectoryWatcherListener {

    /**
     * Represents a reaction on a file change.
     *
     * @param e event that carries changed file structure/structures
     */
    void fileChanged(DirectoryWatcherEvent e);
}
