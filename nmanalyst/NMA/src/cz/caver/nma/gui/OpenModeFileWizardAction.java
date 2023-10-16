package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.nma.loader.ModeFileFormat;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import java.awt.Dialog;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Map;
import org.openide.DialogDisplayer;
import org.openide.WizardDescriptor;
import org.openide.awt.*;
import org.openide.util.Lookup;

/**
 * Action for triggering the structure opening wizard.
 */
@ActionID(category = "File", id = "cz.caver.gui.structure.OpenStructureFileWizardAction")
public final class OpenModeFileWizardAction implements ActionListener {

    private static final Log log = new Log(Functions.class);

    @Override
    public void actionPerformed(ActionEvent e) {
        showOpenWizard(null);
    }

    public static void showOpenWizard(File[] pdbFiles) {
        OpenModeWizardIterator wizardIterator = new OpenModeWizardIterator();
        if (pdbFiles != null) {
            // forward to WEBNMA panel
            wizardIterator.nextPanel(ModeFileFormat.WEBNMA);
        }

        @SuppressWarnings("unchecked")
        WizardDescriptor wizardDescriptor = new WizardDescriptor(wizardIterator);
        // {0} will be replaced by WizardDescriptor.Panel.getComponent().getName()
        // {1} will be replaced by WizardDescriptor.Iterator.name()
        wizardDescriptor.setTitleFormat(new MessageFormat("{0} ({1})"));
        wizardDescriptor.setTitle("Open Molecular Dynamics");
        //wizardDescriptor.setOptions(options);
        //wizardDescriptor.putProperty(WizardDescriptor., Boolean.FALSE);
        wizardDescriptor.putProperty(OpenModeWizardPanel.SELECTED_FILES, pdbFiles);

        Dialog dialog = DialogDisplayer.getDefault().createDialog(wizardDescriptor);
        dialog.setVisible(true);
        dialog.toFront();

        boolean cancelled = wizardDescriptor.getValue() != WizardDescriptor.FINISH_OPTION;
        if (!cancelled) {
            File[] files = (File[]) wizardDescriptor.getProperty(OpenModeWizardPanel.SELECTED_FILES);
            Map<Map.Entry<Integer, File>, Structure> fileStructMap = (Map<Map.Entry<Integer, File>, Structure>) wizardDescriptor.getProperty(OpenModeWizardPanel.SELECTED_FILE_STRUCT_MAP);
            File topologyFile = files[0];
            File[] trajectoryFiles = Arrays.copyOfRange(files, 1, files.length);
            ModeFileFormat format = (ModeFileFormat) wizardDescriptor.getProperty(OpenModeWizardPanel.FORMAT);
            Object o = wizardDescriptor.getProperty(OpenModeWizardPanelWEBNMA.DYNAMICS);

            boolean dynamic = true;
            if (o != null) {
                // for WEBNMAs is selected otherwise is null
                dynamic = (Boolean) o;
            }

            if (format == ModeFileFormat.WEBNMA && !dynamic) {
                NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
                for (Map.Entry<Map.Entry<Integer, File>, Structure> f : fileStructMap.entrySet()) {
                    // Invoke the computation
                    nmaController.loadNormalModesAsync(f.getValue(), f.getKey().getValue(), result -> {
                        /*setNmaListSelWholeModeRangeSync();

                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                if (!nmaListSelModel.isEmpty()) {
                    log.log(SeverityLevel.WARN, "importButtonActionPerformed");
                    nmaController.setActiveNmaListSelMapByStruct(result.getStructure(), nmaListSelContent);
                }
                // re-enable all GUI components
                               WindowManager.getDefault().invokeWhenUIReady(() -> {
                setGUIEnabled(true, false, false);
                });*/
                    });
                }
            }
            /*else if (format == ModeFileFormat.WEBNMA && trajectoryFiles.length == 0) {
                // load dynamics from single WEBNMA
                lc.loadDynamicsFromWEBNMA(topologyFile);
            } else {
                lc.loadDynamics(topologyFile, trajectoryFiles, format);
            }*/
        }
    }

}
