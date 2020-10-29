package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.log.Log;
import cz.caver.tunnelgraph.calculators.Param;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Calculators2DSet {

    private final static Log log = new Log(Calculators2DSet.class);
    
    /**
     * Calculators mapped by first and then second parameters. Order of addition
     * is kept.
     */
    private Map<Param, Map<Param, Calculator2D>> calculators = new LinkedHashMap<>();

    public void addCalculator(Calculator2D calc) {
        Param p1 = calc.getFirstParam();
        Param p2 = calc.getSecondParam();
        Map<Param, Calculator2D> firstMap = calculators.get(p1);
        if (firstMap == null) {
            firstMap = new LinkedHashMap<>();
            calculators.put(p1, firstMap);
        }
        firstMap.put(p2, calc);
        log.debug("Calculator added: '" + calc.toString() + "'.");
    }

    public Calculator2D getCalculator(Param p1, Param p2) {
        Map<Param, Calculator2D> firstMap = calculators.get(p1);
        if (firstMap == null) {
            return null;
        }

        Calculator2D calc = firstMap.get(p2);

        return calc;
    }

    public List<Param> getParams() {
        return new ArrayList<>(calculators.keySet());
    }

    public List<Param> getParams(Param p) {
        Map<Param, Calculator2D> map = calculators.get(p);
        if (map == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(map.keySet());
    }

    public boolean isEmpty() {
        return calculators.isEmpty();
    }

    public boolean contains(Calculator2D calc) {
        if (calc == null) {
            return false;
        }

        return getCalculator(calc.getFirstParam(), calc.getSecondParam()) != null;
    }
    
}
