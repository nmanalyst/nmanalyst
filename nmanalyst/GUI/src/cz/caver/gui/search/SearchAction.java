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
 * Search in structure action which is registered as a button on the main
 * toolbar.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
//@ActionID(category = "Window", id = "cz.caver.gui.search.SearchAction")
//@ActionRegistration(iconBase = "resources/search.png", displayName = "Search in Structure...")
//@ActionReferences({
//    @ActionReference(path = "Menu/Structure", position = 35, separatorBefore = 34),
//    @ActionReference(path = "Toolbars/File", position = 35),
//    @ActionReference(path = "Shortcuts", name= "D-F")})
public class SearchAction extends AbstractAction {

    private static final String TITLE = "Search in Structure";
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
        dlg.setType(SearchDialogType.SELECT);
        
        dlg.setAlwaysOnTop(true);
        dlg.setVisible(true);
    }
    
}
