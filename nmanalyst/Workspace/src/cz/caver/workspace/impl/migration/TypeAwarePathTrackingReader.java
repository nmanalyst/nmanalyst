package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.ErrorWriter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.ReaderWrapper;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.meta.TypeMeta;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TypeAwarePathTrackingReader extends ReaderWrapper {
    
    private final String CLASS_ATTRIBUTE;
    private final TypeAwarePathTracker pathTracker;
    
    public TypeAwarePathTrackingReader(HierarchicalStreamReader reader, Set<TypeMeta> types, Mapper mapper) {
        super(reader);
        CLASS_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.CLASS_ATTRIBUTE);
        pathTracker = new TypeAwarePathTracker(getNodeName(), types, mapper);
        pathTracker.pushElement(getNodeName(), null);
    }

    public TypeAwarePathTracker getPathTracker() {
        return pathTracker;
    }
    
    @Override
    public void moveDown() {
        super.moveDown();
        pathTracker.pushElement(getNodeName(), getAttribute(CLASS_ATTRIBUTE));
    }

    @Override
    public void moveUp() {
        super.moveUp();
        pathTracker.popElement();
    }

    @Override
    public void appendErrors(ErrorWriter errorWriter) {
        errorWriter.add("path", pathTracker.getPath().toString());
        super.appendErrors(errorWriter);
    }
    
}
