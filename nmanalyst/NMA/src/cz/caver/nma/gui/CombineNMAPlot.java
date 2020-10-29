/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui;

import cz.caver.nma.NMAController;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import java.awt.Color;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class CombineNMAPlot extends MatrixPlot {

    private final NMAController nmaController;

    public CombineNMAPlot(IMatrixDataset dataset) {
        super(dataset);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    @Override
    protected void registerDataItemShape(AbstractDataItemShape shape) {
        super.registerDataItemShape(shape);

        if ((nmaController.getCombineStroredBlockHeight() == this.BLOCK_HEIGHT
                || nmaController.getCombineStroredBlockWidth() == this.BLOCK_WIDTH)) {
            if (shape instanceof SimpleDataItemNMAShape || shape instanceof SimpleDataItemSphereLabelShape
                    || shape instanceof SimpleDataItemCombineNMALabelShape) {
//                RectangularDataItemShape nmaShape = null;
//                if (shape instanceof SimpleDataItemNMAShape) {
//                    nmaShape = (SimpleDataItemNMAShape) shape;
//                } else if (shape instanceof SimpleDataItemSphereLabelShape) {
//                    nmaShape = (SimpleDataItemSphereLabelShape) shape;
//                } else if (shape instanceof SimpleDataItemCombineNMALabelShape) {
//                    nmaShape = (SimpleDataItemCombineNMALabelShape) shape;
//                }
//                int xCenter = (int) nmaShape.getShape().getCenterX();
//                int yCenter = (int) nmaShape.getShape().getCenterY();
//                nmaController.addToQuadTree(xCenter, yCenter, shape);
            }
        }
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemCombineNMALabelShape(item, area, new Color(224, 236, 244), true);
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemSphereLabelShape(item, area, new Color(224, 236, 244), true);
    }

    /**
     * Returns the shape that will be used to render the actual data items.
     *
     * @param item the data item for which the shape is requested
     * @param area the allocated area for the shape in the plot
     * @return
     */
    @Override
    protected SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemNMAShape(item, area, item.getColor(dataset.getZProperty(), dataset).toColor(), true);
    }

}
