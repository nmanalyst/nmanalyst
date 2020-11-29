package cz.visitlab.visualization.deprecated;

//package cz.caver.visualization.newAPI.editable.ui;
//
//import static com.caversoft.log.Log.get;
//import cz.caver.visualization.newAPI.editable.variables.AbstractEditableCollection;
//import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
//import java.util.ArrayList;
//import java.util.List;
//import lombok.NonNull;
//
///**
// * The UI components that can be used to modify instances of any {@link AbstractEditableCollection}.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// * @param <T> the type of internal data representation in the editable variable
// */
//public class CollectionVariableUI<T> extends LabeledVariableUI<AbstractEditableCollection<T>> {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The list of generated UI components for each value withing the collection variable.
//     */
//    List<AbstractVariableUI<?>> variableUIs = new ArrayList<>();
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link CollectionVariableUI} for a specific editable variable. The constructor generates
//     * additional UI components for each value withing the collection variable.
//     *
//     * @param variable the editable variable that will be modified via this UI component
//     */
//    public CollectionVariableUI(@NonNull AbstractEditableCollection<T> variable) {
//        super(variable);
//
//        // Adds the individual UI elements for each variable within the collection.
//        for (IEditableVariable<T> var : variable.getVariables()) {
//            AbstractVariableUI<?> ui = var.generateVariableUI();
//            variableUIs.add(ui);
//            add(ui);
//        }
//    }
//
////==============================================================================
//// AbstractVariableUI
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the call is forwarded to all generated ui panels.
//     */
//    @Override
//    protected void updateUIFromVariable() {
//        for (LabeledVariableUI<?> ui : variableUIs) {
//            ui.updateUIFromVariable();
//        }
//    }
//}
