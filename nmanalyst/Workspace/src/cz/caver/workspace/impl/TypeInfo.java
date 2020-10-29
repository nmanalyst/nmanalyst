package cz.caver.workspace.impl;

import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TypeInfo {
    
    private UUID uuid;
    private Date timestamp;
    private String alias;
    private Class<?> type;
    private List<String> fieldOrder;

    public TypeInfo(UUID uuid, String alias, Class<?> type, List<String> fieldOrder) {
        this.uuid = uuid;
        this.alias = alias;
        this.type = type;
        this.fieldOrder = fieldOrder;
    }

    public UUID getUUID() {
        return uuid;
    }

    public Date getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Date timestamp) {
        this.timestamp = timestamp;
    }

    public String getAlias() {
        return alias;
    }

    public Class<?> getType() {
        return type;
    }

    public List<String> getFieldOrder() {
        return fieldOrder;
    }
    
}
