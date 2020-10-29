package com.caversoft.tunnel.model;

import com.caversoft.structure.primary.Atom;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector4f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "0fc17022-331c-4321-b8ac-f2ee7f03ee34",
        fieldOrder = { "id", "snapshotId", "spheres", "gates", "bottleneckRadius",
            "contactAtomSerialNumbers", "name", "filename" })
public class StorableTunnelSnapshot {
    
    @XStreamAlias("id")
    public int id;
    
    @XStreamAlias("snapshotId")
    public int snapshotId;
    
    @XStreamAlias("spheres")
    public List<Vector4f> spheres;
    
    @XStreamAlias("gates")
    public List<Gate> gates;
    
    @XStreamAlias("bottleneckRadius")
    public float bottleneckRadius;
    
    @XStreamAlias("cotactAtomSerialNumbers")
    public List<Set<Integer>> contactAtomSerialNumbers;
    
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("filename")
    public String filename;
    
    public StorableTunnelSnapshot() {
        // For deserialization
    }
    
    public StorableTunnelSnapshot(TunnelSnapshot snapshot) {
        id = snapshot.getId();
        snapshotId = snapshot.getSnapshotId();
        spheres = snapshot.getSpheres();
        gates = snapshot.getGates();
        bottleneckRadius = snapshot.getBottleneckRadius();
        // TODO Why concactAtoms == null???
        if (snapshot.getContactAtoms() != null) {
            contactAtomSerialNumbers = new ArrayList<>();
            for (Set<Atom> atoms : snapshot.getContactAtoms()) {
                Set<Integer> atomSerialNumbers = new HashSet<>();
                for (Atom atom : atoms) {
                    atomSerialNumbers.add(atom.getSerialNumber());
                }
                contactAtomSerialNumbers.add(atomSerialNumbers);
            }
        }
        name = snapshot.getName();
        filename = snapshot.getFilename();
    }
    
}
