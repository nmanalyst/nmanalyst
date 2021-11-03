
package cz.caver.nma.gui.correlation;

import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.visualization.matrix.MatrixPanel;

/**
 *
 * @author xbyska
 */
public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController> {
    
    public CorrelationPanel() {
        super(NMADataType.CORRELATION, NMAController.class);
    }
    
}
