package com.caversoft.loader.mol2;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters MOL2 files that have
 * extensions equal to: null {@code mol}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class MOL2StructureFileFilter extends StructureFileFilter {

    public MOL2StructureFileFilter() {
        super("MOL2 File", true, "mol2");
    }
}
