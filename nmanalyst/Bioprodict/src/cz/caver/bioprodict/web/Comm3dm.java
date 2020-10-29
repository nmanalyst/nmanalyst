package cz.caver.bioprodict.web;

import com.caversoft.core.gui.dialog.Dialogs;
import cz.caver.bioprodict.Article3dm;
import cz.caver.bioprodict.Compound3dm;
import cz.caver.bioprodict.Compound3dmType;
import cz.caver.bioprodict.Literature3dm;
import cz.caver.bioprodict.LiteratureMutation3dm;
import cz.caver.bioprodict.LiteraturePosition3dm;
import cz.caver.bioprodict.Position3dm;
import cz.caver.bioprodict.Structure3dm;
import cz.caver.bioprodict.SuperFamily3dm;
import cz.caver.controller.web.WebComm;
import cz.caver.security.licences.Licence;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import javax.xml.xpath.XPathExpressionException;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Comm3dm {

    public static Licence LICENCE;
    private final String baseUrl = "https://3dm.invalid";
    private static String sessionString = null;
    private static int FAMILY_ID = 1;
    private static int SUBSET_ID = 1;
    private static int NUMBERING_SCHEME = -1;
    public static String ERROR_MESSAGE = "";

    public void init() {
        try {
            if (sessionString == null) { // TODO: add time ensurance that the session has not expired!
                sessionString = this.login();
            }
            
//            if(LICENCE == null) {
//                LICENCE = new Licence();
//            }
        } catch (UnknownHostException e) {
            Dialogs.networkConnectionNotWorking();
        } catch (Exception e) {
            System.err.println(e.toString());
        }
    }

    private String login() throws Exception {
        return this.sendRequest("output", "token", String.format("username=%s&password=%s", LICENCE.getUserName(), LICENCE.getPassword()));
    }

    private String sendRequest(String category, String mode, String restUrl) throws Exception {
        if (sessionString != null) {
            return WebComm.sendGetRequest(baseUrl + String.format("username=%s&sessionstring=%s", LICENCE.getUserName(), sessionString), String.format("category=%s&mode=%s&%s", category, mode, restUrl));
        } else {
            return WebComm.sendGetRequest(baseUrl, String.format("category=%s&mode=%s&%s", category, mode, restUrl));
        }
    }

    private Document sendRequestGetXml(String category, String mode) {
        return this.sendRequestGetXml(category, mode, "");
    }

    private Document sendRequestGetXml(String category, String mode, String restUrl) {
        try {
            String data = sendRequest(category, mode, restUrl);

            if (data != null) {
                if (data.startsWith("ERROR:")) {
                    System.err.println(data);
                    ERROR_MESSAGE = data;
                    return null;
                } else {
                    ERROR_MESSAGE = "";
                    return WebComm.loadXml(data);
                }
            }
        } catch (Exception e) {
            System.err.println(e.toString());
        }
        return null;
    }

    public Document getSuperFamiliesXmlDoc() {
        return this.sendRequestGetXml("xml", "superfamilyinfo");
    }

    private List<SuperFamily3dm> getSuperFamiliesFromXmlDoc(Document xml) {
        List<SuperFamily3dm> superFamilies = new ArrayList<>();

        NodeList nodes = xml.getElementsByTagName("superfamily");

        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            String id = node.getAttributes().getNamedItem("sfamid").getTextContent();

            superFamilies.add(new SuperFamily3dm(id, node.getTextContent()));
        }

        return superFamilies;
    }

    public List<SuperFamily3dm> getSuperFamilies() {
        Document xml = this.getSuperFamiliesXmlDoc();

        if(xml == null)
            return null;
        
        return this.getSuperFamiliesFromXmlDoc(xml);
    }

    public Document getSuperFamilySubset(String familyID) {
        return this.sendRequestGetXml("xml", "listsubsets", String.format("familyid=%s", familyID));
    }

    public List<Compound3dm> searchCompounds(SuperFamily3dm superFam, String keyword) {

        Document xml = this.sendRequestGetXml("xml", "identifierinfo", String.format("sfamid=%s&identifier=%s&familyid=%d&subsetid=%d&numberingscheme=%d", superFam.getId(), keyword, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        if (xml == null) {
            return null;
        }

        List<Compound3dm> compounds = new ArrayList<>();

        NodeList nodes = xml.getFirstChild().getChildNodes();

        for (int i = 0; i < nodes.getLength(); i++) { // structures, drugs, etc. level                        
            Node groupsNode = nodes.item(i);

            for (int j = 0; j < groupsNode.getChildNodes().getLength(); j++) {
                Node node = groupsNode.getChildNodes().item(j);

                Compound3dmType type = Compound3dmType.parseFromName(node.getNodeName());
                String idef = node.getTextContent();

                compounds.add(new Compound3dm(type, idef));
            }
        }

        return compounds;
    }

    public Document getStructuresXmlDoc(SuperFamily3dm superFamily, String idef) {

        return this.sendRequestGetXml("xml", "getcompound", String.format("sfamid=%s&structures=%s&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily.getId(), idef, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));
    }

    public List<Structure3dm> getStructures(SuperFamily3dm superFamily, Compound3dm compound) throws XPathExpressionException {
        Document xml = this.getStructuresXmlDoc(superFamily, compound.getIdef());

        if (xml == null) {
            return null;
        }

        List<Structure3dm> structures = new ArrayList<>();

        Node root = xml.getFirstChild();
        for (int i = 0; i < root.getChildNodes().getLength(); i++) { // <structures>
            Node structuresN = root.getChildNodes().item(i);

            for (int j = 0; j < structuresN.getChildNodes().getLength(); j++) { // <structure>
                Node structN = structuresN.getChildNodes().item(j);

                String name = structN.getAttributes().getNamedItem("proteinname").getTextContent();
                int proteinId = Integer.parseInt(structN.getAttributes().getNamedItem("proteinid").getTextContent());
                int alnseqid = Integer.parseInt(structN.getAttributes().getNamedItem("alnseqid").getTextContent());
                String data = structN.getTextContent();

                structures.add(new Structure3dm(name, proteinId, alnseqid, data));
            }
        }

        return structures;
    }

    /**
     *
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getBFactor(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "bvalue", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getConservation(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "topconserved", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getCorrelations(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "correlatedmutations", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getLigandContacts(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "ligandcontacts", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getRMSD(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "rmsd", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getMutations(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "mutations", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getIntraMolecularContacts(String superFamily, String code, int listSize, int minValue) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&listsize=%d&minvalue=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "sidechainaccessibility", code, listSize, minValue, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getSideChainAccessibility(String superFamily, String code) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "sidechainaccessibility", code, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @param listSize
     * @param minValue
     * @return
     */
    public List<Position3dm> getHydrophobicity(String superFamily, String code) {
        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "hydrophobicity", code, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param superFamily
     * @param keyword
     * @param values
     * @return
     */
    public Literature3dm getLiterature(String superFamily, String keyword, int values) {
        Document xml = this.sendRequestGetXml("xml", "literaturehotspot", String.format("sfamid=%s&keyword=%s&listsize=%d&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, keyword, values, Comm3dm.FAMILY_ID, Comm3dm.SUBSET_ID, Comm3dm.NUMBERING_SCHEME));

        return this.parseLiterature(superFamily, keyword, xml);
    }

    /**
     *
     * @param superFamily
     * @param code
     * @return
     */
    public List<Position3dm> getCores(String superFamily, String code) {
        // TODO: no info in Bioprodict sheet found!!!

        return null;
//        int familyid = 1;
//        int subsetid = 1;
//        int numberingscheme = -1;
//
//        Document xml = this.sendRequestGetXml("xml", "positioninfo", String.format("sfamid=%s&fieldname=%s&proteinname=%s&familyid=%d&subsetid=%d&numberingscheme=%d", superFamily, "hydrophobicity", code, familyid, subsetid, numberingscheme));
//
//        return this.parsePositions(superFamily, xml);
    }

    /**
     *
     * @param xml
     * @return
     */
    private List<Position3dm> parsePositions(String sFamId, Document xml) {
        List<Position3dm> positions = new ArrayList<>();

        for (int i = 0; i < xml.getFirstChild().getChildNodes().getLength(); i++) {
            Node node = xml.getFirstChild().getChildNodes().item(i);

            int residueNumber = Integer.parseInt(node.getAttributes().getNamedItem("residuenumber").getTextContent());
            int alignmentpos = Integer.parseInt(node.getAttributes().getNamedItem("alignmentpos").getTextContent());
            float value = Float.parseFloat(node.getAttributes().getNamedItem("value").getTextContent());

            positions.add(new Position3dm(sFamId, residueNumber, alignmentpos, value));
        }

        return positions;
    }

    /**
     *
     * @return
     */
    private Literature3dm parseLiterature(String sFamId, String keyword, Document xml) {

        List<Article3dm> articles = new ArrayList<>();
        List<LiteraturePosition3dm> positions = new ArrayList<>();
        for (int i = 0; i < xml.getFirstChild().getChildNodes().getLength(); i++) {
            Node node = xml.getFirstChild().getChildNodes().item(i);

            switch (node.getNodeName().toLowerCase()) {
                case "articles":
                    for (int n = 0; n < node.getChildNodes().getLength(); n++) {
                        articles.add(parseLiteratureArticle(node.getChildNodes().item(n)));
                    }
                    break;
                case "positions":
                    for (int n = 0; n < node.getChildNodes().getLength(); n++) {
                        positions.add(parseLiteraturePosition3dm(sFamId, node.getChildNodes().item(n)));
                    }
                    break;
            }
        }

        return new Literature3dm(keyword, articles, positions);
    }

    /**
     *
     * @param node
     * @return
     */
    private LiteraturePosition3dm parseLiteraturePosition3dm(String sFamId, Node node) {
        int number = Integer.parseInt(node.getAttributes().getNamedItem("number").getTextContent());
        int mutations = Integer.parseInt(node.getAttributes().getNamedItem("mutations").getTextContent());

        return new LiteraturePosition3dm(sFamId, number, mutations);
    }

    /**
     *
     * @param node
     * @return
     */
    private Article3dm parseLiteratureArticle(Node node) {

        String type = node.getAttributes().getNamedItem("type").getTextContent();
        String identifier = node.getAttributes().getNamedItem("identifier").getTextContent();

        Article3dm article = new Article3dm(type, identifier);

        for (int i = 0; i < node.getChildNodes().getLength(); i++) {
            Node child = node.getChildNodes().item(i);
            article.addMutation(parseLiteratureMutation3dm(child));
        }

        return article;
    }

    /**
     *
     * @param node
     * @return
     */
    private LiteratureMutation3dm parseLiteratureMutation3dm(Node node) {

        String mutant = node.getAttributes().getNamedItem("mutant").getTextContent();
        String protein = node.getAttributes().getNamedItem("protein").getTextContent();
        String accession = node.getAttributes().getNamedItem("accession").getTextContent();
        int alignmentPos = Integer.parseInt(node.getAttributes().getNamedItem("alignmentposition").getTextContent());

        return null;
        //return new LiteratureMutation3dm(mutant, protein, accession, alignmentPos);
    }

    /**
     *
     * @param position
     */
    public void openInWebBrowser(Position3dm position) {
        try {
            //https://3dm.invalid

            // 26 &
            // 3D =
            // 3F ?                        
            String sfamid = "";
            int filterId = 1;

            //Set your page url in this string. For eg, I m using URL for Google Search engine
            String url = String.format("%s?username=%s&sessionstring=%s&category=pages&sfamid=%s&numberingscheme=%d&filterid=%d&mode=detail&familyid=%d&tdp=%d",
                    baseUrl,
                    LICENCE.getUserName(),
                    sessionString,
                    position.getSFamId(),
                    Comm3dm.NUMBERING_SCHEME,
                    filterId,
                    Comm3dm.FAMILY_ID,
                    position.getAligmentPosition());

            //url = url.replace("&", "%26").replace("=", "%3D").replace("?", "3F")
            url = url.replace("\n", "").replace("\r", "");

            java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
        } catch (java.io.IOException e) {
            System.out.println(e.getMessage());
        }
    }
}
