
package cz.caver.nma.gui.correlation;

import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import java.awt.event.MouseEvent;

/**
 *
 * @author xbyska
 */
public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController> {
    
    public CorrelationPanel() {
        super(NMADataType.CORRELATION, NMAController.class);
    }
    
     /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        if (controller.getDataset(NMADataType.CORRELATION) != null) {
            return new PropertyFilterPanel(controller.getDataset(NMADataType.CORRELATION), NMAPropertyID.CORRELATION);
        }
        return null;
    }
}
