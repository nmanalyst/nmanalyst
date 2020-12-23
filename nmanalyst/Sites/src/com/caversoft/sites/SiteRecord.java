package com.caversoft.sites;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores information about a site of interest inside a structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SiteRecord {

    private final String name;
    /**
     * Type of the site.
     */
    private final SiteType siteType;
    /**
     * Decription of the source of the site (PDB source file, CSA, Uniprot...).
     */
    private final SiteSource source;
    /**
     * Records of residues forming the site.
     */
    private final List<ResidueRecord> residueRecords;

    public SiteRecord(String name, SiteType siteType, SiteSource source) {
        this.name = name;
        this.siteType = siteType;
        this.source = source;
        residueRecords = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public SiteType getSiteType() {
        return siteType;
    }

    public SiteSource getSource() {
        return source;
    }

    public List<ResidueRecord> getResidueRecords() {
        return residueRecords;
    }

    public void addResidueRecord(ResidueRecord r) {
        residueRecords.add(r);
    }

    @Override
    public String toString() {
        return name + " " + residueRecords.toString();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 23 * hash + (this.name != null ? this.name.hashCode() : 0);
        hash = 23 * hash + (this.residueRecords != null ? this.residueRecords.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final SiteRecord other = (SiteRecord) obj;
        if ((this.name == null) ? (other.name != null) : !this.name.equals(other.name)) {
            return false;
        }
        return this.residueRecords == other.residueRecords || (this.residueRecords != null && this.residueRecords.equals(other.residueRecords));
    }
}
