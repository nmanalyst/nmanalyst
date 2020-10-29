package com.caversoft.loader.amber;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters Amber files that have
 * extensions equal to: null {@code .top},
 * {@code traj}.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id: AmberStructureFileFilter.java 102 2013-01-15 19:45:13Z xsustr $
 */
public class AmberTrajectoryFileFilter extends StructureFileFilter {

    public AmberTrajectoryFileFilter() {
        super("Amber trajectory file", true, "traj", "nc", "cdf", "netcdf");
    }
}
