package cz.visitlab.visualization.data.source;

import cz.visitlab.visualization.data.DefaultDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.data.provider.IDataProviderArgs;
import cz.visitlab.visualization.data.provider.IDataProviderEventListener;
import java.util.HashMap;
import java.util.Map;
import lombok.NonNull;
import cz.visitlab.visualization.data.provider.IDataProvider;

/**
 * The default implementation of {@link IDataSource} that can be used as a base class for all data views.
 *
 * @param <T> the type of data items stored in this data container
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataSource<T extends IDataItem> extends DefaultDataContainer<T> implements IDataSource<T>, IDataProviderEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map with appropriate collectors for each data provider linked to this data source.
     */
    public Map<IDataProvider<? extends IDataProviderArgs>, IDataCollector<T>> collectors = new HashMap<>();

//==============================================================================
// Methods
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void registerDataProvider(@NonNull IDataProvider<? extends IDataProviderArgs> provider, @NonNull IDataCollector<T> collector) {
        provider.registerListener(this);
        this.collectors.put(provider, collector);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it will use the registered convertor to extract data from the provider.
     */
    @Override
    public void onDataComputed(@NonNull IDataProvider<? extends IDataProviderArgs> provider) {
        clear();
        add(collectors.get(provider).collect(provider));
    }

}
