package cz.caver.visualization.newAPI.chart.barchart;

import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.axis.AxisType;
import cz.caver.visualization.newAPI.chart.XYDataView;
import cz.caver.visualization.newAPI.chart.XYRenderer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.gui.Cursor;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.renderer.shape.basic.BarMark;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Collection;
import lombok.NonNull;

/**
 * An {@link XYRenderer} that draws individual data items as bars.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BarRenderer extends XYRenderer {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BarRenderer} for a specified data view. This constructor allows to set the domain and
     * range axes that will be used to define the location and size of the bars. Additionally it enables to set a
     * property that will be used for coloring the bars.
     *
     * @param view    the data view that will be rendered
     * @param domain  the property defining the domain axis
     * @param range   the property defining the range axis
     * @param colorBy the property that will be used to determine the color of data items
     */
    public BarRenderer(@NonNull XYDataView view, @NonNull IPropertyID domain, @NonNull IPropertyID range, @NonNull IPropertyID colorBy) {
        super(view, "Bar Renderer", domain, range, colorBy);
        deactivate();
    }

//==============================================================================
// XYRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        IPropertyID domain = view.getEditableDomainProperty().get();
        IPropertyID range = view.getEditableRangeProperty().get();

        IPropertyID domainSortByProperty = domain;
        IPropertyID rangeSortByProperty = range;

        Axis domainAxis = view.getAxis(domain, false);
        Axis rangeAxis = view.getAxis(range, false);

        for (IDataItem item : view.getUnsorted()) {

            if (item.hasProperty(domain) && item.hasProperty(range)) {

                Collection<PropertyValue> domainValues = view.getUniqueValues(domain);
                Collection<PropertyValue> rangeValues = view.getUniqueValues(range);

                double x = domainAxis.valueToJava2D(item.getPropertyValue(domain), area, AxisType.HORIZONTAL, domainSortByProperty);
                double y = rangeAxis.valueToJava2D(item.getPropertyValue(range), area, AxisType.VERTICAL, rangeSortByProperty);

                int width = (int) Math.ceil(area.getWidth() / domainValues.size());
                int height = (int) (area.getHeight() - y); // we need to flip the value as Y is measured from top

                if (height != 0) {
                    BarMark mark = new BarMark(item);
                    state.marks.add(mark);

                    mark.mapColorTo(colorBy.get());
                    mark.mapSizeTo(new Dimension(width, height));
                    mark.translate(x, y);
                    mark.mapLabelTo(labelBy.get());

                    mark.paint(g2d, view, area, state, cursor);
                }
            }
        }
    }
}
