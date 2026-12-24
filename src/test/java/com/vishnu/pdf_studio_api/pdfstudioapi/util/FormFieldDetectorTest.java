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

    @Test
    void textBlanksLandWhereTheyArePrintedWhenTheCropBoxIsOffset() throws Exception {
        // TextPosition is relative to the crop box and the drawn lines are in user space, so on
        // a page cropped away from 0,0 every text-derived blank was shifted left by the offset.
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(new PDRectangle(800, 1000));
            page.setCropBox(new PDRectangle(100, 100, 600, 800));
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(150, 750);
                cs.showText("Full name ____________________");
                cs.endText();
            }

            FormFieldDetector.Candidate blank = FormFieldDetector.detect(doc).stream()
                    .filter(c -> c.name().equals("full_name")).findFirst().orElseThrow();
            float expectedX = 150 + font.getStringWidth("Full name ") / 1000f * 11;
            assertEquals(expectedX, blank.rect().getLowerLeftX(), 1f);

            var json = FormFieldDetector.detectAsJson(doc).get(0);
            double left = ((Number) ((java.util.Map<?, ?>) json.get("rect")).get("left")).doubleValue();
            assertEquals((expectedX - 100) / 600, left, 0.01);
        }
    }

    @Test
    void aLabelSetWordByWordIsReadAsOneLabel() throws Exception {
        // Producers that position each word separately gave the stripper one segment per word,
        // so "Date of birth ____" was labelled "birth" and typed as plain text.
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(50, 700);
                cs.showText("Date");
                cs.newLineAtOffset(28, 0);
                cs.showText("of");
                cs.newLineAtOffset(14, 0);
                cs.showText("birth");
                cs.newLineAtOffset(30, 0);
                cs.showText("____________________");
                cs.endText();
            }
            List<FormFieldDetector.Candidate> found = FormFieldDetector.detect(doc);
            assertTrue(found.stream().anyMatch(c -> c.name().equals("date_of_birth") && c.type().equals("date")),
                    "label split by word: " + found);
        }
    }

    @Test
    void aFilledInLabelGetsNoFieldOverItsValue() throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(50, 700);
                cs.showText("Invoice");
                cs.newLineAtOffset(42, 0);
                cs.showText("No:");
                cs.newLineAtOffset(40, 0);
                cs.showText("1234");
                cs.endText();
            }
            assertTrue(FormFieldDetector.detect(doc).isEmpty(), "a field was placed over the value");
        }
    }
}
