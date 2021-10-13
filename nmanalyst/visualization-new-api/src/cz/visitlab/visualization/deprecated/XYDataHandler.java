package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import cz.visitlab.visualization.data.IDataContainer;
//import cz.visitlab.visualization.data.IDataContainerEventListener;
//import cz.visitlab.visualization.data.source.IDataSource;
//import cz.visitlab.visualization.dataitem.IDataItem;
//import cz.visitlab.visualization.properties.IPropertyID;
//import java.util.Collection;
//import java.util.HashMap;
//import java.util.HashSet;
//
///**
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XYDataHandler implements IDataContainerEventListener {
//
////==============================================================================
//// Variables
////==============================================================================
//    IDataSource<IDataItem> source;
//    HashMap<HashSet<IPropertyID>, XYDataView> views = new HashMap<>();
//
////==============================================================================
//// Constructors
////==============================================================================
//    public XYDataHandler(IDataSource<IDataItem> source) {
//        super();
//        this.source = source;
//        this.source.registerListener(this);
//    }
//
////==============================================================================
//// Methods
////==============================================================================
//    public XYDataView requestView(IPropertyID domain, IPropertyID range) {
//        HashSet<IPropertyID> set = new HashSet<>();
//        set.add(domain);
//        set.add(range);
//
//        if (!views.containsKey(set)) {
//            XYDataView view = new XYDataView(source, domain, range);
//            views.put(set, view);
//        }
//        return views.get(set);
//    }
//
////==============================================================================
//// IDataContainerEventListener
////==============================================================================
//    @Override
//    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed) {
//        views.clear();
//    }
//
//}
