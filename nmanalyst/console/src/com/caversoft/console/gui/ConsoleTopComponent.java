package com.caversoft.console.gui;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import com.caversoft.console.command.Command;
import com.caversoft.console.script.CaverScriptRunAction;
import com.caversoft.log.Log;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Caret;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.NavigationFilter;
import javax.swing.text.Position;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.Utilities;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOUtils;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Command console window.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ConvertAsProperties(dtd = "-//com.caversoft.console//Console//EN", autostore = false)
@TopComponent.Description(preferredID = ConsoleTopComponent.ID, iconBase = "com/caversoft/console/gui/console.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "controller", openAtStartup = true, position = 1)
@ActionID(category = "Window", id = "com.caversoft.console.gui.ConsoleTopComponent")
@ActionReference(path = "Menu/File", position = 90, separatorAfter = 100)
@TopComponent.OpenActionRegistration(displayName = "#CTL_ConsoleAction", preferredID = "ConsoleTopComponent")
@Messages({
    "CTL_ConsoleAction=Console",
    "CTL_ConsoleTopComponent=Console",
    "HINT_ConsoleTopComponent=Command Line Console"
})
public final class ConsoleTopComponent extends TopComponent implements ConsoleCallbackComponent {

    /**
     * Preferred top component ID.
     */
    public static final String ID = "ConsoleTopComponent";
    /**
     * Log.
     */
    private Log log = new Log(ConsoleTopComponent.class);
    /**
     * Console.
     */
    private Console console = Lookup.getDefault().lookup(Console.class);
    /**
     * Default value for command line counter.
     */
    private final int HISTORY_COUNTER_DEF = -1;
    /**
     * Command line command history counter. Points at actual command listed
     * from history.
     */
    private int historyCounter = HISTORY_COUNTER_DEF;
    private int caretBoundary;
    /**
     * Highlight which emulates selection.
     */
    private Object highlightTag = null;
    private int highlightStart;
    private Highlighter.HighlightPainter highlightPainter
            = new DefaultHighlighter.DefaultHighlightPainter(null);
    /**
     * Support for keyboard selection.
     */
    private boolean resetHightlight = false;
    private int highlightEnd;

    public ConsoleTopComponent() {
        initComponents();
        setName(Bundle.CTL_ConsoleTopComponent());
        setToolTipText(Bundle.HINT_ConsoleTopComponent());
        //putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);
        
        // custom caret disables pasting from, e.g., terminal, on Linux
        Caret caret = new FancyCaret() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!e.isConsumed()) {
                    super.mouseClicked(e);
                }
            }
        };
        caret.setBlinkRate(consoleTextPane.getCaret().getBlinkRate());
        
        // custom navigation filter disables setting or moving caret ahead of caretBoundary
        NavigationFilter filter = new NavigationFilter() {
            @Override
            public void moveDot(NavigationFilter.FilterBypass fb, int dot, Position.Bias bias) {
                // disable dragging cursor, i.e., making a selection
            }

            @Override
            public void setDot(NavigationFilter.FilterBypass fb, int dot, Position.Bias bias) {
                if (dot >= caretBoundary) {
                    super.setDot(fb, dot, bias);
                }
            }
        };
        
        // transfer handler enables copying from console to clipboard
        TransferHandler handler = new TransferHandler() {
            @Override
            protected Transferable createTransferable(JComponent c) {
                if (highlightTag != null) {
                    Highlighter highlighter = consoleTextPane.getHighlighter();
                    Highlighter.Highlight highlight = highlighter.getHighlights()[0];
                    return new StringSelection(
                            getConsoleText(highlight.getStartOffset(), highlight.getEndOffset()));
                } else {
                    return null;
                }
            }

            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }

            @Override
            public boolean canImport(TransferHandler.TransferSupport support) {
                return support.getTransferable().isDataFlavorSupported(DataFlavor.stringFlavor);
            }

            @Override
            public boolean importData(TransferHandler.TransferSupport support) {
                if (canImport(support)) {
                    try {
                        String text = (String) support.getTransferable().getTransferData(DataFlavor.stringFlavor);
                        pasteInput(text);
                    } catch (UnsupportedFlavorException | IOException ex) {
                        return false;
                    }
                    return true;
                }
                return false;
            }
            
        };
        
        consoleTextPane.setCaret(caret);
        consoleTextPane.setNavigationFilter(filter);
        consoleTextPane.setTransferHandler(handler);
        
        KeyStroke cancelKey = KeyStroke.getKeyStroke(KeyEvent.VK_C, KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK);
        String cancelKeyStroke = "ctrl shift c";
        consoleTextPane.getInputMap().put(cancelKey, cancelKeyStroke);
        consoleTextPane.getActionMap().put(cancelKeyStroke, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // cancel command
                clearCommand();
            }
        });

        caretBoundary = console.getPrompt().length();
    }

    /**
     * Gets current line from console.
     *
     * @return current line in console
     */
    private String getCurrentLine() {
        Element rootElem = consoleTextPane.getDocument().getDefaultRootElement();
        int numLines = rootElem.getElementCount();
        Element lineElem = rootElem.getElement(numLines - 1);
        int lineStart = lineElem.getStartOffset();
        int lineEnd = lineElem.getEndOffset();

        String result = "";

        try {
            result = consoleTextPane.getDocument().getText(lineStart, lineEnd - lineStart);
        } catch (BadLocationException ex) {
            System.err.println("wrong offset");
        }

        return result;
    }

    /**
     * Parses command with parameters from current line.
     *
     * @param line line to parse command from
     * @return command with parameters
     */
    private String getCurrentCommand(String line) {
        String result = line;

        result = result.startsWith(console.getPrompt()) ? result.substring(console.getPrompt().length()) : result;
        result = result.endsWith("\n") ? result.substring(0, result.length() - 1) : result;
        result = result.equals(console.getPrompt()) ? "" : result;
        return result.trim();
    }

    /**
     * Prints new line with given string to the console.
     *
     * @param line line to print
     * @param color
     * @param withoutPrompt
     */
    @Override
    public void println(String line, Color color, boolean withoutPrompt) {
        if (line != null && !line.trim().isEmpty()) {
            print(line + "\n", color);
        }
        if (!withoutPrompt) {
            print(console.getPrompt(), Color.BLACK);
        }
    }

    /**
     * Prints new line with given string to the console. A promt is printed on
     * the new line.
     *
     * @param line line to print
     * @param color
     */
    @Override
    public void println(String line, Color color) {
        println(line, color, false);
    }

    /**
     * Appends given string to the end of current line.
     *
     * @param string
     * @param color
     */
    @Override
    public void print(String string, Color color) {
        appendConsoleText(string, color);
        caretBoundary = consoleTextPane.getText().length();
    }
    
    private void appendConsoleText(String string, Color color) {
        StyleContext sc = StyleContext.getDefaultStyleContext();
        AttributeSet aset = sc.addAttribute(SimpleAttributeSet.EMPTY, StyleConstants.Foreground, color.toColor());

        int len = consoleTextPane.getDocument().getLength();
        consoleTextPane.setCaretPosition(len);
        consoleTextPane.setCharacterAttributes(aset, false);
        consoleTextPane.replaceSelection(string);
    }

    /**
     * Completes line using given string. Same substring must be found at the
     * end of current command and on the start of {@code toComplete}.
     *
     * @param toComplete string to complete command with
     */
    private void complete(String toComplete) {
        String line = getCurrentLine().trim();
        int base = 1;
        int i = -1;
        while ((line.length() > base) && (toComplete.length() > base)) {
            if (line.endsWith(toComplete.substring(0, base))) {
                i = base;
                break;
            }
            base++;
        }

        if (i != -1) {
            appendConsoleText(toComplete.substring(i, toComplete.length()), Color.BLACK);
        }
    }

    /**
     * Replaces actual command typed to console with given string.
     *
     * @param toReplaceWith string to replace command with
     */
    private void replaceCmd(String toReplaceWith) {
        try {
            int pos = caretBoundary;
            consoleTextPane.getDocument().remove(pos, consoleTextPane.getDocument().getLength() - pos);
            consoleTextPane.getDocument().insertString(pos, toReplaceWith, null);
        } catch (BadLocationException ex) {
            // nothing
        }
    }

    /**
     * Sets caret to default position, i.e., right after prompt.
     */
    private void setCaretToDefaultPosition() {
        int end = consoleTextPane.getDocument().getLength();
        consoleTextPane.setCaretPosition(Math.min(caretBoundary, end));
    }

    private void setCaretToEnd() {
        int pos = consoleTextPane.getDocument().getLength();
        consoleTextPane.setCaretPosition(pos);
    }

    private void showPossibilities(List<String> pos) {
        if (pos.size() <= 1) {
            complete(pos.isEmpty() ? "" : pos.get(0));
        } else {
            String cmd = getCurrentCommand(getCurrentLine());
            StringBuilder sb = new StringBuilder();
            String delimiter = "";
            //toWrite.append("\n");
            for (String s : pos) {
                sb.append(delimiter);
                sb.append(s);
                delimiter = " ";
            }
            println("\n" + sb.toString(), Color.BLUE);
            appendConsoleText(cmd, Color.BLACK);
        }
    }

    private void resetHistoryCounter() {
        historyCounter = HISTORY_COUNTER_DEF;
    }
    
    private String getConsoleText(int start, int end) {
        try {
            return consoleTextPane.getText(start, end - start);
        } catch (BadLocationException ex) {
            log.error(ex);
            return "";
        }
    }

    private void clearCommand() {
        replaceCmd("");
        resetHistoryCounter();
    }
    
    private void executeCommand(String command) {
        if (!command.isEmpty()) {
            Command.Status status = console.run(command, this);
            if (status == Command.Status.RUNNING) {
                // free EDT but prevent input
                consoleTextPane.setEditable(false);
            }
        } else {
            // empty command, print prompt
            print(console.getPrompt(), Color.BLACK);
        }
    }
    
    private void pasteInput(String text) {
        String[] lines = text.split("\n", -1);
        // execute newlined lines
        for (int i = 0; i < lines.length - 1; i++) {
            String line = lines[i].trim();
            println(line, Color.BLACK, true);
            executeCommand(line);
        }
        // paste last line if not empty
        String lastLine = lines[lines.length - 1].trim();
        if (!lastLine.isEmpty()) {
            try {
                consoleTextPane.getDocument().insertString(consoleTextPane.getCaretPosition(), lastLine, null);
            } catch (BadLocationException ex) {
                // nothing
            }
        }
    }
    
    private boolean deleteHighlightedInput() {
        Highlighter highlighter = consoleTextPane.getHighlighter();
        
        if (highlightTag != null) {
            Highlighter.Highlight highlight = highlighter.getHighlights()[0];
            // get input only selection
            int start = Math.max(caretBoundary, highlight.getStartOffset());
            int end = Math.max(caretBoundary, highlight.getEndOffset());
            try {
                consoleTextPane.getDocument().remove(start, end - start);
                // delete selection
                highlighter.removeHighlight(highlightTag);
                highlightTag = null;
            } catch (BadLocationException ex) {
                // should not happen
            }
            return true;
        }
        
        return false;
    }
    
    private void startOrUpdateKeyboardSelection(boolean forward) {
        Highlighter highlighter = consoleTextPane.getHighlighter();
        
        // reset selection if needed
        int dir = forward ? 1 : -1;
        if (resetHightlight) {
            highlightStart = consoleTextPane.getCaretPosition();
            if (!forward) {
                highlightStart++;
            }
            highlightEnd = highlightStart;
        }
        
        // update selection
        highlightEnd += dir;
        boolean clamped = false;
        if (highlightEnd < 0 || highlightEnd > consoleTextPane.getText().length()) {
            highlightEnd = Math.max(0, highlightEnd);
            highlightEnd = Math.min(highlightEnd, consoleTextPane.getText().length());
            clamped = true;
        }
        
        if (!resetHightlight && clamped) {
            return;
        }
        resetHightlight = false;
        
        int start = highlightStart;
        int end = highlightEnd;
        // switch start, end if needed
        if (highlightEnd < highlightStart) {
            start = highlightEnd;
            end = highlightStart;
        }
        
        // set highlight
        try {
            if (highlightTag != null) {
                highlighter.changeHighlight(highlightTag, start, end);
            } else {
                highlightTag = highlighter.addHighlight(start, end, highlightPainter);
            }
        } catch (BadLocationException ex) {
            // should not happen
        }
    }
    
    private void clearConsole() {
        // clear console text
        consoleTextPane.setText(console.getPrompt());
        caretBoundary = console.getPrompt().length();
        setCaretToEnd();
        
        // clear executed commands
        console.clearExecutedCommands();
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jToolBar1 = new javax.swing.JToolBar();
        runScriptButton = new javax.swing.JButton();
        exportScriptButton = new javax.swing.JButton();
        clearConsoleButton = new javax.swing.JButton();
        jScrollPane1 = new javax.swing.JScrollPane();
        consoleTextPane = new javax.swing.JTextPane();

        jToolBar1.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jToolBar1.setFloatable(false);
        jToolBar1.setOrientation(javax.swing.SwingConstants.VERTICAL);
        jToolBar1.setRollover(true);
        jToolBar1.setFocusable(false);
        jToolBar1.setMargin(new java.awt.Insets(0, 0, 0, 2));

        runScriptButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/caversoft/console/gui/run.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(runScriptButton, org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.runScriptButton.text")); // NOI18N
        runScriptButton.setToolTipText(org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.runScriptButton.toolTipText")); // NOI18N
        runScriptButton.setFocusable(false);
        runScriptButton.setMaximumSize(new java.awt.Dimension(25, 25));
        runScriptButton.setMinimumSize(new java.awt.Dimension(25, 25));
        runScriptButton.setPreferredSize(new java.awt.Dimension(25, 25));
        runScriptButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                runScriptButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(runScriptButton);

        exportScriptButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/caversoft/console/gui/save.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(exportScriptButton, org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.exportScriptButton.text")); // NOI18N
        exportScriptButton.setToolTipText(org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.exportScriptButton.toolTipText")); // NOI18N
        exportScriptButton.setFocusable(false);
        exportScriptButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        exportScriptButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        exportScriptButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exportScriptButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(exportScriptButton);

        clearConsoleButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/caversoft/console/gui/clean.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(clearConsoleButton, org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.clearConsoleButton.text")); // NOI18N
        clearConsoleButton.setToolTipText(org.openide.util.NbBundle.getMessage(ConsoleTopComponent.class, "ConsoleTopComponent.clearConsoleButton.toolTipText")); // NOI18N
        clearConsoleButton.setFocusable(false);
        clearConsoleButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        clearConsoleButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        clearConsoleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clearConsoleButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(clearConsoleButton);

        consoleTextPane.setFont(new java.awt.Font("Monospaced", 0, 11)); // NOI18N
        consoleTextPane.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseDragged(java.awt.event.MouseEvent evt) {
                consoleTextPaneMouseDragged(evt);
            }
        });
        consoleTextPane.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                consoleTextPaneMousePressed(evt);
            }
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                consoleTextPaneMouseClicked(evt);
            }
        });
        consoleTextPane.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyTyped(java.awt.event.KeyEvent evt) {
                consoleTextPaneKeyTyped(evt);
            }
            public void keyPressed(java.awt.event.KeyEvent evt) {
                consoleTextPaneKeyPressed(evt);
            }
        });
        jScrollPane1.setViewportView(consoleTextPane);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addComponent(jToolBar1, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 634, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jToolBar1, javax.swing.GroupLayout.DEFAULT_SIZE, 171, Short.MAX_VALUE)
            .addComponent(jScrollPane1)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void runScriptButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_runScriptButtonActionPerformed
        new CaverScriptRunAction(this).actionPerformed(evt);
    }//GEN-LAST:event_runScriptButtonActionPerformed

    private void clearConsoleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clearConsoleButtonActionPerformed
        clearConsole();
    }//GEN-LAST:event_clearConsoleButtonActionPerformed

    private void consoleTextPaneKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_consoleTextPaneKeyPressed
        String command = getCurrentCommand(getCurrentLine());

        // TODO AJ: what is meant by this?
        if (consoleTextPane.getCaret().getMark() != consoleTextPane.getCaret().getDot()) {
            evt.consume();
        }
        
        // disable input when running command
        if (console.isRunning()) {
            evt.consume();
            return;
        }
        
        switch (evt.getKeyCode()) {
            case KeyEvent.VK_TAB:
                evt.consume();
                showPossibilities(console.complete(command));
                break;
            case KeyEvent.VK_ENTER:
                evt.consume();
                print("\n", Color.BLACK);
                executeCommand(command);
                break;
            case KeyEvent.VK_BACK_SPACE: // do not allow to delete prompt
                if (consoleTextPane.getCaretPosition() <= caretBoundary) {
                    evt.consume();
                }
                if (deleteHighlightedInput()) { // delete portion of input
                    evt.consume();
                }
                break;
            case KeyEvent.VK_DELETE: // delete portion of input
                if (deleteHighlightedInput()) { // delete portion of input
                    evt.consume();
                }
                break;
            case KeyEvent.VK_UP: // command line history
                evt.consume();
                if (historyCounter < (console.getHistorySize() - 1)) {
                    historyCounter++;
                    replaceCmd(console.getCommandFromHistory(historyCounter));
                    setCaretToEnd();
                }
                break;
            case KeyEvent.VK_DOWN: // command line history
                evt.consume();
                if (historyCounter > 0) {
                    historyCounter--;
                    replaceCmd(console.getCommandFromHistory(historyCounter));
                } else {
                    clearCommand();
                }
                break;
            case KeyEvent.VK_SHIFT: // mark that new keyboard selection may start
                resetHightlight = true;
                break;
            case KeyEvent.VK_LEFT: 
                if (evt.isShiftDown()) { // perform keyboard selection
                    startOrUpdateKeyboardSelection(false);
                    evt.consume();
                } else if (consoleTextPane.getCaretPosition() <= caretBoundary) { // do not allow to move caret behind prompt
                    evt.consume();
                }
                break;
            case KeyEvent.VK_RIGHT:
                if (evt.isShiftDown()) { // perform keyboard selection
                    startOrUpdateKeyboardSelection(true);
                    evt.consume();
                }
                break;
            case KeyEvent.VK_HOME:
                setCaretToDefaultPosition();
                evt.consume();
                break;
        }
    }//GEN-LAST:event_consoleTextPaneKeyPressed

    private void consoleTextPaneKeyTyped(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_consoleTextPaneKeyTyped
        // if caret is ahead of last prompt and any key is typed, then ignore action
        if (consoleTextPane.getCaretPosition() < caretBoundary) {
            evt.consume();
        }
    }//GEN-LAST:event_consoleTextPaneKeyTyped

    private void consoleTextPaneMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_consoleTextPaneMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (highlightTag != null) {
                // clear previous highlight
                Highlighter highlighter = consoleTextPane.getHighlighter();
                highlighter.removeHighlight(highlightTag);
                highlightTag = null;
            }
            // prepare new highlight
            highlightStart = consoleTextPane.viewToModel(evt.getPoint());
        } else if (evt.getButton() == MouseEvent.BUTTON2) {
            // paste from highlight or from clipboard
            try {
                String text = null;
                if (highlightTag != null) {
                    Highlighter highlighter = consoleTextPane.getHighlighter();
                    Highlighter.Highlight highlight = highlighter.getHighlights()[0];
                    int length = highlight.getEndOffset() - highlight.getStartOffset();
                    text = consoleTextPane.getText(highlight.getStartOffset(), length);
                } else {
                    Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                    if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                        text = (String) clipboard.getData(DataFlavor.stringFlavor);
                    }
                }
                if (text != null) {
                    pasteInput(text);
                }
            } catch (BadLocationException | UnsupportedFlavorException | IOException ex) {
                // nothing
            }
        }
    }//GEN-LAST:event_consoleTextPaneMousePressed

    private void consoleTextPaneMouseDragged(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_consoleTextPaneMouseDragged
        if (!SwingUtilities.isLeftMouseButton(evt)) {
            return;
        }
        int pos = consoleTextPane.viewToModel(evt.getPoint());
        if (pos == highlightStart) {
            return;
        }
        // swhich order
        int start = highlightStart;
        int end = pos;
        if (start > end) {
            start = pos;
            end = highlightStart;
        }
        try {
            Highlighter highlighter = consoleTextPane.getHighlighter();
            if (highlightTag == null) {
                highlightTag = highlighter.addHighlight(start, end, highlightPainter);
            } else {
                highlighter.changeHighlight(highlightTag, start, end);
            }
        } catch (BadLocationException ex) {
            // nothing
        }
    }//GEN-LAST:event_consoleTextPaneMouseDragged

    private void consoleTextPaneMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_consoleTextPaneMouseClicked
        if (SwingUtilities.isLeftMouseButton(evt) && evt.getClickCount() == 2) {
            int pos = consoleTextPane.viewToModel(evt.getPoint());
            try {
                int start = Utilities.getWordStart(consoleTextPane, pos);
                int end = Utilities.getWordEnd(consoleTextPane, pos);
                Highlighter highlighter = consoleTextPane.getHighlighter();
                if (highlightTag != null) {
                    highlighter.changeHighlight(highlightTag, start, end);
                } else {
                    highlightTag = highlighter.addHighlight(start, end, highlightPainter);
                }
            } catch (BadLocationException ex) {
                // nothing
            }
        }
    }//GEN-LAST:event_consoleTextPaneMouseClicked

    private void exportScriptButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exportScriptButtonActionPerformed
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        
        FileFilter filter = new FileNameExtensionFilter("CAVER Analyst Script (.cas)", "cas");
        JFileChooser chooser = new JFileChooser((String) configuration.getParameter(Configuration.PARAM_SCRIPT_DIR));
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setDialogTitle("Select CAVER Analyst Script File...");
        chooser.addChoosableFileFilter(filter);
        chooser.setFileFilter(filter);

        int result = chooser.showSaveDialog(null);
        if (result == JFileChooser.APPROVE_OPTION) {
            StringBuilder sb = new StringBuilder();
            // TODO remove
//            String[] lines = consoleTextPane.getText().split("\n");
//            for (String line : lines) {
//                int prompt = line.indexOf(Console.PROMPT);
//                if (prompt < 0) {
//                    continue;
//                }
//                
//                String command = line.substring(prompt + Console.PROMPT.length());
//                sb.append(command).append(System.lineSeparator());
//            }
            for (String command : console.getExecutedCommands()) {
                sb.append(command).append(System.lineSeparator());
            }
            
            String filename = chooser.getSelectedFile().getName();
            String ext = FilenameUtils.getExtension(filename);
            if (filter.equals(chooser.getFileFilter()) && ext.isEmpty()) {
                // add extension
                filename = filename + ".cas";
            }
            
            try {
                File file = new File(chooser.getSelectedFile().getParent(), filename);
                FileOutputStream fos = new FileOutputStream(file);
                IOUtils.write(sb, fos, StandardCharsets.US_ASCII);
                fos.close();
            } catch (IOException ex) {
                log.error("Failed to write CAVER Analyst script to file " + chooser.getSelectedFile(), ex);
            }
        }
        
        configuration.setParameter(Configuration.PARAM_SCRIPT_DIR, chooser.getCurrentDirectory().getAbsolutePath());
    }//GEN-LAST:event_exportScriptButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton clearConsoleButton;
    private javax.swing.JTextPane consoleTextPane;
    private javax.swing.JButton exportScriptButton;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JToolBar jToolBar1;
    private javax.swing.JButton runScriptButton;
    // End of variables declaration//GEN-END:variables

    @Override
    protected void componentOpened() {
        clearConsole();
    }

    void writeProperties(java.util.Properties p) {
        // nothing
    }

    void readProperties(java.util.Properties p) {
        // nothing
    }

    /**
     * Callback function called after a command is finished.
     *
     * @param result command result
     * @param color
     */
    @Override
    public void finish(String result, Color color) {
        resetHistoryCounter();
        // enable input
        consoleTextPane.setEditable(true);
        // print output and prompt
        println(result, color);
        setCaretToEnd();
    }
    
}
