package com.vishnu.pdf_studio_api.pdfstudioapi.services;

import com.vishnu.pdf_studio_api.pdfstudioapi.enums.Position;
import com.vishnu.pdf_studio_api.pdfstudioapi.model.ColorModel;
import com.vishnu.pdf_studio_api.pdfstudioapi.utils.PdfTools;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Hindi watermark and header text used to fail with "not available in font Helvetica". */
class UnicodePageTextTest {

    @Test
    void aHindiWatermarkIsWritten() throws Exception {
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            assertDoesNotThrow(() -> PdfTools.watermarkPdf(doc, "गोपनीय", 40, ColorModel.BLACK, 0.3f, 45,
                    Position.CENTER, Position.CENTER, 0, 0));
        }
    }

    @Test
    void aHindiHeaderAndLatinFooterAreWritten() throws Exception {
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            assertDoesNotThrow(() -> PdfTools.addHeaderFooter(doc, "रिपोर्ट", "Page {{page}}", 10,
                    ColorModel.BLACK, null, 0, 0, 10f, 10f));
        }
    }
}
