package com.caversoft.graph.axis;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public enum AxisType {

    DOMAIN("Domain axis (X)", Axis.X),
    RANGE("Range axis (Y)", Axis.Y),
    SCALE("Scale axis (Z)", Axis.Z);
    private final String name;
    private final int axisType;

    private AxisType(String name, int axisType) {
        this.name = name;
        this.axisType = axisType;
    }

    public int getAxisType() {
        return axisType;
    }

    @Override
    public String toString() {
        return name;
    }
}
