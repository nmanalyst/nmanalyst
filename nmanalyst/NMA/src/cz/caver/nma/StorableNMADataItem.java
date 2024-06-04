/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.workspace.annotation.WorkspaceType;
import javax.vecmath.Vector4f;

@WorkspaceType(uuid = "8b6f7f19-d207-441f-b7d3-2c4af5f2d539",
        fieldOrder = {"propertyMeasurement", "sphere", "mode"})
public class StorableNMADataItem {

    @XStreamAlias("propertyMeasurement")
    public double propertyMeasurement;

    @XStreamAlias("sphere")
    public Vector4f sphere;

    @XStreamAlias("mode")
    public int mode;

    public StorableNMADataItem() {
        // For deserialization
    }

    public StorableNMADataItem(NMADataItem item, GenericProperty property) {

        this.propertyMeasurement = (double) item.getPropertyValue(property).doubleValue();
        this.sphere = item.getSphere();
        this.mode = item.getMode().getInternalId();
    }
}
