package com.vishnu.pdf_studio_api.pdfstudioapi.services;

import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.CreateFormRequest.FormFieldSpec;
import com.vishnu.pdf_studio_api.pdfstudioapi.utils.PdfTools;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Covers listing a document's fields the way a filling screen reads them back. */
class GetFormFieldsTest {

    private static Path onePagePdf() throws IOException {
        Path path = Files.createTempFile("get-form-fields-", ".pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage(PDRectangle.LETTER));
            doc.save(path.toFile());
        }
        return path;
    }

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

    private static Map<String, Object> field(PDDocument doc, String name) {
        return PdfTools.getFormFields(doc).stream()
                .filter(m -> name.equals(m.get("name"))).findFirst().orElseThrow();
    }

    @Test
    void aChoiceFieldsValueIsReportedWithoutBrackets() throws Exception {
        // PDFBox's getValueAsString on a choice is "[India]" / "[]", which a client filled
        // straight back in as a literal option that does not exist.
        Path pdf = onePagePdf();
        try {
            FormFieldSpec picked = spec("dropdown", "country", 200);
            picked.setOptions(List.of("India", "Other"));
            picked.setValue("India");
            FormFieldSpec empty = spec("listbox", "languages", 260);
            empty.setOptions(List.of("English", "Hindi"));
            Files.write(pdf, PdfTools.createForm(pdf, List.of(picked, empty)));
            try (PDDocument doc = Loader.loadPDF(pdf.toFile())) {
                assertEquals("India", field(doc, "country").get("value"));
                assertEquals("", field(doc, "languages").get("value"));
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }

    @Test
    void malformedFieldsDoNotFailTheListing() throws Exception {
        // A checkbox whose normal appearance is a single stream, a field with no widgets and a
        // number format too long for an int each threw, and took every other field with them.
        Path pdf = onePagePdf();
        try {
            FormFieldSpec box = spec("checkbox", "agree", 160);
            box.setWidth(14);
            box.setHeight(14);
            FormFieldSpec amount = spec("number", "amount", 200);
            amount.setFormat("number");
            Files.write(pdf, PdfTools.createForm(pdf, List.of(box, amount, spec("text", "name", 240))));
            try (PDDocument doc = Loader.loadPDF(Files.readAllBytes(pdf))) {
                PDAcroForm acro = doc.getDocumentCatalog().getAcroForm();
                var widget = acro.getField("agree").getWidgets().get(0);
                var appearance = widget.getAppearance();
                appearance.setNormalAppearance(new org.apache.pdfbox.pdmodel.interactive.annotation
                        .PDAppearanceStream(doc));
                ((PDTextField) acro.getField("amount")).getActions().setK(new org.apache.pdfbox.pdmodel
                        .interactive.action.PDActionJavaScript("AFNumber_Keystroke(99999999999,0,0,0,\"\",true);"));
                PDTextField orphan = new PDTextField(acro);
                orphan.setPartialName("no_widgets");
                orphan.getCOSObject().setItem(COSName.KIDS, new COSArray());
                acro.getFields().add(orphan);
                doc.save(pdf.toFile());
            }
            try (PDDocument doc = Loader.loadPDF(pdf.toFile())) {
                List<Map<String, Object>> fields = PdfTools.getFormFields(doc);
                assertEquals(List.of("agree", "amount", "name", "no_widgets"),
                        fields.stream().map(m -> m.get("name")).toList());
                assertEquals("checkbox", field(doc, "agree").get("type"));
                assertEquals("text", field(doc, "amount").get("type"));
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
    }
}
