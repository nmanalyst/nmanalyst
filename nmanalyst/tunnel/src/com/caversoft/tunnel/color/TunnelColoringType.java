package com.caversoft.tunnel.color;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum TunnelColoringType {

    GEOMETRIC("Geometric"),
    PHYSICAL("Physical"),
    UNIFORM("Uniform");
    
    private final String name;

    private TunnelColoringType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
    
    @Override
    public String toString() {
        return name;
    }
    
}
