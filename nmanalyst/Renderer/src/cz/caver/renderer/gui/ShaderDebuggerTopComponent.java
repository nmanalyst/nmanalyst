package cz.caver.renderer.gui;

import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.controller.ShaderDebuggerController;
import cz.caver.renderer.glsl.DebugGLSLProgram;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLShader;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.fife.ui.rsyntaxtextarea.AbstractTokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Shader debugger window.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ConvertAsProperties(dtd = "-//cz.caver.renderer.gui//ShaderDebugger//EN", autostore = false)
@TopComponent.Description(preferredID = "ShaderDebuggerTopComponent", /*iconBase="SET/PATH/TO/ICON/HERE",*/ persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 100)
@ActionID(category = "Window", id = "cz.caver.renderer.gui.ShaderDebuggerTopComponent")
@ActionReference(path = "Menu/Development", position = 100)
@TopComponent.OpenActionRegistration(displayName = "#CTL_ShaderDebuggerAction", preferredID = "ShaderDebuggerTopComponent")
@Messages({
    "CTL_ShaderDebuggerAction=Shader Debugger",
    "CTL_ShaderDebuggerTopComponent=Shader Debugger",
    "HINT_ShaderDebuggerTopComponent=Shader Debugger"
})
public final class ShaderDebuggerTopComponent extends TopComponent {

    private static final String GLSL_CONTENT_TYPE = "text/glsl";
    private static final String LOG_TITLE = "Log";
    
    private static final Color DARK_RED = new Color(128, 0, 0);
    private static final Color DARK_GREEN = new Color(0, 128, 0);
    
    private ShaderDebuggerController controller;
    
    private GLSLProgram selectedProgram;
    private GLSLShader firstFragmentShader;
    private GLSLShader firstVertexShader;
    private Map<RSyntaxTextArea, GLSLShader> shaderEditors = new LinkedHashMap<>();

    public ShaderDebuggerTopComponent() {
        initComponents();

        setName(Bundle.CTL_ShaderDebuggerTopComponent());
        setToolTipText(Bundle.HINT_ShaderDebuggerTopComponent());

        AbstractTokenMakerFactory atmf = (AbstractTokenMakerFactory) TokenMakerFactory.getDefaultInstance();
        atmf.putMapping(GLSL_CONTENT_TYPE, "cz.caver.renderer.glsl.GLSLTokenMaker");

        initShaderEditor(vertexShaderText);
        initShaderEditor(fragmentShaderText);
        
        controller = Lookup.getDefault().lookup(ShaderDebuggerController.class);
        controller.addProgramListener(p -> {
            StringBuilder sb = new StringBuilder();
            int index = 1;
            for (GLSLShader shader : p.getVertexShaders()) {
                sb.append("shader ").append(String.format("vs%02d", index)).append(":\n");
                sb.append(shader.getLog());
                index++;
            }
            index = 1;
            for (GLSLShader shader : p.getFragmentShaders()) {
                sb.append("shader ").append(String.format("fs%02d", index)).append(":\n");
                sb.append(shader.getLog());
                index++;
            }
            sb.append("program ").append(p.getName()).append(":\n");
            sb.append(p.getLog());
            logText.setText(sb.toString());
        });
    }

    private void initShaderEditor(RSyntaxTextArea textArea) {
        textArea.setSyntaxEditingStyle(GLSL_CONTENT_TYPE);
        textArea.setTabSize(4);
        setTokenStyle(textArea, TokenTypes.COMMENT_EOL, Font.PLAIN, Color.LIGHT_GRAY);
        setTokenStyle(textArea, TokenTypes.COMMENT_MULTILINE, Font.PLAIN, Color.LIGHT_GRAY);
        setTokenStyle(textArea, TokenTypes.DATA_TYPE, Font.PLAIN, Color.BLUE);
        setTokenColor(textArea, TokenTypes.FUNCTION, DARK_RED);
        setTokenFontStyle(textArea, TokenTypes.RESERVED_WORD, Font.PLAIN);
        setTokenStyle(textArea, TokenTypes.RESERVED_WORD_2, Font.PLAIN, DARK_GREEN);
    }
    
    private void setTokenStyle(RSyntaxTextArea textArea, int tokenType, int fontStyle, Color color) {
        Font tokenFont = textArea.getFontForTokenType(tokenType);
        Style style = new Style(color);
        style.font = tokenFont.deriveFont(fontStyle);
        textArea.getSyntaxScheme().setStyle(tokenType, style);
    }

    private void setTokenColor(RSyntaxTextArea textArea, int tokenType, Color color) {
        Font tokenFont = textArea.getFontForTokenType(tokenType);
        Style style = new Style(color);
        style.font = tokenFont;
        textArea.getSyntaxScheme().setStyle(tokenType, style);
    }

    private void setTokenFontStyle(RSyntaxTextArea textArea, int tokenType, int fontStyle) {
        Color tokenColor = textArea.getForegroundForTokenType(tokenType);
        Font tokenFont = textArea.getFontForTokenType(tokenType);
        Style style = new Style(tokenColor);
        style.font = tokenFont.deriveFont(fontStyle);
        textArea.getSyntaxScheme().setStyle(tokenType, style);
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        programsComboBox = new javax.swing.JComboBox<>();
        programsTabbedPane = new javax.swing.JTabbedPane();
        vertexScrollPane = new org.fife.ui.rtextarea.RTextScrollPane();
        vertexShaderText = new org.fife.ui.rsyntaxtextarea.RSyntaxTextArea();
        fragmentScrollPane = new org.fife.ui.rtextarea.RTextScrollPane();
        fragmentShaderText = new org.fife.ui.rsyntaxtextarea.RSyntaxTextArea();
        logScrollPane = new javax.swing.JScrollPane();
        logText = new javax.swing.JTextArea();
        updateProgramButton = new javax.swing.JButton();
        saveButton = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        replaceCheckBox = new javax.swing.JCheckBox();

        programsComboBox.setMaximumRowCount(16);
        programsComboBox.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent evt) {
            }
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent evt) {
            }
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent evt) {
                programsComboBoxPopupMenuWillBecomeVisible(evt);
            }
        });
        programsComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                programsComboBoxActionPerformed(evt);
            }
        });

        programsTabbedPane.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                programsTabbedPaneStateChanged(evt);
            }
        });

        vertexShaderText.setColumns(20);
        vertexShaderText.setRows(5);
        vertexScrollPane.setViewportView(vertexShaderText);

        programsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.vertexScrollPane.TabConstraints.tabTitle"), vertexScrollPane); // NOI18N

        fragmentShaderText.setColumns(20);
        fragmentShaderText.setRows(5);
        fragmentScrollPane.setViewportView(fragmentShaderText);

        programsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.fragmentScrollPane.TabConstraints.tabTitle"), fragmentScrollPane); // NOI18N

        logText.setEditable(false);
        logText.setColumns(20);
        logText.setFont(new java.awt.Font("Consolas", 0, 13)); // NOI18N
        logText.setRows(5);
        logScrollPane.setViewportView(logText);

        programsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.logScrollPane.TabConstraints.tabTitle"), logScrollPane); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(updateProgramButton, org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.updateProgramButton.text")); // NOI18N
        updateProgramButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                updateProgramButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(saveButton, org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.saveButton.text")); // NOI18N
        saveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.jLabel1.text")); // NOI18N

        replaceCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(replaceCheckBox, org.openide.util.NbBundle.getMessage(ShaderDebuggerTopComponent.class, "ShaderDebuggerTopComponent.replaceCheckBox.text")); // NOI18N
        replaceCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                replaceCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(updateProgramButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(saveButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 23, Short.MAX_VALUE)
                        .addComponent(replaceCheckBox))
                    .addComponent(programsTabbedPane)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(jLabel1)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(programsComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(programsComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(programsTabbedPane, javax.swing.GroupLayout.DEFAULT_SIZE, 223, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(updateProgramButton)
                    .addComponent(saveButton)
                    .addComponent(replaceCheckBox))
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void programsComboBoxPopupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent evt) {//GEN-FIRST:event_programsComboBoxPopupMenuWillBecomeVisible
        programsComboBox.removeAllItems();
        for (DebugGLSLProgram program : controller.getAllPrograms()) {
            programsComboBox.addItem(program);
        }
    }//GEN-LAST:event_programsComboBoxPopupMenuWillBecomeVisible

    private void programsComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_programsComboBoxActionPerformed
        // Update the texts of shaders
        DebugGLSLProgram program = (DebugGLSLProgram) programsComboBox.getSelectedItem();
        if (program == null || program == selectedProgram) {
            return;
        }
        selectedProgram = program;
        // Remove log tab
        programsTabbedPane.removeAll();
        shaderEditors.clear();
        // Add vertex shader editors
        int index = 1;
        for (GLSLShader shader : program.getVertexShaders()) {
            String title = String.format("vs%02d", index);
            if (index == 1) {
                vertexShaderText.setText(shader.getSource());
                firstVertexShader = shader;
                programsTabbedPane.add(title, vertexScrollPane);
            } else {
                RSyntaxTextArea textArea = new RSyntaxTextArea();
                initShaderEditor(textArea);
                textArea.setText(shader.getSource());
                shaderEditors.put(textArea, shader);
                programsTabbedPane.add(title, new RTextScrollPane(textArea));
            }
            index++;
        }
        // Add fragment shader editors
        index = 1;
        for (GLSLShader shader : program.getFragmentShaders()) {
            String title = String.format("fs%02d", index);
            if (index == 1) {
                fragmentShaderText.setText(shader.getSource());
                firstFragmentShader = shader;
                programsTabbedPane.add(title, fragmentScrollPane);
            } else {
                RSyntaxTextArea textArea = new RSyntaxTextArea();
                initShaderEditor(textArea);
                textArea.setText(shader.getSource());
                shaderEditors.put(textArea, shader);
                programsTabbedPane.add(title, new RTextScrollPane(textArea));
            }
            index++;
        }
        // Add log text area
        programsTabbedPane.add(LOG_TITLE, logScrollPane);
    }//GEN-LAST:event_programsComboBoxActionPerformed

    private void updateProgramButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_updateProgramButtonActionPerformed
        DebugGLSLProgram program = (DebugGLSLProgram) programsComboBox.getSelectedItem();
        if (program != null) {
            program.setShaderSource(firstVertexShader, vertexShaderText.getText());
            program.setShaderSource(firstFragmentShader, fragmentShaderText.getText());
            for (Map.Entry<RSyntaxTextArea, GLSLShader> editor : shaderEditors.entrySet()) {
                program.setShaderSource(editor.getValue(), editor.getKey().getText());
            }
            RenderingRefresher.requestRefresh();
        }
    }//GEN-LAST:event_updateProgramButtonActionPerformed

    private void saveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveButtonActionPerformed
        DebugGLSLProgram program = (DebugGLSLProgram) programsComboBox.getSelectedItem();
        if (program == null) {
            return;
        }

        JFileChooser chooser = new JFileChooser();
        FileFilter filter = new FileNameExtensionFilter("Shaders (*.frag, *.vert)", "frag", "vert");
        chooser.addChoosableFileFilter(filter);
        chooser.setFileFilter(filter);

        int result = chooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            GLSLShader shader;
            Component component = programsTabbedPane.getSelectedComponent();
            if (component == vertexScrollPane) {
                shader = program.getVertexShaders().iterator().next();
            } else if (component == fragmentScrollPane) {
                shader = program.getFragmentShaders().iterator().next();
            } else if (component instanceof RTextScrollPane) {
                RSyntaxTextArea textArea = (RSyntaxTextArea) ((RTextScrollPane) component).getTextArea();
                shader = shaderEditors.get(textArea);
            } else {
                return;
            }
            try {
                controller.saveShader(shader, chooser.getSelectedFile());
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        }
    }//GEN-LAST:event_saveButtonActionPerformed

    private void replaceCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_replaceCheckBoxActionPerformed
        boolean checked = replaceCheckBox.isSelected();
        vertexShaderText.setTabsEmulated(checked);
        fragmentShaderText.setTabsEmulated(checked);
    }//GEN-LAST:event_replaceCheckBoxActionPerformed

    private void programsTabbedPaneStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_programsTabbedPaneStateChanged
        if (programsTabbedPane.getSelectedComponent() != logScrollPane) {
            saveButton.setEnabled(true);
        } else {
            saveButton.setEnabled(false);
        }
    }//GEN-LAST:event_programsTabbedPaneStateChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private org.fife.ui.rtextarea.RTextScrollPane fragmentScrollPane;
    private org.fife.ui.rsyntaxtextarea.RSyntaxTextArea fragmentShaderText;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JScrollPane logScrollPane;
    private javax.swing.JTextArea logText;
    private javax.swing.JComboBox<cz.caver.renderer.glsl.DebugGLSLProgram> programsComboBox;
    private javax.swing.JTabbedPane programsTabbedPane;
    private javax.swing.JCheckBox replaceCheckBox;
    private javax.swing.JButton saveButton;
    private javax.swing.JButton updateProgramButton;
    private org.fife.ui.rtextarea.RTextScrollPane vertexScrollPane;
    private org.fife.ui.rsyntaxtextarea.RSyntaxTextArea vertexShaderText;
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
        p.setProperty("replaceTabs", Boolean.toString(replaceCheckBox.isSelected()));
    }

    void readProperties(java.util.Properties p) {
        boolean replaceTabs = Boolean.valueOf(p.getProperty("replaceTabs", "true"));
        replaceCheckBox.setSelected(replaceTabs);
        vertexShaderText.setTabsEmulated(replaceTabs);
        fragmentShaderText.setTabsEmulated(replaceTabs);
    }
    
}
