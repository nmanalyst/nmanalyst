package cz.caver.gui.measurement;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.algorithm.measurement.MeasurementComputations;
import cz.caver.measurement.Measurement;
import cz.caver.measurement.MeasurementListener;
import cz.caver.measurement.MeasurementManager;
import cz.caver.measurement.MeasurementType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import org.jfree.data.xy.XYDataset;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * TODO comment
 * 
 * @author Adam Jurčík
 */
@ServiceProvider(service = MeasurementGraphController.class)
public class MeasurementGraphController implements MeasurementListener {
    
    /**
     * Log.
     */
    private Log log = new Log(MeasurementGraphController.class);
    /**
     * Selected measurement.
     */
    private Measurement measurement;
    /**
     * Datasets.
     */
    private Map<Measurement, XYDataset> datasets = new HashMap<>();
    /**
     * Calculators.
     */
    private Map<MeasurementType, Calculator> calculators = new HashMap<>();
    /**
     * Listeners.
     */
    private List<MeasurementGraphListener> listeners = new ArrayList<>();
    /**
     * Background measurement computation.
     */
    private RequestProcessor rp = new RequestProcessor("CA-Measurement Graph", 1, true);
    private RequestProcessor.Task task;

    public MeasurementGraphController() {
        calculators.put(MeasurementType.DISTANCE, new DistanceCalculator());
        calculators.put(MeasurementType.ANGLE, new AngleCalculator());
        calculators.put(MeasurementType.DIHEDRAL_ANGLE, new DihedralAngleCalculator());
        
        MeasurementManager mm = Lookup.getDefault().lookup(MeasurementManager.class);
        mm.addMeasurementListener(this);
    }
    
    public Measurement getMeasurement() {
        return measurement;
    }
    
    public void setMeasurement(Measurement measurement) {
        // fire graph changed event when dataset changes only
        boolean changed = true;
        if (this.measurement != null && measurement != null) {
            XYDataset dataset = datasets.get(this.measurement);
            XYDataset otherDataset = datasets.get(measurement);
            // NOTE prevents also re-running since none datasets are equal
            if (Objects.equals(dataset, otherDataset)) {
                changed = false;
            }
        } else if (this.measurement == null && measurement == null) {
            changed = false;
        }
        
        this.measurement = measurement;
        
        if (changed) {
            fireMeasurementGraphChanged();
        }
    }
    
    public Future<XYDataset> getDataset() {
        if (measurement == null) {
            throw new IllegalStateException("measurement is not set");
        }
        
        XYDataset dataset = datasets.get(measurement);
        if (dataset != null) {
            return CompletableFuture.completedFuture(dataset);
        }
        
        int snapshots = measurement.getAtom(0).getStructure().getSnapshotCount();
        
        ProgressHandle ph = ProgressHandleFactory.createHandle("Computing measurement", () -> {
            return (task != null) ? task.cancel() : false;
        });
        ph.start(snapshots);
        
        // compute dataset async
        FutureTask<XYDataset> futureDataset = new FutureTask<>(() -> {
            Calculator c = calculators.get(measurement.getType());
            return c.getDataset(measurement, ph);
        });
        
        task = rp.create(futureDataset);
        task.addTaskListener((t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                try {
                    XYDataset ds = futureDataset.get();
                    datasets.put(measurement, ds);
                    // notify listeners
                    fireMeasurementGraphChanged();
                } catch (ExecutionException ex) {
                    // do not report cancellation
                    Throwable cause = ex.getCause();
                    if (!(cause instanceof InterruptedException)) {
                        log.error(cause);
                    }
                } catch (InterruptedException ex) {
                    // never happens, already finished
                }
            });
        });
        
        task.schedule(0);
        
        return futureDataset;
    }
    
    public void addMeasurementGraphListener(MeasurementGraphListener l) {
        listeners.add(l);
    }
    
    public void removeMeasurementGraphListener(MeasurementGraphListener l) {
        listeners.remove(l);
    }
    
    private void fireMeasurementGraphChanged() {
        for (MeasurementGraphListener l : listeners) {
            l.measurementGraphChanged(measurement);
        }
    }

    @Override
    public void measurementAdded(Measurement measurement) {
        // nothing
    }

    @Override
    public void measurementRemoved(Measurement measurement) {
        datasets.remove(measurement);
        if (measurement.equals(this.measurement)) {
            setMeasurement(null);
        }
    }

    @Override
    public void measurementChanged(Measurement measurement) {
        datasets.remove(measurement);
        if (measurement.equals(this.measurement)) {
            fireMeasurementGraphChanged();
        }
    }

    @Override
    public void measurementSelectionChanged(Measurement measurement, boolean selected) {
        // nothing
    }
    
    private interface Calculator {
        
        XYDataset getDataset(Measurement measurement, ProgressHandle ph) throws InterruptedException;
        
    }
    
    private static class DistanceCalculator implements Calculator {

        @Override
        public XYDataset getDataset(Measurement measurement, ProgressHandle ph) throws InterruptedException {
            Atom a1 = measurement.getAtom(0);
            Atom a2 = measurement.getAtom(1);
            
            Structure s = a1.getStructure();
            
            double[] distance = new double[s.getSnapshotCount()];
            for (int i = 0; i < s.getSnapshotCount(); i++) {
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                
                distance[i] = MeasurementComputations.distance(
                        a1.getPosition(i),
                        a2.getPosition(i));
                
                ph.progress(i + 1);
            }
            
            return new MeasurementDataset(distance);
        }
        
    }
    
    private static class AngleCalculator implements Calculator {

        @Override
        public XYDataset getDataset(Measurement measurement, ProgressHandle ph) throws InterruptedException {
            Atom a1 = measurement.getAtom(0);
            Atom a2 = measurement.getAtom(1);
            Atom a3 = measurement.getAtom(2);
            
            Structure s = a1.getStructure();
            
            double[] angle = new double[s.getSnapshotCount()];
            for (int i = 0; i < s.getSnapshotCount(); i++) {
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                
                angle[i] = Math.toDegrees(MeasurementComputations.angle(
                        a1.getPosition(i),
                        a2.getPosition(i),
                        a3.getPosition(i)));
                
                ph.progress(i + 1);
            }
            
            return new MeasurementDataset(angle);
        }
        
    }
    
    private static class DihedralAngleCalculator implements Calculator {

        @Override
        public XYDataset getDataset(Measurement measurement, ProgressHandle ph) throws InterruptedException {
            Atom a1 = measurement.getAtom(0);
            Atom a2 = measurement.getAtom(1);
            Atom a3 = measurement.getAtom(2);
            Atom a4 = measurement.getAtom(3);
            
            Structure s = a1.getStructure();
            
            double[] dihedral = new double[s.getSnapshotCount()];
            for (int i = 0; i < s.getSnapshotCount(); i++) {
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                
                dihedral[i] = Math.toDegrees(MeasurementComputations.dihedralAngle(
                        a1.getPosition(i),
                        a2.getPosition(i),
                        a3.getPosition(i),
                        a4.getPosition(i)));
                
                ph.progress(i + 1);
            }
            
            return new MeasurementDataset(dihedral);
        }
        
    }
    
}
