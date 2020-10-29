package cz.caver.workspace.impl.meta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlID;
import javax.xml.bind.annotation.XmlIDREF;
import javax.xml.bind.annotation.XmlType;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@XmlType(propOrder = { "uuid", "alias", "type", "kind", "superclass", "interfaces", "fields" })
public class TypeMeta {

    @XmlID
    @XmlAttribute(name = "uuid")
    private UUID uuid;
    
    @XmlElement(name = "alias")
    private String alias;
    
    @XmlElement(name = "type")
    private String type;
    
    @XmlAttribute(name = "kind")
    private TypeKind kind;
    
    @XmlIDREF
    @XmlElement(name = "superclass")
    private TypeMeta superclass;
    
    @XmlIDREF
    @XmlElement(name = "interface")
    @XmlElementWrapper(name = "interfaces")
    private List<TypeMeta> interfaces = new ArrayList<>();
    
    @XmlElement(name = "field")
    @XmlElementWrapper(name = "fields")
    private List<FieldMeta> fields;
    
    public TypeMeta() {
    }

    public TypeMeta(UUID uuid, String alias, Class<?> type, List<FieldMeta> fields) {
        this.uuid = uuid;
        this.alias = alias;
        this.type = type.getName();
        this.kind = getKind(type);
        this.fields = fields;
    }
    
    public TypeMeta(UUID uuid, String alias, TypeKind kind, String type, List<FieldMeta> fields) {
        this.uuid = uuid;
        this.alias = alias;
        this.type = type;
        this.kind = kind;
        this.fields = fields;
    }
    
    private static TypeKind getKind(Class<?> type) {
        if (type.isEnum()) {
            return TypeKind.ENUM;
        } else if (type.isInterface()) {
            return TypeKind.INTERFACE;
        } else {
            return TypeKind.CLASS;
        }
    }
    
    public UUID getUUID() {
        return uuid;
    }
    
    public String getAlias() {
        return alias;
    }

    public String getType() {
        return type;
    }

    public TypeKind getKind() {
        return kind;
    }

    public void setKind(TypeKind kind) {
        this.kind = kind;
    }
    
    public TypeMeta getSuperclass() {
        return superclass;
    }

    public void setSuperclass(TypeMeta superclass) {
        this.superclass = superclass;
    }
    
    public List<TypeMeta> getInterfaces() {
        return interfaces;
    }

    public List<FieldMeta> getFields() {
        return fields;
    }
    
    public boolean isEnum() {
        return kind == TypeKind.ENUM;
    }
    
    public boolean isInterface() {
        return kind == TypeKind.INTERFACE;
    }
    
    public boolean isClass() {
        return kind == TypeKind.CLASS;
    }
    
    public boolean implementsInterfaces() {
        return interfaces.size() > 0;
    }

    public void addInterface(TypeMeta iface) {
        interfaces.add(iface);
    }

    @Override
    public String toString() {
        return "TypeMeta{" + "uuid=" + uuid + ", alias=" + alias + ", type=" + type + ", kind=" + kind + '}';
    }
    
}
