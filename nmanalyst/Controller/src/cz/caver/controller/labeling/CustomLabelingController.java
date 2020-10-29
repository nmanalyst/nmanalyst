package cz.caver.controller.labeling;

import com.caversoft.log.Log;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.awt.Point;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = CustomLabelingController.class)
@WorkspaceMember(uuid = "6f19e02c-67a9-4218-b126-b6e27bf3fbf1",
        dependecies = "com.caversoft.loader.LoaderController")
public class CustomLabelingController implements StructureListener, StructureModificationListener,
        WorkspaceListener {
 
    private static final Log log = new Log(CustomLabelingController.class);
    
    private Map<Object, CustomLabel> customLabels = new IdentityHashMap<>();
    private Map<Point, String> customTexts = new HashMap<>();
    
    public CustomLabelingController() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
    }

    public void addCustomScreenText(Point p, String text) {
        customTexts.put(p, text);
    }
    
    public void removeCustomScreenTexts() {
        customTexts.clear();
    }
    
    public Map<Point, String> getCustomScreenTexts() {
        return customTexts;
    }
    
    public CustomLabel getCustomLabel(Object element) {
        if (customLabels.containsKey(element)) {
            return customLabels.get(element);
        }

        return null;
    }

    public void addCustomLabel(CustomLabel customLabel) {
        if (customLabel instanceof CustomPointLabel) {
            customLabels.put(((CustomPointLabel) customLabel).getPoint(), customLabel);
        } else {
            customLabels.put(customLabel.getElement(), customLabel);
        }
    }

    public void removeCustomLabel(AbstractStructureElement element) {
        if (customLabels.containsKey(element)) {
            customLabels.remove(element);
        }
    }
    
    public void removeAllLabels() {
        this.customLabels.clear();
    }

    public Collection<CustomLabel> getCustomLabels() {
        return customLabels.values();
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        Structure s = e.getStructure();
        Iterator<Map.Entry<Object, CustomLabel>> clIt = customLabels.entrySet().iterator();
        while (clIt.hasNext()) {
            Map.Entry<Object, CustomLabel> cl = clIt.next();
            if (cl.getValue().getElement().getStructure().equals(s)) {
                clIt.remove();
            }
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        // nothing
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        for (StructureElement se : removedElements) {
            Iterator<Map.Entry<Object, CustomLabel>> clIt = customLabels.entrySet().iterator();
            while (clIt.hasNext()) {
                Map.Entry<Object, CustomLabel> cl = clIt.next();
                if (cl.getValue().getElement().equals(se)) {
                    clIt.remove();
                }
            }
        }
    }
    
    @Override
    public Object save(SaveContext context) throws Exception {
        StorableCustomLabels labels = new StorableCustomLabels();
        
        // save custom labels
        labels.customLabels = new HashSet<>();
        for (Map.Entry<Object, CustomLabel> cl : customLabels.entrySet()) {
            Object subject = cl.getKey();
            CustomLabel label = cl.getValue();
            if (subject instanceof StructureElement) {
                StorableStructure structure = context.getStorable(label.getElement().getStructure(), StorableStructure.class);
                labels.customLabels.add(new StorableCustomLabel(structure, label.getElement(),
                        label.getText(), label.getFontSize(), label.getColor())); 
            } else if (subject instanceof Vector3f) {
                labels.customLabels.add(new StorableCustomLabel((Vector3f) subject,
                        label.getText(), label.getFontSize(), label.getColor()));
            } else {
                log.error("Unable to save label subject of type: " + subject.getClass().getName());
            }
        }
        
        // save custom texts
        labels.customTexts = new HashMap<>(customTexts);
        
        return labels;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableCustomLabels labels = (StorableCustomLabels) data;
        
        // load custom labels
        removeAllLabels();
        for (StorableCustomLabel label : labels.customLabels) {
            if (label.type == CustomLabelType.ATOM) {
                Structure structure = context.getObject(label.structure, Structure.class);
                if (structure == null) {
                    // structure may not have been loaded
                    log.info("Label " + label.text + " not loaded. Missing structure " + label.structure.name);
                    continue;
                }
                Chain chain = structure.getChain(label.structureChainIdef);
                Atom atom = chain.getAtom(Integer.parseInt(label.structureElementIdef));
                addCustomLabel(new CustomLabel(atom, label.text, label.fontSize, label.color));
            } else if (label.type == CustomLabelType.RESIDUE) {
                Structure structure = context.getObject(label.structure, Structure.class);
                if (structure == null) {
                    // structure may not have been loaded
                    log.info("Label " + label.text + " not loaded. Missing structure " + label.structure.name);
                    continue;
                }
                Chain chain = structure.getChain(label.structureChainIdef);
                Residue residue = chain.getResidue(label.structureElementIdef);
                addCustomLabel(new CustomLabel(residue, label.text, label.fontSize, label.color));
            } else if (label.type == CustomLabelType.CHAIN) {
                Structure structure = context.getObject(label.structure, Structure.class);
                if (structure == null) {
                    // structure may not have been loaded
                    log.info("Label " + label.text + " not loaded. Missing structure " + label.structure.name);
                    continue;
                }
                Chain chain = structure.getChain(label.structureElementIdef);
                addCustomLabel(new CustomLabel(chain, label.text, label.fontSize, label.color));
            } else if (label.type == CustomLabelType.POINT) {
                customLabels.put(label.point, new CustomPointLabel(label.point, label.text, label.fontSize, label.color));
            } else {
                log.error("Unable to load label subject of type: " + label.type);
            }
        }
        
        // load custom texts
        removeCustomScreenTexts();
        customTexts.putAll(labels.customTexts);
    }
    
}
