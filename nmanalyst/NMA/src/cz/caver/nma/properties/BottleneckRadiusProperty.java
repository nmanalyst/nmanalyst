package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

public class BottleneckRadiusProperty extends QuantitativeProperty_OLD<INMADataItem> {

//    Map<Tunnel, Double> bottlenecks;
    public BottleneckRadiusProperty() throws IllegalArgumentException {
        super(Color.RED, Color.WHITE, Color.BLUE);
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
//
//        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
//
//        Tunnel activeTunnel = controller.getActiveTunnle()
//        if (!bottlenecks.containsKey(activeTunnel)) {
//        // compute the bottleneck
//        //bottlenecks.add(activeTunnel, value);
//        }
//        float bottleneck = bottlenecks.get(activeTunnel)

        return dataItem.getBR();
    }

}
