package cz.caver.visualization.newAPI.deprecated;

//package cz.caver.visualization.newAPI.dataset;
//
//import cz.caver.visualization.newAPI.dataview.IDataViewListener;
//import com.caversoft.core.events.NotificationBroadcasterAdapter;
//import cz.caver.visualization.newAPI.dataprovider.IDataProvider;
//import cz.caver.visualization.newAPI.dataprovider.IDataProviderListener;
//import java.util.HashMap;
//import java.util.HashSet;
//import java.util.Map;
//import java.util.Objects;
//import java.util.Set;
//import java.util.concurrent.CopyOnWriteArrayList;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//
///**
// * The default implementation of the {@link IDataset} interface that can be used as a base class for all datasets.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class DefaultDataset extends NotificationBroadcasterAdapter implements IDataset, IDataProviderListener {
//
//    /**
//     * The list of data providers with appropriate convertors linked to this dataset.
//     */
//    public Map<IDataProvider, IDataConvertor> providers = new HashMap();
//
//    /**
//     * The storage buffer for the data. Note that this has to be a list since the ordering of the data items might be
//     * important.
//     */
//    protected final CopyOnWriteArrayList<IDataItem> data = new CopyOnWriteArrayList<>();
//    /**
//     * The cached set of visible data items.
//     */
//    protected final Set<IDataItem> visibleItems = new HashSet<>();
//    /**
//     * The cached set of selected data items.
//     */
//    protected final Set<IDataItem> selectedItems = new HashSet<>();
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked it also registers this view as a listener for the provider events.
//     *
//     * @throws NullPointerException if the {@code provider} is null.
//     */
//    public void registerDataProvider(IDataProvider provider, IDataConvertor convertor) {
//        Objects.requireNonNull(provider);
//        provider.registerListener(this);
//        providers.put(provider, convertor);
//    }
//
//    /**
//     * Notifies all listeners that the dataset was modified.
//     * <p>
//     * The notification happens only if the {@link #getNotify()} returns {@code true}).
//     */
//    public void fireDatasetModifiedEvent() {
//        if (getNotify()) {
//            getSpecificListeners(IDatasetListener.class).forEach((listener) -> {
//                listener.onDatasetModified(this);
//            });
//        }
//    }
//
//    ///////////////////////////////////////////////////////////////
//    // IDataProviderListener Interface                           //
//    ///////////////////////////////////////////////////////////////
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the method will use the convertor registered along the provider to extract data from the provider.
//     */
//    public void onDataComputed(IDataProvider provider) {
//        this.data.addAll(providers.get(provider).extractDataItems(provider));
//
//        this.visibleItems.addAll(this.data);
//        this.selectedItems.clear();
//
//        fireDatasetModifiedEvent();
//    }
//
//    ///////////////////////////////////////////////////////////////
//    // IData Interface                                           //
//    ///////////////////////////////////////////////////////////////
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public CopyOnWriteArrayList<? extends IDataItem> getDataItems() {
//        return data;
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public Set<? extends IDataItem> getVisibleDataItems() {
//        return visibleItems;
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public Set<? extends IDataItem> getSelectedDataItems() {
//        return selectedItems;
//    }
//}
