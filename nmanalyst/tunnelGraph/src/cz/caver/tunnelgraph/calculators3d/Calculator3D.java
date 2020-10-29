package cz.caver.tunnelgraph.calculators3d;

import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.series.XYZSeries;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public abstract class Calculator3D {

    private Param firstParam;
    private Param secondParam;
    private Param thirdParam;

    public Calculator3D(Param firstParam, Param secondParam, Param thirdParam) {
        this.firstParam = firstParam;
        this.secondParam = secondParam;
        this.thirdParam = thirdParam;

    }

    public Param getFirstParam() {
        return firstParam;
    }

    public Param getSecondParam() {
        return secondParam;
    }

    public Param getThirdParam() {
        return thirdParam;
    }

    public abstract XYZSeries getXYZSeries();

    public abstract XYZSeries getXYZSeriesOriginalData();

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }

        if (!(obj instanceof Calculator3D)) {
            return false;
        }

        Calculator3D calculatorToCompare = (Calculator3D) obj;

        return (getFirstParam().equals(calculatorToCompare.getFirstParam())
                && getSecondParam().equals(calculatorToCompare.getSecondParam())
                && getThirdParam().equals(calculatorToCompare.getThirdParam()));
    }

    @Override
    public int hashCode() {
        return (getFirstParam() + "" + getSecondParam() + "" + getThirdParam()).hashCode();
    }

    @Override
    public String toString() {
        return getFirstParam() + " - " + getSecondParam() + " - " + getThirdParam();
    }
}
