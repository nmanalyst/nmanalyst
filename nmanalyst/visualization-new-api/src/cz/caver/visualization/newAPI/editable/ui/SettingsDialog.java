package cz.caver.visualization.newAPI.editable.ui;

import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Toolkit;
import javax.swing.JDialog;
import javax.swing.JTabbedPane;
import lombok.NonNull;
import cz.caver.visualization.newAPI.editable.IEditableClass;

/**
 * The default user interface for modifying properties of a visualization. The UI is build such that each renderer has a
 * single auto generated tab with list od exposed variables.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SettingsDialog extends JDialog {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The tabbed panel spanning the whole dialog.
     */
    JTabbedPane tabbedPane1 = new JTabbedPane();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SettingsDialog}.
     *
     * @param owner the {@code Frame} from which the dialog is displayed
     */
    public SettingsDialog(@NonNull Frame owner) {
        super(owner, "Properties", true);

        this.setMinimumSize(new Dimension(500, 400));
        this.add(tabbedPane1);

        // Computes the location of the dialog such that it appears in the middle of the application.
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int locationX = owner.getX() + (owner.getWidth() - getWidth()) / 2;
        locationX = Math.min(locationX, (int) (screenSize.getWidth() - getWidth()));
        locationX = Math.max(locationX, 0);
        int locationY = owner.getY() + (owner.getHeight() - getHeight()) / 2;
        locationY = Math.min(locationY, (int) (screenSize.getHeight() - getHeight()));
        locationY = Math.max(locationY, 0);
        setLocation(locationX, locationY);

    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a new tab with settings for a particular editable. The tab will be added only if there are any exposed
     * variables within the editable. The tab label will be set based on the editable name.
     *
     * @param editable the editable for which a new tab should be generated
     */
    public void addTab(@NonNull IEditableClass editable) {
        if (!editable.getExposedVariables().isEmpty()) {
            this.tabbedPane1.addTab(editable.getName(), new SettingsTab(editable));
        }
    }
}
