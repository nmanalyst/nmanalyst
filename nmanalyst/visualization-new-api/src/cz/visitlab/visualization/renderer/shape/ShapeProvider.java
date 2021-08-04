package cz.visitlab.visualization.renderer.shape;

import cz.visitlab.visualization.renderer.shape.basic.DataItemShapeID;
import cz.visitlab.visualization.renderer.shape.basic.PointMark;
import cz.visitlab.visualization.renderer.shape.basic.CrossShape;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.renderer.shape.basic.BlockMark;
import cz.visitlab.visualization.renderer.shape.selectors.RectangularSelectorShape;
import cz.visitlab.visualization.renderer.shape.selectors.SelectorShapeID;
import java.awt.geom.Point2D;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.NonNull;
import org.openide.util.Exceptions;

/**
 * The static class supporting registering shapes
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ShapeProvider {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map of registered data item shapes and their respective generators.
     */
    private static Map<IDataItemShapeID, Function<IDataItem, AbstractVisualMark>> shapes;

    /**
     * The map of registered selector shapes and their respective generators.
     */
    private static Map<ISelectorShapeID, BiFunction<Point2D, Point2D, AbstractSelectorShape>> selectors;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * The static initializer that registers all the basic shapes provided by
     * this module.
     */
    static {
        shapes = new HashMap<>();
        ShapeProvider.registerDataItemShape(DataItemShapeID.POINT, PointMark.class);
        ShapeProvider.registerDataItemShape(DataItemShapeID.CROSS, CrossShape.class);
        ShapeProvider.registerDataItemShape(DataItemShapeID.BLOCK, BlockMark.class);

        selectors = new HashMap<>();
        ShapeProvider.registerSelectorShape(SelectorShapeID.RECTANGLE, RectangularSelectorShape.class);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a data item shape generated a specified data item.
     *
     * @param shapeID the shape identifier
     * @param item    the data item
     *
     * @return the generated data item shape
     */
    public static AbstractVisualMark getShape(@NonNull IDataItemShapeID shapeID, @NonNull IDataItem item) {
        return shapes.get(shapeID).apply(item);
    }

    /**
     * Returns a new selector shape generated based on a user-defined selection.
     *
     * @param shapeID the shape identifier
     * @param start   the start point of a user-defined selection
     * @param end     the end point of a user-defined selection
     *
     * @return the generated selector shape
     */
    public static AbstractSelectorShape getShape(@NonNull ISelectorShapeID shapeID, @NonNull Point2D start, @NonNull Point2D end) {
        return selectors.get(shapeID).apply(start, end);
    }

    /**
     * Registers a new data item shape using shape class.
     *
     * @param shapeID the shape identifier
     * @param clazz   the shape class
     */
    public static void registerDataItemShape(@NonNull IDataItemShapeID shapeID, @NonNull Class<? extends AbstractVisualMark> clazz) {
        registerDataItemShape(shapeID, (IDataItem item) -> {
            try {
                Constructor<? extends AbstractVisualMark> constructor = clazz.getConstructor(IDataItem.class);
                return constructor.newInstance(item);
            } catch (NoSuchMethodException | SecurityException | InstantiationException | IllegalAccessException | IllegalArgumentException | InvocationTargetException ex) {
                Exceptions.printStackTrace(ex);
            }
            // We use points shape as a default fallback.
            // TODO log
            return new PointMark(item);
        });
    }

    /**
     * Registers a new data item shape using explicit generator.
     *
     * @param shapeID   the shape identifier
     * @param generator the shape generator
     */
    public static void registerDataItemShape(@NonNull IDataItemShapeID shapeID, @NonNull Function<IDataItem, @NonNull AbstractVisualMark> generator) {
        shapes.put(shapeID, generator);
    }

    /**
     * Registers a new selector item shape using shape class.
     *
     * @param shapeID the shape identifier
     * @param clazz   the shape class
     */
    public static void registerSelectorShape(@NonNull ISelectorShapeID shapeID, @NonNull Class<? extends AbstractSelectorShape> clazz) {
        registerSelectorShape(shapeID, (start, end) -> {
            try {
                Constructor<? extends AbstractSelectorShape> constructor = clazz.getConstructor(Point2D.class, Point2D.class);
                return constructor.newInstance(start, end);
            } catch (NoSuchMethodException | SecurityException | InstantiationException | IllegalAccessException | IllegalArgumentException | InvocationTargetException ex) {
                Exceptions.printStackTrace(ex);
            }
            // We use rectangular selector shape as a default fallback.
            // TODO log
            return new RectangularSelectorShape(start, end);
        });
    }

    /**
     * Registers a new selector shape using explicit generator.
     *
     * @param shapeID   the shape identifier
     * @param generator the shape generator
     */
    public static void registerSelectorShape(@NonNull ISelectorShapeID shapeID, @NonNull BiFunction<Point2D, Point2D, AbstractSelectorShape> generator) {
        selectors.put(shapeID, generator);
    }
}
