package cz.visitlab.visualization.axis;

import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.ScalarValue;
import cz.visitlab.visualization.renderer.axis.AngularAxisTick;
import cz.visitlab.visualization.renderer.axis.AxisTick;

/**
 * The special type of continuous axis that represents angles (i.e., it wrap on itself after 2*PI).
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AngularAxis extends ContinuousAxis {

    public AngularAxis(IPropertyID property, IDataContainer<? extends IDataItem> container) {
        super(property, container);
        // We do not want the last tick to be generated.
        lastTick = false;
    }

    @Override
    protected AxisTick generateAxisTick(ScalarValue value, RenderArea area, AxisType type, IPropertyID sortBy) {
        return new AngularAxisTick(value, valueToJava2D(value, area, type, sortBy), 2);
    }

}
