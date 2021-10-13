package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import cz.visitlab.core.util.CodeUtils;
//import cz.visitlab.visualization.properties.IPropertyID;
//import cz.visitlab.visualization.renderer.axis.AxisRenderer;
//import java.util.ArrayList;
//import java.util.Arrays;
//import org.apache.commons.lang3.builder.EqualsBuilder;
//import org.apache.commons.lang3.builder.HashCodeBuilder;
//
///**
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class PropertyRenderBlock {
//
////==============================================================================
//// Variables
////==============================================================================
//    public IPropertyID property;
//    public AxisRenderer domain;
//    public AxisRenderer range;
//    public ArrayList<XYRenderer> renderers = new ArrayList<>();
//
////==============================================================================
//// Constructors
////==============================================================================
//    public PropertyRenderBlock(IPropertyID property, AxisRenderer domain, AxisRenderer range, XYRenderer... renderers) {
//        this.property = property;
//        this.domain = domain;
//        this.range = range;
//        this.renderers.addAll(Arrays.asList(renderers));
//    }
//
////==============================================================================
//// Object
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The two property render blocks are considered to be the same if they have the same
//     * {@link #property}, {@link #domain}, {@link #range}, and {@link #renderers}.
//     */
//    @Override
//    public boolean equals(Object obj) {
//        CodeUtils.equalsBuilder(this, obj, () -> {
//            PropertyRenderBlock rhs = (PropertyRenderBlock) obj;
//            return new EqualsBuilder()
//                    .append(this.property, rhs.property)
//                    .append(this.domain, rhs.domain)
//                    .append(this.range, rhs.range)
//                    .append(this.renderers, rhs.renderers);
//        });
//        return true;
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The hashcode is computed using the {@link #property}, {@link #domain}, {@link #range}, and {@link #renderers}.
//     */
//    @Override
//    public int hashCode() {
//        return new HashCodeBuilder()
//                .append(this.property)
//                .append(this.domain)
//                .append(this.range)
//                .append(this.renderers)
//                .toHashCode();
//    }
//
//}
