package cz.caver.gui.visualization;

import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GLAnimatorControl;
import com.jogamp.opengl.awt.GLJPanel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.display.OpenGLEventManager;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.util.HighlightManager;
import java.awt.KeyboardFocusManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/**
 * Visualization window.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.visualization//Visualization//EN", autostore = false)
@TopComponent.Description(preferredID = "VisualizationTopComponent", iconBase = "resources/visualization.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "visualization", openAtStartup = true, position = 10)
@ActionID(category = "Window", id = "cz.caver.gui.visualization.VisualizationTopComponent")
@ActionReference(path = "Menu/View", position = 1, separatorAfter = 2)
@TopComponent.OpenActionRegistration(displayName = "#CTL_VisualizationAction", preferredID = "VisualizationTopComponent")
@Messages({
    "CTL_VisualizationAction=Visualization Window",
    "CTL_VisualizationTopComponent=Visualization",
    "HINT_VisualizationTopComponent=Visualization of loaded structures"
})
public final class VisualizationTopComponent extends TopComponent {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    private DisplayManager dm;
    private OpenGLEventManager ogm;
    private GLJPanel glJPanel;
    private GLAnimatorControl glAnimatorControl;
    private JPopupMenu contextMenu = null;
    private JPopupMenu tunnelContextMenu = null;
    private HighlightManager highlightManager = Lookup.getDefault().lookup(HighlightManager.class);
    private JMenuItem centerMenuItem = null;
    private JMenuItem centerSelectionMenuItem = null;
    private boolean ctrlDown = false;
    private boolean shiftDown = false;

    public VisualizationTopComponent() {
        initComponents();
        setName(Bundle.CTL_VisualizationTopComponent());
        setToolTipText(Bundle.HINT_VisualizationTopComponent());
        putClientProperty(TopComponent.PROP_CLOSING_DISABLED, Boolean.TRUE);

        dm = Lookup.getDefault().lookup(DisplayManager.class);
        ogm = Lookup.getDefault().lookup(OpenGLEventManager.class);
        
        // the canvas is the widget that's drawn in the JFrame
        glJPanel = dm.getGLPanel(DisplayType.DEFAULT);
        add(glJPanel);
        glJPanel.addGLEventListener(ogm);
        glJPanel.setSize(getSize());
        glAnimatorControl = dm.getAnimator(DisplayType.DEFAULT);

        glAnimatorControl.start();
        glAnimatorControl.setUpdateFPSFrames(1, null);
        
        // cannot be paused synchronously, anim thread probably not started yet
        Pause.schedule(glAnimatorControl);
        
        initContextMenu();
    }

    private void initContextMenu() {
        this.contextMenu = new JPopupMenu();
        tunnelContextMenu = new JPopupMenu();
        JMenuItem graphMenuItem = new JMenuItem("Show graph");
        tunnelContextMenu.add(graphMenuItem);

        centerMenuItem = new JMenuItem("Center & Zoom");
        centerMenuItem.addActionListener(e -> {
            centerHighlighted();
            contextMenu.setVisible(false);
        });
        this.contextMenu.add(centerMenuItem);

        centerSelectionMenuItem = new JMenuItem("Center Selection");
        centerSelectionMenuItem.addActionListener(e -> {
            if (!selectionController.getActiveSelections().isEmpty()) {
                CenteringUtils.centerSelections(selectionController.getActiveSelections());
                contextMenu.setVisible(false);
            }
        });
        this.contextMenu.add(centerSelectionMenuItem);

        glJPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (contextMenu != null) {
                    contextMenu.setVisible(false);
                }

                if (e.getButton() == 3) {
                    //if (rm.isTunnelPicked(e.getX(), e.getY(), e.getComponent().getWidth(), e.getComponent().getHeight())) {
                    //    tunnelContextMenu.show(VisualizationTopComponent.this, e.getX(), e.getY());                        
                    //} else {
                        centerMenuItem.setEnabled(highlightManager.getHighlightedAtom() != null);
                        // only if there is active selection which has some atoms selected                        
                        boolean emptySelectionExists = false;
                        for (GlobalSelection currentSelection : selectionController.getActiveSelections()) {
                            if (currentSelection.getAtomCount()==0) {
                                emptySelectionExists = true;
                            }
                        }
                        centerSelectionMenuItem.setEnabled(!emptySelectionExists && !selectionController.getActiveSelections().isEmpty());
                        contextMenu.show(VisualizationTopComponent.this, e.getX(), e.getY());
                    //}
                }
            }
        });
    }

//    public boolean isTunnelPicked(int x, int y, int width, int height) {
//        PickResult result = pickManager.doScreenPick(x, y, width, height, renderableStructures.values(), false);
//        return result.getType() == PickResult.TUNNEL;
//    }
    
    /**
     * Centers the scene according to the highlighted item.
     */
    private void centerHighlighted() {
        if (highlightManager.getHighlightedAtom() == null) {
            return;
        }

//        Vector3f center;
//        switch (pickManager.getPickMode()) {
//            case ATOM:
//                center = pickManager.getCurrentlySelectedAtom().getPosition();
//                break;
//            case CHAIN:
//                center = StructureHelper.getCenter(pickManager.getCurrentlySelectedAtom().getChain());
//                break;
//            case RESIDUE:
//            case SECONDARY_STRUCTURE:
//                center = StructureHelper.getCenter(pickManager.getCurrentlySelectedAtom().getResidue());
//                break;
//            default:
//                return;
//        }

        Atom atom = highlightManager.getHighlightedAtom();
        CenteringUtils.centerStructureElements(new HashSet<>(Arrays.asList(atom)));                    
    }

    @Override
    protected void componentActivated() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().clearFocusOwner();
        // call super method according to documentation
        super.componentActivated();
    }
    
    private static class Pause implements Runnable {

        private static final int DELAY = 100;
        private static final int MAX_ATTEMPTS = 5;
        
        private static RequestProcessor rp = new RequestProcessor("CA-Animator-Pause", 1);
        
        private final GLAnimatorControl animator;
        private int attempts = 0;

        public Pause(GLAnimatorControl animator) {
            this.animator = animator;
        }
        
        @Override
        public void run() {
            if (animator.isStarted()) {
                animator.pause();
            } else if (attempts < MAX_ATTEMPTS) {
                // reschedule later
                attempts++;
                rp.schedule(this, DELAY, TimeUnit.MILLISECONDS);
            }
        }
        
        static void schedule(GLAnimatorControl animator) {
            Pause ap = new Pause(animator);
            rp.schedule(ap, DELAY, TimeUnit.MILLISECONDS);
        }
        
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent evt) {
                formComponentResized(evt);
            }
        });
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.X_AXIS));
    }// </editor-fold>//GEN-END:initComponents

    private void formComponentResized(java.awt.event.ComponentEvent evt) {//GEN-FIRST:event_formComponentResized
        glJPanel.setSize(getSize());
    }//GEN-LAST:event_formComponentResized

    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
    void writeProperties(java.util.Properties p) {
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }
    
}
