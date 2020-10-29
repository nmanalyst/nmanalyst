package com.caversoft.core.utilities.directory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@ServiceProvider(service = DirectoryController.class)
public class DirectoryController {

    private List<DirectoryWatcher> watchers = new ArrayList<>();

    /**
     * Adds the file to the list of watched files and starts watching it.
     * 
     * @param listener
     * @param file
     * 
     * @throws IOException
     */
    public void addWatch(DirectoryWatcherListener listener, File file) throws IOException {
        DirectoryWatcher dw = new DirectoryWatcher(listener, file);
        dw.startWatchingAsync();

        watchers.add(dw);
    }

    /**
     * Stops watching the file and removes it from the list of watched files.
     * 
     * @param file
     */
    public void removeWatch(File file) {
        List<DirectoryWatcher> removed = watchers.stream()
                .filter(w -> w.getFile().equals(file)).collect(Collectors.toList());
        
        watchers.forEach(DirectoryWatcher::stopWatching);
        watchers.removeAll(removed);
    }

    public DirectoryWatcherListener getDirectoryWatcherEventListener(File file){
        DirectoryWatcher watcher = null;
        for (DirectoryWatcher dw : this.watchers) {
            if (dw.getFile().equals(file)) {
                watcher = dw;
                break;
            }
        }
        return watcher == null?null:watcher.getListener();
    }

    public List<DirectoryWatcher> getWatchers() {
        return watchers;
    }

}
