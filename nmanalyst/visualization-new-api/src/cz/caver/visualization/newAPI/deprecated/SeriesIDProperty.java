package cz.caver.visualization.newAPI.deprecated;

import cz.caver.visualization.newAPI.properties.CategoricalProperty;

/**
 * The definition of a series ID property that can be used to bind several data items into a single series.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SeriesIDProperty extends CategoricalProperty {

    /**
     * Constructs a {@link SeriesIDProperty}.
     */
    public SeriesIDProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "Series ID";
    }
}
