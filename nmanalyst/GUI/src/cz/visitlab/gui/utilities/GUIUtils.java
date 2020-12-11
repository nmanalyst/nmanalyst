package cz.visitlab.gui.utilities;

import cz.caver.gui.settings.GUIOptionsPanelController;
import com.caversoft.core.gui.dialog.ConfirmDialog;
import lombok.NonNull;

/**
 * The utility class that contains methods relevant to GUI.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class GUIUtils {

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
