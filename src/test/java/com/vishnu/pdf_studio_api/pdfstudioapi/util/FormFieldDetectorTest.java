package com.vishnu.pdf_studio_api.pdfstudioapi.util;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FormFieldDetectorTest {

    @Test
    void findsUnderscoreBlanksDrawnBoxesAndLabelledGaps() throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(50, 750);
                cs.showText("Full name ____________________");
                cs.newLineAtOffset(0, -40);
                cs.showText("Date of birth:");
                cs.newLineAtOffset(0, -40);
                cs.showText("Married");
                cs.endText();
                cs.addRect(110, 668, 12, 12);
                cs.stroke();
                cs.moveTo(120, 600);
                cs.lineTo(320, 600);
                cs.stroke();
                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(50, 602);
                cs.showText("Email");
                cs.endText();
            }

            List<FormFieldDetector.Candidate> found = FormFieldDetector.detect(doc);
            assertTrue(found.stream().anyMatch(c -> c.name().equals("full_name") && c.type().equals("text")),
                    "underscore blank: " + found);
            assertTrue(found.stream().anyMatch(c -> c.type().equals("date")), "labelled gap: " + found);
            assertTrue(found.stream().anyMatch(c -> c.type().equals("checkbox")), "drawn box: " + found);
            assertTrue(found.stream().anyMatch(c -> c.type().equals("email")), "drawn line: " + found);
        }
    }

    @Test
    void namesAndTypesComeFromLabels() {
        assertEquals("date_of_birth", FormFieldDetector.slug("Date of birth"));
        assertEquals("signature", FormFieldDetector.typeFor("Signature of applicant", false));
        assertEquals("phone", FormFieldDetector.typeFor("Mobile No", false));
        assertEquals("text", FormFieldDetector.typeFor("Page heading", false));
        assertEquals("text", FormFieldDetector.typeFor("Village", false));
        assertEquals("number", FormFieldDetector.typeFor("Age", false));
    }
}
