package cz.caver.nma.gui;

import cz.caver.nma.util.DefaultPathConfigurationProvider;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Configuration panel for managing path mappings.
 * This provides a user interface for viewing and editing path mappings.
 */
public class PathMappingConfigurationPanel extends JPanel {
    
    private final DefaultPathConfigurationProvider configProvider;
    private final JTable mappingsTable;
    private final DefaultTableModel tableModel;
    private final JTextField windowsPathField;
    private final JTextField macOSPathField;
    private final JTextField baseDirField;
    private boolean modified = false;
    
    /**
     * Creates a new PathMappingConfigurationPanel.
     */
    public PathMappingConfigurationPanel() {
        configProvider = Lookup.getDefault().lookup(DefaultPathConfigurationProvider.class);
        
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        
        // Create mappings table
        String[] columnNames = {"Windows Path", "macOS Path"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
        mappingsTable = new JTable(tableModel);
        mappingsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        mappingsTable.getTableHeader().setReorderingAllowed(false);
        
        JScrollPane tableScrollPane = new JScrollPane(mappingsTable);
        tableScrollPane.setPreferredSize(new Dimension(600, 200));
        
        // Create form for adding mappings
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Add Mapping"));
        
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(5, 5, 5, 5);
        
        formPanel.add(new JLabel("Windows Path:"), c);
        
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1.0;
        windowsPathField = new JTextField(30);
        formPanel.add(windowsPathField, c);
        
        c.gridx = 2;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0.0;
        JButton windowsBrowseButton = new JButton("Browse...");
        windowsBrowseButton.addActionListener((ActionEvent e) -> browseForPath(windowsPathField));
        formPanel.add(windowsBrowseButton, c);
        
        c.gridx = 0;
        c.gridy = 1;
        formPanel.add(new JLabel("macOS Path:"), c);
        
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1.0;
        macOSPathField = new JTextField(30);
        formPanel.add(macOSPathField, c);
        
        c.gridx = 2;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0.0;
        JButton macOSBrowseButton = new JButton("Browse...");
        macOSBrowseButton.addActionListener((ActionEvent e) -> browseForPath(macOSPathField));
        formPanel.add(macOSBrowseButton, c);
        
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 3;
        c.fill = GridBagConstraints.HORIZONTAL;
        JButton addMappingButton = new JButton("Add Mapping");
        addMappingButton.addActionListener((ActionEvent e) -> addMapping());
        formPanel.add(addMappingButton, c);
        
        // Create form for adding base directories
        JPanel baseDirPanel = new JPanel(new GridBagLayout());
        baseDirPanel.setBorder(BorderFactory.createTitledBorder("Add Base Directory"));
        
        c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(5, 5, 5, 5);
        
        baseDirPanel.add(new JLabel("Directory:"), c);
        
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1.0;
        baseDirField = new JTextField(30);
        baseDirPanel.add(baseDirField, c);
        
        c.gridx = 2;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0.0;
        JButton baseDirBrowseButton = new JButton("Browse...");
        baseDirBrowseButton.addActionListener((ActionEvent e) -> browseForDirectory(baseDirField));
        baseDirPanel.add(baseDirBrowseButton, c);
        
        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 3;
        c.fill = GridBagConstraints.HORIZONTAL;
        JButton addBaseDirButton = new JButton("Add Base Directory");
        addBaseDirButton.addActionListener((ActionEvent e) -> addBaseDirectory());
        baseDirPanel.add(addBaseDirButton, c);
        
        // Create button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        
        JButton removeButton = new JButton("Remove Selected");
        removeButton.addActionListener((ActionEvent e) -> removeMapping());
        buttonPanel.add(removeButton);
        
        JButton clearButton = new JButton("Clear All");
        clearButton.addActionListener((ActionEvent e) -> clearMappings());
        buttonPanel.add(clearButton);
        
        // Add document listeners to track changes
        DocumentListener changeListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                modified = true;
            }
            
            @Override
            public void removeUpdate(DocumentEvent e) {
                modified = true;
            }
            
            @Override
            public void changedUpdate(DocumentEvent e) {
                modified = true;
            }
        };
        
        windowsPathField.getDocument().addDocumentListener(changeListener);
        macOSPathField.getDocument().addDocumentListener(changeListener);
        baseDirField.getDocument().addDocumentListener(changeListener);
        
        // Combine panels
        JPanel formMasterPanel = new JPanel(new BorderLayout());
        formMasterPanel.add(formPanel, BorderLayout.NORTH);
        formMasterPanel.add(baseDirPanel, BorderLayout.CENTER);
        
        // Add components to main panel
        add(new JLabel("Path Mappings:"), BorderLayout.NORTH);
        add(tableScrollPane, BorderLayout.CENTER);
        add(formMasterPanel, BorderLayout.SOUTH);
        add(buttonPanel, BorderLayout.SOUTH);
        
        // Load existing mappings
        loadMappings();
    }
    
    /**
     * Loads mappings from the configuration provider.
     */
    private void loadMappings() {
        if (configProvider == null) {
            return;
        }
        
        // Clear existing rows
        tableModel.setRowCount(0);
        
        // Add Windows to macOS mappings
        for (String windowsPath : configProvider.getWindowsRootDirectories()) {
            String macOSPath = configProvider.mapWindowsPathToMacOS(windowsPath);
            if (macOSPath != null) {
                tableModel.addRow(new Object[]{windowsPath, macOSPath});
            }
        }
        
        // Add macOS to Windows mappings
        for (String macOSPath : configProvider.getMacOSRootDirectories()) {
            String windowsPath = configProvider.mapMacOSPathToWindows(macOSPath);
            if (windowsPath != null) {
                boolean exists = false;
                
                // Check if this mapping already exists
                for (int i = 0; i < tableModel.getRowCount(); i++) {
                    if (tableModel.getValueAt(i, 0).equals(windowsPath) 
                            && tableModel.getValueAt(i, 1).equals(macOSPath)) {
                        exists = true;
                        break;
                    }
                }
                
                if (!exists) {
                    tableModel.addRow(new Object[]{windowsPath, macOSPath});
                }
            }
        }
    }
    
    /**
     * Adds a mapping to the configuration.
     */
    private void addMapping() {
        String windowsPath = windowsPathField.getText().trim();
        String macOSPath = macOSPathField.getText().trim();
        
        if (windowsPath.isEmpty() || macOSPath.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Both Windows and macOS paths must be specified.",
                    "Validation Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        // Check if this mapping already exists
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            if (tableModel.getValueAt(i, 0).equals(windowsPath) 
                    && tableModel.getValueAt(i, 1).equals(macOSPath)) {
                JOptionPane.showMessageDialog(
                        this,
                        "This mapping already exists.",
                        "Duplicate Mapping",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        
        // Add to config provider
        if (configProvider != null) {
            configProvider.addWindowsToMacOSMapping(windowsPath, macOSPath);
            configProvider.addMacOSToWindowsMapping(macOSPath, windowsPath);
        }
        
        // Add to table
        tableModel.addRow(new Object[]{windowsPath, macOSPath});
        
        // Clear fields
        windowsPathField.setText("");
        macOSPathField.setText("");
        
        modified = true;
    }
    
    /**
     * Adds a base directory to the configuration.
     */
    private void addBaseDirectory() {
        String baseDir = baseDirField.getText().trim();
        
        if (baseDir.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Base directory must be specified.",
                    "Validation Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        File dirFile = new File(baseDir);
        if (!dirFile.exists() || !dirFile.isDirectory()) {
            JOptionPane.showMessageDialog(
                    this,
                    "The specified path does not exist or is not a directory.",
                    "Validation Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        // Add to config provider
        if (configProvider != null) {
            configProvider.addCustomBaseDirectory(dirFile);
        }
        
        // Clear field
        baseDirField.setText("");
        
        modified = true;
        
        JOptionPane.showMessageDialog(
                this,
                "Base directory added: " + baseDir,
                "Base Directory Added",
                JOptionPane.INFORMATION_MESSAGE);
    }
    
    /**
     * Removes the selected mapping from the configuration.
     */
    private void removeMapping() {
        int selectedRow = mappingsTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please select a mapping to remove.",
                    "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        String windowsPath = (String) tableModel.getValueAt(selectedRow, 0);
        String macOSPath = (String) tableModel.getValueAt(selectedRow, 1);
        
        // Remove from config provider (not directly supported, but we can recreate all mappings)
        // TODO: Add removeMapping method to DefaultPathConfigurationProvider
        
        // Remove from table
        tableModel.removeRow(selectedRow);
        
        modified = true;
    }
    
    /**
     * Clears all mappings from the configuration.
     */
    private void clearMappings() {
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to clear all mappings?\nThis cannot be undone.",
                "Confirm Clear",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        
        // Clear from config provider (not directly supported, but we can recreate all mappings)
        // TODO: Add clearMappings method to DefaultPathConfigurationProvider
        
        // Clear table
        tableModel.setRowCount(0);
        
        modified = true;
    }
    
    /**
     * Opens a file browser for selecting a path.
     * 
     * @param field The text field to update
     */
    private void browseForPath(JTextField field) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Path");
        fileChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        
        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(fileChooser.getSelectedFile().getAbsolutePath());
        }
    }
    
    /**
     * Opens a file browser for selecting a directory.
     * 
     * @param field The text field to update
     */
    private void browseForDirectory(JTextField field) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Directory");
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        
        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(fileChooser.getSelectedFile().getAbsolutePath());
        }
    }
    
    /**
     * Shows the path mapping configuration dialog.
     */
    public static void showDialog() {
        PathMappingConfigurationPanel panel = new PathMappingConfigurationPanel();
        
        DialogDescriptor descriptor = new DialogDescriptor(
                panel,
                "Path Mapping Configuration",
                true,
                DialogDescriptor.OK_CANCEL_OPTION,
                null,
                null);
        
        Object result = DialogDisplayer.getDefault().notify(descriptor);
        
        if (result == DialogDescriptor.OK_OPTION && panel.modified) {
            // Notify the user that the application may need to be restarted
            JOptionPane.showMessageDialog(
                    null,
                    "Path mapping configuration has been updated.\n"
                    + "You may need to restart the application for changes to take effect.",
                    "Configuration Updated",
                    JOptionPane.INFORMATION_MESSAGE);
        }
    }
}