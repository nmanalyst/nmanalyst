package cz.caver.visualization.properties;

import cz.visitlab.core.controller.AbstractController;
import cz.caver.visualization.properties.basic.AlphabeticalProperty;
import cz.caver.visualization.properties.basic.AreaProperty;
import cz.caver.visualization.properties.basic.DataItemIDProperty;
import cz.caver.visualization.properties.basic.DonorAcceptorProperty;
import cz.caver.visualization.properties.basic.TimeProperty;
import cz.caver.visualization.properties.basic.HydrophobicityProperty;
import cz.caver.visualization.properties.basic.ChargeProperty;
import cz.caver.visualization.properties.basic.MergedItemsCountProperty;
import cz.caver.visualization.properties.basic.ResidueSequenceProperty;
import cz.caver.visualization.properties.basic.AtomElementProperty;
import cz.caver.visualization.properties.basic.AtomResidueIDProperty;
import cz.caver.visualization.properties.spatial.PositionXProperty;
import cz.caver.visualization.properties.spatial.PositionYProperty;
import cz.caver.visualization.properties.spatial.PositionZProperty;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.basic.ResidueSequenceChainProperty;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;

/**
 * The controller storing all registered properties that can be used to describe
 * data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = PropertyController_OLD.class)
public class PropertyController_OLD extends AbstractController {

    /**
     * Returns the instance of this controller using the default lookup API.
     *
     * @return the instance of this controller
     */
    public static PropertyController_OLD getDefault() {
        return Lookup.getDefault().lookup(PropertyController_OLD.class);
    }

    /**
     * The list of all registered properties.
     */
    protected final HashMap<IPropertyID, GenericProperty> registeredProperties = new HashMap<>();

    /**
     * Constructs a new controller and register all default properties.
     */
    public PropertyController_OLD() {
        // SPECIAL PROPERTIES
        registerProperty(SpecialPropertyID.ID, new DataItemIDProperty());

        // GENERAL
        registerProperty(PropertyID.ALPHABETICAL, new AlphabeticalProperty());
        registerProperty(PropertyID.TIME, new TimeProperty());
        registerProperty(PropertyID.AREA, new AreaProperty());
        registerProperty(PropertyID.POSITION_X, new PositionXProperty());
        registerProperty(PropertyID.POSITION_Y, new PositionYProperty());
        registerProperty(PropertyID.POSITION_Z, new PositionZProperty());

        // RESIDUE AND ATOMS
        registerProperty(PropertyID.HYDROPHOBICITY, new HydrophobicityProperty());
        registerProperty(PropertyID.CHARGE, new ChargeProperty());
        registerProperty(PropertyID.DONORS_ACCEPTORS, new DonorAcceptorProperty());
        registerProperty(PropertyID.RESIDUE_SEQUENCE_NUMBER, new ResidueSequenceProperty());
        registerProperty(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER, new ResidueSequenceChainProperty());
        registerProperty(PropertyID.ATOM_ELEMENT, new AtomElementProperty());
        registerProperty(PropertyID.ATOM_RESIDUE_ID, new AtomResidueIDProperty());
        //registerProperty(PropertyID.RESIDUE_SET, new ResidueSetProperty());

        // OTHER
        registerProperty(PropertyID.NUMBER_OF_MERGED_ITEMS, new MergedItemsCountProperty());
    }

    /**
     * Registers a new property.
     *
     * @param propertyID the ID under which the property will be registered
     * @param property the property to be registered
     *
     * @ if {@code property} is {@code null}
     * @throws IllegalStateException if {@code property} with the same ID was
     * already registered.
     *
     */
    public final void registerProperty(IPropertyID propertyID, GenericProperty property) {
        if (registeredProperties.containsKey(propertyID)) {
            // TODO: throw an exception? Log?
            //throw new IllegalStateException("The property with the given ID (" + property.getIdentifier() + ") is already registered");
        }
        registeredProperties.put(propertyID,  Assert.nonNullArgument(property, "property"));
    }

    /**
     * Returns the property registered with the specified ID. In case that there
     * is no property registered with the ID an IllegalStateException is thrown.
     *
     * @param propertyID the ID of the requested property
     * @return the registered property
     *
     * @throws IllegalStateException if there is no property registered with the
     * given identifier
     */
    public GenericProperty getProperty(IPropertyID propertyID) {
        if (!registeredProperties.containsKey(propertyID)) {
            throw new IllegalStateException("There is no property registered with the given identifier (" + propertyID.toString() + "). Make sure that the property was registered in the property controller.");
        }
        return registeredProperties.get(propertyID);
    }

    /**
     * Returns the collection of all registered properties.
     *
     * @return the collection or registered properties
     */
    public Collection<GenericProperty> getGenericProperties() {
        return registeredProperties.values();
    }

    /**
     * The helper static alias for the {@link #getProperty(IPropertyID)}. The
     * method returns the property registered with the specified identifier.
     *
     * @param propertyID the ID of the requested property
     * @return the registered property
     */
    /*public static GenericProperty getGenericProperty(IPropertyID propertyID) {
        return PropertyController.getDefault().getProperty(propertyID);
    }*/
    /**
     * Returns the set of generic properties corresponding to the specified
     * collection of IDs.
     *
     * @param propertyIDs the collection of IDs for the requested properties
     * @return the requested set of properties
     */
    /*public Set<GenericProperty> getGenericProperties(Collection<IPropertyID> propertyIDs) {
        Set<GenericProperty> result = new HashSet<>();
        for (IPropertyID propertyID : propertyIDs) {
            result.add(getGenericProperty(propertyID));
        }
        return result;
    }*/
    /**
     * The helper static alias for the {@link #getProperty(IPropertyID)}. The
     * method returns the property registered with the specified identifier and
     * cast it to {@link QuantitativeProperty_OLD}.
     *
     * @param propertyID the ID of the requested property
     * @return the registered quantitative property
     */
    public QuantitativeProperty_OLD<IDataItem_OLD> getQuantitativeProperty(IPropertyID propertyID) {
        try {
            return (QuantitativeProperty_OLD<IDataItem_OLD>) getProperty(propertyID);
        } catch (ClassCastException ex) {
            throw new IllegalArgumentException("The property registered with the specified identifier (" + propertyID + ") is not a quantitative property.");
        }
    }

    /**
     * Returns the set of quantitative properties corresponding to the specified
     * collection of IDs.
     *
     * @param propertyIDs the collection of IDs for the requested quantitative
     * properties
     * @return the requested set of quantitative properties
     */
    public Set<QuantitativeProperty_OLD<IDataItem_OLD>> getQuantitativeProperties(Collection<IPropertyID> propertyIDs) {
        Set<QuantitativeProperty_OLD<IDataItem_OLD>> result = new HashSet<>();
        propertyIDs.forEach((propertyID) -> {
            result.add(getQuantitativeProperty(propertyID));
        });
        return result;
    }

    /**
     * Returns the property registered with the specified identifier and cast it
     * to {@link CategoricalProperty_OLD}.
     *
     * @param propertyID the ID of the requested property
     * @return the registered quantitative property
     */
    public CategoricalProperty_OLD<IDataItem_OLD> getCategoricalProperty(IPropertyID propertyID) {
        try {
            return (CategoricalProperty_OLD<IDataItem_OLD>) getProperty(propertyID);
        } catch (ClassCastException ex) {
            throw new IllegalArgumentException("The property registered with the specified identifier (" + propertyID + ") is not a categorical property.");
        }
    }

    /**
     * Returns the set of categorical properties corresponding to the specified
     * collection of IDs.
     *
     * @param propertyIDs the collection of IDs for the requested categorical
     * properties
     * @return the requested set of categorical properties
     */
    public Set<CategoricalProperty_OLD<IDataItem_OLD>> getCategoricalProperties(Collection<IPropertyID> propertyIDs) {
        Set<CategoricalProperty_OLD<IDataItem_OLD>> result = new HashSet<>();
        for (IPropertyID propertyID : propertyIDs) {
            result.add(getCategoricalProperty(propertyID));
        }
        return result;
    }

    /**
     * Returns the identifier under which the specified property was registered.
     * In case that the property was not registered an IllegalStateException is
     * thrown.
     *
     * @param property the property whose identifier is requested
     * @return the property identifier
     */
    public IPropertyID getIdentifier(GenericProperty property) {
        for (IPropertyID propertyID : registeredProperties.keySet()) {
            if (registeredProperties.get(propertyID) == property) {
                return propertyID;
            }
        }
        throw new IllegalStateException("The property (" + property.getName() + ") was not registered. Make sure that the property was registered in the property controller.");
    }

    /**
     * Checks if there is a property registered with the specified identifier.
     *
     * @param identifier the identifier to check
     * @return {@code true} if there is a property registered with the given
     * identifier; {@code false} otherwise
     */
    public boolean isPropertyRegistered(IPropertyID identifier) {
        return registeredProperties.containsKey(identifier);
    }

    /**
     * Returns the property identified by the specified string or {@code null}
     * if no such property was find.
     *
     * @param propertyString the string
     * @return the property instance or {@code null} if there is no property
     * that could be identified by the given string
     */
    public GenericProperty findProperty(String propertyString) {
        for (IPropertyID propertyID : registeredProperties.keySet()) {
            if (registeredProperties.get(propertyID).getName().equals(propertyString) || propertyID.toString().equals(propertyString)) {
                return registeredProperties.get(propertyID);
            }
        }
        return null;
    }
}
