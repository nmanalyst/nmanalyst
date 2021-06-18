package com.caversoft.graph.chart;

import com.caversoft.graph.axis.Axis;
import java.util.ArrayList;
import java.util.List;

/**
 * Type of graphic chart interpretation.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public enum ChartType {

    BAR("Bar chart", Axis.X | Axis.Y),
    LINE("Line chart", Axis.X | Axis.Y),
    HEAT_PLOT("Heat plot", Axis.X | Axis.Y | Axis.Z),
    GANTT("Gantt chart", Axis.X | Axis.Y);
    private final String name;
    private int axisTypes;

    private ChartType(String name, int axisTypes) {
        this.name = name;
        this.axisTypes = axisTypes;
    }

    public int getAxisTypes() {
        return axisTypes;
    }

    public static ChartType[] getValues(int dimension) {
        List<ChartType> filteredValues = new ArrayList<>();
        for (ChartType type : ChartType.values()) {
            if ((type.getAxisTypes() & dimension) == dimension) {
                filteredValues.add(type);
            }
        }
        return filteredValues.toArray(new ChartType[filteredValues.size()]);
    }

    @Override
    public String toString() {
        return name;
    }
}
