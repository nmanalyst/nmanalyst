package cz.visitlab.visualization.deprecated;

//package cz.caver.visualization.newAPI.data.source;
//
//import com.caversoft.core.utilities.CodeUtils;
//import cz.caver.core.controller.AbstractController;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import cz.caver.visualization.newAPI.dataprovider.IDataProvider;
//import cz.caver.visualization.newAPI.dataprovider.IDataProviderEventListener;
//import cz.caver.visualization.newAPI.dataview.DefaultDataView;
//import cz.caver.visualization.newAPI.dataview.IDataView;
//import java.util.Collection;
//import java.util.HashMap;
//import java.util.Map;
//import java.util.function.Supplier;
//import lombok.NonNull;
//import org.openide.util.Lookup;
//import org.openide.util.lookup.ServiceProvider;
//
///**
// *
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//@ServiceProvider(service = DataProviderController.class)
//public class DataProviderController extends AbstractController implements IDataProviderEventListener {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The map of registered data providers and their respective data supplier for each data item type.
//     */
//    public Map<IDataProvider, Map<Class<? extends IDataItem>, Supplier<Collection<? extends IDataItem>>>> supplier = new HashMap();
//
//    /**
//     * Returns the default instance of the controller using the lookup API.
//     *
//     * @return the singleton instance
//     */
//    public final static DataProviderController getDefault() {
//        return Lookup.getDefault().lookup(DataProviderController.class);
//    }
//
//    /**
//     * Registers a new data provider as a source of the data. The method also defines a data collector that will be used
//     * for collect the data from the provider.
//     *
//     * @param provider  the data provider
//     * @param clazz     TODO
//     * @param collector the data collector
//     */
//    public void registerDataSupplier(
//            @NonNull IDataProvider provider,
//            @NonNull Class<? extends IDataItem> clazz,
//            @NonNull Supplier<Collection<? extends IDataItem>> supplier) {
//
//        CodeUtils.putToMapOfHashMaps(this.supplier, provider, clazz, supplier);
//    }
//
//    @Override
//    public void onDataComputed(IDataProvider provider) {
//
//    }
//
//    public IDataView generateDataView() {
//        DefaultDataView view = new DefaultDataView();
//        return view;
//    }
//
//}
