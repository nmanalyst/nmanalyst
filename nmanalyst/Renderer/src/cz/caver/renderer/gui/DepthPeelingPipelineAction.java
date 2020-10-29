package cz.caver.renderer.gui;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.pipeline.Pipeline;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.AbstractAction;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenuItem;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.Presenter;

@ActionID(category = "Development", id = "cz.caver.renderer.gui.DepthPeelingPipelineAction")
@ActionRegistration(displayName = "#CTL_DepthPeelingPipelineAction", lazy = false)
@ActionReference(path = "Menu/Development/Rendering Pipeline", position = 100)
@Messages("CTL_DepthPeelingPipelineAction=Depth Peeling")
public final class DepthPeelingPipelineAction extends AbstractAction implements ActionListener, Presenter.Menu {

    @Override
    public void actionPerformed(ActionEvent e) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.debugSetPipeline(Pipeline.Type.DEPTH_PEELING);
    }
    
    @Override
    public JMenuItem getMenuPresenter() {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        JCheckBoxMenuItem item = new JCheckBoxMenuItem("Depth Peeling");
        item.setSelected(rm.debugIsDepthPeelingPipelineSet());
        item.addActionListener(this);
        
        RenderingPipelineUtils.getButtonGroup().add(item);
        
        return item;
    }
    
}
