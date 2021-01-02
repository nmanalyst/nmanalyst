package cz.visitlab.visualization.data.source;

import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.data.provider.IDataProviderArgs;
import lombok.NonNull;
import cz.visitlab.visualization.data.provider.IDataProvider;

/**
 * A data source is a type {@link IDataContainer} that can collect data items from multiple data providers. The data
 * source is a primary container for generating the individual data views.
 *
 * @param <T> the type of data items stored in this data container
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataSource<T extends IDataItem> extends IDataContainer<T> {

    /**
     * Registers a new data provider together with a data convertor that will be used to collect the data from the
     * provider.
     *
     * @param provider  the data provider
     * @param collector the data collector
     */
    public void registerDataProvider(@NonNull IDataProvider<? extends IDataProviderArgs> provider, @NonNull IDataCollector<T> collector);
}
