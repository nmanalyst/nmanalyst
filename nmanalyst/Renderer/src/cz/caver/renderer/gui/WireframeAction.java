package cz.caver.renderer.gui;

import cz.caver.renderer.RenderManager;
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

@ActionID(category = "Development", id = "cz.caver.renderer.gui.WireframeAction")
@ActionRegistration(displayName = "#CTL_WireframeAction", lazy = false)
@ActionReference(path = "Menu/Development/Rendering Pipeline", position = 200, separatorBefore = 190)
@Messages("CTL_WireframeAction=Wireframe")
public final class WireframeAction extends AbstractAction implements ActionListener, Presenter.Menu {

    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    
    @Override
    public void actionPerformed(ActionEvent e) {
        boolean wireframe = rm.debugIsRenderWireframeEnabled();
        rm.debugSetRenderWireframeEnabled(!wireframe);
    }

    @Override
    public JMenuItem getMenuPresenter() {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem("Wireframe");
        item.setSelected(rm.debugIsRenderWireframeEnabled());
        item.addActionListener(this);
        return item;
    }
    
}
