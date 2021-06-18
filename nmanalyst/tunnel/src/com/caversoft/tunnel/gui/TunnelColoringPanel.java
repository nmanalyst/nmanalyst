package com.caversoft.tunnel.gui;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.gui.DefaultColoringPanel;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import java.util.Optional;
import java.util.Set;
import org.openide.util.Lookup;

/**
 * Tunnel coloring panel.
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public final class TunnelColoringPanel extends DefaultColoringPanel implements TunnelListener, WorkspaceStateListener {

    private TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);

    public TunnelColoringPanel(ColorController controller) {
        super("Tunnels", controller, 3, ColoringGlobalType.TUNNEL);
        init();
    }

    private void init() {
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        for (Tunnel tunnel : e.getTunnelResult().getTunnels()) {
            colorablesModel.addElement(tunnel);
        }
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        for (Tunnel tunnel : e.getTunnelResult().getTunnels()) {
            colorablesModel.removeElement(tunnel);
        }
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        colorablesModel.removeElement(e.getTunnel());
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        if (tunnelController.getActiveDataItemsCount() == 1) {
            colorablesModel.setSelectedItem(tunnelController.getFirstActiveDataItem());
        }
        refresh();
    }

    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void coloringChanged(ColoringGlobalType type) {
        Tunnel t = (Tunnel) colorController.getActiveColorable();
        if (t == null) {
            // t == null after workspace load
            // TODO split events or prevent firing when workspace loading
            return;
        }
        
        ColoringStrategy cs = getCurrentColoringStrategy();
        Set<ColoringGroup> groups = getSelectedColoringGroups();
        
        Optional<ColorProfile> changedStrategy = colorController.getColorProfiles(t).stream()
                .filter(cp -> groups.contains(cp.getColoringGroup())) // only check profiles of selected groups
                .filter(cp -> cp.getColoringStrategy() != cs)
                .findAny();
        
        if (changedStrategy.isPresent()) {
            loadGUIFromProfile(changedStrategy.get());
        }
        
        super.coloringChanged(type);
    }

    @Override
    protected String getColorableName() {
        if (tunnelController.getActiveDataItemsCount() == 1) {
            return tunnelController.getFirstActiveDataItem().getName();
        }
        return null;
    }

    @Override
    protected void applyCurrentSettingsToAll(boolean activeOnly) {
        if (activeOnly) {
            for (Tunnel selection : tunnelController.getActiveDataItems()) {
                colorController.applyCurrentSettingsToColorable(selection);
            }
        } else {
            for (TunnelResult results : tunnelController.getTunnelResults()) {
                for (Tunnel tunnel : results.getTunnels()) {
                    colorController.applyCurrentSettingsToColorable(tunnel);
                }
            }
        }
    }

    @Override
    public void onWorkspaceLoadFinished() {
        if (colorController.hasActiveColorProfiles()) {
            loadGUIFromProfile(colorController.getActiveColorProfiles().iterator().next());
            colorController.fireColoringChanged();
        }
    }

    @Override
    public void onWorkspaceSaveStarted() {
        // no reaction
    }

    @Override
    public void onWorkspaceSaveFinished() {
        // no reaction
    }

    @Override
    public void onWorkspaceLoadStarted() {
        // no reaction
    }
    
}
