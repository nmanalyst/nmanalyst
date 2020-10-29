package cz.caver.visualization.newAPI.data.source;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataprovider.IDataProvider;
import cz.caver.visualization.newAPI.dataprovider.IDataProviderArgs;
import java.util.Collection;

/**
 * A functional interface representing a function that enables to collect data from {@link IDataProvider}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items that can be collected by this collector
 */
@FunctionalInterface
public interface IDataCollector<T extends IDataItem> {

    /**
     * Collects data items from the specified data provider.
     *
     * @param provider the source data provider
     *
     * @return the collection of data items
     */
    Collection<T> collect(IDataProvider<? extends IDataProviderArgs> provider);
}
