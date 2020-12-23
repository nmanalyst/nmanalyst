package com.caversoft.graph.axis;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public enum AxisParameter {

    /**
     * Tunnel name.
     */
    TUNNEL_NAME("Tunnel name", null, ParameterType.TUNNEL_CATEGORY, Axis.X, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel ID (priority).
     */
    TUNNEL_NUMBER("Tunnel ID", null, ParameterType.TUNNEL_CATEGORY, Axis.X, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel snapshot ID.
     */
    SNAPSHOT_NUMBER("Tunnel snapshot", null, ParameterType.SNAPSHOT_CATEGORY, Axis.X, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel snapshot bottleneck - one value per snapshot.
     */
    SNAPSHOT_BOTTLENECK("Bottleneck radius", "Å", ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel snapshot maximum - one value per snapshot.
     */
    SNAPSHOT_MAXIMUM("Maximum radius", "Å", ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel snapshot lenght - set of values per snapshot.
     */
    SNAPSHOT_LENGTH("Lenght", "Å", ParameterType.SNAPSHOT_VALUE_SET, Axis.X | Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel spanshot total lenght - one value per snapshot.
     */
    SNAPSHOT_TOTAL_LENGTH("Total lenght", "Å", ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel distance of last sphere from starting point - set of values for
     * snapshot.
     */
    SNAPSHOT_DISTANCE("Distance", "Å", ParameterType.SNAPSHOT_VALUE_SET, Axis.X | Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel total distance - discance of last sphere from starting point - one
     * value for tunnel snapshot.
     */
    SNAPSHOT_TOTAL_DISTANCE("Total distance", "Å", ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Snapshot radius for each sphere - set of values per snapshot.
     */
    SNAPSHOT_RADIUS("Tunnel radius", "Å", ParameterType.SNAPSHOT_VALUE_SET, Axis.Y | Axis.Z, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Average radius of a snapshot - single value for snapshot.
     */
    SNAPSHOT_AVG_RADIUS("Average radius", "Å", ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Curvature value for tunnel snapshot - single value for snapshot.
     */
    SNAPSHOT_CURVATURE("Curvature", null, ParameterType.SNAPSHOT_VALUE, Axis.Y, DataType.STATIC | DataType.DYNAMIC),
    /**
     * Tunnel average length - one value per tunnel.
     */
    TUNNEL_AVG_LENGTH("Tunnel average lenght", "Å", ParameterType.TUNNEL_VALUE, Axis.Y, DataType.DYNAMIC),
    /**
     * Tunnel average distance - one value per tunnel.
     */
    TUNNEL_AVG_DISTANCE("Tunnel average distance", "Å", ParameterType.TUNNEL_VALUE, Axis.Y, DataType.DYNAMIC),
    /**
     * Tunnel average curvature - one value per tunnel.
     */
    TUNNEL_AVG_CURVATURE("Tunnel average curvature", null, ParameterType.TUNNEL_VALUE, Axis.Y, DataType.DYNAMIC),
    /**
     * Tunnel average bottleneck - one value per tunnel.
     */
    TUNNEL_AVG_BOTTLENECK("Tunnel average bottleneck radius", "Å", ParameterType.TUNNEL_VALUE, Axis.Y, DataType.DYNAMIC),
    /**
     * Tunnel average curvature - one value per tunnel.
     */
    TUNNEL_AVG_RADIUS("Tunnel average radius", null, ParameterType.TUNNEL_VALUE, Axis.Y, DataType.DYNAMIC);
    private final String name;
    private final String unit;
    private ParameterType parameterType;
    private int axisType;
    private int graphType;

    private AxisParameter(String name) {
        this.name = name;
        this.unit = null;
    }

    private AxisParameter(String name, String unit, ParameterType type, int axisType, int graphType) {
        this.name = name;
        this.unit = (unit != null) ? " [" + unit + "]" : null;
        this.parameterType = type;
        this.axisType = axisType;
        this.graphType = graphType;
    }

    public ParameterType getType() {
        return parameterType;
    }

    public int getAxisType() {
        return axisType;
    }

    public int getGraphType() {
        return graphType;
    }

    public String getTitle() {
        return name + (unit == null ? "" : unit);
    }

    public static AxisParameter[] getValues(List<ParameterType> types, int axisTypes, int graphTypes) {
        List<AxisParameter> filteredParameters = new ArrayList<>();
        for (AxisParameter parameter : AxisParameter.values()) {
            if (((parameter.getAxisType() & axisTypes) == axisTypes) && ((parameter.getGraphType() & graphTypes) == graphTypes) && (types.contains(parameter.getType()))) {
                filteredParameters.add(parameter);
            }
        }
        return filteredParameters.toArray(new AxisParameter[filteredParameters.size()]);
    }

    @Override
    public String toString() {
        return name;
    }
}
