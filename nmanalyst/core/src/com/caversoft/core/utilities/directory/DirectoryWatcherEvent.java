package com.caversoft.core.utilities.directory;

import java.io.File;
import java.util.EventObject;

/**
 * Representation of an event related to a change in a file.
 */
public class DirectoryWatcherEvent extends EventObject {

    private File file;

    @SuppressWarnings("unchecked")
    public DirectoryWatcherEvent(File file) {
        super(file);

        this.file = file;
    }

    public File getFile() {
        return this.file;
    }
}
