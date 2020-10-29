/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui;

import com.caversoft.color.Color;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class SimpleDataItemNMALabelShape extends RectangularDataItemShape {

    private NMAController nmaController;

    public SimpleDataItemNMALabelShape(IDataItem_OLD item, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        super(item, shape, paint, displayToolTip);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    @Override
    public void drawImpl(Graphics2D g2d) {

        LinkedHashMap<NMA, Double> map = null;
        if (nmaController.isColoringByAverageOveralp()) {
            map = nmaController.getReturnSortedMapByStruct(nmaController.getSelectedStructure());
        } else {
            map = nmaController.getReturnSortedMapSingleModeMapByStruct(nmaController.getSelectedStructure());
        }

        Color color = new Color(240, 240, 240);
        if (map != null && getDataItem() instanceof NMA) {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (NMA nma : map.keySet()) {
                double value = 0;
                if (map.containsKey(nma)) {
                    value = Math.abs(map.get(nma));
                }
                min = Math.min(min, value);
                max = Math.max(max, value);
            }

            double value = 0;
            if (map.containsKey((NMA) getDataItem())) {
                value = Math.abs(map.get((NMA) getDataItem()));
                color = Color.interpolate(new Color(255, 237, 160), new Color(240, 59, 32), (float) ((value - min) / (max - min)));
            } else {
                color = new Color(240, 240, 240);
            }

        }

        /*if (!nmaController.getNmaCombinationMap().isEmpty()) {
            int cpty = 10;
            for (Entry<NMACombination, Double> entryComb : nmaController.getNmaCombinationMap().entrySet()) {
                if (entryComb.getKey().getNmalist().contains(getDataItem())) {
                    g2d.setColor(entryComb.getKey().getColor());
                    g2d.drawRect((int) shape.getX(), (int) shape.getHeight() - cpty, (int) shape.getWidth(), 10);
                    g2d.fillRect((int) shape.getX(), (int) shape.getHeight() - cpty, (int) shape.getWidth(), 10);
                    cpty += 10;
                }
            }
        }*/
        g2d.setColor(color.toColor());

        g2d.fill(shape);

        if (getDataItem().isSelected()) {
            g2d.setColor(Color.BLUE.toColor());
            g2d.fill(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), 5));

//            g2d.setStroke(new BasicStroke(2));
            g2d.setColor(Color.BLACK.toColor());
            g2d.draw(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight() - 1));
        }

        //g2d.drawRect((int) shape.getX(), (int) shape.getHeight() - 20, (int) shape.getWidth(), 20);
        // g2d.fillRect((int) shape.getX(), (int) shape.getHeight() - 20, (int) shape.getWidth(), 20);
    }

}
