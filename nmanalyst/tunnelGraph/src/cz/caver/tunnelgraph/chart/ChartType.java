package cz.caver.tunnelgraph.chart;

import cz.caver.tunnelgraph.calculators.GraphType;
import java.util.ArrayList;
import java.util.List;

/**
 * Type of graphic chart interpretation.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id$
 */
public enum ChartType {

    LINE("Line chart", GraphType.STATIC | GraphType.DYNAMIC),
    BAR("Bar chart", GraphType.STATIC | GraphType.DYNAMIC),
    HEAT_PLOT("Heat map", GraphType.DYNAMIC);
    //GANTT("Gantt diagram");
    private final String name;
    private int typesFlag;

    private ChartType(String name, int typesFlag) {
        this.name = name;
        this.typesFlag = typesFlag;
    }

    public int getTypesFlag() {
        return typesFlag;
    }

    public static ChartType[] getValues(int typeFlags) {
        List<ChartType> filteredTypes = new ArrayList<>();
        for (ChartType type : ChartType.values()) {
            if ((type.getTypesFlag() & typeFlags) == typeFlags) {
                filteredTypes.add(type);
            }
        }
        return filteredTypes.toArray(new ChartType[filteredTypes.size()]);
    }

    @Override
    public String toString() {
        return name;
    }
}
