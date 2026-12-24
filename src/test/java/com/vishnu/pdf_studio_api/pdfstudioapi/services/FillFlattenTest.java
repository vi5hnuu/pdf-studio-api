package com.vishnu.pdf_studio_api.pdfstudioapi.services;

import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.CreateFormRequest.FormFieldSpec;
import com.vishnu.pdf_studio_api.pdfstudioapi.exception.ApiException;
import com.vishnu.pdf_studio_api.pdfstudioapi.utils.PdfTools;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Covers what fill-flatten does with a value a field will not take.
 *
 * <p>Swallowing it was wrong — flatten() then baked in the empty field and returned 200, losing
 * the user's data irreversibly with nothing to indicate it. But failing on *every* rejection was
 * also wrong: a signature field throws unconditionally from setValue(String), and clients send
 * one because get-form-fields lists it, so that would have failed every contract and agreement.
 */
class FillFlattenTest {

    private static FormFieldSpec spec(String type, String name, float y) {
        FormFieldSpec f = new FormFieldSpec();
        f.setType(type);
        f.setName(name);
        f.setPage(0);
        f.setX(72);
        f.setY(y);
        f.setWidth(180);
        f.setHeight(24);
        return f;
    }

    /** A one-page PDF carrying a text field and a signature field. */
    private Path formWithSignature() throws IOException {
        Path blank = Files.createTempFile("fill-flatten-test-", ".pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage(PDRectangle.LETTER));
            doc.save(blank.toFile());
        }
        byte[] withForm = PdfTools.createForm(blank,
                List.of(spec("text", "fullName", 600), spec("signature", "signature", 500)));
        Path path = Files.createTempFile("fill-flatten-form-", ".pdf");
        Files.write(path, withForm);
        return path;
    }

    @Test
    @DisplayName("a blank for a signature field is skipped, not treated as a failure")
    void signatureFieldIsSkipped() throws Exception {
        final Path form = formWithSignature();
        // Exactly what the app sends: every discovered field, signature included.
        final byte[] out = assertDoesNotThrow(() -> PdfTools.fillFlatten(form,
                Map.of("fullName", "Ada Lovelace", "signature", "")));
        assertTrue(out.length > 0);
        // The text field's value still has to survive into the flattened page.
        try (PDDocument doc = Loader.loadPDF(out)) {
            assertTrue(new org.apache.pdfbox.text.PDFTextStripper().getText(doc).contains("Ada"),
                    "the filled value should be baked into the page");
        }
    }

    @Test
    @DisplayName("a value a fillable field rejects is reported, naming the field")
    void rejectedValueIsReported() throws Exception {
        final Path form = formWithSignature();
        // A checkbox only accepts its own export value or Off, so a word it does not know is a
        // genuine rejection rather than a structural one.
        Path blank = Files.createTempFile("fill-flatten-cb-", ".pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage(PDRectangle.LETTER));
            doc.save(blank.toFile());
        }
        byte[] withCheckbox = PdfTools.createForm(blank, List.of(spec("checkbox", "agree", 600)));
        Path cbForm = Files.createTempFile("fill-flatten-cb-form-", ".pdf");
        Files.write(cbForm, withCheckbox);

        ApiException thrown = assertThrows(ApiException.class,
                () -> PdfTools.fillFlatten(cbForm, Map.of("agree", "definitely-not-an-option")));
        assertTrue(thrown.getMessage().contains("agree"),
                "the failure should name the field, was: " + thrown.getMessage());
        assertTrue(form.toFile().exists());
    }

    @Test
    void pushButtonsAreSkippedAndFieldsAreDescribed() throws Exception {
        Path pdf = Files.createTempFile("fill-describe-", ".pdf");
        try (PDDocument blank = new PDDocument()) {
            blank.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            blank.save(pdf.toFile());
        }
        try {
            FormFieldSpec date = field("date", "dob", 100);
            date.setDateFormat("dd/mm/yyyy");
            date.setFormat("date");
            date.setRequired(true);
            date.setTooltip("Date of birth");
            FormFieldSpec button = field("pushbutton", "reset_all", 140);
            button.setAction("reset");
            FormFieldSpec a = field("number", "a", 180);
            FormFieldSpec total = field("number", "total", 220);
            FormFieldSpec.CalculationSpec sum = new FormFieldSpec.CalculationSpec();
            sum.setFunction("SUM");
            sum.setFields(List.of("a"));
            total.setCalculation(sum);
            FormFieldSpec.Condition when = new FormFieldSpec.Condition();
            when.setParentField("a");
            when.setOperator("isNotEmpty");
            total.setCondition(when);
            Files.write(pdf, PdfTools.createForm(pdf, List.of(date, button, a, total)));

            try (PDDocument doc = org.apache.pdfbox.Loader.loadPDF(pdf.toFile())) {
                Map<String, Object> dob = PdfTools.getFormFields(doc).stream()
                        .filter(m -> "dob".equals(m.get("name"))).findFirst().orElseThrow();
                assertEquals("date", dob.get("type"));
                assertEquals("dd/mm/yyyy", dob.get("date_format"));
                assertEquals(Boolean.TRUE, dob.get("required"));
                assertEquals("Date of birth", dob.get("tooltip"));
                assertEquals(0, dob.get("page"));
                assertNotNull(dob.get("rect"));
                Map<String, Object> totalField = PdfTools.getFormFields(doc).stream()
                        .filter(m -> "total".equals(m.get("name"))).findFirst().orElseThrow();
                assertEquals(Map.of("function", "SUM", "fields", List.of("a")), totalField.get("calculation"));
                assertEquals("a", ((Map<?, ?>) totalField.get("condition")).get("parent"));
            }

            byte[] kept = assertDoesNotThrow(() -> PdfTools.fillFlatten(pdf,
                    Map.of("dob", "01/02/2000", "reset_all", "", "a", "2"), false));
            try (PDDocument out = org.apache.pdfbox.Loader.loadPDF(kept)) {
                assertEquals("01/02/2000",
                        out.getDocumentCatalog().getAcroForm().getField("dob").getValueAsString(),
                        "keeping the form editable must keep the field and its value");
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    private static FormFieldSpec field(String type, String name, float y) {
        FormFieldSpec f = new FormFieldSpec();
        f.setType(type);
        f.setName(name);
        f.setX(72);
        f.setY(y);
        f.setWidth(160);
        f.setHeight(22);
        return f;
    }

    @Test
    void aDrawnSignatureIsPlacedInItsField() throws Exception {
        Path pdf = Files.createTempFile("fill-sign-", ".pdf");
        try (PDDocument blank = new PDDocument()) {
            blank.addPage(new PDPage());
            blank.save(pdf.toFile());
        }
        try {
            Files.write(pdf, PdfTools.createForm(pdf, List.of(field("signature", "sign_here", 100))));
            java.awt.image.BufferedImage ink = new java.awt.image.BufferedImage(40, 20,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(ink, "png", png);
            String b64 = java.util.Base64.getEncoder().encodeToString(png.toByteArray());

            byte[] out = PdfTools.fillFlatten(pdf, Map.of(), Map.of("sign_here", b64), false);
            try (PDDocument doc = Loader.loadPDF(out)) {
                assertNotNull(doc.getDocumentCatalog().getAcroForm().getField("sign_here")
                        .getWidgets().get(0).getAppearance().getNormalAppearance());
            }
            assertThrows(ApiException.class,
                    () -> PdfTools.fillFlatten(pdf, Map.of(), Map.of("sign_here", "%%%"), true));
            Map<String, String> tooMany = new java.util.HashMap<>();
            for (int i = 0; i < 21; i++) tooMany.put("sign_" + i, b64);
            assertThrows(ApiException.class, () -> PdfTools.fillFlatten(pdf, Map.of(), tooMany, false));
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    @Test
    void anUnfilledFieldThatCannotBeDrawnDoesNotFailTheRequest() throws Exception {
        // Every field without an appearance was regenerated together, so one third-party field
        // PDFBox could not draw failed a request that never touched it.
        Path pdf = Files.createTempFile("fill-unfilled-", ".pdf");
        try (PDDocument blank = new PDDocument()) {
            blank.addPage(new PDPage());
            blank.save(pdf.toFile());
        }
        try {
            Files.write(pdf, PdfTools.createForm(pdf, List.of(field("text", "name", 100), field("text", "note", 140))));
            try (PDDocument doc = Loader.loadPDF(Files.readAllBytes(pdf))) {
                org.apache.pdfbox.pdmodel.interactive.form.PDField note =
                        doc.getDocumentCatalog().getAcroForm().getField("note");
                // A value the form's Latin font has no glyphs for, left for the reader to draw.
                note.getCOSObject().setString(org.apache.pdfbox.cos.COSName.V, "\u0928\u092E\u0938\u094D\u0924\u0947");
                note.getWidgets().get(0).getCOSObject().removeItem(org.apache.pdfbox.cos.COSName.AP);
                doc.save(pdf.toFile());
            }
            byte[] out = assertDoesNotThrow(() -> PdfTools.fillFlatten(pdf, Map.of("name", "Ada"), false));
            try (PDDocument doc = Loader.loadPDF(out)) {
                assertEquals("Ada", doc.getDocumentCatalog().getAcroForm().getField("name").getValueAsString());
            }
            byte[] flat = assertDoesNotThrow(() -> PdfTools.fillFlatten(pdf, Map.of("name", "Ada"), true));
            try (PDDocument doc = Loader.loadPDF(flat)) {
                assertTrue(new org.apache.pdfbox.text.PDFTextStripper().getText(doc).contains("Ada"));
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    private static String inkPng() throws IOException {
        java.awt.image.BufferedImage ink = new java.awt.image.BufferedImage(40, 20,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(ink, "png", png);
        return java.util.Base64.getEncoder().encodeToString(png.toByteArray());
    }

    @Test
    void aSignatureForAMissingOrNonSignatureFieldIsReported() throws Exception {
        final Path form = formWithSignature();
        try {
            String ink = inkPng();
            ApiException thrown = assertThrows(ApiException.class, () -> PdfTools.fillFlatten(form,
                    Map.of(), Map.of("signature", ink, "nope", ink, "fullName", ink), true));
            assertTrue(thrown.getMessage().contains("nope"), thrown.getMessage());
            assertTrue(thrown.getMessage().contains("fullName"), thrown.getMessage());
            assertFalse(thrown.getMessage().contains("signature,"), thrown.getMessage());
        } finally {
            Files.deleteIfExists(form);
        }
    }

    @Test
    void aSignatureOnARotatedPageIsTurnedOntoItsRectangle() throws Exception {
        Path pdf = Files.createTempFile("fill-sign-rotated-", ".pdf");
        try (PDDocument blank = new PDDocument()) {
            PDPage page = new PDPage();
            page.setRotation(90);
            blank.addPage(page);
            blank.save(pdf.toFile());
        }
        try {
            Files.write(pdf, PdfTools.createForm(pdf, List.of(field("signature", "sign_here", 100))));
            byte[] out = PdfTools.fillFlatten(pdf, Map.of(), Map.of("sign_here", inkPng()), false);
            try (PDDocument doc = Loader.loadPDF(out)) {
                var widget = doc.getDocumentCatalog().getAcroForm().getField("sign_here").getWidgets().get(0);
                PDRectangle r = widget.getRectangle();
                var ap = widget.getAppearance().getNormalAppearance().getAppearanceStream();
                assertEquals(r.getHeight(), ap.getBBox().getWidth(), 0.01, "the box should be laid out upright");
                java.awt.geom.Rectangle2D placed = ap.getBBox().transform(ap.getMatrix()).getBounds2D();
                assertEquals(0, placed.getX(), 0.01);
                assertEquals(0, placed.getY(), 0.01);
                assertEquals(r.getWidth(), placed.getWidth(), 0.01);
                assertEquals(r.getHeight(), placed.getHeight(), 0.01);
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }
}
