package com.vishnu.pdf_studio_api.pdfstudioapi.services;

import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.CreateFormRequest.FormFieldSpec;
import com.vishnu.pdf_studio_api.pdfstudioapi.utils.PdfTools;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Positions are measured on the page as the app renders it: its crop box.
 *
 * <p>They used to be resolved against the media box, so on a cropped page — including any page
 * the Crop tool produced — fields, stamps, annotations and redaction boxes landed offset by the
 * crop, and a redaction in the wrong place leaves the content it was meant to hide.
 */
class CropBoxGeometryTest {

    @Test
    void aFieldAtTheTopLeftOfACroppedPageSitsAtTheCropsCorner() throws Exception {
        Path pdf = Files.createTempFile("cropped-", ".pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(new PDRectangle(600, 800));
            page.setCropBox(new PDRectangle(100, 100, 400, 600));
            doc.addPage(page);
            doc.save(pdf.toFile());
        }
        try {
            FormFieldSpec f = new FormFieldSpec();
            f.setType("text");
            f.setName("corner");
            f.setX(0);
            f.setY(0);
            f.setWidth(50);
            f.setHeight(20);
            byte[] out = PdfTools.createForm(pdf, List.of(f));
            try (PDDocument doc = Loader.loadPDF(out)) {
                PDRectangle r = doc.getDocumentCatalog().getAcroForm().getField("corner")
                        .getWidgets().get(0).getRectangle();
                assertEquals(100f, r.getLowerLeftX(), 0.01f);
                assertEquals(700f, r.getUpperRightY(), 0.01f);
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }
}
