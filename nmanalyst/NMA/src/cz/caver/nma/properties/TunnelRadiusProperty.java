/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 *
 * @author pierreb
 */
public class TunnelRadiusProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public TunnelRadiusProperty() throws IllegalArgumentException {
        super(Color.RED, Color.WHITE, Color.BLUE);
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getTunnelRadius();
    }

}
