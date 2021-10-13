package cz.visitlab.visualization.chart.barchart;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.chart.XYRenderer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.DefaultDataView;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.renderer.shape.basic.BarMark;
import java.awt.Graphics2D;
import java.util.Collection;
import javax.vecmath.Vector2f;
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
     * Constructs a new {@link BarRenderer} for a specified data view.
     *
     * @param view the data view that will be rendered
     */
    public BarRenderer(@NonNull DefaultDataView<? extends IDataItem> view) {
        super(view, "Bar Renderer");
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
        IPropertyID domainSortByProperty = domain.get();
        IPropertyID rangeSortByProperty = range.get();

        Axis domainAxis = view.getAxis(domain.get(), false);
        Axis rangeAxis = view.getAxis(range.get(), false);

        for (IDataItem item : view.getUnsorted()) {

            if (item.hasProperty(domain.get()) && item.hasProperty(range.get())) {

                Collection<PropertyValue> domainValues = view.getUniqueValues(domain.get());
                Collection<PropertyValue> rangeValues = view.getUniqueValues(range.get());

                double x = domainAxis.valueToJava2D(item.getPropertyValue(domain.get()), area, AxisType.HORIZONTAL, domainSortByProperty);
                double y = rangeAxis.valueToJava2D(item.getPropertyValue(range.get()), area, AxisType.VERTICAL, rangeSortByProperty);

                int width = (int) Math.ceil(area.getWidth() / domainValues.size());
                int height = (int) (area.getHeight() - y); // we need to flip the value as Y is measured from top

                if (height != 0) {
                    BarMark mark = new BarMark(item);
                    state.marks.add(mark);

                    mark.mapColorTo(colorBy.get());
                    mark.mapSizeTo(new Vector2f(width, height));
                    mark.translate(x, y);
                    mark.mapLabelTo(labelBy.get());

                    mark.paint(g2d, view, area, state, cursor);
                }
            }
        }
    }
}
