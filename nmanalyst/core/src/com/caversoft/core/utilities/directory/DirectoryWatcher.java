package com.caversoft.core.utilities.directory;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * TODO comment.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * 
 * @see http://docs.oracle.com/javase/tutorial/essential/io/notification.html
 */
public class DirectoryWatcher implements Runnable {
    
    private Logger log = Logger.getLogger(DirectoryWatcher.class.getName());
    
    private Path registeredDir;
    private WatchKey watchKey;
    private WatchService watcher;
    private DirectoryWatcherListener listener;
    private boolean watching = false;

    public DirectoryWatcher(DirectoryWatcherListener listener, File dir) throws IOException {
        this.listener = listener;
        
        watcher = FileSystems.getDefault().newWatchService();
        registeredDir = dir.toPath();
        watchKey = registeredDir.register(watcher, StandardWatchEventKinds.ENTRY_MODIFY);
    }

    public File getFile() {
        return registeredDir.toFile();
    }
    
    public DirectoryWatcherListener getListener() {
        return listener;
    }

    @Override
    public void run() {
        watching = true;
        startWatching();
    }
    
    public void startWatchingAsync() {
        Executors.newSingleThreadExecutor().submit(this);
    }

    public void stopWatching() {
        watching = false;
    }
    
    public void startWatching() {
        while (watching) {
            // wait for key to be signaled
            try {
                WatchKey key = watcher.take();

                for (WatchEvent<?> event : key.pollEvents()) {
                    WatchEvent.Kind<?> kind = event.kind();

                    // This key is registered only
                    // for ENTRY_CREATE events,
                    // but an OVERFLOW event can
                    // occur regardless if events
                    // are lost or discarded.
                    if (kind == StandardWatchEventKinds.OVERFLOW) {
                        continue;
                    }

                    // The filename is the
                    // context of the event.
                    Path filename = (Path) event.context();

                    // Verify that the new
                    //  file is a text file.
                    // Resolve the filename against the directory.
                    // If the filename is "test" and the directory is "foo",
                    // the resolved name is "test/foo".
                    Path child = registeredDir.resolve(filename);

                    if (listener != null) {
                        listener.fileChanged(new DirectoryWatcherEvent(child.toFile()));
                    }
                }

                // Reset the key -- this step is critical if you want to
                // receive further watch events.  If the key is no longer valid,
                // the directory is inaccessible so exit the loop.
                boolean valid = key.reset();
                if (!valid) {
                    break;
                }
            } catch (Exception ex) {
                // TODO enable logging also for Core module
                log.log(Level.SEVERE, "DirectoryWatcher:105", ex);
                //return;
            }
        }

        try {
            Thread.sleep(1000);
            if (watching) { // the key was invalid -> so try to restart watcher
                log.warning("restarting DirectoryWatcher");
                run();
            }
        } catch (Exception ex) {
            log.log(Level.SEVERE, "DirectoryWatcher:117", ex);
        }
    }
    
}
