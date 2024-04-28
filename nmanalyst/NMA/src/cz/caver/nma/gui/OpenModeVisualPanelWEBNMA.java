package cz.caver.nma.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FastListModel;
import com.caversoft.core.utilities.file.FileSortType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import cz.caver.nma.loader.WEBNMAModeFileFilter;
import java.awt.Component;
import java.awt.Dimension;
import java.io.File;
import java.util.AbstractMap;
import javax.swing.filechooser.FileFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import javax.swing.DefaultListModel;
import javax.swing.JFileChooser;
import javax.swing.ListCellRenderer;
import javax.swing.ListModel;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public final class OpenModeVisualPanelWEBNMA extends javax.swing.JPanel implements ListDataListener, StructureListener {

    public static final String FILES = "files";

    private static final String EMPTY_INFO = "Select files(s)";
    private static final String VALID_INFO = "";

    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    protected final DefaultListModel<Structure> structureListModel = new DefaultListModel<>();
    protected final StructureController structureController;
    protected boolean notify = true;
    private FastListModel<String> listModel;
    private String[] oldFiles;
    private String message;
    private Map<Map.Entry<Integer, File>, Structure> selectedFileStructMap = new HashMap<>();

    private ArrayList<NMAFileStructureJPanel> panels = new ArrayList<>();

    /**
     * Creates new form OpenModeVisualPanelPDB
     */
    public OpenModeVisualPanelWEBNMA() {
        initComponents();

        structureListModel.addListDataListener(new ListDataListener() {
            @Override
            public void intervalAdded(ListDataEvent e) {
                if (notify) {
                    refreshComboBoxes(false);
                }
            }

            @Override
            public void intervalRemoved(ListDataEvent e) {
                if (notify) {
                    refreshComboBoxes(false);
                }
            }

            @Override
            public void contentsChanged(ListDataEvent e) {
                if (notify) {
                    refreshComboBoxes(false);
                }
            }
        });
        listModel = new FastListModel<>();
        pdbList.setModel(listModel);

        oldFiles = new String[0];
        message = EMPTY_INFO;

        // Registers the StructureListener.
        structureController = Lookup.getDefault().lookup(StructureController.class);
        structureController.addStructureListener(this);
        // everything already initialized, can add listener
        init();
    }

    private void init() {
        listModel.addListDataListener(this);
        nMAFileJScrollPaneJPanel1.getViewportPanel().removeAll();
    }

    @Override
    public String getName() {
        return "Select Mode file(s)";
    }

    /**
     * Should open selected PDB files as one dynamic structure or multiple
     * static structures?
     *
     * @return true if and only if dynamic is selected, false if static
     */
    public boolean isDynamic() {
        //return dynamicRB.isSelected();
        return false;
    }

    public boolean validateDynamics() {
        boolean valid = !listModel.isEmpty();
        if (valid) {
            message = VALID_INFO;
        } else {
            message = EMPTY_INFO;
        }
        return valid;
    }

    public String getMessage() {
        return message;
    }

    protected void refreshComboBoxes(boolean refreshStructures) {
        if (refreshStructures) {
            structureListModel.removeAllElements();
            structureController.getStructures().stream().forEach((structure) -> {
                structureListModel.addElement(structure);
            });
        }
    }

    /**
     * Calculates width of widest element in list, otherwise fixed width is
     * selected, if fixed width=-1 heuristics set 256
     */
    private int getWidestCellWidth() {
        ListCellRenderer<? super String> cellRenderer = pdbList.getCellRenderer();
        int widestListCell = pdbList.getFixedCellWidth();
        for (int i = 0; i < listModel.getSize(); i++) {
            Component listCellRendererComponent = cellRenderer.getListCellRendererComponent(pdbList, listModel.getElementAt(i), i, pdbList.isSelectedIndex(i), true);
            widestListCell = listCellRendererComponent.getPreferredSize().width > widestListCell ? listCellRendererComponent.getPreferredSize().width : widestListCell;
            //System.out.println("Size of component i=" + i +" size:" +listCellRendererComponent.getPreferredSize());
        }
        return widestListCell;
    }

    /**
     * Getter for files in PDB list
     *
     * @return Selected files
     */
    public File[] getSelectedFiles() {
        List<File> files = new ArrayList<>();
        ListModel<String> model = pdbList.getModel();
        for (int i = 0; i < pdbList.getModel().getSize(); i++) {
            String s = model.getElementAt(i);
            files.add(new File(s));
        }
        return files.toArray(new File[files.size()]);
    }

    public Map<Map.Entry<Integer, File>, Structure> getSelectedFilesStructure() {
        for (NMAFileStructureJPanel pan : getPanels()) {
            if (!selectedFileStructMap.values().contains(pan.getSturcture())) {
                selectedFileStructMap.put(new AbstractMap.SimpleEntry(pan.hashCode(), pan.getFile()), pan.getSturcture());
            }
        }
        return selectedFileStructMap;
    }

    public void setSelectedFiles(File[] files) {
        listModel.clear();
        if (files != null && files.length > 0) {
            addSelectedFiles(files);
        }
    }

    private void addSelectedFiles(File[] files) {
        listModel.setListenersEnabled(false);
        for (File f : files) {
            listModel.addElement(f.toString());
            //selectedFileStructMap.put(f, structureListModel.elementAt(0));
        }
        sortList(FileSortType.NUMBERVALUE);
        listModel.setListenersEnabled(true);
        listModel.fireIntervalAdded(listModel, ListDataEvent.INTERVAL_ADDED, files.length - 1);
        pdbList.clearSelection();
        pdbList.setSelectedIndex(0);
        pdbList.setPreferredSize(new Dimension(getWidestCellWidth(), listModel.size() * pdbList.getFixedCellHeight()));
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        addButton = new javax.swing.JButton();
        removeButton = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        pdbList = new javax.swing.JList<>();
        jLabel2 = new javax.swing.JLabel();
        nMAFileJScrollPaneJPanel1 = new cz.caver.nma.gui.NMAFileJScrollPaneJPanel();

        org.openide.awt.Mnemonics.setLocalizedText(addButton, org.openide.util.NbBundle.getMessage(OpenModeVisualPanelWEBNMA.class, "OpenModeVisualPanelWEBNMA.addButton.text")); // NOI18N
        addButton.setFocusable(false);
        addButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(removeButton, org.openide.util.NbBundle.getMessage(OpenModeVisualPanelWEBNMA.class, "OpenModeVisualPanelWEBNMA.removeButton.text")); // NOI18N
        removeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(OpenModeVisualPanelWEBNMA.class, "OpenModeVisualPanelWEBNMA.jLabel1.text")); // NOI18N

        pdbList.setModel(new DefaultListModel<String>());
        pdbList.setFixedCellHeight(16);
        pdbList.setPreferredSize(new java.awt.Dimension(250, 60));
        pdbList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                pdbListMouseClicked(evt);
            }
        });
        jScrollPane1.setViewportView(pdbList);

        jLabel2.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(OpenModeVisualPanelWEBNMA.class, "OpenModeVisualPanelWEBNMA.jLabel2.text")); // NOI18N
        jLabel2.setToolTipText(org.openide.util.NbBundle.getMessage(OpenModeVisualPanelWEBNMA.class, "OpenModeVisualPanelWEBNMA.jLabel2.toolTipText")); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel1)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(addButton, javax.swing.GroupLayout.PREFERRED_SIZE, 103, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(removeButton))
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 462, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addContainerGap())
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(layout.createSequentialGroup()
                            .addComponent(jLabel2)
                            .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGroup(layout.createSequentialGroup()
                            .addComponent(nMAFileJScrollPaneJPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 736, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addContainerGap()))))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(addButton)
                    .addComponent(removeButton))
                .addGap(18, 18, 18)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 93, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jLabel2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nMAFileJScrollPaneJPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 173, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void addButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addButtonActionPerformed
        FileFilter filter = new WEBNMAModeFileFilter().asChooserFilter();
        String pathToLoadFiles = (String) configuration.getParameter(Configuration.PARAM_LAST_SOURCE_DIRECTORY);
        JFileChooser fch = new JFileChooser((String) (pathToLoadFiles == null ? configuration.getParameter("CAVER_HOME_DIR") : pathToLoadFiles));
        fch.addChoosableFileFilter(filter);
        fch.setFileFilter(filter);
        fch.setDialogTitle("Select WEBNMA file(s)");
        fch.setMultiSelectionEnabled(true);

        int returnVal = fch.showOpenDialog(this);
        if (returnVal == JFileChooser.APPROVE_OPTION) {
            addSelectedFiles(fch.getSelectedFiles());
            configuration.setParameter(Configuration.PARAM_LAST_SOURCE_DIRECTORY, fch.getCurrentDirectory().getAbsolutePath());
            for (File f : fch.getSelectedFiles()) {
                NMAFileStructureJPanel p = new NMAFileStructureJPanel(f);
                panels.add(p);
                nMAFileJScrollPaneJPanel1.getViewportPanel().add(p);
                nMAFileJScrollPaneJPanel1.getViewportPanel().revalidate();
                nMAFileJScrollPaneJPanel1.getViewportPanel().repaint();
            }
        }
    }//GEN-LAST:event_addButtonActionPerformed

    private void removeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeButtonActionPerformed
        if (!listModel.isEmpty()) {
            int[] selValues = pdbList.getSelectedIndices();

            if (selValues.length > listModel.getSize()) {
                selValues = new int[listModel.getSize()];
            }
            listModel.setListenersEnabled(false);
            ListIterator<NMAFileStructureJPanel> itPanels = panels.listIterator(panels.size());
            if (selValues.length == panels.size()) {
                nMAFileJScrollPaneJPanel1.getViewportPanel().removeAll();
                listModel.removeAllElements();
                while (itPanels.hasPrevious()) {
                    itPanels.previous();
                    itPanels.remove();
                }
                listModel.setListenersEnabled(true);
                listModel.fireIntervalRemoved(listModel, 0, selValues.length - 1);
                nMAFileJScrollPaneJPanel1.getViewportPanel().repaint();
                return;
            }
            for (int i = selValues.length - 1; i >= 0; i--) {
                while (itPanels.hasPrevious()) {
                    NMAFileStructureJPanel panel = itPanels.previous();
                    if (listModel.getElementAt(selValues[i]) != null) {
                        if (panel.getFile().getPath() == null ? listModel.getElementAt(selValues[i]) == null : panel.getFile().getPath().equals(listModel.getElementAt(selValues[i]))) {
                            nMAFileJScrollPaneJPanel1.getViewportPanel().remove(panel);
                            itPanels.remove();
                            nMAFileJScrollPaneJPanel1.getViewportPanel().repaint();
                        }
                    }
                }
                listModel.removeElementAt(selValues[i]);
                listModel.setListenersEnabled(true);
                listModel.fireIntervalRemoved(listModel, 0, selValues.length - 1);
            }
            setSelectedModeFilename();
            if (panels.isEmpty() && listModel.size() > 0) {
                listModel.removeAllElements();
            }
            pdbList.setPreferredSize(new Dimension(getWidestCellWidth(), listModel.size() * pdbList.getFixedCellHeight()));
        }
    }//GEN-LAST:event_removeButtonActionPerformed

    private void pdbListMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_pdbListMouseClicked
        int[] selValues = pdbList.getSelectedIndices();
        if (selValues.length == 1) {
            setSelectedModeFilename(selValues[0]);
        }
        if (!selectedFileStructMap.isEmpty()) {
            String value = (String) pdbList.getModel().getElementAt(pdbList.getSelectedIndex());
            //Structure struct = selectedFileStructMap.get(new File(value));
        }
    }//GEN-LAST:event_pdbListMouseClicked

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton addButton;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JScrollPane jScrollPane1;
    private cz.caver.nma.gui.NMAFileJScrollPaneJPanel nMAFileJScrollPaneJPanel1;
    private javax.swing.JList<String> pdbList;
    private javax.swing.JButton removeButton;
    // End of variables declaration//GEN-END:variables

    private void sortList(FileSortType sortType) {
        if (sortType == FileSortType.NUMBERVALUE) {
            int fileCount = listModel.getSize();

            SortedMap<Integer, List<String>> files = new TreeMap<>();

            for (Enumeration<String> e = listModel.elements(); e.hasMoreElements();) {
                String file = e.nextElement();
                Integer i = parseIntFromFilename(file);

                if (i > -1) {
                    if (!files.containsKey(i)) {
                        files.put(i, new ArrayList<>());
                    }
                    files.get(i).add(file);
                }
            }
            listModel.setListenersEnabled(false);

            int i = 0;
            for (Map.Entry<Integer, List<String>> e : files.entrySet()) {
                List<String> fls = e.getValue();
                Collections.sort(fls);

                for (String s : fls) {
                    listModel.set(i++, s);
                }

                if (i == fileCount - 1) {
                    listModel.setListenersEnabled(true);
                }
            }
        } else if (sortType == FileSortType.ALPHABETICAL) {
            SortedSet<String> files = new TreeSet<>();

            for (Enumeration<String> e = listModel.elements(); e.hasMoreElements();) {
                String file = e.nextElement();
                //Integer i = this.parseIntFromFilename(file);

                //if (i > -1) {
                files.add(file);
                //}
            }
            listModel.setListenersEnabled(false);

            int i = 0;
            for (String e : files) {
                listModel.set(i++, e);

                if (i == files.size() - 1) {
                    listModel.setListenersEnabled(true);
                }
            }
        }
    }

    public void setSelectedModeFilename() {
        if (oldFiles.length > 0) {
            String[] splittedFilename = oldFiles[0].split(Pattern.quote(File.separator));
            String fileName = splittedFilename[splittedFilename.length - 1];

        } else {
            System.out.println("");
        }

    }

    public void setSelectedModeFilename(int ind) {
        String splittedFilename = pdbList.getModel().getElementAt(ind);
        String[] fileName = splittedFilename.split(Pattern.quote(File.separator));

    }

    @Override
    public void intervalAdded(ListDataEvent e) {
        updateFiles();
        pdbList.clearSelection();
        pdbList.setSelectedIndex(0);
        setSelectedModeFilename();
    }

    @Override
    public void intervalRemoved(ListDataEvent e) {
        updateFiles();
        pdbList.clearSelection();
        if (listModel.size() >= 1) {
            pdbList.setSelectedIndex(0);
        }
        //this.modeLabel.setText(String.format("%d", this.getModeSliderValue()));
    }

    @Override
    public void contentsChanged(ListDataEvent e) {
        // nothing
    }

    private void updateFiles() {
        String[] newFiles = IntStream.range(0, listModel.getSize())
                .mapToObj(listModel::getElementAt)
                .toArray(String[]::new);

        firePropertyChange(FILES, oldFiles, newFiles);

        oldFiles = newFiles;
    }

    private Integer parseIntFromFilename(String str) {
        int index = str.lastIndexOf(System.getProperty("file.separator"));
        str = str.substring(index);

        int start = -1, end = -1;
        for (int p = 0; p < str.length(); p++) {
            Character ch = str.charAt(p);

            if (Character.isDigit(ch)) {
                if (start == -1) {
                    start = end = p;
                } else {
                    end = p;
                }
            } else if (start > -1) {
                break;
            }
        }

        if (start == -1) {
            return -1;
        }

        return Integer.parseInt(str.substring(start, end + 1));
    }

    public ArrayList<NMAFileStructureJPanel> getPanels() {
        return panels;
    }

    @Override
    public void structureAdded(StructureEvent e) {
        structureListModel.addElement(e.getStructure());
        refreshComboBoxes(true);
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        structureListModel.removeElement(e.getStructure());
        refreshComboBoxes(true);
    }

    @Override
    public void structureChanged(StructureEvent e) {
    }
}
