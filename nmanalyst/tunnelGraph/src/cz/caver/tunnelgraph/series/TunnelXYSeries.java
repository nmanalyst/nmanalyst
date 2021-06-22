package cz.caver.tunnelgraph.series;

import java.util.List;
import org.jfree.data.xy.XYSeries;

/**
 * TODO comment
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class TunnelXYSeries extends XYSeries {

    public TunnelXYSeries(Comparable<?> key) {
        super(key);
    }

    public void addList(List<Number> domainAxisData, List<Number> rangeAxisData) {
        for (int i = 0; i < domainAxisData.size(); i++) {
            super.add(domainAxisData.get(i), rangeAxisData.get(i));
        }
    }
    
}
