package cz.caver.renderer.effect.xml;

import java.util.List;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "vertexShaderPaths", "fragmentShaderPaths" })
public class PassNode {
    
    @XmlElement(name = "path")
    @XmlElementWrapper(name = "vertex-shaders")
    private List<String> vertexShaderPaths;
    
    @XmlElement(name = "path")
    @XmlElementWrapper(name = "fragment-shaders")
    private List<String> fragmentShaderPaths;

    public List<String> getVertexShaderPaths() {
        return vertexShaderPaths;
    }

    public List<String> getFragmentShaderPaths() {
        return fragmentShaderPaths;
    }
    
}