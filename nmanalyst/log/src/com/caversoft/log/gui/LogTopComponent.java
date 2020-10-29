package com.caversoft.log.gui;

import com.caversoft.color.Color;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.log.ConsoleRedirecter;
import com.caversoft.log.LogController;
import com.caversoft.log.LogListener;
import com.caversoft.log.SeverityLevel;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.DefaultComboBoxModel;
import javax.swing.Timer;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Window for displaying log.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ConvertAsProperties(dtd = "-//com.caversoft.log.gui//Log//EN", autostore = false)
@TopComponent.Description(preferredID = "LogTopComponent", iconBase = "resources/icons/log.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "console", openAtStartup = false, position = 50)
@ActionID(category = "Window", id = "com.caversoft.log.gui.LogTopComponent")
@ActionReference(path = "Menu/File", position = 80)
@TopComponent.OpenActionRegistration(displayName = "#CTL_LogAction", preferredID = "LogTopComponent")
@Messages({
    "CTL_LogAction=Application Log",
    "CTL_LogTopComponent=Application Log",
    "HINT_LogTopComponent=Displays and archives log messages"
})
public final class LogTopComponent extends TopComponent implements LogListener {

    /**
     * Maximum buffered messages.
     */
    private static final int MAX_MESSAGES = 1000;
    /**
     * Error message attributes.
     */
    private static final SimpleAttributeSet ERROR_ATTRIBUTES
            = getColoredAttributes(Color.RED);
    /**
     * Warning message attributes.
     */
    private static final SimpleAttributeSet WARN_ATTRIBUTES
            = getColoredAttributes(new Color(255, 96, 0));
    
    /**
     * Log controller.
     */
    private LogController logController = Lookup.getDefault().lookup(LogController.class);
    /**
     * Buffer. Prevents dead-locking GUI by many short messages.
     */
    private BlockingQueue<Message> buffer = new LinkedBlockingQueue<>();
    /**
     * Whether log is pending.
     */
    private AtomicBoolean pending = new AtomicBoolean(false);
    /**
     * Timer that is used to schedule flush.
     */
    private Timer timer;
    /**
     * Document.
     */
    private BatchDocument document = new BatchDocument();
    /**
     * Flag used to detect that user clicked in the text area. Click causes
     * caret position to change thus prevents log area from correct scrolling.
     * This flag is checked on every log event and if it's true the caret
     * position is updated accordingly.
     */
    private boolean dirtyScroll;
    
    public LogTopComponent() {
        initComponents();
        setName(Bundle.CTL_LogTopComponent());
        setToolTipText(Bundle.HINT_LogTopComponent());

        timer = new Timer(100, this::flushMessages);
        timer.setRepeats(false);
        
        logTextPane.setDocument(document);
        
        init();
    }

    private void init() {
        scrollLockToggleButton.setSelected(true);
        severityLevelComboBox.setSelectedIndex(logController.getLevel().index());
        setScrollLockEnabled(true);

        logController.addLogListener(this);
        logController.setUseBuffer(false);
        ConsoleRedirecter.redirectOutput();
    }

    @Override
    public void messageLogged(String logMessage, SeverityLevel level) {
        buffer.add(new Message(level, logMessage));
        if (!pending.getAndSet(true)) {
            boolean ok = false;
            try {
                EventQueueUtils.invokeWhenIdle(() -> {
                    pending.set(false);
                    appendMessages();
                });
                ok = true;
            } finally {
                if (!ok) {
                    pending.set(false);
                }
            }
        }
    }
    
    private void appendMessages() {
        List<Message> messages = new ArrayList<>();
        buffer.drainTo(messages, MAX_MESSAGES);
        if (messages.isEmpty()) {
            // xjurc: prevents updating document with empty batch
            // stupid, but works
            return;
        }
        
        // enable scrolling
        if (dirtyScroll) {
            setScrollLockEnabled(true);
        }
        
        // add buffered messages
        for (Message msg : messages) {
            AttributeSet a = null;
            if (msg.level == SeverityLevel.ERROR) {
                a = ERROR_ATTRIBUTES;
            } else if (msg.level == SeverityLevel.WARN) {
                a = WARN_ATTRIBUTES;
            }
            // faster way of splitting string
            int end = msg.message.indexOf('\n');
            int begin = 0;
            while (end > 0) {
                String str = msg.message.substring(begin, end);
                document.appendBatchString(str, a);
                document.appendBatchLineFeed(a);
                begin = end + 1;
                end = msg.message.indexOf('\n', begin);
            }
        }
        
        try {
            document.processBatchUpdates(document.getLength());
        } catch (BadLocationException ex) {
            // should not happen
        }
        
        if (!buffer.isEmpty()) {
            timer.restart();
        }
    }
    
    private void flushMessages(ActionEvent e) {
        EventQueueUtils.invokeWhenIdle(this::appendMessages);
    }
    
    private void setScrollLockEnabled(boolean enabled) {
        if (enabled) {
            logTextPane.setCaretPosition(logTextPane.getDocument().getLength());
            dirtyScroll = false;
        }

        DefaultCaret caret = (DefaultCaret) logTextPane.getCaret();
        caret.setUpdatePolicy(enabled ? DefaultCaret.ALWAYS_UPDATE : DefaultCaret.NEVER_UPDATE);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        logToolBar = new javax.swing.JToolBar();
        severityLevelComboBox = new javax.swing.JComboBox<SeverityLevel>();
        separator1 = new javax.swing.JLabel();
        clearButton = new javax.swing.JButton();
        separator2 = new javax.swing.JLabel();
        scrollLockToggleButton = new javax.swing.JToggleButton();
        logScrollPane = new javax.swing.JScrollPane();
        logTextPane = new javax.swing.JTextPane();

        setAutoscrolls(true);

        logToolBar.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        logToolBar.setFloatable(false);
        logToolBar.setRollover(true);
        logToolBar.setMaximumSize(new java.awt.Dimension(226, 26));
        logToolBar.setMinimumSize(new java.awt.Dimension(104, 26));
        logToolBar.setPreferredSize(new java.awt.Dimension(196, 26));
        logToolBar.setRequestFocusEnabled(false);

        severityLevelComboBox.setModel(new DefaultComboBoxModel<SeverityLevel>(SeverityLevel.values()));
        severityLevelComboBox.setToolTipText(org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.toolTipText")); // NOI18N
        severityLevelComboBox.setFocusable(false);
        severityLevelComboBox.setMaximumSize(new java.awt.Dimension(150, 20));
        severityLevelComboBox.setMinimumSize(new java.awt.Dimension(150, 20));
        severityLevelComboBox.setName(""); // NOI18N
        severityLevelComboBox.setPreferredSize(new java.awt.Dimension(150, 20));
        severityLevelComboBox.setRequestFocusEnabled(false);
        severityLevelComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                severityLevelComboBoxActionPerformed(evt);
            }
        });
        logToolBar.add(severityLevelComboBox);

        org.openide.awt.Mnemonics.setLocalizedText(separator1, org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.separator1.text")); // NOI18N
        separator1.setMaximumSize(new java.awt.Dimension(6, 0));
        separator1.setMinimumSize(new java.awt.Dimension(6, 0));
        separator1.setPreferredSize(new java.awt.Dimension(6, 0));
        separator1.setRequestFocusEnabled(false);
        separator1.setVerifyInputWhenFocusTarget(false);
        logToolBar.add(separator1);

        clearButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons/clean.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(clearButton, org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.clearButton.text")); // NOI18N
        clearButton.setToolTipText(org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.clearButton.toolTipText")); // NOI18N
        clearButton.setFocusPainted(false);
        clearButton.setFocusable(false);
        clearButton.setMargin(new java.awt.Insets(1, 7, 1, 7));
        clearButton.setMaximumSize(new java.awt.Dimension(22, 22));
        clearButton.setMinimumSize(new java.awt.Dimension(22, 22));
        clearButton.setPreferredSize(new java.awt.Dimension(22, 22));
        clearButton.setRequestFocusEnabled(false);
        clearButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clearButtonActionPerformed(evt);
            }
        });
        logToolBar.add(clearButton);

        org.openide.awt.Mnemonics.setLocalizedText(separator2, org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.separator2.text")); // NOI18N
        separator2.setMaximumSize(new java.awt.Dimension(4, 0));
        separator2.setMinimumSize(new java.awt.Dimension(4, 0));
        separator2.setPreferredSize(new java.awt.Dimension(4, 0));
        separator2.setRequestFocusEnabled(false);
        separator2.setVerifyInputWhenFocusTarget(false);
        logToolBar.add(separator2);

        scrollLockToggleButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons/scrollbar.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(scrollLockToggleButton, org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.scrollLockToggleButton.text")); // NOI18N
        scrollLockToggleButton.setToolTipText(org.openide.util.NbBundle.getMessage(LogTopComponent.class, "LogTopComponent.scrollLockToggleButton.toolTipText")); // NOI18N
        scrollLockToggleButton.setBorderPainted(false);
        scrollLockToggleButton.setFocusable(false);
        scrollLockToggleButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        scrollLockToggleButton.setMargin(new java.awt.Insets(1, 7, 1, 7));
        scrollLockToggleButton.setMaximumSize(new java.awt.Dimension(22, 22));
        scrollLockToggleButton.setMinimumSize(new java.awt.Dimension(22, 22));
        scrollLockToggleButton.setPreferredSize(new java.awt.Dimension(22, 22));
        scrollLockToggleButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        scrollLockToggleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                scrollLockToggleButtonActionPerformed(evt);
            }
        });
        logToolBar.add(scrollLockToggleButton);

        logScrollPane.setBorder(null);

        logTextPane.setEditable(false);
        logTextPane.setFont(new java.awt.Font("Monospaced", 0, 11)); // NOI18N
        logTextPane.setForeground(Color.CAVER_DARK_BLUE);
        logScrollPane.setViewportView(logTextPane);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(logToolBar, javax.swing.GroupLayout.DEFAULT_SIZE, 498, Short.MAX_VALUE)
            .addComponent(logScrollPane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addComponent(logToolBar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(logScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 95, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void clearButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clearButtonActionPerformed
        logTextPane.setText("");
    }//GEN-LAST:event_clearButtonActionPerformed

    private void severityLevelComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_severityLevelComboBoxActionPerformed
        logController.setLevel((SeverityLevel) severityLevelComboBox.getSelectedItem());
    }//GEN-LAST:event_severityLevelComboBoxActionPerformed

    private void scrollLockToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_scrollLockToggleButtonActionPerformed
        setScrollLockEnabled(scrollLockToggleButton.isSelected());
    }//GEN-LAST:event_scrollLockToggleButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton clearButton;
    private javax.swing.JScrollPane logScrollPane;
    private javax.swing.JTextPane logTextPane;
    private javax.swing.JToolBar logToolBar;
    private javax.swing.JToggleButton scrollLockToggleButton;
    private javax.swing.JLabel separator1;
    private javax.swing.JLabel separator2;
    private javax.swing.JComboBox<SeverityLevel> severityLevelComboBox;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // nothing
    }

    void readProperties(java.util.Properties p) {
        // nothing
    }
    
    private static SimpleAttributeSet getColoredAttributes(Color color) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, color.toColor());
        return a;
    }
    
    static class Message {
        
        SeverityLevel level;
        String message;

        public Message(SeverityLevel level, String message) {
            this.level = level;
            this.message = message;
        }
        
    }
    
}
