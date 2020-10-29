package cz.caver.controller.labeling;

import com.caversoft.color.Color;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "f2aa864a-2544-4b8b-ab7f-7ac80b539c27",
        fieldOrder = { "type", "structure", "structureChainIdef", "structureElementIdef",
            "point", "text", "fontSize", "color" })
public class StorableCustomLabel {
    
    @XStreamAlias("type")
    public CustomLabelType type;
    
    @XStreamAlias("structure")
    public StorableStructure structure;
    
    @XStreamAlias("structureChainIdef")
    public String structureChainIdef;
    
    @XStreamAlias("structureElementIdef")
    public String structureElementIdef;
    
    @XStreamAlias("point")
    public Vector3f point;
    
    @XStreamAlias("text")
    public String text;
    
    @XStreamAlias("fontSize")
    public int fontSize;
    
    @XStreamAlias("color")
    public Color color;
    
    public StorableCustomLabel() {
        // For deserialization
    }
    
    public StorableCustomLabel(StorableStructure structure, StructureElement element, String text, int fontSize, Color color) {
        if (element instanceof Atom) {
            type = CustomLabelType.ATOM;
            Atom atom = (Atom) element;
            structureChainIdef = atom.getChain().getIdentifier();
            structureElementIdef = Integer.toString(atom.getSerialNumber());
        } else if (element instanceof Residue) {
            type = CustomLabelType.RESIDUE;
            Residue residue = (Residue) element;
            structureChainIdef = residue.getChain().getIdentifier();
            structureElementIdef = residue.getSequenceIdef();
        } else if (element instanceof Chain) {
            type = CustomLabelType.CHAIN;
            structureElementIdef = ((Chain) element).getIdentifier();
        }
        this.structure = structure;
        this.text = text;
        this.fontSize = fontSize;
        this.color = color;
    }
    
    public StorableCustomLabel(Vector3f point, String text, int fontSize, Color color) {
        type = CustomLabelType.POINT;
        this.point = point;
        this.text = text;
        this.fontSize = fontSize;
        this.color = color;
    }
    
}
