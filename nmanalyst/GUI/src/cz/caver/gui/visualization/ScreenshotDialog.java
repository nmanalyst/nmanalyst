package cz.caver.gui.visualization;

import com.caversoft.color.Color;
import cz.visitlab.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.io.File;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ScreenshotDialog extends com.caversoft.core.gui.dialog.AbstractDialog implements ColorableComponent {

    private SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private float ratio = 1f;
    private static Color LAST_BACKGROUND_COLOR = null;

    /**
     * Creates new form SearchDialog
     */
    public ScreenshotDialog(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        // default settings of size
        TopComponent tc = WindowManager.getDefault().findTopComponent("VisualizationTopComponent");
        if (tc != null) {
            ratio = (float) tc.getSize().width / tc.getSize().height;
            updateRatio();
            updateScreenshotHeight();
        }

        // default path
       // File dir = new File(FileUtilities.CAVER_HOME_FOLDER + File.separator + "screenshots");
       File dir ;
       if(configuration.getParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY) != null){
             dir=  new File((String)configuration.getParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY));   
       }else{
           String path = System.getProperty("user.home") + System.getProperty("file.separator") + "Pictures";
           if(new File(path).exists()){
               dir = new File(path);
           }else{
                dir = new File(configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR) + File.separator + "screenshots");
           }
       }

        if (!dir.exists()) {
            dir.mkdirs();
        }

        backgroundColorLabel.setBackground(((Color) configuration.getParameter("BACKGROUND_COLOR")).toColor());
        backgroundColorLabel.setOpaque(true);

        if (LAST_BACKGROUND_COLOR != null) {
            backgroundColorLabel.setBackground(LAST_BACKGROUND_COLOR.toColor());
        }

        // predefined name
        DateFormat df = new SimpleDateFormat("yyyyMMddHHmmss");
        pathTextbox.setText(dir.getAbsolutePath() + File.separator + String.format("screen_%s.png", df.format(new Date())));

        //transparentCheckbox.setVisible(false);
    }

    private int getScreenshotWidth() {
        return (int) widthSpinner.getValue();
    }

    private int getScreenshotHeight() {
        return (int) heightSpinner.getValue();
    }

    private void updateScreenshotHeight() {
        heightSpinner.setValue((int) (getScreenshotWidth() / ratio));
    }

    private void updateRatio() {
        ratioResultLabel.setText(String.format("%.2f", ratio));
    }

    private boolean performSave() {
        File file = new File(pathTextbox.getText());
        file = FileUtilities.checkExtensionIfExists(file, ".png");

        if (!FileUtilities.rewriteFileConfirm(file)) {
            return false;
        }

        if (!FileUtilities.canWrite(file)) {
            Dialogs.cannotWriteFile(file);
            return false;
        }

        configuration.setParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY, file.getParentFile().getAbsolutePath());      

        int width = getScreenshotWidth();
        int height = getScreenshotHeight();
        if (transparentCheckbox.isSelected()) {
            renderManager.requestScreenshot(file, width, height, true, Color.BLACK);
        } else {
            renderManager.requestScreenshot(file, width, height, false, new Color(backgroundColorLabel.getBackground()));
        }
        RenderingRefresher.requestRefresh();

        return true;
    }

    @Override
    public void applyColor(Color color) {
        // remove tranpsarency to prevent unexpected behaviour of the color box
        color = new Color(color.getR(), color.getG(), color.getB(), 1.f);
        backgroundColorLabel.setBackground(color.toColor());
    }

    private void saveActionPerformed() {
        if (performSave()) {
            LAST_BACKGROUND_COLOR = new Color(backgroundColorLabel.getBackground());
            setVisible(false);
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

        cancelButton = new javax.swing.JButton();
        saveButton = new javax.swing.JButton();
        widthLabel = new javax.swing.JLabel();
        heightLabel = new javax.swing.JLabel();
        widthSpinner = new javax.swing.JSpinner();
        heightSpinner = new javax.swing.JSpinner();
        transparentCheckbox = new javax.swing.JCheckBox();
        backgroundLabel = new javax.swing.JLabel();
        backgroundColorLabel = new javax.swing.JLabel();
        pathTextbox = new javax.swing.JTextField();
        pathLabel = new javax.swing.JLabel();
        searchButton = new javax.swing.JButton();
        ratioLabel = new javax.swing.JLabel();
        minmaxLabel = new javax.swing.JLabel();
        ratioResultLabel = new javax.swing.JLabel();
        resetColorButton = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        org.openide.awt.Mnemonics.setLocalizedText(cancelButton, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.cancelButton.text")); // NOI18N
        cancelButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(saveButton, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.saveButton.text")); // NOI18N
        saveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(widthLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.widthLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(heightLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.heightLabel.text")); // NOI18N

        widthSpinner.setModel(new javax.swing.SpinnerNumberModel(1920, 200, 40000, 10));
        widthSpinner.setEditor(new javax.swing.JSpinner.NumberEditor(widthSpinner, "#"));
        widthSpinner.setMinimumSize(new java.awt.Dimension(60, 23));
        widthSpinner.setPreferredSize(new java.awt.Dimension(60, 23));
        widthSpinner.setValue(1280);
        widthSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                widthSpinnerStateChanged(evt);
            }
        });

        heightSpinner.setModel(new javax.swing.SpinnerNumberModel(1080, 200, 40000, 10));
        heightSpinner.setEditor(new javax.swing.JSpinner.NumberEditor(heightSpinner, "#"));
        heightSpinner.setEnabled(false);
        heightSpinner.setMinimumSize(new java.awt.Dimension(60, 23));
        heightSpinner.setPreferredSize(new java.awt.Dimension(60, 23));
        heightSpinner.setValue(900);

        org.openide.awt.Mnemonics.setLocalizedText(transparentCheckbox, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.transparentCheckbox.text")); // NOI18N
        transparentCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                transparentCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(backgroundLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.backgroundLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(backgroundColorLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.backgroundColorLabel.text")); // NOI18N
        backgroundColorLabel.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0)));
        backgroundColorLabel.setPreferredSize(new java.awt.Dimension(100, 20));
        backgroundColorLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                backgroundColorLabelMouseClicked(evt);
            }
        });

        pathTextbox.setText(org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.pathTextbox.text")); // NOI18N
        pathTextbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                pathTextboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(pathLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.pathLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(searchButton, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.searchButton.text")); // NOI18N
        searchButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                searchButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(ratioLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.ratioLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(minmaxLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.minmaxLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(ratioResultLabel, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.ratioResultLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(resetColorButton, org.openide.util.NbBundle.getMessage(ScreenshotDialog.class, "ScreenshotDialog.resetColorButton.text")); // NOI18N
        resetColorButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetColorButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(24, 24, 24)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(pathLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(pathTextbox))
                            .addGroup(layout.createSequentialGroup()
                                .addGap(0, 0, Short.MAX_VALUE)
                                .addComponent(saveButton, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(cancelButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(searchButton, javax.swing.GroupLayout.DEFAULT_SIZE, 71, Short.MAX_VALUE)))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(backgroundLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(widthLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(heightLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(heightSpinner, javax.swing.GroupLayout.DEFAULT_SIZE, 71, Short.MAX_VALUE)
                            .addComponent(widthSpinner, javax.swing.GroupLayout.DEFAULT_SIZE, 71, Short.MAX_VALUE)
                            .addComponent(backgroundColorLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(transparentCheckbox)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(resetColorButton, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(minmaxLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addGroup(layout.createSequentialGroup()
                                .addGap(9, 9, 9)
                                .addComponent(ratioLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(ratioResultLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))))
                .addGap(24, 24, 24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(widthLabel)
                        .addComponent(widthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(minmaxLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(heightSpinner, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(heightLabel))
                    .addComponent(ratioLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(ratioResultLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(11, 11, 11)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(backgroundColorLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(backgroundLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(transparentCheckbox, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                        .addComponent(resetColorButton)))
                .addGap(7, 7, 7)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(pathTextbox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pathLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(searchButton))
                .addGap(39, 39, 39)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cancelButton)
                    .addComponent(saveButton))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void saveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveButtonActionPerformed
        saveActionPerformed();
    }//GEN-LAST:event_saveButtonActionPerformed

    private void cancelButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cancelButtonActionPerformed
        setVisible(false);
    }//GEN-LAST:event_cancelButtonActionPerformed

    private void transparentCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_transparentCheckboxActionPerformed
        backgroundColorLabel.setEnabled(false);
    }//GEN-LAST:event_transparentCheckboxActionPerformed

    private void searchButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_searchButtonActionPerformed
        String path;
       if(configuration.getParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY) != null){
             path =  (String)configuration.getParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY);   
       }else{
           String p = System.getProperty("user.home") + System.getProperty("file.separator") + "Pictures";
           if(new File(p).exists()){
               path =p;
           }else{
                path = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
           }
       }
       JFileChooser chooser = new JFileChooser(path);
        FileNameExtensionFilter filter = new FileNameExtensionFilter("BMP - Windows Bitmap (*.bmp)", "bmp");
        chooser.setFileFilter(filter);
        filter = new FileNameExtensionFilter("JPG - JPEG Bitmap (*.jpg)", "jpg");
        chooser.setFileFilter(filter);
        filter = new FileNameExtensionFilter("PNG - Portable Network Graphics (*.png)", "png");
        chooser.setFileFilter(filter);

        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
            return;
        } else {
//            if (!FileUtilities.canWrite(chooser.getSelectedFile())) {
//                Dialogs.cannotWriteFile(chooser.getSelectedFile());
//                return;
//            } // validity of the selected output path has to be checked
//            else
            // validity of the selected output path has to be checked
            if (!chooser.getCurrentDirectory().isDirectory() || !chooser.getCurrentDirectory().canWrite()) {
                JOptionPane.showMessageDialog(chooser, "Output path is invalid or cannot write to chosen directory.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }

        // check if the user included extension
        String ext = "";
        if (chooser.getFileFilter() instanceof FileNameExtensionFilter) {
            ext = ((FileNameExtensionFilter) chooser.getFileFilter()).getExtensions()[0];
        }
        File selectedFile = FileUtilities.checkExtensionIfExists(chooser.getSelectedFile(), ext);

        pathTextbox.setText(selectedFile.getAbsolutePath());
    }//GEN-LAST:event_searchButtonActionPerformed

    private void backgroundColorLabelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_backgroundColorLabelMouseClicked
        ColorChooser dialog = new ColorChooser("Choose a color", this, backgroundColorLabel.getBackground());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            applyColor(dialog.getColor());
        }
    }//GEN-LAST:event_backgroundColorLabelMouseClicked

    private void widthSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_widthSpinnerStateChanged
        this.updateScreenshotHeight();
    }//GEN-LAST:event_widthSpinnerStateChanged

    private void pathTextboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_pathTextboxActionPerformed
        saveActionPerformed();
    }//GEN-LAST:event_pathTextboxActionPerformed

    private void resetColorButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetColorButtonActionPerformed
        backgroundColorLabel.setBackground(((Color) configuration.getParameter("BACKGROUND_COLOR")).toColor());
        backgroundColorLabel.setOpaque(true);
        
        LAST_BACKGROUND_COLOR = null;
    }//GEN-LAST:event_resetColorButtonActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel backgroundColorLabel;
    private javax.swing.JLabel backgroundLabel;
    private javax.swing.JButton cancelButton;
    private javax.swing.JLabel heightLabel;
    private javax.swing.JSpinner heightSpinner;
    private javax.swing.JLabel minmaxLabel;
    private javax.swing.JLabel pathLabel;
    private javax.swing.JTextField pathTextbox;
    private javax.swing.JLabel ratioLabel;
    private javax.swing.JLabel ratioResultLabel;
    private javax.swing.JButton resetColorButton;
    private javax.swing.JButton saveButton;
    private javax.swing.JButton searchButton;
    private javax.swing.JCheckBox transparentCheckbox;
    private javax.swing.JLabel widthLabel;
    private javax.swing.JSpinner widthSpinner;
    // End of variables declaration//GEN-END:variables
}
