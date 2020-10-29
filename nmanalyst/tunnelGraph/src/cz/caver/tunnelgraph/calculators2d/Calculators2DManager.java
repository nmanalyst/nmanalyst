package cz.caver.tunnelgraph.calculators2d;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Calculators2DManager {

    private static Calculators2DManager instance;
    private final Calculators2DSet dynamicCalculators;
    private final Calculators2DSet staticCalculators;

    private Calculators2DManager() {
        dynamicCalculators = new Calculators2DSet();
        staticCalculators = new Calculators2DSet();

        addCalculators();
    }

    public static Calculators2DManager getInstance() {
        if (instance == null) {
            instance = new Calculators2DManager();
        }

        return instance;
    }

    public Calculators2DSet getDynamicCalculators2D() {
        return dynamicCalculators;
    }

    public Calculators2DSet getStaticCalculators2D() {
        return staticCalculators;
    }

    private void addCalculator(Calculator2D calc) {
        addDynamicCalculator(calc);
        addStaticCalculator(calc);
    }

    private void addDynamicCalculator(Calculator2D calc) {
        dynamicCalculators.addCalculator(calc);
    }

    private void addStaticCalculator(Calculator2D calc) {
        staticCalculators.addCalculator(calc);
    }

    private void addCalculators() {
        addCalculator(new Calculator2DLengthRadius());
        addCalculator(new Calculator2DDistanceRadius());
        addCalculator(new Calculator2DRadiusLength());
        addCalculator(new Calculator2DRadiusDistance());
        addDynamicCalculator(new Calculator2DSnapshotLength());
        addDynamicCalculator(new Calculator2DLengthSnapshot());
        addDynamicCalculator(new Calculator2DSnapshotCurvature());
        addDynamicCalculator(new Calculator2DCurvatureSnapshot());
        addDynamicCalculator(new Calculator2DSnapshotAvgWidth());
        addDynamicCalculator(new Calculator2DAvgWidthSnapshot());
        addDynamicCalculator(new Calculator2DSnapshotMinWidth());
        addDynamicCalculator(new Calculator2DMinWidthSnapshot());
    }
}
