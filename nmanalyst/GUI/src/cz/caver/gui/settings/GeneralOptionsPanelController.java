package cz.caver.gui.settings;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.JComponent;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;

@OptionsPanelController.TopLevelRegistration(
        id = GeneralOptionsPanelController.PANEL_ID,
        categoryName = "#OptionsCategory_Name_General",
        iconBase = "resources/settings24.png",
        keywords = "#OptionsCategory_Keywords_General",
        keywordsCategory = "General",
        position = 100)
@NbBundle.Messages({
    "OptionsCategory_Name_General=General",
    "OptionsCategory_Keywords_General=general"
})
public final class GeneralOptionsPanelController extends OptionsPanelController {
    
    /**
     * Registered top level panel ID.
     */
    public static final String PANEL_ID = "GeneralOptions";
    
    private GeneralPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;

    @Override
    public void update() {
        getPanel().load();
        changed = false;
    }

    @Override
    public void applyChanges() {
        getPanel().store();
        // xjurc: change the home directory through dialog only since it is BIG BIG change
//        Preferences pref = NbPreferences.forModule(FileUtilities.class);
//        String old = pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER);
//        getPanel().store();
//        DirectoryController directoryController = Lookup.getDefault().lookup(DirectoryController.class);
//        String newDir = pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER);
//
//        if (getCopy()) {
//            try {
//                FileUtils.copyDirectory(new File(old), new File(newDir), true);
//                LogController logController = Lookup.getDefault().lookup(LogController.class);
//                FileLog l = (FileLog) logController.getLogListener(FileLog.class);
//                l.moveLog();
//            } catch (IOException ex) {
//                Exceptions.printStackTrace(ex);
//            }
//        }
//
//        ArrayList<DirectoryWatcher> watchers = new ArrayList<>(directoryController.getWatchers());
//        Collections.copy(watchers,directoryController.getWatchers());
//        directoryController.getWatchers().clear();
//
//        for (DirectoryWatcher dw : watchers) {
//            int l = old.length();            
//            String path = dw.getFile().getPath().substring(l, dw.getFile().getPath().length());
//            String newDirWatch = newDir + path;
//
//            try {
//                dw.stopWatching();
//                directoryController.addWatch(dw.getListener(), new File(newDirWatch));                
//            } catch (IOException ex) {
//                Exceptions.printStackTrace(ex);
//            }
//        }
//        watchers.clear();
//
//        if (getDelete()) {
//            try {
//                FileUtils.deleteDirectory(new File(old));
//            } catch (IOException ex) {
//                Exceptions.printStackTrace(ex);
//            }
//        }
//
        changed = false;
    }

    @Override
    public void cancel() {
        getPanel().rollback();
    }

    @Override
    public boolean isValid() {
        return getPanel().valid();
    }

    @Override
    public boolean isChanged() {
        return changed;
    }

    @Override
    public HelpCtx getHelpCtx() {
        return null; // new HelpCtx("...ID") if you have a help set
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return getPanel();
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener l) {
        pcs.addPropertyChangeListener(l);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener l) {
        pcs.removePropertyChangeListener(l);
    }

    private GeneralPanel getPanel() {
        if (panel == null) {
            panel = new GeneralPanel(this);
        }
        return panel;
    }

    void changed() {
        if (!changed) {
            changed = true;
            pcs.firePropertyChange(OptionsPanelController.PROP_CHANGED, false, true);
        }
        pcs.firePropertyChange(OptionsPanelController.PROP_VALID, null, null);
    }
    
}
