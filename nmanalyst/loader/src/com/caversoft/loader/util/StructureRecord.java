package com.caversoft.loader.util;

import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.StructureFileFormat;
import com.caversoft.loader.pdb.PDBReader;
import com.caversoft.loader.pqr.PQRReader;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.vecmath.Vector3f;

/**
 * What a workspace records of a structure's file at save, so that a file found or picked for the structure at load
 * can be told apart from another file of the same name: its atom count, a hash of its residue names and a hash of its
 * coordinates. All three are read from the file with the loader's own reader for its format (PDB or PQR; another
 * format gets no record), in the reader's order, coordinates at three decimals.
 */
public final class StructureRecord {

    private final int atomCount;
    private final String residueNamesSha256;
    private final String coordinatesSha256;

    private StructureRecord(int atomCount, String residueNamesSha256, String coordinatesSha256) {
        this.atomCount = atomCount;
        this.residueNamesSha256 = residueNamesSha256;
        this.coordinatesSha256 = coordinatesSha256;
    }

    /**
     * The record of a structure file, read with the loader's reader for the format.
     *
     * @return the record, or null when the format has no reader here or the file cannot be read as that format
     */
    public static StructureRecord read(File file, StructureFileFormat format) {
        if (file == null || !file.isFile() || (format != StructureFileFormat.PDB && format != StructureFileFormat.PQR)) {
            return null;
        }
        try (Reader in = LoaderUtils.determineInputReader(file)) {
            if (in == null) {
                return null;
            }
            PDBReader reader = format == StructureFileFormat.PQR ? new PQRReader(in) : new PDBReader(in);
            return of(reader.readStructures());
        } catch (Exception ex) {
            return null;
        }
    }

    /** The record of structures as a reader returned them. */
    static StructureRecord of(List<Structure> structures) throws NoSuchAlgorithmException {
        MessageDigest residues = MessageDigest.getInstance("SHA-256");
        MessageDigest coordinates = MessageDigest.getInstance("SHA-256");
        int atoms = 0;
        for (Structure s : structures) {
            for (Residue r : s.getResidues()) {
                residues.update((r.getIdentifier() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            for (Atom a : s.getAllAtoms()) {
                Vector3f p = a.getPosition(0);
                coordinates.update(String.format(Locale.ROOT, "%.3f %.3f %.3f\n", p.x, p.y, p.z)
                        .getBytes(StandardCharsets.UTF_8));
                atoms++;
            }
        }
        return new StructureRecord(atoms, hex(residues.digest()), hex(coordinates.digest()));
    }

    /** The record a workspace's manifest holds for a structure, or null when it holds none (saved before records). */
    public static StructureRecord of(StructureMapping mapping) {
        if (mapping == null || mapping.getAtomCount() == null || mapping.getResidueNamesSha256() == null
                || mapping.getCoordinatesSha256() == null) {
            return null;
        }
        return new StructureRecord(mapping.getAtomCount(), mapping.getResidueNamesSha256(), mapping.getCoordinatesSha256());
    }

    /** Writes this record into a manifest entry. */
    public void writeTo(StructureMapping mapping) {
        mapping.setAtomCount(atomCount);
        mapping.setResidueNamesSha256(residueNamesSha256);
        mapping.setCoordinatesSha256(coordinatesSha256);
    }

    /**
     * How a file differs from the record saved with the workspace, in words.
     *
     * @return null when it does not differ
     */
    public static String difference(File file, StructureFileFormat format, StructureRecord saved) {
        StructureRecord found = read(file, format);
        if (found == null) {
            return "it could not be read as a " + (format == null ? "structure" : format.name()) + " file";
        }
        List<String> differences = new ArrayList<>();
        if (found.atomCount != saved.atomCount) {
            differences.add(found.atomCount + " atoms where the saved file had " + saved.atomCount);
        }
        if (!found.residueNamesSha256.equals(saved.residueNamesSha256)) {
            differences.add("other residue names");
        }
        if (!found.coordinatesSha256.equals(saved.coordinatesSha256)) {
            differences.add("other coordinates");
        }
        return differences.isEmpty() ? null : String.join(", ", differences);
    }

    public int getAtomCount() {
        return atomCount;
    }

    public String getResidueNamesSha256() {
        return residueNamesSha256;
    }

    public String getCoordinatesSha256() {
        return coordinatesSha256;
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
