package cz.visitlab.visualization.data.source;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.data.provider.IDataProviderArgs;
import java.util.Collection;
import cz.visitlab.visualization.data.provider.IDataProvider;

/**
 * A functional interface representing a function that enables to collect data from {@link IDataProvider}.
 *
 * @param <T> the type of data items that can be collected by this collector
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@FunctionalInterface
public interface IDataCollector<T extends IDataItem> {

    /**
     * Collects data items from a specified data provider.
     *
     * @param provider the data provider
     *
     * @return the collection of data items
     */
    Collection<T> collect(IDataProvider<? extends IDataProviderArgs> provider);
}
