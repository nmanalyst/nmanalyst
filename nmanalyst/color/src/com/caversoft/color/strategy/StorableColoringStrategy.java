package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Collections;
import java.util.Map;

/**
 * Storable counterpart of {@link ColoringStrategy}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = "73a27332-332c-4ef4-b54a-dfe307f7972f",
        fieldOrder = { "name", "coloringType", "colors" })
public class StorableColoringStrategy {

    // FIXME: Strings are vulnarable to changes
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("coloringType")
    public String coloringType;
    
    @XStreamAlias("colors")
    public Map<Integer, Color> colors;
    
    public StorableColoringStrategy() {
        // for deserialization
    }
    
    /**
     * Creates a new storable coloring strategy which will be stored without
     * colors.
     * 
     * @param strategy coloring strategy
     */
    public StorableColoringStrategy(ColoringStrategy strategy) {
        this(strategy, Collections.emptyMap());
    }
    
    /**
     * Creates a new storable coloring strategy which will be stored along with
     * {@code colors}.
     * 
     * @param strategy coloring strategy
     * @param colors colors
     */
    public StorableColoringStrategy(ColoringStrategy strategy, Map<Integer, Color> colors) {
        name = strategy.getName();
        coloringType = strategy.getType().getName();
        this.colors = colors;
    }
    
}
