package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.io.binary.Token;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.migration.NodeInfo;
import cz.caver.workspace.migration.Type;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.io.input.CountingInputStream;


/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BinaryStreamPreProcessor {
    
    private final String ID_ATTRIBUTE;
    private final String CLASS_ATTRIBUTE;
    private final String REFERENCE_ATTRIBUTE;
    
    private Map<Long, String> names = new HashMap<>();
    private List<NodeInfo> nodes = new ArrayList<>();
    
    private CountingInputStream countingIn;
    private DataInputStream dataIn;
    
    private int beforeRead;
    private Token pushback;
    private Token.Formatter tokenFormatter = new Token.Formatter();
    
    private Set<TypeMeta> types;
    private Mapper mapper;
    private TypeAwarePathTracker pathTracker;

    public BinaryStreamPreProcessor(Set<TypeMeta> types, Mapper mapper) {
        this.types = types;
        this.mapper = mapper;
        // Set constants
        ID_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.ID_ATTRIBUTE);
        CLASS_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.CLASS_ATTRIBUTE);
        REFERENCE_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.REFERENCE_ATTRIBUTE);
    }
    
    public Map<Long, String> getStrings() {
        return Collections.unmodifiableMap(names);
    }

    public List<NodeInfo> getNodes() {
        return nodes;
    }
    
    public void process(byte[] buffer) throws IOException {
        countingIn = new CountingInputStream(new ByteArrayInputStream(buffer));
        dataIn = new DataInputStream(countingIn);
        
        Deque<NodeInfoImpl> nodeStack = new ArrayDeque<>();
        
        int beforeReadAhead = -1;
        boolean done = false;
        while (!done) {
            // Read token
            Token token = readToken();
            if (beforeReadAhead >= 0) {
                beforeRead = beforeReadAhead;
            }
            beforeReadAhead = -1;
            if (token.getType() == Token.TYPE_START_NODE) {
                String nodeName = getName(token);
                // New node encountered, push new position and store result
                NodeInfoImpl node = new NodeInfoImpl(beforeRead, nodeName);
                nodes.add(node);
                nodeStack.push(node);
                // Create type aware path tracker if first node
                if (pathTracker == null) {
                    pathTracker = new TypeAwarePathTracker(nodeName, types, mapper);
                }
                // Read token ahead to see if there are attributes
                beforeReadAhead = countingIn.getCount();
                token = readToken();
                if (token.getType() != Token.TYPE_ATTRIBUTE) {
                    // There are no attributes
                    pathTracker.pushElement(node.name, null);
                }
                pushBack(token);
            } else if (token.getType() == Token.TYPE_ATTRIBUTE) {
                NodeInfoImpl node = nodeStack.peek();
                // Store class attribute if present
                String attributeName = getName(token);
                if (attributeName.equals(ID_ATTRIBUTE)) {
                    node.id = Long.parseLong(token.getValue());
                } else if (attributeName.equals(REFERENCE_ATTRIBUTE)) {
                    node.reference = Long.parseLong(token.getValue());
                } else if (attributeName.equals(CLASS_ATTRIBUTE)) {
                    node.implType = token.getValue();
                }
                // Read token ahead to see if there are attributes
                beforeReadAhead = countingIn.getCount();
                token = readToken();
                if (token.getType() != Token.TYPE_ATTRIBUTE) {
                    // There are no more attributes
                    pathTracker.pushElement(node.name, node.implType);
                }
                pushBack(token);
            } else if (token.getType() == Token.TYPE_END_NODE) {
                // Pop current position and set length
                NodeInfoImpl node = nodeStack.pop();
                node.length = countingIn.getCount() - node.offset;
                node.type = pathTracker.getNodeType();
                pathTracker.popElement();
                // Root node was processed, we are done
                done = nodeStack.isEmpty();
            }
        }
    }
    
    private String getName(Token token) {
        return names.get(token.getId());
    }
    
    private Token readToken() throws IOException {
        Token token;
        if (pushback != null) {
            token = pushback;
            pushback = null;
        } else {
            beforeRead = countingIn.getCount();
            token = tokenFormatter.read(dataIn);
            if (token.getType() == Token.TYPE_MAP_ID_TO_VALUE) {
                // We have found string, process and read next token
                names.put(token.getId(), token.getValue());
                token = readToken();
            }
        }
        return token;
    }
    
    private void pushBack(Token token) {
        pushback = token;
    }
    
    private static class NodeInfoImpl implements NodeInfo {
        
        private int offset;
        private int length;
        private long id = 0;
        private long reference = 0;
        private String name;
        private String implType;
        private Type type;
        
        protected NodeInfoImpl(int offset, String name) {
            this.offset = offset;
            this.name = name;
        }
        
        @Override
        public int getOffset() {
            return offset;
        }

        @Override
        public int getLength() {
            return length;
        }

        @Override
        public long getId() {
            return id;
        }

        @Override
        public long getReference() {
            return reference;
        }
        
        @Override
        public boolean isObject() {
            return id > 0;
        }
        
        @Override
        public boolean isReference() {
            return reference > 0;
        }
        
        @Override
        public Type getType() {
            return type;
        }
        
    }
    
}
