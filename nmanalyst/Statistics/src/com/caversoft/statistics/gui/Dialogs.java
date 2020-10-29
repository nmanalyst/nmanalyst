package com.caversoft.statistics.gui;

import java.io.File;
import javax.swing.JOptionPane;

/**
 * This class encapsulates common statistics dialogs.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Dialogs {
    
    /**
     * Show a dialog asking whether to compute bottlenecks.csv statistics file
     * or not.
     * 
     * @param bottlenecks
     * 
     * @return {@code true} if the user wants to compute bottlenecks.csv,
     *   {@code false} otherwise
     */
    public static boolean showComputeBottlenecksDialog(File bottlenecks) {
        return JOptionPane.showConfirmDialog(
                null,
                String.format("The file '%s' doesn't exist! Do you want to compute it?", bottlenecks.getAbsolutePath()),
                "Statistics",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    
}
