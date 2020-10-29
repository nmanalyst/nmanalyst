//package cz.caver.visualization.gui;
//
//import cz.caver.visualization.IVisType;
//import cz.caver.visualization.data.datasets.nested.NestedDataset;
//
///**
// * The extension of {@link AbstractVisPlot} that makes sure that all
// * ChangeListener are correctly registered for plots using nested datasets.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// * @param <T> the type of corresponding dataset
// */
//public abstract class AbstractNestedPlot<T extends NestedDataset> extends AbstractVisPlot<T> {
//
//    /**
//     * Constructs a new plot with specified values.
//     *
//     * @param dataset the dataset to be rendered; can be {@code null}
//     */
//    public AbstractNestedPlot(T dataset) {
//        super(dataset, false);
////        if (dataset != null) {
////            dataset.getNestedDataset(visType).addChangeListener(this);
////        }
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The method takes care of registering and unregistering the change
//     * listeners for the nested dataset
//     */
////    @Override
////    public void setDataset(T dataset) {
////        if (this.dataset != null) {
////            this.dataset.removeChangeListener(this);
////        }
////        super.setDataset(dataset);
////
////        if (dataset != null) {
////            dataset.getNestedDataset(visType).addChangeListener(this);
////        }
////    }
//
//}
