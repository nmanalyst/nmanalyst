package cz.visitlab.gui.utilities;

import cz.caver.gui.settings.GUIOptionsPanelController;
import com.caversoft.core.gui.dialog.ConfirmDialog;
import cz.visitlab.core.assertion.Assert;
import java.awt.Font;
import javax.swing.ImageIcon;
import lombok.NonNull;

/**
 * The utility class storing various default settings and other useful functions relevant to GUI that can be used across
 * the application.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class GUIUtils {

//==============================================================================
// Static Variables
//==============================================================================
    /**
     * The default font.
     */
    public final static Font DEFAULT_FONT = new Font("Tahoma", 0, 11);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Returns an icon loaded from a specified resource path. The method is using GUIManager
     *
     * @param resource the resource path
     *
     * @return the icon
     *
     * @throws IllegalArgumentException if the {@code resource} is empty
     */
    public static ImageIcon getIcon(@NonNull String resource) {
        Assert.nonEmpty(resource, "path");
        return new ImageIcon(GUIUtils.class.getResource(resource));
    }

    /**
     * Shows a remove confirmation dialog if the user wants a confirmation to appear (yes by default). The showing can
     * be suppressed by checking the "Do not show again" box in the dialog. The appearance status is preserved in
     * Application Settings in section GUI and the appearance can be restored here.
     * <p>
     * TODO: It might be better to split this one general ask remove option into separate, more specific options.
     *
     * @param message the message to ask
     *
     * @return {@code true} if remove, {@code false} otherwise
     */
    public static boolean tryShowAskRemoveDialog(@NonNull String message) {
        boolean remove = true;

        if (GUIOptionsPanelController.getAskRemove()) {
            ConfirmDialog dialog = new ConfirmDialog(message);
            dialog.setVisible(true);

            remove = dialog.getReturnStatus() == ConfirmDialog.RET_OK;

            if (remove) {
                // save to preferences
                GUIOptionsPanelController.setAskRemove(!dialog.dontShowAgain());
            }
        }

        return remove;
    }

}
