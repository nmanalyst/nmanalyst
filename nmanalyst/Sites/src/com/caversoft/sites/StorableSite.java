package com.caversoft.sites;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;

/**
 * Storable representation of a {@link Site}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = StorableSite.UUID,
        fieldOrder = {"source", "externalId", "atomIdefs", "residueIdefs", "position"})
public class StorableSite {

    public static final String UUID = "352f75cc-282a-4482-9906-5359acd1588d";

    @XStreamAlias("source")
    public SiteSource source;

    @XStreamAlias("externalId")
    public int externalId;

    /**
     * Atom identifiers formatted as {@code ChainIdef:AtomSerialNumber}.
     */
    @XStreamAlias("atomIdefs")
    public List<String> atomIdefs;

    /**
     * Residue identifiers formatted as {@code ChainIdef:ResidueSequenceNumber}
     * or as {@code ResidueId} in case of old data.
     */
    @XStreamAlias("residueIdefs")
    public List<String> residueIdefs;

    @XStreamAlias("position")
    public Vector3f position;

    public StorableSite() {
        // deserialization
    }

    public StorableSite(Site site) {
        source = site.getSource();
        externalId = site.getExternalId();
        atomIdefs = new ArrayList<>();
        for (Atom atom : site.getAtoms()) {
            atomIdefs.add(atom.getChain().getIdentifier() + ":" + atom.getSerialNumber());
        }
        residueIdefs = new ArrayList<>();
        for (Residue residue : site.getResidues()) {
            residueIdefs.add(residue.getChainSequenceIdef());
        }
        position = site.getPosition();
    }
    
    public List<Atom> getAtoms(Structure structure) {
        return atomIdefs.stream()
                .map(id -> structure.findAtom(id))
                .collect(Collectors.toList());
    }
    
    public List<Residue> getResidues(Structure structure) {
        String idef = residueIdefs.stream().findAny().orElse(null);
        if (idef != null && !idef.contains(":")) {
            // residues were stored using ids from 20.9.2016 to 31.7.2017
            List<Integer> ids = residueIdefs.stream()
                    .map(id -> Integer.parseInt(id))
                    .collect(Collectors.toList());
            return structure.getResiduesByIds(ids);
        }
        
        return residueIdefs.stream()
                .map(id -> structure.findResidue(id))
                .collect(Collectors.toList());
    }
    
    /*
     * Migrations.
     */
    
    /*
     * Adds "int externalId" field with default value -1.
     */
    @WorkspaceMigration(timestamp = "1.8.2016 15:40", typeUUID = StorableSite.UUID,
            typeMigrations = {
                @WorkspaceMigration.TypeMigration(typeUUID = StorableSite.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                        fieldAlias = "externalId", fieldType = "int")
            }
    )
    private static void addExternalId(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        // the source is in the node that is being migrated (<StorableSite>)
        // start a new node with same name and copy id
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));

        // copy source field
        mc.copyChild(source, destination);

        // write externalId field
        destination.startNode("externalId");
        destination.setValue("-1");
        destination.endNode();

        // copy remaining fields
        mc.copyChildren(source, destination);

        // end the migrated node
        destination.endNode();
    }

    /*
     * Migrates atomSerialNumbers (list of ints) to atomIdefs (list of Strings)
     * and residueSequenceNumbers (list of ints) to residueIdefs (list of Strings).
     */
    @WorkspaceMigration(timestamp = "31.7.2017 15:30", typeUUID = StorableSite.UUID,
            typeMigrations = {
                @WorkspaceMigration.TypeMigration(typeUUID = StorableSite.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                        fieldAlias = "atomIdefs", fieldType = "java.util.List"),
                @WorkspaceMigration.TypeMigration(typeUUID = StorableSite.UUID, kind = WorkspaceMigration.TypeMigrationKind.FIELD_ADDED,
                        fieldAlias = "residueIdefs", fieldType = "java.util.List")
            }
    )
    private static void migrateAtomAndResidueIdefs(HierarchicalStreamReader source,
            HierarchicalStreamWriter destination, MigrationContext mc) throws MigrationException {
        // the source is in the node that is being migrated (<StorableSite>)
        // start a new node with same name and copy id
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));

        // copy source field
        mc.copyChild(source, destination);
        // copy externalId field
        mc.copyChild(source, destination);
        
        // write atomIdefs field
        source.moveDown();
        destination.startNode("atomIdefs");
        destination.addAttribute("id", source.getAttribute("id"));
        
        // write idefs
        copyIdentifiers(source, destination);
        
        // end atomIdefs field
        destination.endNode();
        source.moveUp();
        
        // write residueIdefs field
        source.moveDown();
        destination.startNode("residueIdefs");
        destination.addAttribute("id", source.getAttribute("id"));
        
        // write idefs
        copyIdentifiers(source, destination);
        
        // end atomIdefs field
        destination.endNode();
        source.moveUp();
        
        // copy remaining fields
        mc.copyChildren(source, destination);

        // end the migrated node
        destination.endNode();
    }
    
    private static void copyIdentifiers(HierarchicalStreamReader source, HierarchicalStreamWriter destination) {
        // copy int identifiers as strings
        while (source.hasMoreChildren()) {
            source.moveDown();
            destination.startNode("string");
            destination.setValue(source.getValue());
            destination.endNode();
            source.moveUp();
        }
    }
    
}
