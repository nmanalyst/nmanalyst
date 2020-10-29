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

@ActionID(category = "Development", id = "cz.caver.renderer.gui.BasicPipelineAction")
@ActionRegistration(displayName = "#CTL_BasicPipelineAction", lazy = false)
@ActionReference(path = "Menu/Development/Rendering Pipeline", position = 0)
@Messages("CTL_BasicPipelineAction=Basic")
public final class BasicPipelineAction extends AbstractAction implements ActionListener, Presenter.Menu {

    @Override
    public void actionPerformed(ActionEvent e) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.debugSetPipeline(Pipeline.Type.BASIC);
    }

    @Override
    public JMenuItem getMenuPresenter() {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        JCheckBoxMenuItem item = new JCheckBoxMenuItem("Basic");
        item.setSelected(rm.debugIsBasicPipelineSet());
        item.addActionListener(this);
        
        RenderingPipelineUtils.getButtonGroup().add(item);
        
        return item;
    }
    
}
