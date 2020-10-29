//package cz.caver.visualization.properties.basic;
//
//import com.caversoft.color.Color;
//import cz.caver.visualization.data.interfaces.IDataItem;
//import cz.caver.visualization.properties.GenericProperty;
//
///**
// * The basic empty property for any {@link IDataItem}.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class DefaultEmptyProperty extends GenericProperty<IDataItem> {
//
//    /**
//     * Constructs a new default property with default values.
//     */
//    public DefaultEmptyProperty() {
//        super(PropertyID.DEFAULT, Color.DEFAULT_COLOR, Color.DEFAULT_COLOR);
//    }
//
//    /**
//     * {
//     *
//     * @inherit}
//     * <p>
//     * The default property always returns zero.
//     */
//    @Override
//    public double computeValue(IDataItem dataItem) {
//        return 0;
//    }
//}
