package com.caversoft.loader.gromacs;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters Gromacs files that have
 * extensions equal to: null {@code .gro},
 * {@code xtc},
 * {@code trr}.
 *
 * @author Filip Volner <author12@nmanalyst.invalid>
 */
public class GromacsTrajectoryFileFilter extends StructureFileFilter {

    public GromacsTrajectoryFileFilter() {
        super("Gromacs trajectory file", true, "xtc", "trr");
    }
}
