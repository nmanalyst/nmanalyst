package cz.caver.gui.settings;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.directory.DirectoryController;
import com.caversoft.core.utilities.directory.DirectoryWatcherEvent;
import com.caversoft.core.utilities.directory.DirectoryWatcherListener;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * This component enables to edit advanced CAVER 3 tunnel calculation settings.
 * <p>
 * TODO rename and move since it is CAVER 3 specific
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.settings//Caver3//EN", autostore = false)
//@TopComponent.Description(preferredID = "Caver3TopComponent", iconBase = "resources/caver3settings.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 120)
//@ActionID(category = "Window", id = "cz.caver.gui.settings.Caver3TopComponent")
//@ActionReference(path = "Menu/Tunnel", position = 32)
//@TopComponent.OpenActionRegistration(displayName = "#CTL_Caver3Action", preferredID = "Caver3TopComponent")
@Messages({
    "CTL_Caver3Action=Advanced Settings",
    "CTL_Caver3TopComponent=Tunnel Advanced Settings",
    "HINT_Caver3TopComponent=Tunnel computation advanced settings"
})
public final class Caver3TopComponent extends TopComponent implements DirectoryWatcherListener {

    /**
     * Log.
     */
    private Log log = new Log(Caver3TopComponent.class);
    /**
     * Last settings.
     */
    private String lastSettings = "";

    public Caver3TopComponent() {
        initComponents();
        setName(Bundle.CTL_Caver3TopComponent());
        setToolTipText(Bundle.HINT_Caver3TopComponent());

        saveAsSettingsButton.setVisible(false);
        loadSettingsButton.setVisible(false);

        init();
        
        setMinimumSize(new Dimension(470, 0));
        setPreferredSize(new Dimension(530, 0));
    }

    private void init() {
        reloadConfigData();
        saveSettingsButton.setEnabled(false);

        // watching for changes of settings.txt
        DirectoryController dc = Lookup.getDefault().lookup(DirectoryController.class);
        Configuration c = Lookup.getDefault().lookup(Configuration.class);
        
        File caver3Dir = new File(
                (String) c.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);
        
        try {
            dc.addWatch(this, caver3Dir);
        } catch (IOException ex) {
            log.error(ex);
        }
    }

    private void reloadConfigData() {
        // sets the data              
        String data = Caver3.getConfigData();
        
        settingsTextPane.setText(data);
        settingsTextPane.setCaretPosition(0);

        actualizeParamsComboBox(data);
    }

    private void actualizeParamsComboBox(String data) {
        List<SettingsParam> params = new ArrayList<>();

        String[] lines = data.split("\n");

        int caret = 0;
        for (String l : lines) {
            if (l.startsWith("#") || l.matches("")) {
                caret += l.length() + 1; // +1 for caret at EOL
                continue;
            }

            String[] parts = l.split(" ");
            String value = parts.length > 0 ? parts[1] : "";
            
            params.add(new SettingsParam(parts[0], value, caret));

            caret += l.length() + 1; // +1 for caret at EOL
        }

        Collections.sort(params, (p1, p2) -> p1.toString().compareTo(p2.toString()));

        paramsComboBox.setModel(new DefaultComboBoxModel<>(
                params.stream().toArray(SettingsParam[]::new)));

        adjustPopupWidth(paramsComboBox, paramsComboBox.getFontMetrics(paramsComboBox.getFont()));
    }

    public void rollbackSettings() {
        if (!lastSettings.isEmpty()) {
            settingsTextPane.setText(lastSettings);
            saveSettingsButton.setEnabled(true);
        }
    }

    public void storeValidSettings() {
        lastSettings = Caver3.getConfigData();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        saveSettingsButton = new javax.swing.JButton();
        restoreSettingsButton = new javax.swing.JButton();
        scrollPane = new javax.swing.JScrollPane();
        settingsTextPane = new javax.swing.JTextPane();
        saveAsSettingsButton = new javax.swing.JButton();
        loadSettingsButton = new javax.swing.JButton();
        paramsComboBox = new javax.swing.JComboBox<>();

        org.openide.awt.Mnemonics.setLocalizedText(saveSettingsButton, org.openide.util.NbBundle.getMessage(Caver3TopComponent.class, "Caver3TopComponent.saveSettingsButton.text")); // NOI18N
        saveSettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveSettingsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(restoreSettingsButton, org.openide.util.NbBundle.getMessage(Caver3TopComponent.class, "Caver3TopComponent.restoreSettingsButton.text")); // NOI18N
        restoreSettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreSettingsButtonActionPerformed(evt);
            }
        });

        settingsTextPane.setFont(new java.awt.Font("Monospaced", 0, 13)); // NOI18N
        settingsTextPane.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent evt) {
                settingsFocusLostHandler(evt);
            }
        });
        settingsTextPane.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                textPaneKeyReleased(evt);
            }
        });
        scrollPane.setViewportView(settingsTextPane);

        org.openide.awt.Mnemonics.setLocalizedText(saveAsSettingsButton, org.openide.util.NbBundle.getMessage(Caver3TopComponent.class, "Caver3TopComponent.saveAsSettingsButton.text")); // NOI18N
        saveAsSettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveAsSettingsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(loadSettingsButton, org.openide.util.NbBundle.getMessage(Caver3TopComponent.class, "Caver3TopComponent.loadSettingsButton.text")); // NOI18N
        loadSettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loadSettingsButtonActionPerformed(evt);
            }
        });

        paramsComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                paramsComboBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addComponent(saveSettingsButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(saveAsSettingsButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(loadSettingsButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(restoreSettingsButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(paramsComboBox, 0, 71, Short.MAX_VALUE)
                .addGap(3, 3, 3))
            .addComponent(scrollPane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(saveSettingsButton)
                    .addComponent(restoreSettingsButton)
                    .addComponent(saveAsSettingsButton)
                    .addComponent(loadSettingsButton)
                    .addComponent(paramsComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 485, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void restoreSettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreSettingsButtonActionPerformed
        int result = JOptionPane.showConfirmDialog(null,
                "Do you really want to reset to factory default?",
                "Restore computation settings",
                JOptionPane.YES_NO_OPTION);
        
        if (result == JOptionPane.YES_OPTION) {
            Caver3.restoreConfig();
            // AJ: already reloaded on config.txt file change
            //reloadConfigData();
        }
    }//GEN-LAST:event_restoreSettingsButtonActionPerformed

    private void saveSettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveSettingsButtonActionPerformed
        int result = JOptionPane.showConfirmDialog(null,
                "Do you really want to update computation settings?",
                "Update computation settings",
                JOptionPane.YES_NO_OPTION);
        
        if (result == JOptionPane.YES_OPTION) {
            Caver3.saveConfig(settingsTextPane.getText());
            saveSettingsButton.setEnabled(false);
        }
    }//GEN-LAST:event_saveSettingsButtonActionPerformed

    private void saveAsSettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveAsSettingsButtonActionPerformed
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        int result = fc.showDialog(this, "Select File");
        if (result == JFileChooser.APPROVE_OPTION) {
            // saves the config first
            Caver3.saveConfig(settingsTextPane.getText());
            saveSettingsButton.setEnabled(false);

            // get destination file
            File selectedFile = fc.getSelectedFile();
            if (!selectedFile.getName().contains(".txt")) {
                selectedFile = new File(selectedFile.getAbsolutePath() + ".txt");
            }

            if (FileUtilities.rewriteFileConfirm(selectedFile)) {
                Caver3.saveTextDataToFile(settingsTextPane.getText(), selectedFile.getAbsolutePath());
            }
        }
    }//GEN-LAST:event_saveAsSettingsButtonActionPerformed

    /**
     *
     * @param box is the ComboBox that is about to show its own popup menu
     * @param metrics is used to calculate the width of your combo box's items
     * @see
     * http://stackoverflow.com/questions/3969757/how-to-have-jcombobox-drop-down-list-which-is-wider-than-the-jcombobox-itself
     */
    public static void adjustPopupWidth(JComboBox<?> box, FontMetrics metrics) {
        if (box.getItemCount() == 0) {
            return;
        }
        Object comp = box.getUI().getAccessibleChild(box, 0);
        if (!(comp instanceof JPopupMenu)) {
            return;
        }

        // find which option is the widest, to set this width as pop up menu's preferred!
        int maxWidth = 0;
        for (int i = 0; i < box.getItemCount(); i++) {
            if (box.getItemAt(i) == null) {
                continue;
            }
            int currentWidth = metrics.stringWidth(box.getItemAt(i).toString());
            if (maxWidth < currentWidth) {
                maxWidth = currentWidth;
            }
        }
        JPopupMenu popup = (JPopupMenu) comp;
        JScrollPane scrollPane = (JScrollPane) popup.getComponent(0);
        Dimension size = scrollPane.getPreferredSize();
        // +20, as the vertical scroll bar occupy space too.
        size.width = maxWidth + 40;
        scrollPane.setPreferredSize(size);
        scrollPane.setMaximumSize(size);
    }

    private void loadSettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_loadSettingsButtonActionPerformed
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        
        int result = fc.showDialog(this, "Select File");
        
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fc.getSelectedFile();
            // ensure files can be processed before proceeding
            if (file.exists() && file.canRead()) {
                try {
                    Caver3.loadConfig(file);
                    reloadConfigData();
                } catch (IOException ex) {
                    log.error(ex);
                }
            }
        }
    }//GEN-LAST:event_loadSettingsButtonActionPerformed

    private void textPaneKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_textPaneKeyReleased
        saveSettingsButton.setEnabled(true);
    }//GEN-LAST:event_textPaneKeyReleased

    private void settingsFocusLostHandler(java.awt.event.FocusEvent evt) {//GEN-FIRST:event_settingsFocusLostHandler
        //        if (this.saveSettingsButton.isEnabled()
        //                && !this.getParent().hasFocus()
        //                && !this.loadSettingsButton.hasFocus()
        //                && !this.saveAsSettingsButton.hasFocus()
        //                && !this.restoreSettingsButton.hasFocus()) {
        //            this.saveSettingsButton.doClick();
        //        }
    }//GEN-LAST:event_settingsFocusLostHandler

    private void paramsComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_paramsComboBoxActionPerformed
        if (paramsComboBox.getSelectedItem() == null) {
            return;
        }

        try {
            SettingsParam param = (SettingsParam) paramsComboBox.getSelectedItem();
            
            // set caret, this will automatically scroll
            int caret = param.caret;
            if (!param.value.isEmpty()) {
                // place caret at value start
                caret += param.name.length() + 1;
            }
            settingsTextPane.setCaretPosition(caret);
            
            // set highlight
            Highlighter h = settingsTextPane.getHighlighter();
            h.removeAllHighlights();
            h.addHighlight(param.caret, param.caret + param.name.length(),
                    new DefaultHighlighter.DefaultHighlightPainter(Color.LIGHT_GRAY));
            
            settingsTextPane.repaint();
            settingsTextPane.requestFocusInWindow();
        } catch (BadLocationException ex) {
            log.warn(ex);
        }
    }//GEN-LAST:event_paramsComboBoxActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton loadSettingsButton;
    private javax.swing.JComboBox<SettingsParam> paramsComboBox;
    private javax.swing.JButton restoreSettingsButton;
    private javax.swing.JButton saveAsSettingsButton;
    private javax.swing.JButton saveSettingsButton;
    private javax.swing.JScrollPane scrollPane;
    private javax.swing.JTextPane settingsTextPane;
    // End of variables declaration//GEN-END:variables

    @Override
    public void componentOpened() {
        // nothing
    }

    @Override
    public void componentClosed() {
        // nothing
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
    public void fileChanged(DirectoryWatcherEvent e) {
        if (e.getFile().getName().equals(Caver3.CONFIG_FILE)) {
            // update UI on EDT
            WindowManager.getDefault().invokeWhenUIReady(this::reloadConfigData);
        }
    }
    
    private static class SettingsParam {
    
        final String name;
        final String value;
        final int caret;

        public SettingsParam(String name, String value, int caret) {
            this.name = name;
            this.value = value;
            this.caret = caret;
        }

        @Override
        public String toString() {
            return name;
        }

    }
    
}
