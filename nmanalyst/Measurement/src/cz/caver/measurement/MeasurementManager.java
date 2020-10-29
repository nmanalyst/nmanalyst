package cz.caver.measurement;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = MeasurementManager.class)
@WorkspaceMember(uuid = "9dce71d9-e284-463a-967a-c2f5e93c80b5",
        dependecies = { "com.caversoft.loader.LoaderController" })
public class MeasurementManager implements StructureListener, StructureModificationListener,
        WorkspaceListener {

    private Measurement selected = null;
    private List<Measurement> measurements = new ArrayList<>();
    
    private List<MeasurementListener> listeners = new ArrayList<>();
    
    public MeasurementManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
    }
    
    public List<Measurement> getMeasurements() {
        return measurements;
    }
    
    public void addMeasurement(Measurement measurement) {
        measurements.add(measurement);
        // notify listeners
        for (MeasurementListener listener : listeners) {
            listener.measurementAdded(measurement);
        }
    }
    
    public void removeMeasurement(Measurement measurement) {
        // clear selection
        clearMeasurementSelection();
        // remove
        measurements.remove(measurement);
        // notify listeners
        for (MeasurementListener listener : listeners) {
            listener.measurementRemoved(measurement);
        }
    }
    
    public void updateMeasurement(Measurement measurement) {
        fireMeasurementChanged(measurement);
    }
    
    public void clearMeasurements() {
        List<Measurement> all = new ArrayList<>(measurements);
        // remove all measurements
        for (Measurement m : all) {
            removeMeasurement(m);
        }
    }
    
    public boolean hasMeasurement(Measurement measurement) {
        return measurements.contains(measurement);
    }
    
    public void clearMeasurementSelection() {
        Measurement oldSelected = selected;
        selected = null;
        if (oldSelected != null) {
            fireMeasurementSelectionChanged(oldSelected, false);
        }
    }
    
    public void selectMeasurement(Measurement measurement) {
        clearMeasurementSelection();
        // select measurement
        selected = measurement;
        if (selected != null) {
            fireMeasurementSelectionChanged(selected, true);
        }
    }
    
    public Measurement getSelectedMeasurement() {
        return selected;
    }
    
    private void fireMeasurementChanged(Measurement measurement) {
        for (MeasurementListener listener : listeners) {
            listener.measurementChanged(measurement);
        }
    }
    
    private void fireMeasurementSelectionChanged(Measurement measurement, boolean selected) {
        for (MeasurementListener l : listeners) {
            l.measurementSelectionChanged(measurement, selected);
        }
    }
    
    public void addMeasurementListener(MeasurementListener listener) {
        listeners.add(listener);
    }
    
    public void removeMeasurementListener(MeasurementListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        Structure structure = e.getStructure();
        List<Measurement> all = new ArrayList<>(measurements);
        for (Measurement m : all) {
            for (Atom a : m.getAtoms()) {
                if (a != null && a.getStructure().equals(structure)) {
                    removeMeasurement(m);
                    break;
                }
            }
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        // nothing
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        // get removed atoms
        Set<Atom> removedAtoms = StructureHelper.getAtoms(removedElements);
        
        // update measurements that contain removed atoms
        for (Measurement measurement : measurements) {
            boolean changed = false;
            for (int i = 0; i < measurement.getTypeAtomCount(); i++) {
                Atom atom = measurement.getAtom(i);
                if (atom != null
                        && atom.getStructure().equals(structure)
                        && removedAtoms.contains(atom)) {
                    measurement.setAtom(i, null);
                    changed = true;
                }
            }
            if (changed) {
                fireMeasurementChanged(measurement);
            }
        }
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableMeasurements sms = new StorableMeasurements();
        sms.measurements = new ArrayList<>();
        
        for (Measurement m : measurements) {
            StorableMeasurement sm = new StorableMeasurement();

            sm.type = m.getType();
            sm.structures = new ArrayList<>();
            sm.atomIdefs = new ArrayList<>();
            for (Atom a : m.getAtoms()) {
                if (a != null) {
                    sm.structures.add(context.getStorable(a.getStructure(), StorableStructure.class));
                    sm.atomIdefs.add(a.getChain().getIdentifier() + ":" + a.getSerialNumber());
                } else {
                    sm.structures.add(null);
                    sm.atomIdefs.add(null);
                }
            }
            sm.color = m.getColor();
            sm.visible = m.isVisible();

            sms.measurements.add(sm);

            // save selected measurement
            if (m == selected) {
                sms.selected = sm;
            }
        }
        
        return sms;
    }

    @Override
    public void load(final Object data, final LoadContext context) throws Exception {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                clearMeasurements();
                
                StorableMeasurements sms = (StorableMeasurements) data;
                Measurement sel = null;
                for (StorableMeasurement sm : sms.measurements) {
                    Measurement m = new Measurement();
                    m.setType(sm.type);
                    m.setColor(sm.color);
                    m.setVisible(sm.visible);
                    
                    List<Atom> atoms = new ArrayList<>();
                    for (int i = 0; i < sm.atomIdefs.size(); i++) {
                        Atom a = null;
                        String atomIdef = sm.atomIdefs.get(i);
                        if (atomIdef != null) {
                            Structure structure = context.getObject(sm.structures.get(i), Structure.class);
                            a = structure.findAtom(atomIdef);
                        }
                        atoms.add(a);
                    }
                    m.setAtoms(atoms);
                    
                    // add measurement
                    addMeasurement(m);
                    
                    if (sm == sms.selected) {
                        sel = m;
                    }
                }
                
                // set selected measurement
                selectMeasurement(sel);
            }
        });
    }
    
}
