package cz.caver.visualization.newAPI.editable.ui;

import cz.caver.visualization.newAPI.editable.variables.EditableColor;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import javax.swing.JColorChooser;
import javax.swing.JDialog;
import javax.swing.JPanel;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of {@link EditableColor}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorVariableUI extends LabeledVariableUI<EditableColor> {

    /**
     * The color panel depicting the currently set color.
     */
    JPanel colorPanel = new JPanel();

    ;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ColorVariableUI} for a specific color variable.
     *
     * @param variable the editable variable that will be modified via this UI component
     */
    public ColorVariableUI(@NonNull EditableColor variable) {
        super(variable);

        colorPanel.setPreferredSize(new Dimension(30, 30));
        colorPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                colorPanelMouseClicked(evt);
            }
        });
        add(colorPanel);
        updateUIFromVariable();
    }

//==============================================================================
// AbstractVariableUI
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected void updateUIFromVariable() {
        colorPanel.setBackground(variable.get().toColor());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * The method invoked when user clicks on the {@link #colorPanel}. When invoked the color chooser will be displayed
     * and when a color is selected it will be passed to the variable controlled by this UI.
     *
     * @param evt the mouse event responsible for invocation
     */
    private void colorPanelMouseClicked(MouseEvent evt) {
        final JColorChooser colorChooser = new JColorChooser();
        JDialog dialog = JColorChooser.createDialog(
                this,
                variable.getName(),
                false,
                colorChooser,
                (ActionEvent event) -> {
                    variable.set(new com.caversoft.color.Color(colorChooser.getColor()));
                    colorPanel.setBackground(colorChooser.getColor());
                },
                (ActionEvent event) -> {
                    // nothing if cancel button was used
                });
        dialog.setVisible(true);
    }
}
