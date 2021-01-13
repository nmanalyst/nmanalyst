/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui;

import cz.caver.nma.NMAController;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class SimpleDataItemNMAShape extends RectangularDataItemShape {

    private final NMAController nmaController;

    public SimpleDataItemNMAShape(IDataItem_OLD item, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        super(item, shape, paint, displayToolTip);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void drawImpl(Graphics2D g2d) {
        // Fills the shape.
        g2d.setPaint(paint);
        if (fill) {
            g2d.fill(shape);
        }

        // Draws the otline of the shape.
        //Stroke storedStroke = g2d.getStroke();
        
        /*if (nmaController.getHighlightedMode() != null && getDataItem().getProperties().contains(
                (GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE))) {
            if (outline) {
                if (nmaController.getHighlightedMode().getName().equals(
                        getDataItem().getPropertyValue(NMAPropertyID.MODE).stringValue())) {
                    g2d.setColor(Color.BLACK);
                    //g2d.setColor(Color.red);
//                g2d.setStroke(new BasicStroke(2));
                    Rectangle2D shape = (Rectangle2D) getShape();
                    g2d.drawLine((int) shape.getX(), (int) shape.getY(), (int) shape.getX(), (int) (shape.getY() + shape.getHeight()));
                    g2d.drawLine((int) (shape.getX() + shape.getWidth()), (int) shape.getY(), (int) (shape.getX() + shape.getWidth()), (int) (shape.getY() + shape.getHeight()));
//                g2d.draw(shape);
                }
                if (nmaController.getHighlightedSphere() == getDataItem().getPropertyValue(NMAPropertyID.SPHERE_ID).doubleValue()) {
                    g2d.setColor(Color.BLACK);
                    Rectangle2D shape = (Rectangle2D) getShape();
                    g2d.drawLine((int) shape.getX(), (int) shape.getY(), (int) (shape.getX() + shape.getWidth()), (int) shape.getY());
                    g2d.drawLine((int) shape.getX(), (int) (shape.getY() + shape.getHeight()), (int) (shape.getX() + shape.getWidth()), (int) (shape.getY() + shape.getHeight()));
                }
            }
        }*/
    }

}
