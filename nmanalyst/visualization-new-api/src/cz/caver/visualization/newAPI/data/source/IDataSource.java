package cz.caver.visualization.newAPI.data.source;

import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataprovider.IDataProvider;
import cz.caver.visualization.newAPI.dataprovider.IDataProviderArgs;
import lombok.NonNull;

/**
 * A data source is a type {@link IDataContainer} that can collect data items from multiple data providers. The data
 * source is a primary container for generating the individual data views.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this data container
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
