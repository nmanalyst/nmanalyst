package com.caversoft.structure.boundingbox;

import com.caversoft.structure.Structure;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.lookup.ServiceProvider;

/**
 * Stores computed object oriented bounding boxes for structures.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
@ServiceProvider(service = StructureOOBoundingBoxController.class)
public class StructureOOBoundingBoxController {

    private Map<Structure, StructureOOBoundingBox> ooBoundingBoxes = null;

    public StructureOOBoundingBoxController() {
        ooBoundingBoxes = new HashMap<>();
    }

    public StructureOOBoundingBox getOoBoundingBox(Structure structure) {
        return ooBoundingBoxes.get(structure);
    }

    public void setOoBoundingBox(Structure structure, StructureOOBoundingBox boundingBox) {
        ooBoundingBoxes.put(structure, boundingBox);
    }
}
