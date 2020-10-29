package com.caversoft.loader.pdbx;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PDBXSAXAtomParser extends DefaultHandler {

    private Structure structure = null;
    private Atom currentAtom = null;
    private Residue currentResidue = null;
    private List<Vector3f> atomPositions = new ArrayList<>();
    private StringBuilder buffer = new StringBuilder(128);
    private boolean bufferData = false;
    private int atomCounter = 0;

    public PDBXSAXAtomParser(Structure structure) {
        this.structure = structure;
    }

    @Override
    public void startDocument() throws SAXException {
    }

    @Override
    public void endDocument() throws SAXException {
    }

    public List<Vector3f> getAtomPositions() {
        return atomPositions;
    }

    @Override
    public void startElement(String uri, String localName,
            String qName, Attributes attributes) {
        switch (qName.toLowerCase()) {
            case "pdbx:atom_site": // create a new atom
                currentAtom = new Atom();
                currentAtom.setSerialNumber(Integer.parseInt(attributes.getValue("id")));
                currentAtom.setId(atomCounter++);
                atomPositions.add(new Vector3f());
                break;
            case "pdbx:auth_atom_id": // CB, O, CG, ...                
            case "pdbx:cartn_x":
            case "pdbx:cartn_y":
            case "pdbx:cartn_z":
            case "pdbx:auth_seq_id":
            case "pdbx:type_symbol":
                bufferData = true;
                buffer.delete(0, buffer.length());
                break;
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {

        switch (qName.toLowerCase()) {
            case "pdbx:atom_site":
                if (currentResidue != null) {
                    currentResidue.addAtom(currentAtom);
                }
                break;
            case "pdbx:auth_atom_id": // CB, O, CG, ...
                currentAtom.setName(buffer.toString());
                break;
            case "pdbx:cartn_x":
                atomPositions.get(currentAtom.getId()).x = Float.parseFloat(buffer.toString());
                break;
            case "pdbx:cartn_y":
                atomPositions.get(currentAtom.getId()).y = Float.parseFloat(buffer.toString());
                break;
            case "pdbx:cartn_z":
                atomPositions.get(currentAtom.getId()).z = Float.parseFloat(buffer.toString());
                break;
            case "pdbx:auth_seq_id":
                currentResidue = structure.findResidue(buffer.toString());
                break;
            case "pdbx:type_symbol":
                currentAtom.setElement((byte) Chemistry.getAtomType(buffer.toString()).getAtomicNumber());
                break;
        }

        bufferData = false;
    }

    @Override
    public void characters(char ch[], int start, int length) {
        if (bufferData) {
            buffer.append(ch, start, length);
        }
    }

    @Override
    public void ignorableWhitespace(char ch[], int start, int length) {
    }
}
