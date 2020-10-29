package cz.caver.gui.tunnel.intramolecular;

import com.caversoft.color.Color;
import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import cz.caver.controller.settings.SettingsController;
import cz.caver.gui.tunnel.BindingSitePanel;
import cz.caver.gui.tunnel.NewBindingSiteItemDialog;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JSpinner;
import javax.swing.JSpinner.NumberEditor;
import javax.swing.text.NumberFormatter;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SiteDefinitionDialog extends AbstractDialog {

    private SettingsController settingsController;
    private StructureController structureController;
    private SiteController siteController;
    /**
     * Programatic change of absolute position spinners.
     */
    private boolean programmaticPositionChange = false;
    /**
     * Combo box model for binding sites found in CSA DB for current structure.
     */
    private DefaultComboBoxModel<Site> bindingSiteComboBoxModel;
    /**
     *
     */
    private Site selectedSite = null;

    /**
     * Creates new form SiteDefinitionDialog
     */
    public SiteDefinitionDialog(java.awt.Frame parent, boolean modal) {
        super();
        initComponents();

        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        siteController = Lookup.getDefault().lookup(SiteController.class);

        bindingSiteComboBoxModel = new DefaultComboBoxModel<>();
        this.updateKnownBindingSites();

        siteComboBox.setModel(bindingSiteComboBoxModel);
        siteComboBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                siteComboBoxActionPerformed(e);
            }
        });

        setupSpinners();

        if (this.siteComboBox.getItemCount() > 0) {
            this.siteComboBox.setSelectedIndex(0);
        }
    }

    /**
     *
     */
    private void updateKnownBindingSites() {
        bindingSiteComboBoxModel.removeAllElements();
        if (getSelectedStructure() != null) {
            List<Site> bindingSites = siteController.getSites(getSelectedStructure());

            for (Site s : bindingSites) {
                bindingSiteComboBoxModel.addElement(s);
            }
        }
    }

    /**
     * Enables/disables GUI for custom binding site settings.
     *
     * @param enabled
     */
    private void setBindingSiteSettingsGUIEnabled(boolean enabled) {
        itemsRadioButton.setEnabled(enabled);
        setBindingSiteItemsGUIEnabled(itemsRadioButton.isSelected() && enabled);
        absoluteRadioButton.setEnabled(enabled);

        setBindingSiteAbsolutePositionGUIEnabled(absoluteRadioButton.isSelected() && enabled);
    }

    /**
     * Enables/disables GUI for custom binding site items definition.
     *
     * @param enabled
     */
    private void setBindingSiteItemsGUIEnabled(boolean enabled) {
        itemsRadioButton.setSelected(enabled);
        bindingSiteItemsScrollPane.setEnabled(enabled);
        //bindingSiteItemsPanel.setEnabled(enabled);
        if (enabled) {
            bindingSiteItemsPanel.setBackground(Color.white);
        } else {
            bindingSiteItemsPanel.setBackground(Color.LIGHT_GRAY);
        }
        for (int i = 0; i < bindingSiteItemsPanel.getComponentCount(); i++) {
            bindingSiteItemsPanel.getComponent(i).setEnabled(enabled);
        }
        if (bindingSiteComboBoxModel.getSize() == 0) {
            restoreItemsButton.setEnabled(false);
        } else {
            restoreItemsButton.setEnabled(enabled);
        }
        addItemButton.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for binding sites.
     *
     * @param enabled
     */
    private void setStartingPointGUIEnabled(boolean enabled) {
        //startingPointPanel.setEnabled(enabled);
        bindingSiteLabel.setEnabled(enabled);
        siteComboBox.setEnabled(enabled);
        setBindingSiteSettingsGUIEnabled(enabled);
    }

    /**
     * Enables/disables binding site's absolute position settings.
     *
     * @param enabled
     */
    private void setBindingSiteAbsolutePositionGUIEnabled(boolean enabled) {
        absoluteRadioButton.setSelected(enabled);
        xCoordLabel.setEnabled(enabled);
        yCoordLabel.setEnabled(enabled);
        zCoordLabel.setEnabled(enabled);
        xCoordSpinner.setEnabled(enabled);
        yCoordSpinner.setEnabled(enabled);
        zCoordSpinner.setEnabled(enabled);
    }

    private Site addNewSite() {
        Structure structure = getSelectedStructure();
        Site site = new Site(/*siteController.generateSiteId(structure), */structure, SiteSource.CUSTOM);
        siteController.addSite(structure, site);

        this.updateKnownBindingSites();

        return site;
    }

    public void enableImmediateValidation(JSpinner spinner) {
        NumberEditor editor = (NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    private void setupSpinners() {
        JSpinner.NumberEditor xEditor = new JSpinner.NumberEditor(xCoordSpinner, "0.000");
        DecimalFormat xFormat = xEditor.getFormat();
        xFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        xCoordSpinner.setEditor(xEditor);
        ((JSpinner.DefaultEditor) xCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(xCoordSpinner);

        JSpinner.NumberEditor yEditor = new JSpinner.NumberEditor(yCoordSpinner, "0.000");
        DecimalFormat yFormat = yEditor.getFormat();
        yFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        yCoordSpinner.setEditor(yEditor);
        ((JSpinner.DefaultEditor) yCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(yCoordSpinner);

        JSpinner.NumberEditor zEditor = new JSpinner.NumberEditor(zCoordSpinner, "0.000");
        DecimalFormat zFormat = zEditor.getFormat();
        zFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        zCoordSpinner.setEditor(zEditor);
        ((JSpinner.DefaultEditor) zCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(zCoordSpinner);

//        addFocusListener(xCoordSpinner);
//        addFocusListener(yCoordSpinner);
//        addFocusListener(zCoordSpinner);
    }

    public void setSelectedBindingSite(Site bs) {
        this.selectedSite = bs;

        if (bs != null) {
            if (!bs.isEmpty()) {
                this.absoluteRadioButton.setSelected(false);
                this.itemsRadioButton.setSelected(true);
            } else {
                this.setAbsolutePosition(bs.getPosition());
                this.absoluteRadioButton.setSelected(true);
                this.itemsRadioButton.setSelected(false);
            }

            //bindingSiteComboBoxModel.setSelectedItem(bs.toString());
            refreshBindingSiteItemsPanel();

            //if (!bs.isEmpty()) {
            this.siteComboBox.setSelectedItem(bs);
            //}
        }
    }

    private void refreshBindingSiteItemsPanel() {
        // all previous residue items are removed
        bindingSiteItemsPanel.removeAll();
        if (this.selectedSite != null) {
            // residue items for currently selected binding site are added
            for (Residue residue : this.selectedSite.getResidues()) {
                bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, residue));
            }
            for (Atom atom : this.selectedSite.getAtoms()) {
                bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, atom));
            }
            bindingSiteItemsPanel.revalidate();
            bindingSiteItemsPanel.repaint();
        }
    }

    /**
     *
     */
    public Site getSelectedBindingSite() {
        return this.selectedSite;
    }

    /**
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param item
     */
    private void addBindingSiteItem(Object item) {
        this.addBindingSiteItem(item, false);
    }

    /**
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param item
     * @param silent if true no gizmo update is performed.
     */
    private void addBindingSiteItem(Object item, boolean silent) {
        if (item instanceof Atom) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Atom) item));
            //tunnelController.getActiveBindingSite().addAtom((Atom) item);
            siteController.getCurrentSite().addAtom((Atom) item);
        }
        if (item instanceof Residue) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Residue) item));
            //tunnelController.getActiveBindingSite().addResidue((Residue) item);
            siteController.getCurrentSite().addResidue((Residue) item);
        }
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
        if (!silent) {
            siteController.getCurrentSite().calculatePosition();
            //tunnelController.recalculateBindingSitePosition();
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
            //setAbsolutePosition(tunnelController.getActiveBindingSite().getPosition());
        }
    }

    public void removeBindingSiteItem(Object item) {
        if (item instanceof Atom) {
            siteController.getCurrentSite().removeAtom((Atom) item);
            //tunnelController.getActiveBindingSite().removeAtom((Atom) item);
        }
        if (item instanceof Residue) {
            siteController.getCurrentSite().removeResidue((Residue) item);
            //tunnelController.getActiveBindingSite().removeResidue((Residue) item);
        }
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
        siteController.getCurrentSite().calculatePosition();
        //tunnelController.recalculateBindingSitePosition();
        //setAbsolutePosition(tunnelController.getActiveBindingSite().getPosition());
        setAbsolutePosition(siteController.getCurrentSite().getPosition());
    }

    /**
     * Returns items (atoms and residues) for all present items defining current
     * binding site.
     *
     * @return list of atoms or residues
     */
    private List<StructureElement> getBindingSiteItems() {
        List<StructureElement> items = new ArrayList<>();
        if (bindingSiteItemsPanel.getComponentCount() > 0) {
            for (int i = 0; i < bindingSiteItemsPanel.getComponentCount(); i++) {
                BindingSitePanel bsp = (BindingSitePanel) bindingSiteItemsPanel.getComponent(i);
                items.add(bsp.getElement());
            }
        }
        return items;
    }

    /**
     * Returns currently set binding site's absolute position.
     *
     * @return absolute position coordinates
     */
    private Vector3f getAbsolutePosition() {
        return new Vector3f((Float) xCoordSpinner.getValue(), (Float) yCoordSpinner.getValue(), (Float) zCoordSpinner.getValue());
    }

    /**
     * Sets the starting point's absolute position.
     *
     * @param position given position.
     */
    private void setAbsolutePosition(Vector3f position) {
        programmaticPositionChange = true;
        xCoordSpinner.setValue(position.x);
        yCoordSpinner.setValue(position.y);
        zCoordSpinner.setValue(position.z);
        programmaticPositionChange = false;
    }

    /**
     *
     */
    private void updateSelectedBindingSite() {
        if (this.absoluteRadioButton.isSelected()) {
            if (this.selectedSite == null) {
                this.selectedSite = new Site(/*siteController.generateSiteId(getSelectedStructure()),*/
                        getSelectedStructure(),
                        SiteSource.CUSTOM);
            }

            this.selectedSite.removeItems();
            this.selectedSite.setPosition(this.getAbsolutePosition());
        } else {
            this.selectedSite = (Site) this.siteComboBox.getSelectedItem();
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        startingPointPanel = new javax.swing.JPanel();
        bindingSiteLabel = new javax.swing.JLabel();
        siteComboBox = new javax.swing.JComboBox<Site>();
        itemsRadioButton = new javax.swing.JRadioButton();
        bindingSiteItemsScrollPane = new javax.swing.JScrollPane();
        bindingSiteItemsPanel = new javax.swing.JPanel();
        restoreItemsButton = new javax.swing.JButton();
        addItemButton = new javax.swing.JButton();
        absoluteRadioButton = new javax.swing.JRadioButton();
        xCoordLabel = new javax.swing.JLabel();
        xCoordSpinner = new javax.swing.JSpinner();
        yCoordLabel = new javax.swing.JLabel();
        yCoordSpinner = new javax.swing.JSpinner();
        zCoordLabel = new javax.swing.JLabel();
        zCoordSpinner = new javax.swing.JSpinner();
        newSiteButton = new javax.swing.JButton();
        okButton = new javax.swing.JButton();
        cancelButton = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });

        startingPointPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.startingPointPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(bindingSiteLabel, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.bindingSiteLabel.text")); // NOI18N

        siteComboBox.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        siteComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                siteComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(itemsRadioButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.itemsRadioButton.text")); // NOI18N
        itemsRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itemsRadioButtonActionPerformed(evt);
            }
        });

        bindingSiteItemsScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        bindingSiteItemsPanel.setBackground(new java.awt.Color(255, 255, 255));
        bindingSiteItemsPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        bindingSiteItemsPanel.addContainerListener(new java.awt.event.ContainerAdapter() {
            public void componentAdded(java.awt.event.ContainerEvent evt) {
                bindingSiteItemsPanelComponentAdded(evt);
            }
            public void componentRemoved(java.awt.event.ContainerEvent evt) {
                bindingSiteItemsPanelComponentRemoved(evt);
            }
        });
        bindingSiteItemsPanel.setLayout(new javax.swing.BoxLayout(bindingSiteItemsPanel, javax.swing.BoxLayout.Y_AXIS));
        bindingSiteItemsScrollPane.setViewportView(bindingSiteItemsPanel);

        org.openide.awt.Mnemonics.setLocalizedText(restoreItemsButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.restoreItemsButton.text")); // NOI18N
        restoreItemsButton.setFocusable(false);
        restoreItemsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        restoreItemsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreItemsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(addItemButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.addItemButton.text")); // NOI18N
        addItemButton.setFocusable(false);
        addItemButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        addItemButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addItemButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(absoluteRadioButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.absoluteRadioButton.text")); // NOI18N
        absoluteRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                absoluteRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(xCoordLabel, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.xCoordLabel.text")); // NOI18N

        xCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(Float.valueOf(0.0f), null, null, Float.valueOf(0.1f)));
        xCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setPreferredSize(new java.awt.Dimension(45, 20));
        xCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                xCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(yCoordLabel, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.yCoordLabel.text")); // NOI18N

        yCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(Float.valueOf(0.0f), null, null, Float.valueOf(0.1f)));
        yCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                yCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(zCoordLabel, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.zCoordLabel.text")); // NOI18N

        zCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(Float.valueOf(0.0f), null, null, Float.valueOf(0.1f)));
        zCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                zCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(newSiteButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.newSiteButton.text")); // NOI18N
        newSiteButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                newSiteButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout startingPointPanelLayout = new javax.swing.GroupLayout(startingPointPanel);
        startingPointPanel.setLayout(startingPointPanelLayout);
        startingPointPanelLayout.setHorizontalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(itemsRadioButton)
                    .addComponent(absoluteRadioButton)
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGap(21, 21, 21)
                        .addComponent(xCoordLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(xCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(yCoordLabel)
                        .addGap(2, 2, 2)
                        .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(zCoordLabel)
                        .addGap(2, 2, 2)
                        .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(0, 127, Short.MAX_VALUE))
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGap(21, 21, 21)
                        .addComponent(bindingSiteItemsScrollPane))
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGap(28, 28, 28)
                        .addComponent(restoreItemsButton)
                        .addGap(2, 2, 2)
                        .addComponent(addItemButton)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addComponent(bindingSiteLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(siteComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(newSiteButton)))
                .addContainerGap())
        );
        startingPointPanelLayout.setVerticalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, startingPointPanelLayout.createSequentialGroup()
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(bindingSiteLabel)
                    .addComponent(siteComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(newSiteButton))
                .addComponent(itemsRadioButton)
                .addGap(0, 0, 0)
                .addComponent(bindingSiteItemsScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 170, Short.MAX_VALUE)
                .addGap(3, 3, 3)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(restoreItemsButton)
                    .addComponent(addItemButton))
                .addComponent(absoluteRadioButton)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(xCoordLabel)
                    .addComponent(yCoordLabel)
                    .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(zCoordLabel)
                    .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(xCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(okButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.okButton.text")); // NOI18N
        okButton.setActionCommand(org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.okButton.actionCommand")); // NOI18N
        okButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                okButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(cancelButton, org.openide.util.NbBundle.getMessage(SiteDefinitionDialog.class, "SiteDefinitionDialog.cancelButton.text")); // NOI18N
        cancelButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap(350, Short.MAX_VALUE)
                .addComponent(okButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cancelButton)
                .addContainerGap())
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(startingPointPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addContainerGap()))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap(335, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cancelButton)
                    .addComponent(okButton))
                .addGap(5, 5, 5))
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(startingPointPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGap(34, 34, 34)))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents
    private void siteComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_siteComboBoxActionPerformed
        // if a binding site is selected
        if (siteComboBox.getSelectedIndex() > -1) {
            selectedSite = siteController.getSites(getSelectedStructure()).get(siteComboBox.getSelectedIndex());
            if (getSelectedBindingSite().isEmpty()) {
                absoluteRadioButtonActionPerformed(evt);
                setAbsolutePosition(selectedSite.getPosition());
                //System.out.println(getSelectedBindingSite() + ": " + getSelectedBindingSite().getPosition());
            } else {
                itemsRadioButtonActionPerformed(evt);
            }
            refreshBindingSiteItemsPanel();
            // position of selected binding site is updated
            //
        }
    }//GEN-LAST:event_siteComboBoxActionPerformed

    private void itemsRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itemsRadioButtonActionPerformed
        //itemsRadioButton.setSelected(true);
        //absoluteRadioButton.setSelected(false);
        setBindingSiteAbsolutePositionGUIEnabled(false);
        setBindingSiteItemsGUIEnabled(true);
        if (siteController.getCurrentSite() != null) {
            siteController.getCurrentSite().addItems(getBindingSiteItems());
            // position of selected binding site is updated
            siteController.getCurrentSite().calculatePosition();
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
        }
    }//GEN-LAST:event_itemsRadioButtonActionPerformed

    private void bindingSiteItemsPanelComponentAdded(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentAdded
        // nothing
    }//GEN-LAST:event_bindingSiteItemsPanelComponentAdded

    private void bindingSiteItemsPanelComponentRemoved(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentRemoved
        // nothing
    }//GEN-LAST:event_bindingSiteItemsPanelComponentRemoved

    private void restoreItemsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreItemsButtonActionPerformed
        // all previous residue items are removed
        bindingSiteItemsPanel.removeAll();
        // copy of selected binding site is set as current
        siteController.setCurrentSite(getSelectedBindingSite());
        // residue items for currently selected binding site are added
        for (Residue residue : getSelectedBindingSite().getResidues()) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, residue));
        }
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
        // position of selected binding site is updated
        setAbsolutePosition(siteController.getCurrentSite().getPosition());
    }//GEN-LAST:event_restoreItemsButtonActionPerformed

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController.getActiveStructures().isEmpty()) {
            return null;
        }
        return structureController.getFirstActiveStructure();
    }

    private void addItemButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addItemButtonActionPerformed
        NewBindingSiteItemDialog dialog = new NewBindingSiteItemDialog(WindowManager.getDefault().getMainWindow(), true, getSelectedStructure());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            for (Object object : dialog.getItems()) {
                addBindingSiteItem(object);
            }
        }
    }//GEN-LAST:event_addItemButtonActionPerformed

    private void absoluteRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_absoluteRadioButtonActionPerformed
        //absoluteRadioButton.setSelected(true);
        //itemsRadioButton.setSelected(false);
        setBindingSiteItemsGUIEnabled(false);
        setBindingSiteAbsolutePositionGUIEnabled(true);

        Site currSite = this.selectedSite; // siteController.getCurrentSite();
        if (currSite != null && currSite.getSource() != SiteSource.CUSTOM) {
            Site site = this.addNewSite();
            siteController.addSite(getSelectedStructure(), site);
            site.setPosition(getAbsolutePosition());
        }
    }//GEN-LAST:event_absoluteRadioButtonActionPerformed

    private void xCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_xCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            siteController.setCurrentSiteAbsolutePosition(getAbsolutePosition());
        }
    }//GEN-LAST:event_xCoordSpinnerStateChanged

    private void yCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_yCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            siteController.setCurrentSiteAbsolutePosition(getAbsolutePosition());
        }
    }//GEN-LAST:event_yCoordSpinnerStateChanged

    private void zCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_zCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            siteController.setCurrentSiteAbsolutePosition(getAbsolutePosition());
        }
    }//GEN-LAST:event_zCoordSpinnerStateChanged

    private void okButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_okButtonActionPerformed
        this.updateSelectedBindingSite();
        doClose(RET_OK);
    }//GEN-LAST:event_okButtonActionPerformed

    private void cancelButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cancelButtonActionPerformed
        this.selectedSite = null;
        doClose(RET_CANCEL);
    }//GEN-LAST:event_cancelButtonActionPerformed

    private void formWindowClosing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        doClose(RET_CANCEL);
    }//GEN-LAST:event_formWindowClosing

    private void newSiteButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_newSiteButtonActionPerformed
        this.addNewSite();
    }//GEN-LAST:event_newSiteButtonActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JRadioButton absoluteRadioButton;
    private javax.swing.JButton addItemButton;
    private javax.swing.JPanel bindingSiteItemsPanel;
    private javax.swing.JScrollPane bindingSiteItemsScrollPane;
    private javax.swing.JLabel bindingSiteLabel;
    private javax.swing.JButton cancelButton;
    private javax.swing.JRadioButton itemsRadioButton;
    private javax.swing.JButton newSiteButton;
    private javax.swing.JButton okButton;
    private javax.swing.JButton restoreItemsButton;
    private javax.swing.JComboBox<Site> siteComboBox;
    private javax.swing.JPanel startingPointPanel;
    private javax.swing.JLabel xCoordLabel;
    private javax.swing.JSpinner xCoordSpinner;
    private javax.swing.JLabel yCoordLabel;
    private javax.swing.JSpinner yCoordSpinner;
    private javax.swing.JLabel zCoordLabel;
    private javax.swing.JSpinner zCoordSpinner;
    // End of variables declaration//GEN-END:variables
}
