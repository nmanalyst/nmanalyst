package com.caversoft.graph.calculator;

import com.caversoft.graph.axis.AxisParameter;
import com.caversoft.graph.axis.calculator.ValueCalculator;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 */
public class Calculator2DSnapshot extends Calculator2D {
//    private final ValueCalculator firstParameterCalculator;
//    private final ValueCalculator secondParameterCalculator;
//
//    public Calculator2DSnapshot(AxisParameter firstParameter, AxisParameter secondParameter) {
//        super(firstParameter, secondParameter);
//
//        firstParameterCalculator = graphController.getDataCalculator(firstParameter);
//        secondParameterCalculator = graphController.getDataCalculator(secondParameter);
//    }
//    @Override
//    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels) {
//        return getDataSet(tunnels, 0);
//    }
//
//    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels, int snapshot) {
//        List<Tunnel> tunnelList = new ArrayList<>(tunnels);
//        XYSeriesCollection data = new XYSeriesCollection();
//
//        List<List<Number>> firstParamData = firstParameterCalculator.getAxisData(tunnelList, snapshot);
//        List<List<Number>> secondParamData = secondParameterCalculator.getAxisData(tunnelList, snapshot);
//
//        //if (firstParamData.get(0).size() == secondParamData.get(0).size()) {
//        for (int i = 0; i < tunnelList.size(); i++) {
//            TunnelXYSeries dataSeries = new TunnelXYSeries(tunnelList.get(i).getInternalId());
//            dataSeries.setDescription(tunnelList.get(i).getName());
//            //System.out.println("Tunnel: " + tunnelList.get(i) + ":");
//            //System.out.println(firstParamData.get(i));
//            //System.out.println(secondParamData.get(i));
//            dataSeries.addList(firstParamData.get(i), secondParamData.get(i));
//            data.addSeries(dataSeries);
//        }
//        //}
//
//        return new TunnelDataSet(data, getFirstParam(), getSecondParam(), getName());
//    }
//    @Override
//    public String getName() {
//        return getFirstParameter() + " - " + getSecondParameter() + " (1)";
//    }
}
