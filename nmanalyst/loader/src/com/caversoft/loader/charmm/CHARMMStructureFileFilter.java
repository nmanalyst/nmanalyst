package com.caversoft.loader.charmm;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters CHARMM files that have
 * extensions equal to: null {@code .psf},
 * {@code dcd}.
 *
 * @author Filip Volner <author12@nmanalyst.invalid>
 */
public class CHARMMStructureFileFilter extends StructureFileFilter {

    public CHARMMStructureFileFilter() {
        super("CHARMM topology file", true, "psf");
    }
}
