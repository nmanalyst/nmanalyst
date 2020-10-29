/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui;

import com.caversoft.color.Color;
import cz.caver.nma.NMAController;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import org.openide.util.Lookup;

/**
 *
 * @author pierreb
 */
public class SimpleDataItemSphereLabelShape extends RectangularDataItemShape {

    private NMAController nmaController;

    public SimpleDataItemSphereLabelShape(IDataItem_OLD item, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        super(item, shape, paint, displayToolTip);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    @Override
    public void drawImpl(Graphics2D g2d) {
        Color color = new Color(240, 240, 240);
        g2d.setColor(color.toColor());

        g2d.fill(shape);

        if (getDataItem().isSelected()) {
            g2d.setColor(Color.BLUE.toColor());
            g2d.fill(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), 2));

//            g2d.setStroke(new BasicStroke(2));
            g2d.setColor(Color.BLACK.toColor());
            g2d.draw(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight() - 1));
        }
    }
}
