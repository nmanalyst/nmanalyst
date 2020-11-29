package cz.visitlab.visualization.chart;

//package cz.caver.visualization.newAPI.chart;
//
//import cz.caver.visualization.newAPI.gui.RenderArea;
//import cz.caver.visualization.newAPI.gui.layout.*;
//import java.awt.Insets;
//
///**
// * The default implementation of {@link ILayoutManager} that can be used as a base class for all layout managers.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class MultiChartLayout extends DefaultLayout {
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link XYLayout} that defines three render hooks (DOMAIN_AXIS_AREA, RANGE_AXIS_AREA, DATA_AREA).
//     */
//    public MultiChartLayout() {
//        // the space allocated for regions with axes
//        int axesSpace = 50;
//
//        // Defines the RANGE_AXIS_AREA hook.
//        registerHook(RenderHook.RANGE_AXIS_AREA, available -> {
//            Insets insets = getRequiredInsets(RenderHook.RANGE_AXIS_AREA);
//            RenderArea hookArea = new RenderArea(
//                    available.getMinX() + insets.left,
//                    available.getMinY() + insets.top,
//                    axesSpace - insets.left - insets.right,
//                    available.height - axesSpace - insets.top - insets.bottom);
//            return hookArea;
//        });
//
//        // Defines the DOMAIN_AXIS_AREA hook.
//        registerHook(RenderHook.DOMAIN_AXIS_AREA, available -> {
//            RenderArea rangeArea = getHookArea(RenderHook.RANGE_AXIS_AREA, available); // todo computed multiple times
//            Insets insets = getRequiredInsets(RenderHook.DOMAIN_AXIS_AREA);
//            RenderArea hookArea = new RenderArea(
//                    available.getMinX() + axesSpace + insets.left,
//                    available.getMinY() + available.height - axesSpace + insets.top,
//                    available.width - rangeArea.width - insets.left - insets.right,
//                    axesSpace - insets.top - insets.bottom);
//            return hookArea;
//        });
//
//        // Defines the DATA_AREA hook.
//        registerHook(RenderHook.DATA_AREA, available -> {
//            RenderArea rangeArea = getHookArea(RenderHook.RANGE_AXIS_AREA, available); // todo computed multiple times
//            RenderArea domainArea = getHookArea(RenderHook.DOMAIN_AXIS_AREA, available); // todo computed multiple times
//            RenderArea hookArea = new RenderArea(
//                    rangeArea.getMinX() + rangeArea.width,
//                    rangeArea.getMinY(),
//                    domainArea.width,
//                    rangeArea.height
//            );
//            return hookArea;
//        });
//    }
//}
