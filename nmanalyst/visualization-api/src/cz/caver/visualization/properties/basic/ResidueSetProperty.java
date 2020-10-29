//package cz.caver.visualization.properties.basic;
//
//import cz.caver.visualization.data.molecule.ResidueDataItem;
//import java.util.HashSet;
//import java.util.Set;
//import cz.caver.visualization.dataitem.interfaces.IResidueSetDataItem;
//
///**
// * A property that allows to assign a set of amino acids to any
// * {@link IResidueSetDataItem}.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class ResidueSetProperty extends CategoricalSetProperty<IResidueSetDataItem> {
//
//    /**
//     * Constructs a new residue set property.
//     *
//     * @throws IllegalArgumentException if {@code identifier} is {@code null}
//     */
//    public ResidueSetProperty() throws IllegalArgumentException {
//        super();
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The property from the set of amino acids obtained from the data item.
//     */
//    @Override
//    public Set<String> computeValue(IResidueSetDataItem item) {
//        Set<String> values = new HashSet<>();
//        for (ResidueDataItem residue : item.getResidueDataItems()) {
//            values.add(residue.getName());
//        }
//        return values;
//    }
//
//}
