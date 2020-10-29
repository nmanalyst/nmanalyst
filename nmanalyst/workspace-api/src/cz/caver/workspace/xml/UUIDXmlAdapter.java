package cz.caver.workspace.xml;

import java.util.UUID;
import javax.xml.bind.annotation.adapters.XmlAdapter;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class UUIDXmlAdapter extends XmlAdapter<String, UUID> {

    @Override
    public String marshal(UUID value) {
        return value.toString();
    }
    
    @Override
    public UUID unmarshal(String value) {
        return UUID.fromString(value);
    }
    
}
