package cz.caver.nma;

import java.awt.Frame;
import java.awt.Image;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.Set;
import javax.swing.Action;
import org.openide.nodes.Node;
import org.openide.windows.Mode;
import org.openide.windows.TopComponent;
import org.openide.windows.TopComponentGroup;
import org.openide.windows.WindowManager;
import org.openide.windows.Workspace;

/** A window manager that knows one TopComponent, registered by id; everything else is inert. Test seam:
 *  NMAController.synchronizeListSelectionForNMA asks WindowManager.getDefault().findTopComponent("NMATopComponent"). */
public class StubWindowManager extends WindowManager {

    public static volatile TopComponent NMA_TOP_COMPONENT;
    /** Whether the registered TopComponent counts as opened (isOpened), as a window the user opened does. */
    public static volatile boolean NMA_TOP_COMPONENT_OPENED;

    @Override public Mode findMode(String name) { return null; }
    @Override public Mode findMode(TopComponent tc) { return null; }
    @Override public Set<? extends Mode> getModes() { return Collections.emptySet(); }
    @Override public Frame getMainWindow() { return null; }
    @Override public void updateUI() { }
    @Override protected WindowManager.Component createTopComponentManager(TopComponent c) { return null; }
    @Override public Workspace createWorkspace(String name, String displayName) { return null; }
    @Override public Workspace findWorkspace(String name) { return null; }
    @Override public Workspace[] getWorkspaces() { return new Workspace[0]; }
    @Override public void setWorkspaces(Workspace[] workspaces) { }
    @Override public Workspace getCurrentWorkspace() { return null; }
    @Override public TopComponentGroup findTopComponentGroup(String name) { return null; }
    @Override public void addPropertyChangeListener(PropertyChangeListener l) { }
    @Override public void removePropertyChangeListener(PropertyChangeListener l) { }
    @Override protected void topComponentOpen(TopComponent tc) { }
    @Override protected void topComponentClose(TopComponent tc) { }
    @Override protected void topComponentRequestActive(TopComponent tc) { }
    @Override protected void topComponentRequestVisible(TopComponent tc) { }
    @Override protected void topComponentDisplayNameChanged(TopComponent tc, String displayName) { }
    @Override protected void topComponentHtmlDisplayNameChanged(TopComponent tc, String htmlDisplayName) { }
    @Override protected void topComponentToolTipChanged(TopComponent tc, String toolTip) { }
    @Override protected void topComponentIconChanged(TopComponent tc, Image icon) { }
    @Override protected void topComponentActivatedNodesChanged(TopComponent tc, Node[] activatedNodes) { }
    @Override protected boolean topComponentIsOpened(TopComponent tc) { return NMA_TOP_COMPONENT_OPENED && tc != null && tc == NMA_TOP_COMPONENT; }
    @Override protected Action[] topComponentDefaultActions(TopComponent tc) { return new Action[0]; }
    @Override protected String topComponentID(TopComponent tc, String preferredID) { return preferredID; }

    @Override
    public TopComponent findTopComponent(String tcID) {
        return "NMATopComponent".equals(tcID) ? NMA_TOP_COMPONENT : null;
    }
}
