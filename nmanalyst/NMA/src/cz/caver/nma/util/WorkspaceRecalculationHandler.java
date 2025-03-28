package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.CompletableFuture;

/**
 * Handler for recalculating workspace data when loading fails. This provides a
 * fallback mechanism to recreate data that couldn't be loaded.
 */
public class WorkspaceRecalculationHandler {

    private static final Log LOG = new Log(Functions.class);

    /**
     * Shows a dialog asking if the user wants to recalculate missing data.
     *
     * @param structureName The structure name
     * @param dataType The type of data (e.g., "normal modes", "correlations")
     * @return True if the user wants to recalculate, false otherwise
     */
    public static boolean confirmRecalculation(String structureName, String dataType) {
        String message = "Unable to load " + dataType + " data for structure " + structureName + ".\n\n"
                + "Would you like to recalculate this data?\n"
                + "Note: This may take some time depending on the structure size.";

        NotifyDescriptor nd = new NotifyDescriptor.Confirmation(
                message,
                "Recalculate Missing Data",
                NotifyDescriptor.YES_NO_OPTION);

        Object result = DialogDisplayer.getDefault().notify(nd);
        return result == NotifyDescriptor.YES_OPTION;
    }

    /**
     * Shows a progress dialog for recalculation.
     *
     * @param message The progress message
     * @param future The future to track
     */
    public static void showRecalculationProgress(String message, CompletableFuture<?> future) {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);

        JLabel messageLabel = new JLabel(message);
        JButton cancelButton = new JButton("Cancel");

        panel.add(messageLabel, BorderLayout.NORTH);
        panel.add(progressBar, BorderLayout.CENTER);
        panel.add(cancelButton, BorderLayout.SOUTH);

        DialogDescriptor descriptor = new DialogDescriptor(
                panel,
                "Recalculating Data",
                true,
                new Object[]{},
                null,
                DialogDescriptor.DEFAULT_ALIGN,
                null,
                null);

        Dialog dialog = DialogDisplayer.getDefault().createDialog(descriptor);

        cancelButton.addActionListener((ActionEvent e) -> {
            future.cancel(true);
            dialog.dispose();
        });

        // Close the dialog when the future completes
        future.whenComplete((result, ex) -> {
            SwingUtilities.invokeLater(() -> {
                dialog.dispose();

                if (ex != null) {
                    // Show error dialog
                    NotifyDescriptor errorND = new NotifyDescriptor.Message(
                            "Error during recalculation: " + ex.getMessage(),
                            NotifyDescriptor.ERROR_MESSAGE);
                    DialogDisplayer.getDefault().notify(errorND);
                }
            });
        });

        // Show the dialog
        dialog.setVisible(true);
    }

    /**
     * Recalculates normal modes for a structure.
     *
     * @param structure The structure
     * @return A future that completes when recalculation is done
     */
    public static CompletableFuture<NMAResult> recalculateNormalModes(Structure structure) {
        CompletableFuture<NMAResult> future = new CompletableFuture<>();

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            future.completeExceptionally(new IllegalStateException("NMAController not found"));
            return future;
        }

        try {
            // Start normal mode computation
            controller.computeNormalModesAsync(structure, result -> {
                future.complete(result);
            });

            return future;
        } catch (Exception e) {
            future.completeExceptionally(e);
            return future;
        }
    }

    /**
     * Recalculates correlations for a structure.
     *
     * @param structure The structure
     * @return A future that completes when recalculation is done
     */
    public static CompletableFuture<Boolean> recalculateCorrelations(Structure structure) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            future.completeExceptionally(new IllegalStateException("NMAController not found"));
            return future;
        }

        try {
            controller.computeCorrelations(
                    new HashSet(Arrays.asList(structure)),
                    () -> future.complete(true));

            return future;
        } catch (Exception e) {
            future.completeExceptionally(e);
            return future;
        }
    }

    /**
     * Recalculates fluctuations for a structure.
     *
     * @param structure The structure
     * @return A future that completes when recalculation is done
     */
    public static CompletableFuture<Boolean> recalculateFluctuations(Structure structure) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            future.completeExceptionally(new IllegalStateException("NMAController not found"));
            return future;
        }

        try {
            controller.computeFluctuationsAsync(structure)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            future.completeExceptionally(ex);
                        } else {
                            future.complete(true);
                        }
                    });

            return future;
        } catch (Exception e) {
            future.completeExceptionally(e);
            return future;
        }
    }
}
