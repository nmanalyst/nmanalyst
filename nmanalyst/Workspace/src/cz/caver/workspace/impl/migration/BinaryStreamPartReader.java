package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.converters.ErrorWriter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.StreamException;
import com.thoughtworks.xstream.io.binary.Token;
import cz.caver.workspace.migration.NodeReader;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BinaryStreamPartReader implements NodeReader {

    private DataInputStream in;
    private DepthState depthState = new DepthState();
    private Map<Long, String> strings;
    
    private Token pushback;
    private Token.Formatter tokenFormatter = new Token.Formatter();
    
    public BinaryStreamPartReader(byte[] buffer, int offset, int length, Map<Long, String> strings) {
        this.strings = strings;
        in = new DataInputStream(new ByteArrayInputStream(buffer, offset, length));
        moveDown();
    }
    
    @Override
    public boolean hasMoreChildren() {
        return depthState.hasMoreChildren();
    }

    @Override
    public String getNodeName() {
        return depthState.getName();
    }

    @Override
    public String getValue() {
        return depthState.getValue();
    }

    @Override
    public String getAttribute(String name) {
        return depthState.getAttribute(name);
    }

    @Override
    public String getAttribute(int index) {
        return depthState.getAttribute(index);
    }

    @Override
    public int getAttributeCount() {
        return depthState.getAttributeCount();
    }

    @Override
    public String getAttributeName(int index) {
        return depthState.getAttributeName(index);
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Iterator getAttributeNames() {
        return depthState.getAttributeNames();
    }

    @Override
    public void moveDown() {
        depthState.push();
        Token firstToken = readToken();
        switch (firstToken.getType()) {
            case Token.TYPE_START_NODE:
                depthState.setName(strings.get(firstToken.getId()));
                break;
            default:
                throw new StreamException("Expected StartNode");
        }
        while (true) {
            Token nextToken = readToken();
            switch (nextToken.getType()) {
                case Token.TYPE_ATTRIBUTE:
                    depthState.addAttribute(strings.get(nextToken.getId()), nextToken.getValue());
                    break;
                case Token.TYPE_VALUE:
                    depthState.setValue(nextToken.getValue());
                    break;
                case Token.TYPE_END_NODE:
                    depthState.setHasMoreChildren(false);
                    pushBack(nextToken);
                    return;
                case Token.TYPE_START_NODE:
                    depthState.setHasMoreChildren(true);
                    pushBack(nextToken);
                    return;
                default:
                    throw new StreamException("Unexpected token " + nextToken);
            }
        }
    }

    @Override
    public void moveUp() {
        depthState.pop();
        // We're done with this depth. Skip over all tokens until we get to the end.
        int depth = 0;
        slurp:
        while (true) {
            Token nextToken = readToken();
            switch(nextToken.getType()) {
                case Token.TYPE_END_NODE:
                    if (depth == 0) {
                        break slurp;
                    } else {
                        depth--;
                    }
                    break;
                case Token.TYPE_START_NODE:
                    depth++;
                    break;
                default:
                    // Ignore other tokens
            }
        }
        // Peek ahead to determine if there are any more kids at this level.
        Token nextToken = readToken();
        switch(nextToken.getType()) {
            case Token.TYPE_END_NODE:
                depthState.setHasMoreChildren(false);
                break;
            case Token.TYPE_START_NODE:
                depthState.setHasMoreChildren(true);
                break;
            default:
                throw new StreamException("Unexpected token " + nextToken);
        }
        pushBack(nextToken);
    }
    
    @Override
    public boolean skipToChild(String childNodeName) {
        while (hasMoreChildren()) {
            moveDown();
            if (getNodeName().equals(childNodeName)) {
                return true;
            }
            moveUp();
        }
        return false;
    }
    
    private Token readToken() {
        if (pushback == null) {
            try {
                Token token = tokenFormatter.read(in);
                switch (token.getType()) {
                    case Token.TYPE_MAP_ID_TO_VALUE:
                        // Ignore, we have strings already, read next one
                        return readToken();
                    default:
                        return token;
                }
            } catch (IOException e) {
                throw new StreamException(e);
            }
        } else {
            Token result = pushback;
            pushback = null;
            return result;
        }
    }

    public void pushBack(Token token) {
        if (pushback == null) {
            pushback = token;
        } else {
            // If this happens, I've messed up :( -joe.
            throw new Error("Cannot push more than one token back");
        }
    }

    @Override
    public void close() {
        try {
            in.close();
        } catch (IOException e) {
            throw new StreamException(e);
        }
    }

    @Override
    public String peekNextChild() {
        if (depthState.hasMoreChildren()) {
            return strings.get(pushback.getId());
        }
        return null;
    }

    @Override
    public HierarchicalStreamReader underlyingReader() {
        return this;
    }

    @Override
    public void appendErrors(ErrorWriter errorWriter) {
        // TODO: When things go bad, it would be good to know where!
    }
    
    private static class DepthState {

        private static final String EMPTY_STRING = "";

        private static class State {
            String name;
            String value;
            List<Attribute> attributes;
            boolean hasMoreChildren;
            State parent;
        }

        private static class Attribute {
            String name;
            String value;
        }

        private State current;

        public void push() {
            State newState = new State();
            newState.parent = current;
            current = newState;
        }

        public void pop() {
            current = current.parent;
        }

        public String getName() {
            return current.name;
        }

        public void setName(String name) {
            current.name = name;
        }

        public String getValue() {
            return current.value == null ? EMPTY_STRING : current.value;
        }

        public void setValue(String value) {
            current.value = value;
        }

        public boolean hasMoreChildren() {
            return current.hasMoreChildren;
        }

        public void setHasMoreChildren(boolean hasMoreChildren) {
            current.hasMoreChildren = hasMoreChildren;
        }

        public void addAttribute(String name, String value) {
            Attribute attribute = new Attribute();
            attribute.name = name;
            attribute.value = value;
            if (current.attributes == null) {
                current.attributes = new ArrayList<>();
            }
            current.attributes.add(attribute);
        }

        public String getAttribute(String name) {
            if (current.attributes == null) {
                return null;
            } else {
                for (Attribute attribute : current.attributes) {
                    if (attribute.name.equals(name)) {
                        return attribute.value;
                    }
                }
                return null;
            }
        }

        public String getAttribute(int index) {
            if (current.attributes == null) {
                return null;
            } else {
                Attribute attribute = current.attributes.get(index);
                return attribute.value;
            }
        }

        public String getAttributeName(int index) {
            if (current.attributes == null) {
                return null;
            } else {
                Attribute attribute = current.attributes.get(index);
                return attribute.name;
            }
        }

        public int getAttributeCount() {
            return current.attributes == null ? 0 : current.attributes.size();
        }

        @SuppressWarnings("unchecked")
        public Iterator<String> getAttributeNames() {
            if (current.attributes == null) {
                return Collections.EMPTY_SET.iterator();
            } else {
                final Iterator<Attribute> attributeIterator = current.attributes.iterator();
                return new Iterator<String>() {
                    @Override
                    public boolean hasNext() {
                        return attributeIterator.hasNext();
                    }

                    @Override
                    public String next() {
                        Attribute attribute = attributeIterator.next();
                        return attribute.name;
                    }

                    @Override
                    public void remove() {
                        throw new UnsupportedOperationException();
                    }
                };
            }
        }
    }
    
}