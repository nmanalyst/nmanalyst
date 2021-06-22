package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Lookup;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SimilarityDataCalculator extends AbstractAxisDataCalculator {

    @Override
    public List<Number> getAxisData(Tunnel tunnel, int snapshotId) {
        MacroGridController controller = Lookup.getDefault().lookup(MacroGridController.class);
        return controller.getGraph(tunnel) == null ? new ArrayList<Number>() : controller.getGraph(tunnel);
    }
}
