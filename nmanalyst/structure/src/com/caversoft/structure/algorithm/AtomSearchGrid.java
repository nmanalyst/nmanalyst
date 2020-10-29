package com.caversoft.structure.algorithm;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;

/**
 * Class for faster searching in set of atoms, when you need to search atoms
 * by their location. The class is an implementation of spatial hashing.
 */
public class AtomSearchGrid {
    
    private static float DEFAULT_CELL_SIZE = 5f;
    
    // tato trieda sluzi len na to, aby som mohol mat maticu listov
    private static class AtomList {
        List<Atom> list = new ArrayList<>();
    }
    
    private final float cellSize;
    private final AtomList[][][] grid;
    private final int[] subdivision = new int[3];
    private final Vector3f minXYZ;
    
    private static int getNearestSnapshot(Set<Atom> atoms) {
        if (atoms.isEmpty()) {
            return -1; // the value is not used
        }
        return atoms.iterator().next().getStructure().getNearestSnaphotId();
    }
    
    public AtomSearchGrid(Set<Atom> atoms, Vector3f minXYZ, Vector3f maxXYZ) {
        this(atoms, getNearestSnapshot(atoms), minXYZ, maxXYZ);
    }
    
    public AtomSearchGrid(Set<Atom> atoms, int snapshot, Vector3f minXYZ, Vector3f maxXYZ) {
        this(atoms, snapshot, minXYZ, maxXYZ, DEFAULT_CELL_SIZE);
    }
    
    public AtomSearchGrid(Set<Atom> atoms, int snapshot, Vector3f minXYZ, Vector3f maxXYZ, float cellSize) {
        this.minXYZ = minXYZ;
        this.cellSize = cellSize;
        subdivision[0] = (int) Math.ceil((maxXYZ.x - minXYZ.x) / cellSize);
        subdivision[1] = (int) Math.ceil((maxXYZ.y - minXYZ.y) / cellSize);
        subdivision[2] = (int) Math.ceil((maxXYZ.z - minXYZ.z) / cellSize);
        grid = new AtomList[subdivision[0]][subdivision[1]][subdivision[2]];
        
        for (Atom atom : atoms) {
            addAtom(atom, snapshot);
        }
    }

    public AtomSearchGrid(Structure structure, Vector3f minXYZ, Vector3f maxXYZ) {
        this(structure != null ? new HashSet<>(structure.getAtomsExcludingSolvent()) : new HashSet<Atom>(), minXYZ, maxXYZ);
    }
    
    public float getCellSize() {
        return cellSize;
    }
    
    public int[] getLocalCoords(Tuple3f p) {
        return getLocalCoords(p.x, p.y, p.z);
    }
    
    public int[] getLocalCoords(float x, float y, float z) {
        Vector3f globalCoords = new Vector3f(x, y, z);
        globalCoords.sub(minXYZ);
        globalCoords.scale(1f / cellSize);
        
        int[] coords = new int[3];
        coords[0] = (int) globalCoords.x;
        coords[1] = (int) globalCoords.y;
        coords[2] = (int) globalCoords.z;
        
        return coords;
    }
    
    private boolean inBounds(int[] coords) {
        for (int i = 0; i < 3; i++) {
            if (coords[i] < 0 || coords[i] >= subdivision[i]) {
                return false;
            }
        }
        return true;
    }
    
    private void addAtom(Atom atom, int snapshot) {
        int[] coords = getLocalCoords(atom.getPosition(snapshot));
        if (!inBounds(coords)) {
            // TODO: Why this happens while computing LSMS?
            //System.err.println("ATOM NOT IN BOUNDING BOX!: " + atom.toString() + " <chain " + atom.getResidue().getChain().getIdentifier() + ">");
            return;
        }
        if (grid[coords[0]][coords[1]][coords[2]] == null) {
            grid[coords[0]][coords[1]][coords[2]] = new AtomList();
        }
        grid[coords[0]][coords[1]][coords[2]].list.add(atom);
    }
    
    public List<Atom> getCellContent(int x, int y, int z) {
        int coords[] = { x, y, z };
        if (!inBounds(coords) || grid[x][y][z] == null) {
            return null;
        }
        return grid[x][y][z].list;
    }
    
}
