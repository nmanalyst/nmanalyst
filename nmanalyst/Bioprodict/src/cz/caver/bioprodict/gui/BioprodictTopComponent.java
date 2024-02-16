package cz.caver.bioprodict.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.Article3dm;
import cz.caver.bioprodict.BioprodictVisualizationHelper;
import cz.caver.bioprodict.Position3dm;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Top component which displays something.
 */
//@ConvertAsProperties(dtd = "-//cz.caver.bioprodict.gui//BioprodictStatistics//EN", autostore = false)
//@TopComponent.Description(preferredID = "BioprodictTopComponent", iconBase = "resources/tunnel_statistics.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 200)
//@ActionID(category = "Window", id = "cz.caver.bioprodict.gui.BioprodictTopComponent")
//@ActionReference(path = "Menu/Tools", position = 11)
//@TopComponent.OpenActionRegistration(
//        displayName = "#CTL_ComputationStatisticsAction",
//        preferredID = "BioprodictTopComponent")
@Messages({
    "CTL_ComputationStatisticsAction=Bioprodict 3DM",
    "CTL_ComputationStatisticsTopComponent=Bioprodict 3DM",
    "HINT_ComputationStatisticsTopComponent=Bioprodict 3DM Window"
})
public final class BioprodictTopComponent extends TopComponent implements StructureListener {

    private StructureController structureController = null;
    private boolean preventCallback = false;

    public BioprodictTopComponent() {
        initComponents();
        setName(Bundle.CTL_ComputationStatisticsTopComponent());
        setToolTipText(Bundle.HINT_ComputationStatisticsTopComponent());

        structureController = Lookup.getDefault().lookup(StructureController.class);
        structureController.addStructureListener(this);

        this.tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                tabPageActivatedHandler(tabbedPane.getSelectedComponent());
            }
        });
    }

    /**
     *
     * @param structure
     * @param propName
     * @param positions
     * @param residues
     */
    public void addTabPage(Structure structure, String propName, List<Position3dm> positions, List<Residue> residues) {
        BioprodictPanel panel = this.getPanel(structure, propName);

        panel.setData(structure, propName, positions, residues);
        this.tabbedPane.setSelectedComponent(panel);
    }

    /**
     *
     * @param structure
     * @param propName
     * @param articles
     */
    public void addTabPage(Structure structure, String propName, List<Article3dm> articles) {
        BioprodictPanel panel = this.getPanel(structure, propName);

        panel.setData(structure, propName, articles);
        this.tabbedPane.setSelectedComponent(panel);
    }

    private BioprodictPanel getPanel(Structure structure, String propName) {
        BioprodictPanel panel = this.findTabPage(structure, propName);

        if (panel == null) {
            this.preventCallback = true;
            panel = new BioprodictPanel();
            panel.setName(structure.getPDBId() + ":" + propName);
            this.tabbedPane.add(panel);
            this.addCloseButtonToTabPage(panel);

            panel.getTitleLabel().setText(structure.getPDBId() + ": " + propName);
            this.preventCallback = false;
        }

        return panel;
    }

    /**
     *
     * @param structure
     * @param propName
     * @return
     */
    private BioprodictPanel findTabPage(Structure structure, String propName) {
        for (Component component : this.tabbedPane.getComponents()) {
            if (component instanceof BioprodictPanel) {
                BioprodictPanel biop = (BioprodictPanel) component;

                if (structure.equals(biop.getStructure()) && propName.equals(biop.getPropName())) {
                    return biop;
                }
            }
        }

        return null;
    }

    /**
     *
     * @param panel
     */
    private void addCloseButtonToTabPage(BioprodictPanel panel) {
        int index = this.tabbedPane.indexOfTab(panel.getName());
        JPanel pnlTab = new JPanel(new GridBagLayout());
        pnlTab.setOpaque(false);
        JLabel lblTitle = new JLabel(panel.getName());
        panel.setTitleLabel(lblTitle);
        JLabel btnClose = new JLabel();
        btnClose.setText("");
        btnClose.setAlignmentX(RIGHT_ALIGNMENT);
        btnClose.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png")));
        btnClose.setName(panel.getName() + "CLOSE");
        //btnClose.setPreferredSize(new Dimension(20, 16));
        btnClose.setBorder(new EmptyBorder(0, 10, 0, 0));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;

        pnlTab.add(lblTitle, gbc);

        gbc.gridx++;
        gbc.weightx = 0;
        pnlTab.add(btnClose, gbc);

        this.tabbedPane.setTabComponentAt(index, pnlTab);

        btnClose.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                {
                    JLabel btn = (JLabel) e.getSource();
                    String tabName = btn.getName().replace("CLOSE", "");
                    tabbedPane.remove(tabbedPane.indexOfTab(tabName));

                    if (tabbedPane.getComponentCount() == 1) {
                        BioprodictVisualizationHelper.clearScene();
                    }
                }
            }
        });
    }

    /**
     *
     * @param component
     */
    private void tabPageActivatedHandler(Component component) {
        if (this.preventCallback) {
            return;
        }

        if (this.tabbedPane.getComponentCount() == 0) {
            BioprodictVisualizationHelper.clearScene();
        }

        if (component instanceof BioprodictPanel) {
            BioprodictPanel panel = (BioprodictPanel) component;

            if (structureController.isActive(panel.getStructure())) {
                BioprodictVisualizationHelper.colorResidues(panel.getStructure(), panel.getPositions());
            }
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        tabbedPane = new javax.swing.JTabbedPane();

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(tabbedPane, javax.swing.GroupLayout.DEFAULT_SIZE, 326, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(tabbedPane, javax.swing.GroupLayout.DEFAULT_SIZE, 416, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTabbedPane tabbedPane;
    // End of variables declaration//GEN-END:variables

    @Override
    public void componentOpened() {
        // TODO add custom code on component opening
    }

    @Override
    public void componentClosed() {
        // TODO add custom code on component closing
    }

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
        // TODO store your settings
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
        // TODO read your settings according to their version
    }

    @Override
    public void structureAdded(StructureEvent e) {
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        if (e.getStructure() == null) {
            return;
        }

        Set<Component> compsToRemove = new HashSet<>();

        for (Component c : tabbedPane.getComponents()) {
            if (!(c instanceof BioprodictPanel)) {
                continue;
            }

            BioprodictPanel p = (BioprodictPanel) c;

            if (e.getStructure().equals(p.getStructure())) {
                compsToRemove.add(c);
            }
        }

        for (Component c : compsToRemove) {
            tabbedPane.remove(c);
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
    }
}
