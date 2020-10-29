package cz.caver.workspace.migration;

import com.thoughtworks.xstream.io.ExtendedHierarchicalStreamReader;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface NodeReader extends ExtendedHierarchicalStreamReader {
    
    boolean skipToChild(String childNodeName);
    
}
