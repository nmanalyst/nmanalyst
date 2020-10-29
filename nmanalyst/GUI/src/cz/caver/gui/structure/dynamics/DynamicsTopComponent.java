package cz.caver.gui.structure.dynamics;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import cz.caver.gui.undertesting.AbstractTopComponent;
import java.util.List;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Window for structure dynamics/animation control.
 */
@TopComponent.Description(preferredID = DynamicsTopComponent.UNIQUE_NAME, iconBase = "resources/dynamics.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "controller", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = DynamicsTopComponent.UNIQUE_PACKAGE + "." + DynamicsTopComponent.UNIQUE_NAME)
@ActionReference(path = "Menu/Structure", position = 60)
@TopComponent.OpenActionRegistration(displayName = "#CTL_DynamicsAction", preferredID = "DynamicsTopComponent")
@Messages({
    "CTL_DynamicsAction=Dynamics",
    "CTL_DynamicsTopComponent=Structure Dynamics",
    "HINT_DynamicsTopComponent=Controls structure dynamics playback"
})
public final class DynamicsTopComponent extends AbstractTopComponent<DynamicsController> implements StructureListener, StructureActivityListener, DynamicsListener {

    /**
     * The unique name under which this top component is registered in window
     * manager.
     */
    public final static String UNIQUE_NAME = "DynamicsTopComponent";
    /**
     * The unique package under which this top component is registered in window
     * manager.
     */
    public final static String UNIQUE_PACKAGE = "cz.caver.gui.structure.dynamics";

    private static final int SUB_FRAMES = 100;

    private final StructureController structureController;
    private Structure structure;
    private int firstFrame = 1;
    private int lastFrame = 1;
    private final float extendedFrame = 0.95f;
    private float pausedFrame = 1;
    /**
     * Marks that components are currently being updated from inside (not by the
     * user) so no events should be repeatedly fired
     */
    private boolean componentUpdatingPhase;
    private boolean frameSpinnersStateChangedEnabled = true;
    private boolean frameSliderStateChangedEnabled = true;

    /**
     * Constructs and initializes this top component with default settings.
     */
    public DynamicsTopComponent() {
        super(DynamicsController.class, Bundle.CTL_DynamicsTopComponent(), Bundle.HINT_DynamicsTopComponent(), true);
        initComponents();
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        init();

        if (structureController.getActiveStructures().size() == 1) {
            setStructure(structureController.getFirstActiveStructure());
        } else {
            this.structure = null;
        }

        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        controller.registerListener(this);
    }

    private void setStructure(Structure structure) {
        if (structure.isDynamic()) {
            this.structure = structure;
            smoothAnimationCheckBox.setSelected(structure.isInterpolationEnabled());
            controller.setStructure(structure);
        } else {
            this.structure = null;
        }
    }

    private void setWindowTitle(final String title) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (title == null) {
                    setName(Bundle.CTL_DynamicsTopComponent());
                } else {
                    setName(Bundle.CTL_DynamicsTopComponent() + " (" + title + ")");
                }
            }
        });
    }

    /**
     * Sets the initial values of UI components according to the type of loaded
     * data (no structure, one structure, set of snapshots).
     */
    private void refresh(boolean updateRanges) {
        if (structure == null) {
            setWindowTitle(null);
            currentFrameTotalLabel.setText("1");
            fromTotalLabel.setText("1");
            toTotalLabel.setText("1");
            // reset frame spinners values
            frameSpinnersStateChangedEnabled = false;
            fromFrameSpinner.setValue(1);
            toFrameSpinner.setValue(1);
            frameSpinnersStateChangedEnabled = true;
            // reset frame slider value
            setFrameSliderValue(0);
            playButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_forward.png")));
            setGUIEnabled(false);
        } else {
            setGUIEnabled(true);
            setWindowTitle(structure.getName());
            if (updateRanges) {
                updateRanges(0, structure.getSnapshotCount() - 1, true);
            }
            // set frame slider max range
            frameSliderStateChangedEnabled = false;
            frameSlider.setMaximum(SUB_FRAMES * (lastFrame - firstFrame + 1));
            frameSliderStateChangedEnabled = true;
            // set others
            speedSpinner.setValue(controller.getFramesPerSecond());
            if (controller.isRunning()) {
                playButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_pause.png")));
                playButton.setToolTipText("Pause animation playback");
            } else {
                playButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_forward.png")));
                playButton.setToolTipText("Start animation playback");
            }
            // update GUI based on the selected structure
            goToFrame(structure.getCurrentFrame(), true);
        }
    }

    private void refresh() {
        refresh(true);
    }

    private void refreshStructure() {
        pausedFrame = 1;
        if (controller.isRunning()) {
            controller.pause();
        }
        if (structureController.getActiveStructures().size() == 1) {
            setStructure(structureController.getFirstActiveStructure());
        } else {
            structure = null;
        }
        refresh();
    }

    /**
     * Go to a frame and update GUI elements
     *
     * @param frame the frame to go to
     * @param programmatic change came naturally from animation (so that only
     * GUI will be updated)
     */
    private void goToFrame(float frame, boolean programmatic) {
        if (componentUpdatingPhase) {
            return;
        }

        // TODO move to dynamics controller
        // stopping frame depends on offset
        int step = controller.getStep();
        int offset = controller.getOffset();
        int stopFrame = offset + ((lastFrame - offset) / step) * step;
        if (frame > (stopFrame + extendedFrame) && controller.isRunning()) {
            if (repeatCheckBox.isSelected()) {
                if (step > 1) {
                    // starting frame depends on offset
                    int stepCount = (Math.abs(firstFrame - offset) + step - 1) / step;
                    if (offset < firstFrame) {
                        goToFrame(offset + stepCount * step, false);
                    } else {
                        goToFrame(offset, false);
                    }
                } else {
                    goToFrame(firstFrame, false);
                }
            } else {
                controller.pause();
                refresh(false);
            }
            return;
        }

        componentUpdatingPhase = true;

        if (!programmatic) {
            controller.setCurentFrame(frame);
        }
        if (structure != null) {
            int spinnerFrame;
            float sliderFrame;
            if (structure.isInterpolationEnabled()) {
                spinnerFrame = nearestKeyFrame(frame);
                sliderFrame = frame;
//                System.out.println("Frame: " + frame + ", spinnerFrame: " + spinnerFrame);
            } else {
                spinnerFrame = structure.getNearestSnaphotId();
                sliderFrame = structure.getNearestSnaphotId();
            }

            if (!frameSlider.getValueIsAdjusting()) {
                setFrameSliderValue(sliderFrame);
            }
            currentFrameSpinner.setValue(Math.min(spinnerFrame, lastFrame) + 1);

            // remember last frame
            pausedFrame = structure.getCurrentFrame();
        }

        componentUpdatingPhase = false;
    }

    private int nearestKeyFrame(float frame) {
        int step = controller.getStep();
        int offset = controller.getOffset();
        return offset + Math.round((frame - offset) / step) * step;
    }

    /**
     * Update frame range displayed on animation GUI
     *
     * @param start first frame
     * @param end last frame
     * @param programmatic <code>true</code> if change came from outside (for
     * example new structure loaded)
     */
    private void updateRanges(int start, int end, boolean programmatic) {
        if (componentUpdatingPhase) {
            return;
        }
        componentUpdatingPhase = true;
        firstFrame = start;
        lastFrame = end;
        setFrameSliderValue(structure.getCurrentFrame());
        setSpinnerRange(currentFrameSpinner, start + 1, end + 1);
        setSpinnerRange(fromFrameSpinner, 1, end);
        setSpinnerRange(toFrameSpinner, start + 2, structure.getSnapshotCount());
        if (programmatic) {
            fromFrameSpinner.setValue(start + 1);
            toFrameSpinner.setValue(end + 1);
            currentFrameTotalLabel.setText(Integer.toString(end + 1));
            fromTotalLabel.setText(Integer.toString(end + 1));
            toTotalLabel.setText(Integer.toString(end + 1));
        }
        componentUpdatingPhase = false;
        // update structure
        // TODO better do this using DynamicsController
        structure.setLastFrame(lastFrame);
        if (structure.getCurrentFrame() < firstFrame) {
            goToFrame(firstFrame, false);
        }
        if (structure.getCurrentFrame() > lastFrame) {
            goToFrame(lastFrame, false);
        }
    }

    private void setSpinnerRange(JSpinner spinner, int minimum, int maximum) {
        SpinnerNumberModel model = (SpinnerNumberModel) spinner.getModel();
        model.setMinimum(minimum);
        model.setMaximum(maximum);
    }

    /**
     * Sets the function state of all UI components.
     *
     * @param enabled true if all the components are enabled, false otherwise
     */
    public void setGUIEnabled(boolean enabled) {
        currentFrameLabel.setEnabled(enabled);
        currentFrameSpinner.setEnabled(enabled);
        currentFrameDividerLabel.setEnabled(enabled);
        currentFrameTotalLabel.setEnabled(enabled);
        stepLabel.setEnabled(enabled);
        stepSpinner.setEnabled(enabled);
        stepFramesLabel.setEnabled(enabled);
        speedLabel.setEnabled(enabled);
        speedSpinner.setEnabled(enabled);
        speedFpsLabel.setEnabled(enabled);
        repeatCheckBox.setEnabled(enabled);
        boolean notRunning = !controller.isRunning() && enabled;
        fromFrameSpinner.setEnabled(notRunning);
        toFrameSpinner.setEnabled(notRunning);
        fromLabel.setEnabled(enabled);
        fromDividerLabel.setEnabled(enabled);
        fromTotalLabel.setEnabled(enabled);
        frameSlider.setEnabled(enabled);
        toLabel.setEnabled(enabled);
        toDividerLabel.setEnabled(enabled);
        toTotalLabel.setEnabled(enabled);
        firstFrameButton.setEnabled(enabled);
        previousFrameButton.setEnabled(enabled);
        playButton.setEnabled(enabled);
        stopButton.setEnabled(enabled);
        nextFrameButton.setEnabled(enabled);
        lastFrameButton.setEnabled(enabled);
        smoothAnimationCheckBox.setEnabled(enabled);
    }

    private float getFrameSliderFrameValue() {
        float value = frameSlider.getValue() / (float) frameSlider.getMaximum();
        return value * ((lastFrame + extendedFrame) - firstFrame) + firstFrame;
    }

    private void setFrameSliderValue(float frame) {
        frameSliderStateChangedEnabled = false;
        float value = (frame - firstFrame) / (lastFrame + extendedFrame - firstFrame);
        frameSlider.setValue((int) (value * frameSlider.getMaximum()));
        frameSliderStateChangedEnabled = true;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        jPanel1 = new javax.swing.JPanel();
        settingsWrapperPanel = new javax.swing.JPanel();
        settingsPanel = new javax.swing.JPanel();
        currentFrameLabel = new javax.swing.JLabel();
        currentFrameDividerLabel = new javax.swing.JLabel();
        currentFrameTotalLabel = new javax.swing.JLabel();
        speedLabel = new javax.swing.JLabel();
        speedSpinner = new javax.swing.JSpinner();
        speedFpsLabel = new javax.swing.JLabel();
        repeatCheckBox = new javax.swing.JCheckBox();
        stepLabel = new javax.swing.JLabel();
        stepSpinner = new javax.swing.JSpinner();
        stepFramesLabel = new javax.swing.JLabel();
        currentFrameSpinner = new javax.swing.JSpinner();
        smoothAnimationCheckBox = new javax.swing.JCheckBox();
        sliderWrapperPanel = new javax.swing.JPanel();
        fromLabel = new javax.swing.JLabel();
        fromDividerLabel = new javax.swing.JLabel();
        fromTotalLabel = new javax.swing.JLabel();
        frameSlider = new javax.swing.JSlider();
        toLabel = new javax.swing.JLabel();
        toDividerLabel = new javax.swing.JLabel();
        toTotalLabel = new javax.swing.JLabel();
        fromFrameSpinner = new javax.swing.JSpinner();
        toFrameSpinner = new javax.swing.JSpinner();
        controlWrapperPanel = new javax.swing.JPanel();
        controlPanel = new javax.swing.JPanel();
        firstFrameButton = new javax.swing.JButton();
        previousFrameButton = new javax.swing.JButton();
        playButton = new javax.swing.JButton();
        stopButton = new javax.swing.JButton();
        nextFrameButton = new javax.swing.JButton();
        lastFrameButton = new javax.swing.JButton();

        jScrollPane1.setBorder(null);
        jScrollPane1.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        settingsWrapperPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 1, 1, 1));
        settingsWrapperPanel.setMaximumSize(new java.awt.Dimension(667, 50));

        org.openide.awt.Mnemonics.setLocalizedText(currentFrameLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.currentFrameLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(currentFrameDividerLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.currentFrameDividerLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(currentFrameTotalLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.currentFrameTotalLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(speedLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.speedLabel.text")); // NOI18N

        speedSpinner.setModel(new javax.swing.SpinnerNumberModel(5, 1, 50, 1));
        speedSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                speedSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(speedFpsLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.speedFpsLabel.text")); // NOI18N

        repeatCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(repeatCheckBox, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.repeatCheckBox.text")); // NOI18N
        repeatCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                repeatCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(stepLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.stepLabel.text")); // NOI18N

        stepSpinner.setModel(new javax.swing.SpinnerNumberModel(Integer.valueOf(1), Integer.valueOf(1), null, Integer.valueOf(1)));
        stepSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                stepSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(stepFramesLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.stepFramesLabel.text")); // NOI18N

        currentFrameSpinner.setModel(new javax.swing.SpinnerNumberModel());
        currentFrameSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                currentFrameSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(smoothAnimationCheckBox, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.smoothAnimationCheckBox.text")); // NOI18N
        smoothAnimationCheckBox.setFocusable(false);
        smoothAnimationCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                smoothAnimationCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout settingsPanelLayout = new javax.swing.GroupLayout(settingsPanel);
        settingsPanel.setLayout(settingsPanelLayout);
        settingsPanelLayout.setHorizontalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(currentFrameLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(currentFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 52, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(currentFrameDividerLabel)
                .addGap(2, 2, 2)
                .addComponent(currentFrameTotalLabel)
                .addGap(18, 18, 18)
                .addComponent(stepLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(stepSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(stepFramesLabel)
                .addGap(18, 18, 18)
                .addComponent(speedLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(speedSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(speedFpsLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(repeatCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(smoothAnimationCheckBox)
                .addContainerGap())
        );
        settingsPanelLayout.setVerticalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                .addComponent(currentFrameLabel)
                .addComponent(currentFrameDividerLabel)
                .addComponent(currentFrameTotalLabel)
                .addComponent(speedLabel)
                .addComponent(speedSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(speedFpsLabel)
                .addComponent(repeatCheckBox)
                .addComponent(stepLabel)
                .addComponent(stepSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(stepFramesLabel)
                .addComponent(currentFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(smoothAnimationCheckBox))
        );

        settingsWrapperPanel.add(settingsPanel);

        sliderWrapperPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 10, 1, 10));
        sliderWrapperPanel.setMaximumSize(new java.awt.Dimension(32767, 50));
        sliderWrapperPanel.setPreferredSize(new java.awt.Dimension(698, 50));

        org.openide.awt.Mnemonics.setLocalizedText(fromLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.fromLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(fromDividerLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.fromDividerLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(fromTotalLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.fromTotalLabel.text")); // NOI18N

        frameSlider.setFont(new java.awt.Font("Ubuntu", 0, 1)); // NOI18N
        frameSlider.setMaximum(200);
        frameSlider.setValue(0);
        frameSlider.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        frameSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                frameSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(toLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.toLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(toDividerLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.toDividerLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(toTotalLabel, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.toTotalLabel.text")); // NOI18N

        fromFrameSpinner.setModel(new javax.swing.SpinnerNumberModel());
        fromFrameSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                fromFrameSpinnerStateChanged(evt);
            }
        });

        toFrameSpinner.setModel(new javax.swing.SpinnerNumberModel());
        toFrameSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                toFrameSpinnerStateChanged(evt);
            }
        });

        javax.swing.GroupLayout sliderWrapperPanelLayout = new javax.swing.GroupLayout(sliderWrapperPanel);
        sliderWrapperPanel.setLayout(sliderWrapperPanelLayout);
        sliderWrapperPanelLayout.setHorizontalGroup(
            sliderWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, sliderWrapperPanelLayout.createSequentialGroup()
                .addComponent(fromLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(fromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(fromDividerLabel)
                .addGap(2, 2, 2)
                .addComponent(fromTotalLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(frameSlider, javax.swing.GroupLayout.DEFAULT_SIZE, 591, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(toLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(toFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(toDividerLabel)
                .addGap(2, 2, 2)
                .addComponent(toTotalLabel))
        );
        sliderWrapperPanelLayout.setVerticalGroup(
            sliderWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, sliderWrapperPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(sliderWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(toTotalLabel)
                    .addComponent(toDividerLabel)
                    .addComponent(frameSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(toLabel)
                    .addComponent(fromDividerLabel)
                    .addComponent(fromTotalLabel)
                    .addComponent(fromLabel)
                    .addComponent(fromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(toFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(5, 5, 5))
        );

        controlWrapperPanel.setMaximumSize(new java.awt.Dimension(360, 50));
        controlWrapperPanel.setLayout(new javax.swing.BoxLayout(controlWrapperPanel, javax.swing.BoxLayout.PAGE_AXIS));

        firstFrameButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_start.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(firstFrameButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.firstFrameButton.text")); // NOI18N
        firstFrameButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.firstFrameButton.toolTipText")); // NOI18N
        firstFrameButton.setMaximumSize(new java.awt.Dimension(55, 26));
        firstFrameButton.setMinimumSize(new java.awt.Dimension(55, 26));
        firstFrameButton.setPreferredSize(new java.awt.Dimension(55, 26));
        firstFrameButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                firstFrameButtonActionPerformed(evt);
            }
        });

        previousFrameButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_previous.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(previousFrameButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.previousFrameButton.text")); // NOI18N
        previousFrameButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.previousFrameButton.toolTipText")); // NOI18N
        previousFrameButton.setMaximumSize(new java.awt.Dimension(55, 26));
        previousFrameButton.setMinimumSize(new java.awt.Dimension(55, 26));
        previousFrameButton.setPreferredSize(new java.awt.Dimension(55, 26));
        previousFrameButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                previousFrameButtonActionPerformed(evt);
            }
        });

        playButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_forward.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(playButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.playButton.text")); // NOI18N
        playButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.playButton.toolTipText")); // NOI18N
        playButton.setMaximumSize(new java.awt.Dimension(55, 26));
        playButton.setMinimumSize(new java.awt.Dimension(55, 26));
        playButton.setPreferredSize(new java.awt.Dimension(55, 26));
        playButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                playButtonActionPerformed(evt);
            }
        });

        stopButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_stop.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(stopButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.stopButton.text")); // NOI18N
        stopButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.stopButton.toolTipText")); // NOI18N
        stopButton.setMaximumSize(new java.awt.Dimension(55, 26));
        stopButton.setMinimumSize(new java.awt.Dimension(55, 26));
        stopButton.setPreferredSize(new java.awt.Dimension(55, 26));
        stopButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                stopButtonActionPerformed(evt);
            }
        });

        nextFrameButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_next.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(nextFrameButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.nextFrameButton.text")); // NOI18N
        nextFrameButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.nextFrameButton.toolTipText")); // NOI18N
        nextFrameButton.setMaximumSize(new java.awt.Dimension(55, 26));
        nextFrameButton.setMinimumSize(new java.awt.Dimension(55, 26));
        nextFrameButton.setPreferredSize(new java.awt.Dimension(55, 26));
        nextFrameButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                nextFrameButtonActionPerformed(evt);
            }
        });

        lastFrameButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/dynamics_end.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(lastFrameButton, org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.lastFrameButton.text")); // NOI18N
        lastFrameButton.setToolTipText(org.openide.util.NbBundle.getMessage(DynamicsTopComponent.class, "DynamicsTopComponent.lastFrameButton.toolTipText")); // NOI18N
        lastFrameButton.setMaximumSize(new java.awt.Dimension(55, 26));
        lastFrameButton.setMinimumSize(new java.awt.Dimension(55, 26));
        lastFrameButton.setPreferredSize(new java.awt.Dimension(55, 26));
        lastFrameButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lastFrameButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout controlPanelLayout = new javax.swing.GroupLayout(controlPanel);
        controlPanel.setLayout(controlPanelLayout);
        controlPanelLayout.setHorizontalGroup(
            controlPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(controlPanelLayout.createSequentialGroup()
                .addComponent(firstFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(previousFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(playButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(stopButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nextFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lastFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        controlPanelLayout.setVerticalGroup(
            controlPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(controlPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                .addComponent(firstFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(previousFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(playButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(stopButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(nextFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lastFrameButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        controlWrapperPanel.add(controlPanel);

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(sliderWrapperPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 931, Short.MAX_VALUE)
            .addComponent(settingsWrapperPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 931, Short.MAX_VALUE)
            .addComponent(controlWrapperPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addComponent(settingsWrapperPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(sliderWrapperPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(controlWrapperPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        jScrollPane1.setViewportView(jPanel1);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1, javax.swing.GroupLayout.Alignment.TRAILING)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jScrollPane1)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void playButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_playButtonActionPerformed
        if (controller.isRunning()) {
            pausedFrame = structure.getCurrentFrame();
            controller.pause();
        } else {
            if (controller.getStructure().getCurrentFrame() >= (lastFrame + extendedFrame)) {
                goToFrame(firstFrame, false);
            }
            controller.play();
            goToFrame(pausedFrame, false);
        }
        refresh(false);
    }//GEN-LAST:event_playButtonActionPerformed

    private void repeatCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_repeatCheckBoxActionPerformed
        controller.setLoopEnabled(repeatCheckBox.isSelected());
    }//GEN-LAST:event_repeatCheckBoxActionPerformed

    private void firstFrameButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_firstFrameButtonActionPerformed
        pausedFrame = firstFrame;
        goToFrame(firstFrame, false);
    }//GEN-LAST:event_firstFrameButtonActionPerformed

    private void lastFrameButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lastFrameButtonActionPerformed
        pausedFrame = lastFrame + extendedFrame;
        goToFrame(lastFrame + extendedFrame, false);
    }//GEN-LAST:event_lastFrameButtonActionPerformed

    private void previousFrameButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_previousFrameButtonActionPerformed
        if ((structure.getCurrentFrame() - controller.getStep()) >= firstFrame) {
            pausedFrame -= controller.getStep();
            goToFrame((int) structure.getCurrentFrame() - controller.getStep(), false);
        } else {
            goToFrame(firstFrame, false);
        }
    }//GEN-LAST:event_previousFrameButtonActionPerformed

    private void nextFrameButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_nextFrameButtonActionPerformed
        if ((structure.getCurrentFrame() + controller.getStep()) <= (lastFrame + extendedFrame)) {
            pausedFrame += controller.getStep();
            goToFrame((int) structure.getCurrentFrame() + controller.getStep(), false);
            //System.out.println("h1");
        } else if (structure.getCurrentFrame() < (lastFrame + extendedFrame)) {
            pausedFrame = lastFrame + extendedFrame;
            //System.out.println("h2:" + (lastFrame + extendedFrame));
            goToFrame(lastFrame + extendedFrame, false);
        } else if (controller.isLoopEnabled()) {
            pausedFrame = firstFrame;
            goToFrame(firstFrame, false);
            //System.out.println("h3");
        }
    }//GEN-LAST:event_nextFrameButtonActionPerformed

    private void speedSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_speedSpinnerStateChanged
        Integer speed = (Integer) speedSpinner.getValue();
        controller.setFramesPerSecond(speed);
    }//GEN-LAST:event_speedSpinnerStateChanged

    private void stepSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_stepSpinnerStateChanged
        Integer step = (Integer) stepSpinner.getValue();

        // move replay to nearest frame first
        int frame = structure.getNearestSnaphotId();
        if (structure.isInterpolationEnabled()) {
            frame = nearestKeyFrame(structure.getCurrentFrame());
        }
        goToFrame(frame, false);

        // change replay step
        controller.setStep(step);

        // set current frame spinner step size
        componentUpdatingPhase = true;
        SpinnerNumberModel model = (SpinnerNumberModel) currentFrameSpinner.getModel();
        model.setStepSize(step);
        componentUpdatingPhase = false;

        if (structure.getAtomPositions() instanceof BufferedAtomPositions) {
            ((BufferedAtomPositions) structure.getAtomPositions()).setSparsity(step);
        }
    }//GEN-LAST:event_stepSpinnerStateChanged

    private void stopButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_stopButtonActionPerformed
        pausedFrame = firstFrame;
        controller.stop();
        goToFrame(firstFrame, false);
        refresh(false);
    }//GEN-LAST:event_stopButtonActionPerformed

    private void frameSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_frameSliderStateChanged
        if (frameSliderStateChangedEnabled) {
            goToFrame(getFrameSliderFrameValue(), false);
        }
    }//GEN-LAST:event_frameSliderStateChanged

    private void currentFrameSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_currentFrameSpinnerStateChanged
        goToFrame((Integer) currentFrameSpinner.getValue() - 1, false);
    }//GEN-LAST:event_currentFrameSpinnerStateChanged

    private void fromFrameSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_fromFrameSpinnerStateChanged
        if (frameSpinnersStateChangedEnabled) {
            updateRanges((Integer) fromFrameSpinner.getValue() - 1, (Integer) toFrameSpinner.getValue() - 1, false);
        }
    }//GEN-LAST:event_fromFrameSpinnerStateChanged

    private void toFrameSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_toFrameSpinnerStateChanged
        if (frameSpinnersStateChangedEnabled) {
            updateRanges((Integer) fromFrameSpinner.getValue() - 1, (Integer) toFrameSpinner.getValue() - 1, false);
        }
    }//GEN-LAST:event_toFrameSpinnerStateChanged

    private void smoothAnimationCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_smoothAnimationCheckBoxActionPerformed
        structure.setInterpolationEnabled(smoothAnimationCheckBox.isSelected());
    }//GEN-LAST:event_smoothAnimationCheckBoxActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel controlPanel;
    private javax.swing.JPanel controlWrapperPanel;
    private javax.swing.JLabel currentFrameDividerLabel;
    private javax.swing.JLabel currentFrameLabel;
    private javax.swing.JSpinner currentFrameSpinner;
    private javax.swing.JLabel currentFrameTotalLabel;
    private javax.swing.JButton firstFrameButton;
    private javax.swing.JSlider frameSlider;
    private javax.swing.JLabel fromDividerLabel;
    private javax.swing.JSpinner fromFrameSpinner;
    private javax.swing.JLabel fromLabel;
    private javax.swing.JLabel fromTotalLabel;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JButton lastFrameButton;
    private javax.swing.JButton nextFrameButton;
    private javax.swing.JButton playButton;
    private javax.swing.JButton previousFrameButton;
    private javax.swing.JCheckBox repeatCheckBox;
    private javax.swing.JPanel settingsPanel;
    private javax.swing.JPanel settingsWrapperPanel;
    private javax.swing.JPanel sliderWrapperPanel;
    private javax.swing.JCheckBox smoothAnimationCheckBox;
    private javax.swing.JLabel speedFpsLabel;
    private javax.swing.JLabel speedLabel;
    private javax.swing.JSpinner speedSpinner;
    private javax.swing.JLabel stepFramesLabel;
    private javax.swing.JLabel stepLabel;
    private javax.swing.JSpinner stepSpinner;
    private javax.swing.JButton stopButton;
    private javax.swing.JLabel toDividerLabel;
    private javax.swing.JSpinner toFrameSpinner;
    private javax.swing.JLabel toLabel;
    private javax.swing.JLabel toTotalLabel;
    // End of variables declaration//GEN-END:variables

    @Override
    public void structureAdded(StructureEvent e) {
    }

    @Override
    public void structureRemoved(StructureEvent e) {
    }

    @Override
    public void structureChanged(StructureEvent e) {
        if (e.getStructure() == structure) {
            if (structure == null) {
                setWindowTitle("");
            } else {
                setWindowTitle(structure.getName());
            }
        }
        if (!e.isSecondaryStructure()) {
            refreshStructure();
        }
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refreshStructure();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refreshStructure();
    }

    @Override
    public void onDynamicsStateChanged(Structure struct) {
        if (structure != null) {
            goToFrame(structure.getCurrentFrame(), true);
            if (!controller.isRunning() && smoothAnimationCheckBox.isSelected()) {
                // round frame when paused or stopped
                float frame = structure.getCurrentFrame();
                float subFrame = frame - (int) frame;
                if (subFrame > 0f) {
                    float curFrame;
                    if (frame <= structure.getSnapshotCount() - 1) {
                        curFrame = Math.round((frame - firstFrame) / (lastFrame - firstFrame + 1)
                                * ((lastFrame + extendedFrame) - firstFrame) + firstFrame);
                    } else {
                        // AJ: workaround which indicates a state betweeen last and first frames
                        // TODO fix in 3.0 and remove
                        curFrame = structure.getSnapshotCount() - 1 + extendedFrame;
                    }
                    structure.setCurrentFrame(curFrame); // TODO move to DynamicsController
                    setFrameSliderValue(Math.round(curFrame));
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
//    @Override
//    public void onAnimatedStructureChanged(Structure structure) {
//    }

    /**
     * {@inheritDoc}
     * <p>
     * When the speed is updated the speed spinner will be also updated.
     */
//    @Override
//    public void onAnimationSpeedChangedEvent(int framesPerSecond) {
//        // Updates a speed spinner if the valus is not the same.
//        if (controller.getFramesPerSecond() != (Integer) speedSpinner.getValue()) {
//            speedSpinner.setValue(controller.getFramesPerSecond());
//        }
//    }

}
