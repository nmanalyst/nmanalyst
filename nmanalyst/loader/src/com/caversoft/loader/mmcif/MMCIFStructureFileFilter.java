package com.caversoft.loader.mmcif;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters mmCIF files that have
 * extensions equal to: null {@code mmCIF}
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class MMCIFStructureFileFilter extends StructureFileFilter {

    public MMCIFStructureFileFilter() {
        super("mmCIF file", true, "cif");
    }
}
