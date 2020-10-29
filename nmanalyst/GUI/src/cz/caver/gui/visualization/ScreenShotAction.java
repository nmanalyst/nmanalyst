package cz.caver.gui.visualization;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.ImageIcon;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

@ActionID(category = "View", id = "cz.caver.gui.visualization.ScreenShotAction")
@ActionRegistration(iconBase = "resources/screenshot.png", displayName = "Screen Capture")
@ActionReferences({
    @ActionReference(path = "Toolbars/Tools", position = 20)
})
public final class ScreenShotAction implements ActionListener {

    //private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    //private SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);

    @Override
    public void actionPerformed(ActionEvent e) {
        
        ScreenshotDialog dlg = new ScreenshotDialog(null, true);
        dlg.setIconImage(new ImageIcon("resources/caver_icon.png").getImage());
        dlg.setTitle("Screenshot");               
        
        dlg.setVisible(true);
        
        
//        JFileChooser chooser = (settingsController.getPathToScreen() == null)
//                ? new JFileChooser()
//                : new JFileChooser(settingsController.getPathToScreen());
//        FileNameExtensionFilter filter = new FileNameExtensionFilter("BMP - Windows Bitmap (*.bmp)", "bmp");
//        chooser.setFileFilter(filter);
//        filter = new FileNameExtensionFilter("JPG - JPEG Bitmap (*.jpg)", "jpg");
//        chooser.setFileFilter(filter);
//        filter = new FileNameExtensionFilter("PNG - Portable Network Graphics (*.png)", "png");
//        chooser.setFileFilter(filter);
//
//        Boolean end = false;
//        Boolean success = false;
//
//        while (!end) {
//            if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
//                end = true;
//            } else {
//                // validity of the selected output path has to be checked
//                if ((chooser.getCurrentDirectory().isDirectory()) && (chooser.getCurrentDirectory().canWrite())) {
//                    if (!chooser.getSelectedFile().exists()) {
//                        success = true;
//                        break;
//                    } else {
//                        QuestionDialog qd = new QuestionDialog(WindowManager.getDefault().getMainWindow(), true, "File already exists, do you wish to overwrite?");
//                        qd.setVisible(true);
//                        if (qd.getReturnStatus() > 0) {
//                            success = true;
//                            break;
//                        }
//                    }
//                } else {
//                    JOptionPane.showMessageDialog(chooser, "Error saving screenshot! Output path is invalid or cannot write to chosen directory.", "Error", JOptionPane.ERROR_MESSAGE);
//                }
//            }
//        }
//
//        if (success) {
//            settingsController.setPathToScreen(chooser.getCurrentDirectory().getAbsolutePath());
//            // visualisation window dimensions are determined
//            TopComponent tc = WindowManager.getDefault().findTopComponent("VisualizationTopComponent");
//            renderManager.requestScreenshot(chooser.getSelectedFile(), ((FileNameExtensionFilter) chooser.getFileFilter()).getExtensions()[0], tc.getSize().width, tc.getSize().height);
//            renderManager.refresh();
//        }
    }
}
