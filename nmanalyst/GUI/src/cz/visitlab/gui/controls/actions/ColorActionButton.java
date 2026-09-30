package cz.visitlab.gui.controls.actions;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import cz.visitlab.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import cz.visitlab.gui.controls.AbstractDataPanel;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.NonNull;

/**
 * A GUI component that displays a {@link ColorChooser} when a user click on it. The current color is obtained via a
 * specified supplier and the new color is forwarded to a specified consumer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorActionButton extends ActionButton implements ColorListener, ColorableComponent {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The registered color supplier which is used to obtain the color.
     */
    private final Supplier<Color> supplier;
    /**
     * The color consumer that can be used to customize how the selected color is applied.
     */
    private final Consumer<Color> consumer;
    /**
     * The controller this button is registered with as a color listener.
     */
    private final ColorController controller;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ActionColorButton}.
     *
     * @param text       the text for the popup color chooser
     * @param tooltip    the string to display as tool tip text (can be {@code null})
     * @param panel      the parent control panel
     * @param controller the controller that this action will listen to for color updates
     * @param supplier   the color supplier that can be used to customize how the color is computed
     * @param consumer   the color consumer that can be used to customize how the selected color is applied
     */
    public ColorActionButton(String text, String tooltip, @NonNull AbstractDataPanel<?> panel, @NonNull ColorController controller, @NonNull Supplier<Color> supplier, @NonNull Consumer<Color> consumer) {
        super("", tooltip, null, panel);

        controller.addColorListener(this);
        this.controller = controller;
        this.supplier = supplier;
        this.consumer = consumer;

        setBorder(javax.swing.BorderFactory.createLineBorder(Color.DARK_GRAY));
        setMaximumSize(new java.awt.Dimension(13, 13));
        setMinimumSize(new java.awt.Dimension(13, 13));
        setPreferredSize(new java.awt.Dimension(13, 13));

        // sets the background
        setBackground(supplier.get().toColor());
        setOpaque(true);

        registerAction(() -> {
            ColorChooser dialog = new ColorChooser(text, this, supplier.get().toColor());
            dialog.setVisible(true);
            if (dialog.getReturnStatus() == ColorChooser.RET_OK) {
                applyColor(dialog.getColor());
            }
        });
    }

    /**
     * Unregisters this button from the controller it listens to. The controller keeps every registered listener for
     * good, so a button whose panel has been discarded has to call this, otherwise it (and everything it references)
     * stays reachable and is still asked for a color.
     */
    public void dispose() {
        controller.removeColorListener(this);
    }

//==============================================================================
// ColorListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void colorableAdded(Colorable colorable) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void colorableRemoved(Colorable colorable) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeColorableChanged(Colorable colorable) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the background of this element will be updated using the registered color supplier.
     */
    @Override
    public void coloringChanged(ColoringGlobalType type) {
        setBackground(supplier.get().toColor());
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void coloringGroupRegistered() {
    }

//==============================================================================
// ColorableComponent
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void applyColor(Color color) {
        consumer.accept(color);
    }

}
