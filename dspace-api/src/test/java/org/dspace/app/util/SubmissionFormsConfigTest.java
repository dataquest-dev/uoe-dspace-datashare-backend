/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.app.util;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Tests for the submission forms shipped in {@code dspace/config/submission-forms.xml}
 * (not the test copy under {@code dspace-api/src/test/data}).
 *
 * <p>{@link DCInputsReader} reads only {@code <form>} elements of {@code <form-definitions>},
 * {@code <row>} elements of a form and {@code <field>}/{@code <relation-field>} elements of a
 * row; anything else is skipped, and the file is not validated against its DTD. A
 * {@code <field>} placed directly in a {@code <form>} is therefore dropped without any error
 * and never reaches the submission UI.
 *
 * <p>The checks mirror the reader's rules in XPath instead of calling
 * {@link DCInputsReader#getInputsByFormName}: building the dataset form's fields resolves their
 * ACLs through the DSpace services, which would need a running kernel.
 *
 * <p>Run with: {@code mvn -pl dspace-api test -DskipUnitTests=false -Dtest=SubmissionFormsConfigTest}
 */
public class SubmissionFormsConfigTest {

    private static final File FORMS = new File("../dspace/config/submission-forms.xml");

    /** dc.relation.isversionof in a row of the DataShare dataset metadata form. */
    private static final String IS_VERSION_OF_IN_DATASET_FORM = "//form[@name='metadatapageone']/row/field"
        + "[normalize-space(dc-schema)='dc' and normalize-space(dc-element)='relation'"
        + " and normalize-space(dc-qualifier)='isversionof']";

    /** Elements DCInputsReader skips: non-forms in form-definitions, non-rows in a form, non-fields in a row. */
    private static final String IGNORED_ELEMENTS = "/input-forms/form-definitions/*[not(self::form)]"
        + " | //form/*[not(self::row)]"
        + " | //row/*[not(self::field or self::relation-field)]";

    private static Document forms;

    @BeforeClass
    public static void parseForms() throws Exception {
        forms = XMLUtils.getTrustedDocumentBuilder(FORMS.getAbsoluteFile().getParent()).parse(FORMS);
    }

    /** The dataset form lets the depositor link another version of the dataset. */
    @Test
    public void datasetFormOffersRelationIsVersionOf() throws Exception {
        assertEquals("dc.relation.isversionof rows in the metadatapageone form",
            1, select(IS_VERSION_OF_IN_DATASET_FORM).getLength());
    }

    /** DCInputsReader reads every form, row and field element, so none is silently dropped. */
    @Test
    public void noFormElementIsIgnoredByReader() throws Exception {
        assertEquals("Elements DCInputsReader ignores (field outside <row>, etc.)",
            List.of(), describe(select(IGNORED_ELEMENTS)));
    }

    private static NodeList select(String xpath) throws Exception {
        return (NodeList) XPathFactory.newInstance().newXPath().evaluate(xpath, forms, XPathConstants.NODESET);
    }

    private static List<String> describe(NodeList elements) {
        List<String> described = new ArrayList<>();
        for (int i = 0; i < elements.getLength(); i++) {
            Element element = (Element) elements.item(i);
            described.add(formName(element) + ": <" + element.getTagName() + "> "
                + text(element, "dc-schema") + "." + text(element, "dc-element") + "."
                + text(element, "dc-qualifier"));
        }
        return described;
    }

    /** Name of the enclosing form, or the parent element name for an element outside any form. */
    private static String formName(Element element) {
        Node parent = element.getParentNode();
        for (Node node = parent; node instanceof Element; node = node.getParentNode()) {
            if ("form".equals(node.getNodeName())) {
                return ((Element) node).getAttribute("name");
            }
        }
        return parent.getNodeName();
    }

    private static String text(Element element, String childName) {
        NodeList children = element.getElementsByTagName(childName);
        return children.getLength() == 0 ? "" : children.item(0).getTextContent().trim();
    }
}
