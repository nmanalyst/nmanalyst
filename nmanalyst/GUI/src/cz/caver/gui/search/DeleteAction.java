package cz.caver.gui.search;

import java.awt.Frame;
import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.windows.WindowManager;

/**
 * Delete from structure action which is registered as a button on the main
 * toolbar.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
//@ActionID(category = "Window", id = "cz.caver.gui.search.DeleteAction")
//@ActionRegistration(iconBase = "resources/delete.png", displayName = "Delete from Structure...")
//@ActionReferences({
//    @ActionReference(path = "Menu/Structure", position = 36, separatorAfter = 37),
//    @ActionReference(path = "Toolbars/File", position = 36),
//    @ActionReference(path = "Shortcuts", name= "D-D")})
public class DeleteAction extends AbstractAction {

    private static final String TITLE = "Delete from Structure";
    private static SearchDialog dlg = null;

    @Override
    public void actionPerformed(ActionEvent e) {
        if (dlg != null) {
            dlg.setVisible(false);
            dlg.dispose();
        }

        Frame mainWindow = WindowManager.getDefault().getMainWindow();
        
        dlg = new SearchDialog(mainWindow, false);
        dlg.setTitle(TITLE);
        dlg.setType(SearchDialogType.DELETE);
        
        dlg.setAlwaysOnTop(true);
        dlg.setVisible(true);
    }
    
}
