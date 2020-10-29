package com.caversoft.graph;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 * @date $Id$
 */
public enum GraphType {

    BOTTLENECKS("Tunnel bottlenecks"),
    PROFILE("Tunnel profile"),
    HEAT_MAP("Heat Map (3D)");
    private final String name;

    private GraphType(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }
}
