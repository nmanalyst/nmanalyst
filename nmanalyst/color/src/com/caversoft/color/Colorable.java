package com.caversoft.color;

import java.util.Map;

/**
 * Colorable entity.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public interface Colorable {

    /**
     * Gets present atom elements in the controllable entity.
     *
     * @return all present atom elements in the entity
     */
    Map<Integer, String> getPresentElements(ColoringType type);
}
