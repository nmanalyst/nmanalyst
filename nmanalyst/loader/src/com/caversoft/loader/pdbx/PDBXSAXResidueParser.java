package com.caversoft.loader.pdbx;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PDBXSAXResidueParser extends DefaultHandler {

    private List<Residue> residues = new ArrayList<>();
    private Map<String, Chain> chains = new HashMap<>();
    private Structure structure = null;
    private Residue currentResidue = null;

    public PDBXSAXResidueParser(Structure structure) {
        this.structure = structure;
    }

    public List<Residue> getResidues() {
        return residues;
    }

    public List<Chain> getChains() {
        return new ArrayList<>(chains.values());
    }

    @Override
    public void startDocument() throws SAXException {
    }

    @Override
    public void endDocument() throws SAXException {
    }

    @Override
    public void startElement(String uri, String localName,
            String qName, Attributes attributes) {
        switch (qName.toLowerCase()) {
            case "pdbx:pdbx_poly_seq_scheme": // create new residue
                currentResidue = new Residue();

                String chainIdef = attributes.getValue("asym_id");

                Chain chain;
                
                if (!chains.containsKey(chainIdef)) {
                    chain = new Chain();
                    chain.setIdentifier(chainIdef);
                    structure.addChain(chain);
                    chains.put(chain.getIdentifier(), chain);
                }
                
                chain = chains.get(chainIdef);

                String monId = attributes.getValue("mon_id");  // ASN, SER, GLY, ...
                String sequenceIdef = attributes.getValue("seq_id");
                int sequenceNumber = Integer.parseInt(sequenceIdef);
                currentResidue.setSequenceNumber(sequenceNumber);
                currentResidue.setSequenceIdef(sequenceIdef);
                currentResidue.setIdentifier(monId);
        
                residues.add(currentResidue);
                currentResidue.setChain(chain);
                chain.addResidue(currentResidue); 
                break;            
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
    }

    @Override
    public void characters(char ch[], int start, int length) {
    }

    @Override
    public void ignorableWhitespace(char ch[], int start, int length) {
    }
}
