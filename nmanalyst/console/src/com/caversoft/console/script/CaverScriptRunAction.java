package com.caversoft.console.script;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.console.gui.ConsoleTopComponent;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 * CAVER script run action implementation.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CaverScriptRunAction implements ActionListener {

    private ConsoleTopComponent ctc;

    public CaverScriptRunAction(ConsoleTopComponent ctc) {
        this.ctc = ctc;
    }
    
    @Override
    public void actionPerformed(ActionEvent e) {
        Configuration conf = Lookup.getDefault().lookup(Configuration.class);
        
        JFileChooser fc = new JFileChooser((String) conf.getParameter(Configuration.PARAM_SCRIPT_DIR));
        fc.setMultiSelectionEnabled(true);
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fc.setDialogTitle("Select CAVER Analyst Script File...");
        fc.addChoosableFileFilter(new FileNameExtensionFilter("CAVER Analyst Script (.cas)", "cas"));

        if (fc.showDialog(null, "Select") == JFileChooser.APPROVE_OPTION) {
            try {
                CaverScript cs = CaverScriptParser.parse(fc.getSelectedFile());
                // run, start at new line
                ctc.print("\n", Color.BLACK);
                CaverScriptProcessor.runScript(cs);
            } catch (CaverScriptParsingException ex) {
                Exceptions.printStackTrace(ex);
            } catch (Exception ex) {
                Exceptions.printStackTrace(ex);
            }
        }
        
        conf.setParameter(Configuration.PARAM_SCRIPT_DIR, fc.getCurrentDirectory().getAbsolutePath());
    }
    
}
