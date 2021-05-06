package cz.visitlab.visualization.properties;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.visualization.color.ContinuousColorScale;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import lombok.NonNull;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * The controller storing all registered properties that can be used to describe data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = PropertyController.class)
public class PropertyController extends AbstractController {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The cached instance of this controller to avoid the lookup API which turned out to be quite slow.
     */
    private static PropertyController instance = null;
    /**
     * This variable will be always {@code true} in runtime and should be always {@code false} when the code is run from
     * the IDE. The variable is set in the installer of the module and the idea is to avoid throwing exceptions in UI
     * designer.
     */
    public static boolean runtime = false;
    /**
     * The logger.
     */
    protected Log log = new Log(PropertyController.class);
    /**
     * The list of all registered properties.
     */
    protected final HashMap<IPropertyID, Property> registeredProperties = new HashMap<>();

//==============================================================================
// Factory
//==============================================================================
    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the default instance of this controller
     */
    public static PropertyController getDefault() {
        if (instance == null) {
            instance = Lookup.getDefault().lookup(PropertyController.class);
            if (instance == null) { // for cases where lookup is not available - this should happen only in the IDE
                instance = new PropertyController();
            }
        }
        return instance;
    }

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyController} and register all default properties.
     */
    public PropertyController() {
        registerProperty(SpecialPropertyID.ID, new CategoricalProperty());
        registerProperty(SpecialPropertyID.CLASS, new CategoricalProperty());
        //registerProperty(PropertyID.DEFAULT, new ScalarProperty());
        registerProperty(PropertyID.RESIDUE_SEQUENCE_NUMBER, new ScalarProperty());
        registerProperty(PropertyID.RESIDUE_NAME, new CategoricalProperty());
        registerProperty(PropertyID.TIME, new ScalarProperty(new ContinuousColorScale(Color.RED, Color.GRAY), "TIME FRAMES"));
        registerProperty(PropertyID.HYDROPHOBICITY, new ScalarProperty(new ContinuousColorScale(Color.GREEN, Color.BLUE)));
        registerProperty(PropertyID.DONORS_ACCEPTORS, new CategoricalProperty());
        registerProperty(PropertyID.CHARGE, new ScalarProperty());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new property.
     *
     * @param propertyID the ID under which the property will be registered
     * @param property   the property to be registered
     */
    public final void registerProperty(@NonNull IPropertyID propertyID, @NonNull Property property) {
        if (registeredProperties.containsKey(propertyID)) {
            log.warn(String.format(
                    "There was already a property registered with the ID ({0}). The old property ({1}) will be replaced by the new property ({2}).",
                    propertyID,
                    registeredProperties.get(propertyID).getClass().getSimpleName(),
                    property.getClass().getSimpleName()));
        }
        registeredProperties.put(propertyID, property);
    }

    /**
     * Returns the property registered with the specified ID. In case that there is no property registered with the ID
     * an IllegalStateException is thrown.
     *
     * @param property the ID of the requested property
     *
     * @return the registered property
     *
     * @throws IllegalStateException if there is no property registered with the given identifier
     */
    public Property getProperty(@NonNull IPropertyID property) {
        if (!registeredProperties.containsKey(property) && runtime) {
            throw new IllegalStateException("There is no property registered with the given identifier (" + property + "). Make sure that the property was registered with the property controller.");
        }
        return registeredProperties.get(property);
    }

    /**
     * Returns an unmodifiable collection of all registered properties.
     *
     * @return the unmodifiable collection of all registered properties
     */
    public Collection<Property> getProperties() {
        return Collections.unmodifiableCollection(registeredProperties.values());
    }

    /**
     * Returns the identifier under which the specified property was registered. In case that the property was not
     * registered an IllegalStateException is thrown.
     *
     * @param property the property whose identifier is requested
     *
     * @return the property identifier
     */
    public IPropertyID getIdentifier(@NonNull Property property) {
        for (IPropertyID propertyID : registeredProperties.keySet()) {
            if (registeredProperties.get(propertyID) == property) {
                return propertyID;
            }
        }
        if (runtime) {
            throw new IllegalStateException("The property (" + property.getName() + ") was not registered. Make sure that the property was registered with the property controller.");
        }
        return SpecialPropertyID.NONE; // this should not be ever run outside IDE
    }

    /**
     * A helper method that checks if a property registered with a specified identifier is of particular type. This
     * method is designed primarily for doing parameter validation in methods and constructors.
     *
     * @param property the identifier to check
     * @param clazz    the required property class
     *
     * @return the same identifier as on the input
     *
     * @throws IllegalArgumentException if the property is not of the requested type
     */
    public IPropertyID requireSpecificProperty(@NonNull IPropertyID property, @NonNull Class<? extends Property> clazz) {
        // ignore some special properties
        if (property == SpecialPropertyID.NONE) {
            return property;
        }
        if (!clazz.isInstance(getProperty(property)) && runtime) {
            throw new IllegalArgumentException("The property registered with the specified identifier (" + property + ") is not an instance of " + clazz.getName() + ".");
        }
        return property;
    }
}
