package cz.caver.tunnelgraph.calculators;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public enum Param {

    MIN_WIDTH("min. radius", "Å"),
    AVG_WIDTH("average radius", "Å"),
    RADIUS("radius", "Å"),
    LENGTH("length", "Å"),
    SNAPSHOT("snapshot"),
    TUNNEL("tunnel number"),
    DISTANCE("distance", "Å"),
    CURVATURE("curvature");
    
    private final String name;
    private final String unit;

    private Param(String name) {
        this.name = name;
        this.unit = null;
    }

    private Param(String name, String unit) {
        this.name = name;
        this.unit = " [" + unit + "]";
    }

    @Override
    public String toString() {
        return name;
    }

    public String getTitle() {
        return name + (unit == null ? "" : unit);
    }
    
}
