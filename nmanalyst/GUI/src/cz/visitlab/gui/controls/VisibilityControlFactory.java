//package cz.visitlab.gui.controls;
//
//import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
//import javax.swing.ImageIcon;
//
///**
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class VisibilityControlFactory {
//
//    /**
//     * The label controlling the visibility of the data.
//     */
//    protected final SwitchableButtonAction visibleSwitch;
//
//    Runnable runable;
//
//    AbstractControlPanel panel;
//
//    public VisibilityControlFactory(Runnable runable, AbstractControlPanel panel) {
//        this.runable = runable;
//        this.panel = panel;
//
//        ImageIcon visibleIcon = new ImageIcon(this.getClass().getResource("/resources/visible.png"));
//        ImageIcon invisibleIcon = new ImageIcon(this.getClass().getResource("/resources/invisible.png"));
//        visibleSwitch = panel.registerSwitchAction(runable, "", "Hide", visibleIcon, "", "Show", invisibleIcon);
//    }
//
//}
