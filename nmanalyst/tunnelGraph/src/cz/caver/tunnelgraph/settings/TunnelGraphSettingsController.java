package cz.caver.tunnelgraph.settings;

import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.save.SaveAsDialog;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import org.openide.util.NbPreferences;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 * @date $Id$
 */
@ServiceProvider(service = TunnelGraphSettingsController.class)
public class TunnelGraphSettingsController {

    private List<TunnelGraphSettingsListener> listeners = new ArrayList<>();
    private final Preferences nbPref = NbPreferences.forModule(SaveAsDialog.class);
    private Param selectAction2D = null;
    private Param selectAction3D = null;
    public final static String SELECT_ACTION_COMMAND2D = "selectAction2D";
    public final static String SELECT_ACTION_COMMAND3D = "selectAction3D";
    public final static int INTERPOLATION_PRECISION_MIN = 1;
    public final static int INTERPOLATION_PRECISION_MAX = 15;
    public final static String INTERPOLATION_COMMAND = "interpolation";
    private int interpolation = 1;

    public TunnelGraphSettingsController() {
        String selectActionString2D = nbPref.get("TunnelSettingsManager.selectAction2D", "");
        if (selectActionString2D.equals(Param.SNAPSHOT.toString())) {
            selectAction2D = Param.SNAPSHOT;
        }

        String selectActionString3D = nbPref.get("TunnelSettingsManager.selectAction3D", "");
        if (selectActionString3D.equals(Param.SNAPSHOT.toString())) {
            selectAction3D = Param.SNAPSHOT;
        }

        //Init curve interpolation always to 1, i.e. no interpolation
        interpolation = 1;//nbPref.getInt("TunnelSettingsManager.selectAction", interpolation);
    }

    public void setSelectAction2D(Param selectAction) {
        if ((selectAction == null && this.selectAction2D != null)
                || (selectAction != null && this.selectAction2D == null)
                || (selectAction != null && this.selectAction2D == null
                && !this.selectAction2D.equals(selectAction))) {
            String prefText = selectAction == null ? "" : selectAction.toString();
            nbPref.put("TunnelSettingsManager.selectAction2D", prefText);
            this.selectAction2D = selectAction;
            fireSetingsChangedEvent(TunnelGraphSettingsController.SELECT_ACTION_COMMAND2D);
        }
    }

    public Param getSelectAction2D() {
        return selectAction2D;
    }

    public void setSelectAction3D(Param selectAction) {
        if ((selectAction == null && this.selectAction3D != null)
                || (selectAction != null && this.selectAction3D == null)
                || (selectAction != null && this.selectAction3D == null && !this.selectAction3D.equals(selectAction))) {
            String textToPref = selectAction == null ? "" : selectAction.toString();
            nbPref.put("TunnelSettingsManager.selectAction3D", textToPref);
            this.selectAction3D = selectAction;
            fireSetingsChangedEvent(TunnelGraphSettingsController.SELECT_ACTION_COMMAND3D);
        }
    }

    public Param getSelectAction3D() {
        return selectAction3D;
    }

    public int getInterpolation() {
        return interpolation;
    }

    public void setInterpolation(int interpolation) {
        if (interpolation < INTERPOLATION_PRECISION_MIN || interpolation > INTERPOLATION_PRECISION_MAX) {
            throw new IllegalArgumentException("Given interpolation precision is out of range.");
        }
        if (this.interpolation != interpolation) {
            nbPref.putInt("TunnelSettingsManager.selectAction", interpolation);
            this.interpolation = interpolation;
            fireSetingsChangedEvent(TunnelGraphSettingsController.INTERPOLATION_COMMAND);
        }
    }

    public void addSettingsListener(TunnelGraphSettingsListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeSettingsListener(TunnelGraphSettingsListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void fireSetingsChangedEvent(String command) {
        for (TunnelGraphSettingsListener listener : listeners) {
            listener.tunnelGraphSettingsChanched(command);
        }
    }
}
