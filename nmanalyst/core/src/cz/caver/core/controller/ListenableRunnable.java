package cz.caver.core.controller;

import java.util.Collections;
import java.util.List;

/**
 *
 * @author Adam
 */
public abstract class ListenableRunnable extends ListenableCallable<Void> {

    public ListenableRunnable(int workunits) {
        super(workunits);
    }

    @Override
    public List<Void> call() throws Exception {
        run();
        return Collections.emptyList();
    }
    
    public abstract void run() throws Exception;
    
}
