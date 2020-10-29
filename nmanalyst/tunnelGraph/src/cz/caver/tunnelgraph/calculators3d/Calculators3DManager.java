package cz.caver.tunnelgraph.calculators3d;

import cz.caver.tunnelgraph.calculators.Param;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Calculators3DManager {

    private static Calculators3DManager instance;
    
    /**
     * Calculators mapped by first and then second parameters. Order of addition
     * is kept.
     */
    private Map<Param, Map<Param, Set<Calculator3D>>> calculators = new LinkedHashMap<>();

    private Calculators3DManager() {
        addCalculators();
    }

    public static Calculators3DManager getInstance() {
        if (instance == null) {
            instance = new Calculators3DManager();
        }

        return instance;
    }

    private void addCalculators() {
        // All Tunnel HeatMap
        addCalculator(new Calculator3DTunnelSnapshotWidth());
        addCalculator(new Calculator3DSnapshotTunnelWidth());
        // Single Tunnel HeatMap
        addCalculator(new Calculator3DLengthSnapshotWidth());
        addCalculator(new Calculator3DSnapshotLengthWidth());
    }
    
    public Calculator3D getCalculator(Param p1, Param p2, Param p3) {
        Map<Param, Set<Calculator3D>> map = calculators.get(p1);

        Set<Calculator3D> set = map.get(p2);

        if (set == null) {
            return null;
        }

        Calculator3D result = null;
        for (Calculator3D calc : set) {
            if (calc.getThirdParam().equals(p3)) {
                result = calc;
                break;
            }
        }

        return result;
    }

    public List<Param> getParams() {
        return new ArrayList<>(calculators.keySet());
    }

    public List<Param> getParams(Param p) {
        Map<Param, Set<Calculator3D>> map = calculators.get(p);
        if (map == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(map.keySet());
    }

    public List<Param> getParams(Param p1, Param p2) {
        Map<Param, Set<Calculator3D>> map = calculators.get(p1);
        Set<Calculator3D> set = map.get(p2);

        List<Param> result = new ArrayList<>();
        for (Calculator3D calc : set) {
            result.add(calc.getThirdParam());
        }

        return result;
    }

    private void addCalculator(Calculator3D calc) {
        Param p1 = calc.getFirstParam();
        Param p2 = calc.getSecondParam();

        Map<Param, Set<Calculator3D>> map = calculators.get(p1);
        if (map == null) {
            map = new LinkedHashMap<>();
            calculators.put(p1, map);
        }

        Set<Calculator3D> set = map.get(p2);
        if (set == null) {
            set = new LinkedHashSet<>();
            map.put(p2, set);
        }
        set.add(calc);
    }
    
}
