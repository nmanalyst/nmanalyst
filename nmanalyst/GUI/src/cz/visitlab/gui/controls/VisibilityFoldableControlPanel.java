//package cz.visitlab.gui.controls;
//
//import cz.visitlab.gui.molecule.tunnel.TunnelPanel;
//import java.awt.Component;
//
///**
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public abstract class VisibilityFoldableControlPanel extends AbstractControlPanel {
//
//    public VisibilityFoldableControlPanel(int height, boolean showHierarchyBullet) {
//        super(height, showHierarchyBullet);
//
//    }
//
////==============================================================================
//// Methods
////==============================================================================
//    private void unfold(boolean visible) {
//        if (visible) {
//            unfoldButton.setIcon(arrowUpIcon);
//            unfoldButton.setToolTipText("Hide tunnels");
//        } else {
//            unfoldButton.setIcon(arrowDownIcon);
//            unfoldButton.setToolTipText("Show tunnels");
//        }
//        for (Component c : getComponents()) {
//            if (c instanceof TunnelPanel) {
//                c.setVisible(visible);
//            }
//        }
//        revalidate();
//        repaint();
//    }
//
//}
