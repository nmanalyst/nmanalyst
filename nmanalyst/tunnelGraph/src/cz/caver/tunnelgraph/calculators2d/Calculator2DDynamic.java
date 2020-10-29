package cz.caver.tunnelgraph.calculators2d;

import cz.caver.tunnelgraph.calculators.Param;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public abstract class Calculator2DDynamic implements Calculator2D {

    private final Param firstParam;
    private final Param secondParam;

    public Calculator2DDynamic(Param firstParam, Param secondParam) {
        this.firstParam = firstParam;
        this.secondParam = secondParam;
    }

    @Override
    public Param getFirstParam() {
        return firstParam;
    }

    @Override
    public Param getSecondParam() {
        return secondParam;
    }
}
