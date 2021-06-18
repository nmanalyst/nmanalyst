package com.caversoft.sites;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Type of site of interest.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
@WorkspaceType(uuid = "a4414fc8-97ea-4a0c-96f5-5b54fc9ba814")
public enum SiteType {

    /**
     * General location inside structure.
     */
    @XStreamAlias("STARTING_POINT")
    STARTING_POINT,
    /**
     * General site of interest.
     */
    @XStreamAlias("SITE")
    SITE,
    /**
     * General site for binding.
     */
    @XStreamAlias("BINDING_SITE")
    BINDING_SITE,
    /**
     * Binding site for enzymes.
     */
    @XStreamAlias("ACTIVE_SITE")
    ACTIVE_SITE
}
