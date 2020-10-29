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
public class SphereOverlapProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public SphereOverlapProperty() throws IllegalArgumentException {
        super(new Color("#f7fcfd"), Color.WHITE, new Color("#4d004b"));
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getSphereOverlap();
    }

}