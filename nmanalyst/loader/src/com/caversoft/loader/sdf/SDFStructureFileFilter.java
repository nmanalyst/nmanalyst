package com.caversoft.loader.sdf;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters SDF files that have
 * extensions equal to: null {@code sdf}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SDFStructureFileFilter extends StructureFileFilter {

    public SDFStructureFileFilter() {
        super("SDF Structure Data File", true, "sdf", "sd");
    }
}
