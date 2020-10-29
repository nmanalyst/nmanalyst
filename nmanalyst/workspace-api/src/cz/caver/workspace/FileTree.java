package cz.caver.workspace;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class FileTree {
    
    private File file;
    private Set<FileTree> children = null;
    
    public FileTree(File file) {
        this.file = file;
    }
    
    public File getFile() {
        return file;
    }
    
    public Set<FileTree> getChildren() {
        if (hasChildren()) {
            return children;
        } else {
            return Collections.emptySet();
        }
    }
    
    public void addChild(File file) {
        if (isLeaf()) {
            children = new HashSet<>();
        }
        children.add(new FileTree(file));
    }
    
    public boolean hasChildren() {
        return children != null;
    }
    
    public boolean isLeaf() {
        return !hasChildren();
    }
    
}
