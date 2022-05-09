/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;

/**
 *
 * @author Pierre
 */
public class NMATrajectoryGenerator<IDType> {

    private Structure structure;

    //private Mesh surfaceMesh;
    private List<NMATrajectoryListener<IDType>> listeners = new ArrayList<>();
    private IDType identifier = null;
    private static RequestProcessor rp = new RequestProcessor("NMATrajectoryGenerator", 1, true);
    private Set<RequestProcessor.Task> tasks = new HashSet<>();
    private boolean canceled = false;

    public NMATrajectoryGenerator(Structure structure,
            int subdivision, int smoothness) {
        this.structure = structure;

    }

    public void addListener(NMATrajectoryListener<IDType> listener) {
        listeners.add(listener);
    }

    /**
     * Sets custom identifier that will be stored to an event when process
     * finishes, to identify this process.
     *
     * @param identifier
     */
    public void setIdentifier(IDType identifier) {
        this.identifier = identifier;
    }

    public void run() {
        generateTrajectory(null);
    }

    /**
     * Runs the entire process
     */
    public void runAsync() {
        TrajectoryGeneration sg = new TrajectoryGeneration();

        RequestProcessor.Task task = rp.create(sg);
        tasks.add(task);

        ProgressHandle ph = ProgressHandleFactory.createHandle("", task::cancel);

        sg.setProgressHandle(ph);

        task.addTaskListener((Task t) -> {
            tasks.remove((RequestProcessor.Task) t);
            EventQueue.invokeLater(() -> {
                ph.finish();
                for (NMATrajectoryListener<IDType> listener : listeners) {
                    listener.trajectoryFinished(new NMATrajectoryEvent<>(NMATrajectoryGenerator.this,
                            structure, identifier, canceled));
                }
            });
        });

        task.schedule(0);
    }

    private class TrajectoryGeneration implements Runnable {

        private ProgressHandle ph;

        public void setProgressHandle(ProgressHandle ph) {
            this.ph = ph;
        }

        @Override
        public void run() {
            try {
                generateTrajectory(ph);
            } catch (OutOfMemoryError e) {
                Dialogs.showOutOfMemoryError();
            }
        }

    }

    private void generateTrajectory(ProgressHandle ph) {
        if (ph != null) {
            ph.start();
        }

        String structName = structure.getName();
        if (ph != null) {
            ph.setDisplayName("Computing " + " for " + structName);
        }

        if (Thread.interrupted()) {
            canceled = true;
            return;
        }

    }

    public void cancel() {
        canceled = true;
        for (RequestProcessor.Task task : tasks) {
            task.cancel();
        }
        tasks.clear();
    }
}
