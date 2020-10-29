package cz.caver.tunnelgraph.tunnels;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.dynamics.DynamicsController;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.calculators3d.Calculator3D;
import cz.caver.tunnelgraph.series.XYZSeries;
import cz.caver.tunnelgraph.settings.TunnelGraphSettingsController;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import java.util.*;
import org.jfree.data.xy.XYSeries;
import org.openide.util.Lookup;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id$
 */
public class InteractionController implements StructureListener {

    private static InteractionController instance;
    private final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private final TunnelGraphSettingsController settingsController = Lookup.getDefault().lookup(TunnelGraphSettingsController.class);
    private final DynamicsController dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
    ;
    private Map<Structure, Set<TunnelDataSet>> structureMap2D = new HashMap<>();
    private Map<TunnelDataSet, Structure> dataMap2D = new HashMap<>();
    private Calculator3D calc3D;
    private Structure structure3D;
    private final static Log log = new Log(InteractionController.class.getName());

    public InteractionController() {
        init();
    }

    public static InteractionController getInstance() {
        if (instance == null) {
            instance = new InteractionController();
        }
        return instance;
    }

    public void register(TunnelDataSet dataset, Structure structure) {
        if (dataset == null) {
            throw new IllegalArgumentException("Dataset cannot be null.");
        }

        if (structure == null) {
            throw new IllegalArgumentException("Structure cannot be null.");
        }

        if (!structureController.getStructures().contains(structure)) {
            throw new IllegalArgumentException("Given structure is not in the structure controller!");
        }

        log.debug("New 2D registration: " + dataset.toString() + ", " + structure.getName()); //FORMER: getIdentification()

        Set<TunnelDataSet> data = structureMap2D.get(structure);
        if (data == null) {
            data = new HashSet<>();
            structureMap2D.put(structure, data);
        }
        data.add(dataset);

        dataMap2D.put(dataset, structure);
    }

    public void remove(TunnelDataSet dataset) {
        if (dataset == null) {
            throw new IllegalArgumentException("Dataset cannot be null.");
        }

        log.debug("Dataset removing: " + dataset.toString());

        Structure mol = dataMap2D.get(dataset);
        if (mol != null) {
            Set<TunnelDataSet> data = structureMap2D.get(mol);
            data.remove(dataset);
        }
    }

    public void setCalculator3D(Calculator3D calc3D, Structure molecule) {
        log.debug("Calculator 3D set: " + calc3D.toString() + ", " + molecule + ".");
        this.calc3D = calc3D;
        this.structure3D = molecule;
    }

    public void removeCalculator3D() {
        log.debug("Calculator 3D removed.");
        this.calc3D = null;
        this.structure3D = null;
    }

    public void pointSelected2D(double x, double y) {
        Param selectionParam = settingsController.getSelectAction2D();
        if (selectionParam == null) {
            log.debug("Point selected in 2D but no param for select action.");
            return;
        }

        Set<Structure> molecules = structureController.getActiveStructures();
        if (molecules.size() != 1) {
            log.debug("Point selected in 2D but no active molecule or selected more than one molecule.");
            return;
        }
        Structure mol = molecules.iterator().next();
        boolean found = false;
        Set<TunnelDataSet> data = structureMap2D.get(mol);
        for (TunnelDataSet dataset : data) {
            if (!selectionParam.equals(dataset.getFirstParam()) && !selectionParam.equals(dataset.getSecondParam())) {
                continue;
            }

            //Find dataset from point
            XYSeries series;
            for (int i = 0; i < dataset.getSeriesCount(); i++) {
                series = dataset.getSeriesCollection().getSeries(i);
                if (dataset.isVisible(series.getKey())) {
                    int id = series.indexOf(x);
                    if (id > 0 && series.getY(id).equals(y)) {
                        found = true;
                        goToPoint(dataset, series, id);
                        break;
                    }
                }
            }
        }

        if (!found) {
            log.debug("No item in manager coresponding with selected point in 2D wasn't found.");
        }
    }

    private void goToPoint(TunnelDataSet dataset, XYSeries series, int itemIndex) {
        if (settingsController.getSelectAction2D().equals(Param.SNAPSHOT)) {
            int snapshot = -1;
            if (dataset.getFirstParam().equals(Param.SNAPSHOT)) {
                snapshot = (int) Math.round((Double) series.getX(itemIndex));
            }
            if (dataset.getSecondParam().equals(Param.SNAPSHOT)) {
                snapshot = (int) Math.round((Double) series.getY(itemIndex));
            }

            if (snapshot >= 0) {
                dynamicsController.setCurentFrame(snapshot - 1);
            }
        }

    }

    public void pointSelected3D(double x, double y) {
        Param selectionParam = settingsController.getSelectAction3D();
        if (selectionParam == null) {
            log.debug("Point in 3D selected but no param for select action.");
            return;
        }

        Set<Structure> molecules = structureController.getActiveStructures();
        if (molecules.size() != 1) {
            log.debug("Point in 3D selected but no active molecule or selected more than one molecule.");
            return;
        }
        Structure mol = molecules.iterator().next();

        if (!mol.equals(structure3D)) {
            log.debug("Selected molecule doesn't match with molecule assigned to 3d calculator.");
            return;
        }

        XYZSeries series = calc3D.getXYZSeries();
        int index = series.indexOf(x, y);
        if (index >= 0) {
            goToPoint(calc3D, index);
        } else {
            log.debug("No item in manager coresponding with selected point in 3D wasn't found.");
        }
    }

    private void goToPoint(Calculator3D calc, int index) {
        if (settingsController.getSelectAction3D().equals(Param.SNAPSHOT)) {
            int snapshot = -1;

            if (calc.getFirstParam().equals(Param.SNAPSHOT)) {
                snapshot = (int) Math.round((Double) calc.getXYZSeries().getX(index));
            }
            if (calc.getSecondParam().equals(Param.SNAPSHOT)) {
                snapshot = (int) Math.round((Double) calc.getXYZSeries().getY(index));
            }

            if (snapshot >= 0) {
                dynamicsController.setCurentFrame(snapshot - 1);
            }
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        //do nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        if (structureMap2D.isEmpty()) {
            return;
        }

        log.debug("Structure was removed. Removing associated datasets.");

        Structure mol = e.getStructure();
        Set<TunnelDataSet> data = structureMap2D.remove(mol);
        if (data != null) {
            for (TunnelDataSet dataset : data) {
                dataMap2D.remove(dataset);
                log.info("Dataset autoremove: " + dataset + ".");
            }
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        //do nothing
    }

    private void init() {
        structureController.addStructureListener(this);
    }
}
