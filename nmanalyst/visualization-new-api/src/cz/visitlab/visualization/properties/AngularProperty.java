package cz.visitlab.visualization.properties;

import com.caversoft.color.Color;
import cz.visitlab.visualization.axis.AngularAxis;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.ContinuousAxis;
import cz.visitlab.visualization.axis.DiscreteAxis;
import cz.visitlab.visualization.color.ContinuousColorScale;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.aggregation.AngularMeanAggregator;
import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import cz.visitlab.visualization.data.aggregation.IAggregator;
import cz.visitlab.visualization.data.aggregation.MeanAggregator;
import cz.visitlab.visualization.dataitem.IDataItem;
import lombok.NonNull;

/**
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AngularProperty extends ScalarProperty {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ScalarProperty} with a random color scale.
     */
    public AngularProperty() {
        this(new ContinuousColorScale(Color.randomBright(), Color.randomBright()));
    }

    /**
     * Constructs a new {@link ScalarProperty} with a specified color scale.
     *
     * @param colorScale the color scale used for this property
     */
    public AngularProperty(@NonNull IColorScale colorScale) {
        this(colorScale, null);
    }

    /**
     * Constructs a new {@link ScalarProperty} with a specified color scale and name.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public AngularProperty(@NonNull IColorScale colorScale, String name) {
        super(colorScale, name);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method returns an instance of {@link DiscreteAxis} if {@code discrete} is {@code true}; otherwise it returns
     * an instance of {@link ContinuousAxis}.
     */
    @Override
    public Axis getAxis(IDataContainer<? extends IDataItem> container, boolean discrete) {
        if (discrete) {
            return new DiscreteAxis(getIdentifier(), container);
        } else {
            return new AngularAxis(getIdentifier(), container);
        }
    }
    
     /**
     * {@inheritDoc}
     */
    @Override
    public IAggregator getAggregator(EAggregationMethod method) {
        switch (method) {
            case MEAN:
                return new AngularMeanAggregator();
            default:
                throw new UnsupportedOperationException("The aggregation method ('" + method + "') is not yet supported.");
        }
    }
}
