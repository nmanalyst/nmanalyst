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
public class SphereRadiusChangeProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public SphereRadiusChangeProperty() throws IllegalArgumentException {
        super(new Color("#4d9221"), new Color("#f7f7f7"), new Color("#c51b7d"));
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getSphereRadiusChange();
    }

}