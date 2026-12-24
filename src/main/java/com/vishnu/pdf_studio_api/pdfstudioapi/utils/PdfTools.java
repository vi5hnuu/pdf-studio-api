package com.vishnu.pdf_studio_api.pdfstudioapi.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.RedactPdfRequest.RedactRegion;
import com.vishnu.pdf_studio_api.pdfstudioapi.enums.*;
import com.vishnu.pdf_studio_api.pdfstudioapi.model.ColorModel;
import com.vishnu.pdf_studio_api.pdfstudioapi.model.Placement;
import com.vishnu.pdf_studio_api.pdfstudioapi.model.RangeModel;
import lombok.extern.slf4j.Slf4j;
import com.vishnu.pdf_studio_api.pdfstudioapi.exception.ApiException;
import com.vishnu.pdf_studio_api.pdfstudioapi.util.PdfRedactor;
import com.vishnu.pdf_studio_api.pdfstudioapi.util.PdfDocuments;
import com.vishnu.pdf_studio_api.pdfstudioapi.util.ImageBounds;
import org.springframework.http.HttpStatus;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.multipdf.Splitter;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.common.PDNameTreeNode;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.interactive.action.PDAction;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript;
import org.apache.pdfbox.pdmodel.interactive.action.PDFormFieldAdditionalActions;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDComboBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDListBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDRadioButton;
import org.apache.pdfbox.pdmodel.interactive.form.PDSignatureField;
import org.apache.pdfbox.pdmodel.interactive.form.PDChoice;
import org.apache.pdfbox.pdmodel.interactive.form.PDPushButton;
import org.apache.pdfbox.pdmodel.interactive.form.PDTerminalField;
import org.apache.pdfbox.pdmodel.interactive.form.PDVariableText;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.action.PDAnnotationAdditionalActions;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionResetForm;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionSubmitForm;
import org.apache.pdfbox.pdmodel.common.filespecification.PDFileSpecification;
import org.apache.pdfbox.cos.COSBase;
import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.SanitizePdfRequest;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceCharacteristicsDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import com.vishnu.pdf_studio_api.pdfstudioapi.dto.request.CreateFormRequest.FormFieldSpec;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.util.Matrix;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
public class PdfTools {
    public static byte[] compressPdf(Path pdfPath, CompressionLevel level) throws IOException {
        try (PDDocument document = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            for (int i = 0; i < document.getNumberOfPages(); i++) {
                compressImagesOnPage(document.getPage(i), document, level);
            }

            document.save(baos, CompressParameters.DEFAULT_COMPRESSION);
            return baos.toByteArray();
        }
    }


    /**
     * Clamps a client-supplied page range to what the document actually has.
     *
     * <p>Ranges arrive straight from the request. A negative {@code fromPage} indexed before
     * the first page and a {@code toPage} past the end ran off the tree — both surfaced as an
     * IndexOutOfBoundsException and a 500, rather than simply doing nothing outside the
     * document. Page numbering tightened this the most: its loop had no upper bound at all.
     *
     * @return {@code [from, to]} inclusive, or {@code null} when the range covers no page
     */
    /**
     * [latin] when it can draw [text], otherwise the bundled Unicode face.
     *
     * <p>The Standard-14 fonts only encode WinAnsi, so Hindi text made PDFBox throw and the user
     * got a raw "U+0917 is not available in font Helvetica" error — in Hindi the watermark's
     * default text failed out of the box.
     */
    static PDFont fontForText(PDDocument doc, String text, PDFont latin) throws IOException {
        return FormFonts.isLatin1(text) ? latin : FormFonts.loadForPageText(doc);
    }

    static int[] clampRange(Integer fromPage, Integer toPage, int pageCount) {
        if (pageCount <= 0) return null;
        int from = fromPage == null ? 0 : Math.max(0, fromPage);
        int to = toPage == null ? pageCount - 1 : Math.min(toPage, pageCount - 1);
        if (from > to) return null;
        return new int[]{from, to};
    }

    public static byte[] watermarkPdf(PDDocument document, String text, int fontSize, ColorModel color, float opacity, double angleDegrees, Position vPos, Position hPos, Integer fromPage, Integer toPage) throws IOException {
        int[] range = clampRange(fromPage, toPage, document.getNumberOfPages());
        if (vPos == null) vPos = Position.CENTER;
        if (hPos == null) hPos = Position.CENTER;

        PDFont font = fontForText(document, text, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD));

        for (int pNo = range == null ? 1 : range[0]; range != null && pNo <= range[1]; pNo++) {
            PDPage page = document.getPage(pNo);
            PDRectangle visible = visibleBox(page);
            float pageWidth = visible.getWidth();
            float pageHeight = visible.getHeight();

            float textWidth = font.getStringWidth(text) / 1000f * fontSize;
            float textHeight = font.getFontDescriptor().getFontBoundingBox().getHeight() / 1000f * fontSize;

            float x = switch (hPos) {
                case START -> 20f;
                case CENTER -> (pageWidth - textWidth) / 2f;
                case END -> pageWidth - textWidth - 20f;
            };
            float y = switch (vPos) {
                case START -> pageHeight - textHeight - 20f;
                case CENTER -> (pageHeight - textHeight) / 2f;
                case END -> 20f;
            };

            try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                PDExtendedGraphicsState gs = new PDExtendedGraphicsState();
                gs.setNonStrokingAlphaConstant(opacity);
                gs.setAlphaSourceFlag(true);
                cs.setGraphicsStateParameters(gs);

                cs.beginText();
                cs.setFont(font, fontSize);
                cs.setNonStrokingColor(color.color());

                double radians = Math.toRadians(angleDegrees);
                Matrix matrix = new Matrix(
                    (float) Math.cos(radians), (float) Math.sin(radians),
                    -(float) Math.sin(radians), (float) Math.cos(radians),
                    x + visible.getLowerLeftX(), y + visible.getLowerLeftY()
                );
                cs.setTextMatrix(matrix);
                cs.showText(text);
                cs.endText();
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    /**
     * Pulls the text layer out of a document.
     *
     * @param pages 0-indexed pages to read; empty or absent reads the whole document. Wanting the
     *              text of one chapter out of a long report should not mean extracting all of it.
     */
    public static String extractText(PDDocument document, List<Integer> pages) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        if (pages == null || pages.isEmpty()) return stripper.getText(document);

        // Grouped into contiguous runs, one getText call each, because
        // PDFTextStripper.processPages walks the *entire* page tree on every call and skips what
        // falls outside its range. Calling it once per page therefore cost O(pages squared) node
        // visits — about four million at the 2000-page cap. A selection still need not be
        // contiguous: "pages 2, 5 and 9" becomes three calls rather than three hundred.
        List<Integer> wanted = pages.stream()
                .filter(index -> index != null && index >= 0 && index < document.getNumberOfPages())
                .distinct()
                .sorted()
                .toList();

        StringBuilder text = new StringBuilder();
        int runStart = 0;
        while (runStart < wanted.size()) {
            int runEnd = runStart;
            while (runEnd + 1 < wanted.size() && wanted.get(runEnd + 1) == wanted.get(runEnd) + 1) {
                runEnd++;
            }
            stripper.setStartPage(wanted.get(runStart) + 1);
            stripper.setEndPage(wanted.get(runEnd) + 1);
            text.append(stripper.getText(document));
            runStart = runEnd + 1;
        }
        return text.toString();
    }

    /**
     * Converts pages to greyscale by rasterising them.
     *
     * <p>Pages outside the selection are carried over as vector artwork rather than re-rendered:
     * that is both faithful (they keep their text and their resolution) and faster, since
     * rendering is by far the expensive part of this tool.
     *
     * @param pages 0-indexed pages to convert; empty or absent converts the whole document
     */
    public static byte[] grayscalePdf(Path pdfPath, List<Integer> pages) throws IOException {
        try (PDDocument source = PdfDocuments.load(pdfPath);
             PDDocument output = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDFRenderer renderer = new PDFRenderer(source);
            LayerUtility lu = new LayerUtility(output);
            IntPredicate greyed = pageSelector(pages);

            for (int i = 0; i < source.getNumberOfPages(); i++) {
                PDRectangle mediaBox = source.getPage(i).getMediaBox();

                PDPage newPage = new PDPage(new PDRectangle(mediaBox.getWidth(), mediaBox.getHeight()));
                output.addPage(newPage);

                if (!greyed.test(i)) {
                    PDFormXObject form = lu.importPageAsForm(source, i);
                    try (PDPageContentStream cs = new PDPageContentStream(output, newPage)) {
                        cs.drawForm(form);
                    }
                    continue;
                }

                BufferedImage pageImage = renderer.renderImageWithDPI(i, 150, ImageType.GRAY);
                PDImageXObject pdImage = LosslessFactory.createFromImage(output, pageImage);
                try (PDPageContentStream cs = new PDPageContentStream(output, newPage)) {
                    cs.drawImage(pdImage, 0, 0, mediaBox.getWidth(), mediaBox.getHeight());
                }
            }

            output.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    private static void compressImagesOnPage(PDPage page, PDDocument document, CompressionLevel level) throws IOException {
        PDResources resources = page.getResources();
        if (resources == null) return;

        COSDictionary xobjectDict = resources.getCOSObject().getCOSDictionary(COSName.XOBJECT);
        if (xobjectDict == null) return;

        for (COSName name : resources.getXObjectNames()) {
            PDXObject xObject;
            try {
                xObject = resources.getXObject(name);
            } catch (IOException e) {
                // Logged rather than silently skipped: compress-pdf answers 200 either way, so an
                // image left at full size looked to the user like a tool that simply does nothing.
                log.warn("compress-pdf: could not read XObject {} ({}) — left uncompressed",
                        name.getName(), e.getMessage());
                continue;
            }
            if (!(xObject instanceof PDImageXObject image)) continue;

            BufferedImage src = image.getImage();
            if (src == null) continue;

            // Flatten to RGB — JPEG does not support transparency
            BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(src, 0, 0, null);
            g.dispose();

            ByteArrayOutputStream imgBaos = new ByteArrayOutputStream();
            ImageWriter jpegWriter = ImageIO.getImageWritersByFormatName("JPEG").next();
            // dispose in a finally: it holds a native encoder, and this runs once per embedded
            // image per page, so a single failing image leaked one for every one after it.
            try {
                ImageWriteParam jpegParams = jpegWriter.getDefaultWriteParam();
                jpegParams.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                jpegParams.setCompressionQuality(level.getQuality());
                try (MemoryCacheImageOutputStream memOut = new MemoryCacheImageOutputStream(imgBaos)) {
                    jpegWriter.setOutput(memOut);
                    jpegWriter.write(null, new IIOImage(rgb, null, null), jpegParams);
                }
            } finally {
                jpegWriter.dispose();
            }

            PDImageXObject compressed = PDImageXObject.createFromByteArray(document, imgBaos.toByteArray(), name.getName());
            xobjectDict.setItem(name, compressed.getCOSObject());
        }
    }

    /**
     * Renders pages to JPEG, as one combined image or a zip of one file per page.
     *
     * @param pages 0-indexed pages to render; empty or absent renders the whole document.
     *              Rendering is the costliest thing this service does, so converting a 200-page
     *              report to get one page was expensive for the user as well as the server.
     */
    public static byte[] pdfToImage(PDDocument document, Boolean singleImage, Direction direction,
                                    Quality quality, Integer imageGap, List<Integer> pages) throws IOException {
        if (singleImage) return pdfToSingleImage(document, direction, quality, imageGap, pages);
        else return pdfToImagesZip(document, quality, pages);
    }

    /**
     * Builds a PDF from images, one image per page.
     *
     * <p>Pages used to be sized one point per pixel, which made a phone photo into a page around
     * 55 by 42 inches and gave a mixed set of images a different page size on every page. A real
     * page size with the image fitted inside it is what makes the result printable;
     * {@link ImagePageSize#MATCH_IMAGE} keeps the original behaviour for callers that want it.
     */
    public static byte[] imagesToPdf(List<MultipartFile> files, ImagePageSize pageSize,
                                     PageOrientation orientation, float marginPt) throws Exception {
        // try-with-resources: the document was previously closed only on the success path, so
        // one unreadable image among many leaked the document and its scratch file.
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {

            for (MultipartFile file : files) {
                // try-with-resources on the part's own stream: ImageIO.read closes the
                // ImageInputStream it wraps, never the InputStream handed to it. This endpoint
                // takes up to app.upload.max-files parts, so that was a file descriptor leaked
                // per image, released only whenever GC got round to it.
                BufferedImage bimg;
                try (var in = file.getInputStream()) {
                    bimg = ImageIO.read(in);
                }
                if (bimg == null) {
                    // ImageIO returns null rather than throwing for a format it cannot decode;
                    // reading width off it produced an opaque NullPointerException.
                    throw new IOException("Unsupported or corrupt image: " + file.getOriginalFilename());
                }
                float imageWidth = bimg.getWidth();
                float imageHeight = bimg.getHeight();

                PDRectangle pageBox = pageBoxFor(pageSize, orientation, imageWidth, imageHeight);
                PDPage page = new PDPage(pageBox);
                document.addPage(page);

                PDImageXObject img = PDImageXObject.createFromByteArray(
                        document, file.getBytes(), file.getOriginalFilename());

                // The content box is the page less the margin; the image is fitted inside it with
                // its proportions intact, which is the whole point of not using pixels as points.
                float margin = Math.max(0f, marginPt);
                float pageWidth = pageBox.getWidth();
                float pageHeight = pageBox.getHeight();
                float usableWidth = Math.max(1f, pageWidth - 2 * margin);
                float usableHeight = Math.max(1f, pageHeight - 2 * margin);
                Placement placement = new Placement(margin / pageWidth, margin / pageHeight,
                        usableWidth / pageWidth, usableHeight / pageHeight, 0f, ImageFit.CONTAIN);
                Rectangle2D.Float target = placement.resolve(pageWidth, pageHeight, imageWidth, imageHeight);

                try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                    contentStream.drawImage(img, target.x, target.y, target.width, target.height);
                }
            }

            document.save(byteArrayOutputStream, CompressParameters.NO_COMPRESSION);
            return byteArrayOutputStream.toByteArray();
        }
    }

    /**
     * The page an image is placed on.
     *
     * <p>Under {@link PageOrientation#AUTO} the page follows the image, so a landscape photo is
     * not letterboxed into a portrait page with bands of white above and below it.
     */
    private static PDRectangle pageBoxFor(ImagePageSize pageSize, PageOrientation orientation,
                                          float imageWidth, float imageHeight) {
        if (pageSize == null) pageSize = ImagePageSize.A4;
        if (pageSize == ImagePageSize.MATCH_IMAGE) {
            return new PDRectangle(imageWidth, imageHeight);
        }

        PageSizePreset preset = pageSize.getPreset();
        boolean landscape = switch (orientation == null ? PageOrientation.AUTO : orientation) {
            case LANDSCAPE -> true;
            case PORTRAIT -> false;
            case AUTO -> imageWidth > imageHeight;
        };
        return landscape
                ? new PDRectangle(preset.getHeight(), preset.getWidth())
                : new PDRectangle(preset.getWidth(), preset.getHeight());
    }

    public static byte[] reorderPdf(Path pdfPath, int[] order) throws Exception {
        // loadedDoc is in the resource list: it was previously loaded and never closed, leaking a
        // document (and its scratch file) on every call.
        try (PDDocument document = new PDDocument();
             PDDocument loadedDoc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {
            final PDPageTree pageTree = loadedDoc.getPages();
            final int total = loadedDoc.getNumberOfPages();

            // Range-checked, and deliberately nothing more. `order` is "build a document from
            // these pages, in this sequence", not "a permutation of every page": delete-pages
            // sends every index except the ones being removed, extract-pages sends only the
            // selected ones, and reverse sends them backwards. Requiring a complete permutation
            // here would reject all three, and rejecting a repeated index would rule out using
            // the same page twice, which the contract never forbade.
            //
            // The one thing genuinely broken was an out-of-range index: the page tree threw
            // IndexOutOfBoundsException, which GlobalExceptionHandler does not recognise, so it
            // surfaced as a 500 rather than saying which page did not exist.
            for (final int pageIndex : order) {
                if (pageIndex < 0 || pageIndex >= total) {
                    throw ApiException.badRequest("Page " + pageIndex
                            + " does not exist; this PDF has " + total + " pages.");
                }
            }

            for (final int pageIndex : order) {
                final PDPage page = pageTree.get(pageIndex);
                document.addPage(page);
            }

            document.save(byteArrayOutputStream, CompressParameters.NO_COMPRESSION);
            final byte[] bytes = byteArrayOutputStream.toByteArray();
            return bytes;
        }
    }

    /** JPEG stores each dimension in 16 bits, so neither side of the result can exceed this. */
    private static final int JPEG_MAX_DIMENSION = 65_535;

    /**
     * Pixel size {@link PDFRenderer#renderImageWithDPI} will produce for {@code page}.
     *
     * <p>Needed because the canvas has to be allocated before any page is rendered, and
     * {@code Graphics2D.drawImage} silently clips rather than complaining — so a canvas measured
     * even slightly differently from the render loses content with no error.
     *
     * <p>Three details have to match PDFBox exactly, and all three are properties of the PDF
     * rather than of PDFBox: the <b>crop box</b> is what gets rendered, not the media box (they
     * differ on trimmed scans and print-ready files); the scale is <b>floored</b>, not rounded;
     * and a page with {@code /Rotate 90} or {@code 270} comes out with its sides swapped.
     * Measuring the media box with rounding and no swap clipped every rotated page in half.
     *
     * <p>{@code PdfRenderedSizeTest} asserts this against the real renderer, so if PDFBox ever
     * changes how it sizes a page the build fails instead of the output quietly losing content.
     */
    static Dimension renderedSize(PDPage page, int dpi) {
        final float scale = dpi / 72f;
        final PDRectangle cropBox = page.getCropBox();
        final int width = (int) Math.max(Math.floor(cropBox.getWidth() * scale), 1);
        final int height = (int) Math.max(Math.floor(cropBox.getHeight() * scale), 1);
        final int rotation = page.getRotation();
        final boolean sidesSwapped = rotation == 90 || rotation == 270;
        return sidesSwapped ? new Dimension(height, width) : new Dimension(width, height);
    }

    /**
     * Joins the selected pages into one JPEG, laid out along {@code direction}.
     *
     * <p>Rewritten because the previous version combined pairwise: each page allocated a new
     * canvas the size of everything so far and copied the lot into it, so N pages did O(N²) work
     * and held two near-full copies at once. At 300 DPI an A4 page is about 8.7 million pixels,
     * and {@code TYPE_INT_RGB} is four bytes each — so a few dozen pages ran to gigabytes and the
     * tool died with an OutOfMemoryError rather than an answer. It also never checked JPEG's
     * 65,535-pixel limit per side, which a vertical join passes at around nineteen A4 pages at
     * 300 DPI, and it leaked two undisposed {@code Graphics2D} per page.
     *
     * <p>Now the final canvas is measured first, refused with a clear message if it cannot be
     * written, and each page is drawn into it once.
     */
    public static byte[] pdfToSingleImage(PDDocument document, Direction direction, Quality quality,
                                          Integer imageGap, List<Integer> pages) throws IOException {
        if (document == null) throw new IllegalArgumentException("pdf document is required");

        if (direction == null) direction = Direction.VERTICAL;
        if (quality == null) quality = Quality.LOW;
        if (imageGap == null) imageGap = 0;
        final int gap = Math.max(0, imageGap);

        final IntPredicate wanted = pageSelector(pages);
        final List<Integer> selected = new ArrayList<>();
        for (int pageIndex = 0; pageIndex < document.getNumberOfPages(); pageIndex++) {
            if (wanted.test(pageIndex)) selected.add(pageIndex);
        }
        // An empty selection used to return a zero-byte array, which the client saved as an
        // empty .jpg and presented as a successful conversion.
        if (selected.isEmpty()) {
            throw ApiException.badRequest("None of the requested pages exist in this document.");
        }

        final PDFRenderer pdfRenderer = new PDFRenderer(document);
        final int dpi = quality.getDpi();

        // Measure before allocating. Page sizes vary within a document, so this walks the real
        // boxes rather than assuming the first page speaks for the rest.
        long totalWidth = 0;
        long totalHeight = 0;
        long maxWidth = 0;
        long maxHeight = 0;
        for (int pageIndex : selected) {
            Dimension size = renderedSize(document.getPage(pageIndex), dpi);
            totalWidth += size.width;
            totalHeight += size.height;
            maxWidth = Math.max(maxWidth, size.width);
            maxHeight = Math.max(maxHeight, size.height);
        }
        final long gaps = (long) gap * (selected.size() - 1);
        final long canvasWidth = direction == Direction.VERTICAL ? maxWidth : totalWidth + gaps;
        final long canvasHeight = direction == Direction.VERTICAL ? totalHeight + gaps : maxHeight;

        if (canvasWidth > JPEG_MAX_DIMENSION || canvasHeight > JPEG_MAX_DIMENSION) {
            throw ApiException.badRequest(
                    "Joining " + selected.size() + " pages at " + dpi + " DPI would be "
                            + canvasWidth + "x" + canvasHeight + " pixels, and a JPEG cannot exceed "
                            + JPEG_MAX_DIMENSION + " on either side. Use a lower quality, fewer pages, "
                            + "or the separate-images option.");
        }

        BufferedImage combined =
                new BufferedImage((int) canvasWidth, (int) canvasHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = combined.createGraphics();
        try {
            // A JPEG has no transparency, so an unpainted gap would come out black.
            canvas.setColor(Color.WHITE);
            canvas.fillRect(0, 0, (int) canvasWidth, (int) canvasHeight);
            int offset = 0;
            for (int pageIndex : selected) {
                BufferedImage pageImage =
                        pdfRenderer.renderImageWithDPI(pageIndex, dpi, ImageType.RGB);
                if (direction == Direction.VERTICAL) {
                    canvas.drawImage(pageImage, 0, offset, null);
                    offset += pageImage.getHeight() + gap;
                } else {
                    canvas.drawImage(pageImage, offset, 0, null);
                    offset += pageImage.getWidth() + gap;
                }
                // Dropped as soon as it is drawn, so only one page render is resident at a time
                // rather than the whole document.
                pageImage.flush();
            }
        } finally {
            // createGraphics() holds native resources. The old pairwise helpers called it twice
            // per page and disposed neither.
            canvas.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(combined, "JPG", out);
            return out.toByteArray();
        } finally {
            combined.flush();
        }
    }

    public static byte[] pdfToImagesZip(PDDocument document, Quality quality, List<Integer> pages) throws IOException {
        if (document == null) throw new IllegalArgumentException("pdf document is required");
        if (quality == null) quality = Quality.LOW;

        try (ByteArrayOutputStream zipOutputStream = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipOutputStream);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDFRenderer pdfRenderer = new PDFRenderer(document);
            IntPredicate wanted = pageSelector(pages);

            for (int pageIndex = 0; pageIndex < document.getNumberOfPages(); pageIndex++) {
                if (!wanted.test(pageIndex)) continue;
                baos.reset();
                BufferedImage pageImage = pdfRenderer.renderImageWithDPI(pageIndex, quality.getDpi(), ImageType.RGB);
                ImageIO.write(pageImage, "JPG", baos);
                ZipEntry entry = new ZipEntry("page_" + (pageIndex + 1) + ".jpg");
                zip.putNextEntry(entry);
                zip.write(baos.toByteArray());
                zip.closeEntry();
            }
            zip.finish();
            return zipOutputStream.toByteArray();
        }
    }

    public static byte[] splitPdf(String outFileName, SplitType type, Integer fixed, List<RangeModel> ranges, PDDocument document) throws IOException {
        try (ByteArrayOutputStream zipOutputStream = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipOutputStream);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            final PDPageTree pt = document.getPages();
            final int totalPages = document.getNumberOfPages();

            // RangeModel carries no validation and the service only checked the list was
            // non-empty, so a negative `from` indexed the page tree with -1 and surfaced as a
            // 500, while `from > to` produced a zero-page PDF that went into the zip and was
            // returned as a success.
            if (ranges != null && (type == SplitType.SPLIT_BY_RANGE || type == SplitType.DELETE_PAGES)) {
                for (RangeModel range : ranges) {
                    int from = range.getFrom();
                    int to = range.getTo();
                    if (from < 0 || from >= totalPages) {
                        throw ApiException.badRequest("Range start " + from
                                + " is outside this PDF, which has " + totalPages + " pages.");
                    }
                    if (to < from) {
                        throw ApiException.badRequest("Range " + from + "-" + to
                                + " ends before it starts.");
                    }
                }
            }
            if (type.equals(SplitType.FIXED_RANGE)) {
                int totalDocs = Math.ceilDiv(document.getNumberOfPages(), fixed);
                for (int docNo = 1; docNo <= totalDocs; docNo++) {
                    // try-with-resources: a failed save previously left this document open.
                    try (PDDocument docX = new PDDocument()) {
                        for (int pNo = (docNo - 1) * fixed; pNo < document.getNumberOfPages() && pNo < docNo * fixed; pNo++) {
                            docX.addPage(pt.get(pNo));
                        }
                        ZipEntry entry = new ZipEntry("range_" + (docNo) + ".pdf");
                        zip.putNextEntry(entry);
                        docX.save(baos);
                    }
                    zip.write(baos.toByteArray());
                    baos.reset();
                    zip.closeEntry();
                }
                zip.finish();
                return zipOutputStream.toByteArray();
            } else if (type.equals(SplitType.EXTRACT_ALL_PAGES)) {
                for (int pNo = 0; pNo < document.getNumberOfPages(); pNo++) {
                    // try-with-resources: the FIXED_RANGE branch above was fixed this way and
                    // the other three branches were missed, so a failure mid-zip leaked one
                    // document — and its scratch file — for every remaining part.
                    try (PDDocument docX = new PDDocument()) {
                        docX.addPage(pt.get(pNo));
                        ZipEntry entry = new ZipEntry("range_" + (pNo + 1) + ".pdf");
                        zip.putNextEntry(entry);
                        docX.save(baos);
                        zip.write(baos.toByteArray());
                        baos.reset();
                        zip.closeEntry();
                    }
                }
                zip.finish();
                return zipOutputStream.toByteArray();
            } else if (type.equals(SplitType.SPLIT_BY_RANGE)) {
                for (int rangeNo = 0; rangeNo < ranges.size(); rangeNo++) {
                    final var range = ranges.get(rangeNo);

                    try (PDDocument docX = new PDDocument()) {
                        for (int pNo = range.getFrom(); pNo < document.getNumberOfPages() && pNo <= range.getTo(); pNo++) {
                            docX.addPage(pt.get(pNo));
                        }
                        ZipEntry entry = new ZipEntry("range_" + (rangeNo + 1) + ".pdf");
                        zip.putNextEntry(entry);
                        docX.save(baos);
                        zip.write(baos.toByteArray());
                        baos.reset();
                        zip.closeEntry();
                    }
                }
                zip.finish();
                return zipOutputStream.toByteArray();
            } else if (type.equals(SplitType.SPLIT_BY_BOOKMARK)) {
                // Collect top-level bookmark page indices using PDFBox outline API
                PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
                if (outline == null) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_BOOKMARKS",
                        "This PDF has no bookmarks to work with.");

                List<Integer> bookmarkPages = new ArrayList<>();
                PDOutlineItem item = outline.getFirstChild();
                Set<COSDictionary> seenOutline = new HashSet<>();
                if (item != null) seenOutline.add(item.getCOSObject());
                while (item != null) {
                    PDPage page = item.findDestinationPage(document);
                    if (page != null) {
                        int idx = document.getPages().indexOf(page);
                        if (idx >= 0 && !bookmarkPages.contains(idx)) bookmarkPages.add(idx);
                    }
                    item = nextOutlineSibling(item, seenOutline);
                }

                if (bookmarkPages.isEmpty()) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_BOOKMARKS",
                        "This PDF has no bookmarks that point at a page.");
                java.util.Collections.sort(bookmarkPages);
                bookmarkPages.add(document.getNumberOfPages()); // sentinel for last chapter end

                for (int i = 0; i < bookmarkPages.size() - 1; i++) {
                    int fromPage = bookmarkPages.get(i);
                    int toPage = bookmarkPages.get(i + 1) - 1;
                    try (PDDocument docX = new PDDocument()) {
                        for (int pNo = Math.max(0, fromPage); pNo <= toPage && pNo < document.getNumberOfPages(); pNo++) {
                            docX.addPage(pt.get(pNo));
                        }
                        ZipEntry entry = new ZipEntry("chapter_" + (i + 1) + ".pdf");
                        zip.putNextEntry(entry);
                        docX.save(baos);
                        zip.write(baos.toByteArray());
                        baos.reset();
                        zip.closeEntry();
                    }
                }
                zip.finish();
                return zipOutputStream.toByteArray();
            } else {
                final var pagesToRemove= new ArrayList<PDPage>();
                for (int rangeNo = 0; rangeNo < ranges.size(); rangeNo++) {
                    final var range = ranges.get(rangeNo);
                    for (int pNo = range.getFrom(); pNo < document.getNumberOfPages() && pNo <= range.getTo(); pNo++) {
                        pagesToRemove.add(pt.get(pNo));
                    }
                }
                // Deleting every page produced a zero-page PDF returned with a 200, which no
                // reader will open — a failure dressed as success.
                if (pagesToRemove.size() >= document.getNumberOfPages()) {
                    throw ApiException.badRequest(
                            "That would delete every page. A PDF must keep at least one.");
                }
                for(final var page : pagesToRemove){
                    document.removePage(page);
                }
                document.save(baos);
                return baos.toByteArray();
            }
        }
    }

    public static byte[] writePageNumbersToPages(PDDocument document, Position vPos, Position hPos, Integer fromPage, Integer toPage, PageNoType pageNoType, ColorModel fillColor, Padding padding, Integer size, Standard14Fonts.FontName fontName) throws IOException {
        // The request DTO applies these defaults in its all-args constructor, but the
        // controller builds it with the no-arg constructor when the (optional) info part is
        // absent — so every field arrives null and this dereferenced one of them. Defaulting
        // where the values are used means an omitted option cannot produce a 500.
        if (pageNoType == null) pageNoType = PageNoType.ONLY_X;
        if (fillColor == null) fillColor = ColorModel.BLACK;
        if (vPos == null) vPos = Position.END;
        if (hPos == null) hPos = Position.CENTER;
        if (size == null) size = 14;
        // addHeaderFooter already defaults its font this way; page numbering did not.
        if (fontName == null) fontName = Standard14Fonts.FontName.HELVETICA;
        if (padding == null) padding = new Padding(); // all-zero, its documented default

        final float defaultMargin=3.0f;
        final String toWrite = pageNoType.getType().replace("Y", String.valueOf(document.getNumberOfPages())).replace("_", " ");
        PDFont font = new PDType1Font(fontName); // You can change the font as needed

        int[] pageRange = clampRange(fromPage, toPage, document.getNumberOfPages());
        for (int pNo = pageRange == null ? 1 : pageRange[0]; pageRange != null && pNo <= pageRange[1]; pNo++) {
            final String text = toWrite.replace("X", String.valueOf(pNo + 1));
            float textWidth = font.getStringWidth(text) / 1000 * size;
            float textHeight = font.getFontDescriptor().getFontBoundingBox().getHeight() / 1000 * size;

            PDPage page = document.getPage(pNo);


            PDRectangle visible = visibleBox(page);
            float pageWidth = visible.getWidth();
            float pageHeight = visible.getHeight();

            float xCoord = switch (hPos) {
                case Position.START -> padding.getLeft() + defaultMargin;
                case Position.CENTER -> Math.max(0, pageWidth / 2 - textWidth / 2.0f);
                case Position.END -> Math.max(0, pageWidth - textWidth - padding.getRight()-defaultMargin);
            };

            float yCoord = switch (vPos) {
                case Position.START -> pageHeight - textHeight - padding.getTop()-defaultMargin;
                case Position.CENTER -> pageHeight / 2-textHeight/2.0f;
                case Position.END -> padding.getBottom()+defaultMargin;
            };

            try (PDPageContentStream contentStream = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, false, true)) {
                contentStream.beginText();
                contentStream.setFont(font, size);
                contentStream.setNonStrokingColor(fillColor.color());
                contentStream.newLineAtOffset(xCoord + visible.getLowerLeftX(), yCoord + visible.getLowerLeftY());
                contentStream.showText(text);
                contentStream.endText();
            }
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        final byte[] bytes = baos.toByteArray();
        baos.close();
        return bytes;
    }

    public static byte[] rotatePdf(PDDocument document,Integer fileAngle,Map<Integer,Integer> pagesAngle,Boolean maintainRatio) throws IOException {
        // Defaulted where they are used, not only in the DTO's all-args constructor: the
        // controller builds the request with the no-arg one when the info part is absent, so
        // every field arrives null. `if (maintainRatio)` then unboxed a null and the tool
        // answered 500 — the same shape as the page-numbering NPE fixed above. Both clients do
        // send these, so this was never reachable from the app or the web; it is the kind of
        // thing that only shows up once some other caller omits an optional field.
        if (maintainRatio == null) maintainRatio = true; // documented default
        if (pagesAngle == null) pagesAngle = Map.of();
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            final PDPageTree pt = document.getPages();
            for(int pNo=0;pNo<document.getNumberOfPages();pNo++){
                final Integer rAngle= pagesAngle.getOrDefault(pNo,fileAngle!=null ? fileAngle : 0);
                final var page = pt.get(pNo);
                rotatePdfPage(document, page, rAngle,maintainRatio);
            }

            document.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }
    private static void rotatePdfPage(PDDocument document, PDPage page, Integer angle, Boolean maintainRatio) throws IOException {
        if(angle==null || angle%360==0) return;

        try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.PREPEND, false, false)) {

            Matrix matrix = Matrix.getRotateInstance(Math.toRadians(angle), 0, 0);
            PDRectangle cropBox = page.getCropBox();

            if (maintainRatio) {
                float tx = (cropBox.getLowerLeftX() + cropBox.getUpperRightX()) / 2;
                float ty = (cropBox.getLowerLeftY() + cropBox.getUpperRightY()) / 2;

                Rectangle rectangle = cropBox.transform(matrix).getBounds();
                float scale = Math.min(cropBox.getWidth() / (float) rectangle.getWidth(), cropBox.getHeight() / (float) rectangle.getHeight());

                cs.transform(Matrix.getTranslateInstance(tx, ty));
                cs.transform(matrix);
                cs.transform(Matrix.getScaleInstance(scale, scale));
                cs.transform(Matrix.getTranslateInstance(-tx, -ty));
            } else {
                cs.transform(matrix);
                Rectangle rectangle = cropBox.transform(matrix).getBounds();
                PDRectangle newBox = new PDRectangle((float) rectangle.getX(), (float) rectangle.getY(), (float) rectangle.getWidth(), (float) rectangle.getHeight());
                page.setCropBox(newBox);
                page.setMediaBox(newBox);
            }
        }
    }

    public static byte[] protectPdf(PDDocument document, String ownerPassword, String userPassword, Set<UserAccessPermission> userAccessPermissions) throws Exception {
        final AccessPermission ap = getUserAccessPermission(userAccessPermissions);
        final StandardProtectionPolicy spp = new StandardProtectionPolicy(ownerPassword, userPassword, ap);
        spp.setEncryptionKeyLength(256);
        document.protect(spp);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        final byte[] bytes = baos.toByteArray();
        baos.close();
        return bytes;
    }

    public static byte[] unprotectPdf(PDDocument document) throws Exception {
        AccessPermission accessPermission = document.getCurrentAccessPermission();
        if (accessPermission.isOwnerPermission()) {
            document.setAllSecurityToBeRemoved(true);
        } else {
            // A client error, not a 500: the PDF opened with its user password, which allows
            // reading but not removing the protection.
            throw ApiException.wrongPassword();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        final byte[] bytes = baos.toByteArray();
        baos.close();
        return bytes;
    }

    private static AccessPermission getUserAccessPermission(Set<UserAccessPermission> userAccessPermissions) {
        final AccessPermission ap = new AccessPermission();//default user has owner permission
        if (!userAccessPermissions.isEmpty()) {
            ap.setCanFillInForm(userAccessPermissions.contains(UserAccessPermission.FILL_IN_FORM));
            ap.setCanAssembleDocument(userAccessPermissions.contains(UserAccessPermission.ASSEMBLE_DOCUMENT));
            ap.setCanExtractContent(userAccessPermissions.contains(UserAccessPermission.EXTRACT));
            ap.setCanModify(userAccessPermissions.contains(UserAccessPermission.MODIFICATION));
            ap.setCanPrint(userAccessPermissions.contains(UserAccessPermission.PRINT));
            ap.setCanExtractForAccessibility(userAccessPermissions.contains(UserAccessPermission.EXTRACT_FOR_ACCESSIBILITY));
            ap.setCanModifyAnnotations(userAccessPermissions.contains(UserAccessPermission.MODIFY_ANNOTATIONS));
            ap.setCanPrintFaithful(userAccessPermissions.contains(UserAccessPermission.FAITHFUL_PRINT));
            if (userAccessPermissions.contains(UserAccessPermission.READ_ONLY)) ap.setReadOnly();
        }
        return ap;
    }

    /**
     * Trims the visible area of some or all pages.
     *
     * <p>The area to keep should be given as {@code keep} — a fraction of each page — rather than
     * as point margins. Margins in points are necessarily measured against <em>one</em> page, and
     * a document whose pages are not all the same size then gets a crop that is wrong everywhere
     * else: too little, too much, or, where the margins exceed the page altogether, none at all.
     * That last case used to pass silently, so a mixed document came back looking cropped on page
     * one and untouched after it.
     *
     * <p>The point margins are still honoured when no fractional box is sent, for callers that
     * have not been updated, but they no longer fail quietly.
     *
     * @param keep      the area to keep as a fraction of each page, in the orientation the page is
     *                  displayed in; {@code null} falls back to the point margins
     * @param overrides crops for individual pages, replacing {@code keep} on the pages they name.
     *                  A document is usually cropped the same way throughout, so the default
     *                  covers it and pages the caller never looks at are still cropped; scans are
     *                  the exception, where one crooked page needs its own treatment.
     * @param pages     0-indexed pages to crop; empty or absent crops the whole document. Scanned
     *                  documents routinely need a few pages trimmed and the rest left alone, which
     *                  was not expressible while this applied to everything.
     */
    public static byte[] cropPdf(PDDocument document, Float marginTop, Float marginBottom,
                                 Float marginLeft, Float marginRight, Placement keep,
                                 Map<Integer, Placement> overrides,
                                 List<Integer> pages) throws IOException {
        if (marginTop == null) marginTop = 0f;
        if (marginBottom == null) marginBottom = 0f;
        if (marginLeft == null) marginLeft = 0f;
        if (marginRight == null) marginRight = 0f;
        IntPredicate cropped = pageSelector(pages);

        for (int i = 0; i < document.getNumberOfPages(); i++) {
            // An override names a page explicitly, so it is honoured even when that page falls
            // outside the general selection: singling a page out is itself the instruction.
            Placement pageKeep = overrides == null ? null : overrides.get(i);
            if (pageKeep == null && !cropped.test(i)) continue;
            if (pageKeep == null) pageKeep = keep;

            PDPage page = document.getPage(i);
            // The area the user saw: cropping a page that is already cropped narrows that view.
            PDRectangle mb = visibleBox(page);

            PDRectangle box = pageKeep != null
                    ? cropBoxFrom(pageKeep, page, mb)
                    : cropBoxFrom(mb, marginTop, marginBottom, marginLeft, marginRight, i);
            page.setCropBox(box);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    /**
     * The kept area of one page, from a fraction of that same page.
     *
     * <p>Because the box is a fraction of the page it is being applied to, it cannot fall outside
     * it however the page is sized or turned — which is exactly what point margins could not
     * promise.
     */
    private static PDRectangle cropBoxFrom(Placement keep, PDPage page, PDRectangle mediaBox) {
        Rectangle2D.Float rect = keep
                .forPageRotation(page.getRotation())
                .resolve(mediaBox.getWidth(), mediaBox.getHeight(), 0, 0);
        return new PDRectangle(
                mediaBox.getLowerLeftX() + rect.x,
                mediaBox.getLowerLeftY() + rect.y,
                rect.width, rect.height);
    }

    /** The kept area of one page from point margins, rejecting margins the page cannot meet. */
    private static PDRectangle cropBoxFrom(PDRectangle mediaBox, float top, float bottom,
                                           float left, float right, int pageIndex) {
        float width = mediaBox.getWidth() - left - right;
        float height = mediaBox.getHeight() - top - bottom;
        if (width <= 0 || height <= 0) {
            throw ApiException.badRequest("The crop margins are larger than page "
                    + (pageIndex + 1) + ", which is " + Math.round(mediaBox.getWidth()) + " by "
                    + Math.round(mediaBox.getHeight()) + " points. This document's pages are not "
                    + "all the same size, so choose the area to keep as a proportion of the page.");
        }
        return new PDRectangle(mediaBox.getLowerLeftX() + left, mediaBox.getLowerLeftY() + bottom,
                width, height);
    }

    public static Map<String, String> getMetadata(PDDocument document) {
        PDDocumentInformation info = document.getDocumentInformation();
        Map<String, String> result = new java.util.LinkedHashMap<>();
        result.put("title", info.getTitle());
        result.put("author", info.getAuthor());
        result.put("subject", info.getSubject());
        result.put("keywords", info.getKeywords());
        result.put("creator", info.getCreator());
        result.put("producer", info.getProducer());
        result.put("page_count", String.valueOf(document.getNumberOfPages()));
        if (info.getCreationDate() != null) result.put("creation_date", info.getCreationDate().getTime().toString());
        if (info.getModificationDate() != null) result.put("modification_date", info.getModificationDate().getTime().toString());
        return result;
    }

    public static byte[] editMetadata(PDDocument document, String title, String author, String subject, String keywords, String creator, String producer) throws IOException {
        PDDocumentInformation info = document.getDocumentInformation();
        // Null leaves a property as it is; blank removes it, so a field can be cleared.
        if (title != null) info.setTitle(title.isBlank() ? null : title);
        if (author != null) info.setAuthor(author.isBlank() ? null : author);
        if (subject != null) info.setSubject(subject.isBlank() ? null : subject);
        if (keywords != null) info.setKeywords(keywords.isBlank() ? null : keywords);
        if (creator != null) info.setCreator(creator.isBlank() ? null : creator);
        if (producer != null) info.setProducer(producer.isBlank() ? null : producer);
        document.setDocumentInformation(info);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    public static byte[] addHeaderFooter(PDDocument document, String headerText, String footerText, Integer fontSize, ColorModel color, Standard14Fonts.FontName fontName, Integer fromPage, Integer toPage, Float topPadding, Float bottomPadding) throws IOException {
        if (fontSize == null) fontSize = 10;
        if (color == null) color = ColorModel.BLACK;
        if (fontName == null) fontName = Standard14Fonts.FontName.HELVETICA;
        if (topPadding == null) topPadding = 10f;
        if (bottomPadding == null) bottomPadding = 10f;
        if (fromPage == null) fromPage = 0;
        if (toPage == null) toPage = document.getNumberOfPages() - 1;

        PDFont latin = new PDType1Font(fontName);
        // Loaded at most once, and only when the header or footer is not Latin.
        PDFont headerFont = fontForText(document, headerText, latin);
        PDFont footerFont = headerFont != latin && !FormFonts.isLatin1(footerText)
                ? headerFont : fontForText(document, footerText, latin);
        int totalPages = document.getNumberOfPages();

        for (int pNo = Math.max(0, fromPage); pNo <= toPage && pNo < totalPages; pNo++) {
            PDPage page = document.getPage(pNo);
            PDRectangle visible = visibleBox(page);
            float pageWidth = visible.getWidth();
            float pageHeight = visible.getHeight();

            String resolvedHeader = headerText != null ? resolveDsl(headerText, pNo + 1, totalPages) : null;
            String resolvedFooter = footerText != null ? resolveDsl(footerText, pNo + 1, totalPages) : null;

            try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.setNonStrokingColor(color.color());

                if (resolvedHeader != null && !resolvedHeader.isBlank()) {
                    cs.setFont(headerFont, fontSize);
                    float textWidth = headerFont.getStringWidth(resolvedHeader) / 1000f * fontSize;
                    float x = (pageWidth - textWidth) / 2f;
                    float y = pageHeight - topPadding - fontSize;
                    cs.beginText();
                    cs.newLineAtOffset(x + visible.getLowerLeftX(), y + visible.getLowerLeftY());
                    cs.showText(resolvedHeader);
                    cs.endText();
                }

                if (resolvedFooter != null && !resolvedFooter.isBlank()) {
                    cs.setFont(footerFont, fontSize);
                    float textWidth = footerFont.getStringWidth(resolvedFooter) / 1000f * fontSize;
                    float x = (pageWidth - textWidth) / 2f;
                    float y = bottomPadding;
                    cs.beginText();
                    cs.newLineAtOffset(x + visible.getLowerLeftX(), y + visible.getLowerLeftY());
                    cs.showText(resolvedFooter);
                    cs.endText();
                }
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    /**
     * Resolves DSL tokens in header/footer text.
     * Supported tokens:
     *   {{page}}            → current page number (1-based)
     *   {{total}}           → total page count
     *   {{page_of_total}}   → "3 of 10"
     *   {{page/total}}      → "3/10"
     *   {{roman}}           → lowercase roman numeral (i, ii, iii …)
     *   {{ROMAN}}           → uppercase roman numeral (I, II, III …)
     */
    private static String resolveDsl(String template, int page, int total) {
        return template
                .replace("{{page}}", String.valueOf(page))
                .replace("{{total}}", String.valueOf(total))
                .replace("{{page_of_total}}", page + " of " + total)
                .replace("{{page/total}}", page + "/" + total)
                .replace("{{roman}}", toRoman(page).toLowerCase(java.util.Locale.ROOT))
                .replace("{{ROMAN}}", toRoman(page));
    }

    private static String toRoman(int n) {
        if (n <= 0) return String.valueOf(n);
        String[] thousands = {"", "M", "MM", "MMM"};
        String[] hundreds  = {"", "C", "CC", "CCC", "CD", "D", "DC", "DCC", "DCCC", "CM"};
        String[] tens      = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};
        String[] ones      = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        return thousands[Math.min(n / 1000, 3)]
             + hundreds[(n % 1000) / 100]
             + tens[(n % 100) / 10]
             + ones[n % 10];
    }

    public static byte[] repairPdf(Path pdfPath) throws IOException {
        try (PDDocument document = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            document.save(baos, CompressParameters.DEFAULT_COMPRESSION);
            return baos.toByteArray();
        }
    }

    public static byte[] flattenPdf(PDDocument document) throws IOException {
        PDAcroForm acroForm = document.getDocumentCatalog().getAcroForm();
        if (acroForm != null) {
            stripDataEntryStyling(acroForm);
            acroForm.flatten();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    public static byte[] addBlankPages(PDDocument document, int[] positions, Float pageWidth, Float pageHeight) throws IOException {
        float bWidth = pageWidth != null ? pageWidth : PDRectangle.A4.getWidth();
        float bHeight = pageHeight != null ? pageHeight : PDRectangle.A4.getHeight();

        if (positions == null || positions.length == 0) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }

        int[] sorted = Arrays.stream(positions).sorted().toArray();
        // try-with-resources: newDoc was closed only after a successful save, so a failure
        // partway through leaked it.
        try (PDDocument newDoc = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDPageTree oldPages = document.getPages();
            int totalOld = document.getNumberOfPages();
            int insertIndex = 0;

            for (int i = 0; i <= totalOld; i++) {
                while (insertIndex < sorted.length && sorted[insertIndex] == i) {
                    newDoc.addPage(new PDPage(new PDRectangle(bWidth, bHeight)));
                    insertIndex++;
                }
                if (i < totalOld) {
                    newDoc.addPage(oldPages.get(i));
                }
            }

            newDoc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Draws artwork onto a range of pages.
     *
     * <p>Two limits used to sit here at once. The artwork had to be a <b>PDF</b>, so a PNG logo or
     * a scanned signature — the things people actually stamp — could not be used; and it was drawn
     * with a bare {@code drawForm}, meaning it landed at its own origin at its own size with no way
     * to say where it should go. An image stamp and a PDF stamp now travel the same placement path.
     *
     * @param stampKind  what the artwork is, decided from its bytes during validation
     * @param placement  where and how big, or {@code null} to draw at natural size at the page
     *                   origin, which is what callers that send no box have always got
     */
    public static byte[] stampPdf(Path sourcePath, Path stampPath, ArtworkKind stampKind,
                                  Float opacity, Integer fromPage, Integer toPage,
                                  Placement placement) throws IOException {
        return stampKind == ArtworkKind.IMAGE
                ? stampWithImage(sourcePath, Files.readAllBytes(stampPath), opacity, fromPage, toPage, placement)
                : stampWithPdf(sourcePath, stampPath, opacity, fromPage, toPage, placement);
    }

    private static byte[] stampWithPdf(Path sourcePath, Path stampPath, Float opacity,
                                       Integer fromPage, Integer toPage, Placement placement) throws IOException {
        try (PDDocument source = PdfDocuments.load(sourcePath);
             PDDocument stamp = PdfDocuments.load(stampPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            // Imported once, then referenced by every page in the range, so a 200-page stamp adds
            // one copy of the artwork to the file rather than two hundred.
            PDFormXObject stampForm = new LayerUtility(source).importPageAsForm(stamp, 0);
            PDRectangle bbox = stampForm.getBBox();

            for (int pageNo : stampRange(source, fromPage, toPage)) {
                PDPage page = source.getPage(pageNo);
                try (PDPageContentStream cs = openStampStream(source, page, opacity)) {
                    if (placement == null) {
                        cs.drawForm(stampForm);
                    } else {
                        Rectangle2D.Float target = resolveOn(page, placement, bbox.getWidth(), bbox.getHeight());
                        cs.saveGraphicsState();
                        // A form draws in its own bbox coordinates, so the matrix maps that box
                        // onto the target rather than mapping the unit square as an image does.
                        cs.transform(matrixFor(target, artworkRotation(page, placement),
                                bbox.getWidth(), bbox.getHeight(),
                                bbox.getLowerLeftX(), bbox.getLowerLeftY()));
                        cs.drawForm(stampForm);
                        cs.restoreGraphicsState();
                    }
                }
            }

            source.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    private static byte[] stampWithImage(Path sourcePath, byte[] imageBytes, Float opacity,
                                         Integer fromPage, Integer toPage, Placement placement) throws IOException {
        try (PDDocument source = PdfDocuments.load(sourcePath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDImageXObject artwork = PDImageXObject.createFromByteArray(source, imageBytes, "stamp");

            for (int pageNo : stampRange(source, fromPage, toPage)) {
                PDPage page = source.getPage(pageNo);
                try (PDPageContentStream cs = openStampStream(source, page, opacity)) {
                    drawArtwork(cs, artwork, page, placement);
                }
            }

            source.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /** The page indices a {@code fromPage}/{@code toPage} pair selects, clamped to the document. */
    private static List<Integer> stampRange(PDDocument document, Integer fromPage, Integer toPage) {
        int first = Math.max(0, fromPage == null ? 0 : fromPage);
        int last = Math.min(document.getNumberOfPages() - 1,
                toPage == null ? document.getNumberOfPages() - 1 : toPage);
        List<Integer> pages = new ArrayList<>();
        for (int i = first; i <= last; i++) pages.add(i);
        return pages;
    }

    private static PDPageContentStream openStampStream(PDDocument document, PDPage page, Float opacity) throws IOException {
        PDPageContentStream cs = new PDPageContentStream(
                document, page, PDPageContentStream.AppendMode.APPEND, true, true);
        if (opacity != null && opacity < 1.0f) {
            PDExtendedGraphicsState gs = new PDExtendedGraphicsState();
            gs.setNonStrokingAlphaConstant(opacity);
            gs.setAlphaSourceFlag(true);
            cs.setGraphicsStateParameters(gs);
        }
        return cs;
    }

    /** Draws an image either into its placement or, with none, filling the page as before. */
    private static void drawArtwork(PDPageContentStream cs, PDImageXObject artwork,
                                    PDPage page, Placement placement) throws IOException {
        if (placement == null) {
            // No box given: sit the image at its natural size in the page's top-left corner, which
            // is the closest image equivalent of an unpositioned PDF stamp.
            PDRectangle mediaBox = visibleBox(page);
            cs.drawImage(artwork, mediaBox.getLowerLeftX(),
                    mediaBox.getUpperRightY() - artwork.getHeight(),
                    artwork.getWidth(), artwork.getHeight());
            return;
        }
        Rectangle2D.Float target = resolveOn(page, placement, artwork.getWidth(), artwork.getHeight());
        cs.drawImage(artwork, matrixFor(target, artworkRotation(page, placement), 1f, 1f, 0f, 0f));
    }

    /**
     * Where artwork lands on a page, honouring how that page is turned.
     *
     * <p>The caller drew the box on the page as displayed. A page carrying {@code /Rotate 90} is
     * shown on its side, so the box has to be fitted against the displayed dimensions and only
     * then mapped back into the page's stored ones — fitting against the stored pair would use
     * the wrong shape, and placing without the mapping would put the artwork somewhere else
     * entirely.
     */
    private static Rectangle2D.Float resolveOn(PDPage page, Placement placement,
                                               float contentWidth, float contentHeight) {
        PDRectangle mediaBox = visibleBox(page);
        boolean quarterTurned = Math.floorMod(page.getRotation() / 90, 2) == 1
                && page.getRotation() % 90 == 0;
        float displayWidth = quarterTurned ? mediaBox.getHeight() : mediaBox.getWidth();
        float displayHeight = quarterTurned ? mediaBox.getWidth() : mediaBox.getHeight();

        Rectangle2D.Float target = placement
                .fitted(displayWidth, displayHeight, contentWidth, contentHeight)
                .forPageRotation(page.getRotation())
                .resolve(mediaBox.getWidth(), mediaBox.getHeight(), contentWidth, contentHeight);
        target.x += mediaBox.getLowerLeftX();
        target.y += mediaBox.getLowerLeftY();
        return target;
    }

    /**
     * How far the artwork itself must be turned to sit upright on a rotated page.
     *
     * <p>The page's own rotation is undone, so a signature dropped on a sideways page reads the
     * same way the page does rather than lying across it.
     */
    private static float artworkRotation(PDPage page, Placement placement) {
        return placement.rotation() - page.getRotation();
    }

    /**
     * Maps artwork of size {@code sourceWidth} x {@code sourceHeight} (origin at
     * {@code sourceX},{@code sourceY}) onto {@code target}, rotated about the target's centre.
     *
     * <p>Built with {@link AffineTransform} rather than by composing {@link Matrix} products
     * because its ordering is unambiguous: each call wraps the transform applied before it.
     */
    private static Matrix matrixFor(Rectangle2D.Float target, float rotationDegrees,
                                    float sourceWidth, float sourceHeight,
                                    float sourceX, float sourceY) {
        // On a quarter turn the artwork is laid out across the target's other axis and then
        // turned into it, so that what ends up covering the page is the target itself. Scaling to
        // the target and then rotating would turn the footprint as well, putting a 198x396 space
        // under a 396x198 image.
        int turns = Math.round(rotationDegrees) % 90 == 0
                ? Math.floorMod(Math.round(rotationDegrees) / 90, 2) : 0;
        float width = turns == 1 ? target.height : target.width;
        float height = turns == 1 ? target.width : target.height;

        AffineTransform at = new AffineTransform();
        at.translate(target.x + target.width / 2f, target.y + target.height / 2f);
        // Negated because PDF user space has y pointing up, in which a positive AffineTransform
        // angle turns counter-clockwise — the opposite of the clockwise degrees callers give.
        if (rotationDegrees != 0f) at.rotate(Math.toRadians(-rotationDegrees));
        at.translate(-width / 2f, -height / 2f);
        at.scale(width / sourceWidth, height / sourceHeight);
        at.translate(-sourceX, -sourceY);
        return new Matrix(at);
    }

    /**
     * Places an image on one or more pages.
     *
     * <p>Was single-page and unconditionally stretching: the drawn size came straight from the
     * requested box with no reference to the image's own proportions, so a signature dropped into
     * a square box came out square. {@link Placement} now decides the geometry, defaulting to
     * preserving proportions, and the image is embedded once however many pages it appears on.
     *
     * @param pages 0-indexed pages to draw on; out-of-range entries are ignored
     */
    public static byte[] placeImage(Path pdfPath, byte[] imageBytes,
                                    List<Integer> pages, Placement placement) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            List<Integer> targets = pages == null ? List.of()
                    : pages.stream().distinct().sorted()
                    .filter(i -> i >= 0 && i < doc.getNumberOfPages()).toList();
            if (targets.isEmpty()) {
                throw ApiException.badRequest("No valid page was selected for the image. "
                        + "This PDF has " + doc.getNumberOfPages() + " page(s).");
            }

            PDImageXObject artwork = PDImageXObject.createFromByteArray(doc, imageBytes, "overlay");

            for (int pageIndex : targets) {
                PDPage page = doc.getPage(pageIndex);
                try (PDPageContentStream cs = new PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    drawArtwork(cs, artwork, page, placement);
                }
            }

            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Draws solid black rectangles over each specified region to permanently redact content.
     * Client sends top-left origin coords; PDFBox uses bottom-left, so Y is inverted.
     */
    public static byte[] redactPdf(Path pdfPath, List<RedactRegion> regions) throws IOException {
        // The DTO declares regions with no default and nothing null-guarded it, so omitting the
        // field NPE'd — and an NPE is not a cause the handler recognises, so it came back as a
        // 500 rather than "you did not say what to redact".
        if (regions == null || regions.isEmpty()) {
            throw ApiException.badRequest("No regions to redact were given.");
        }
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            // Group by page so each page's content stream is rewritten once.
            Map<Integer, List<java.awt.geom.Rectangle2D.Float>> byPage = new LinkedHashMap<>();
            for (RedactRegion region : regions) {
                if (region.getPage() < 0 || region.getPage() >= doc.getNumberOfPages()) continue;
                PDPage page = doc.getPage(region.getPage());
                PDRectangle mediaBox = visibleBox(page);

                // A fractional box is resolved against the page it belongs to, so a document
                // whose pages differ in size or rotation redacts correctly throughout. Point
                // coordinates are taken as-is, for clients that still send them.
                Placement placement = region.placement();
                java.awt.geom.Rectangle2D.Float box;
                if (placement != null) {
                    box = placement.forPageRotation(page.getRotation())
                            .resolve(mediaBox.getWidth(), mediaBox.getHeight(), 0, 0);
                    box.x += mediaBox.getLowerLeftX();
                    box.y += mediaBox.getLowerLeftY();
                } else {
                    // Invert Y: PDFBox origin is bottom-left; client sends top-left origin
                    float pdfY = mediaBox.getUpperRightY() - region.getY() - region.getHeight();
                    box = new java.awt.geom.Rectangle2D.Float(
                            mediaBox.getLowerLeftX() + region.getX(), pdfY, region.getWidth(), region.getHeight());
                }
                byPage.computeIfAbsent(region.getPage(), k -> new ArrayList<>()).add(box);
            }
            // Every box was off the document: returning the file unchanged charged a credit for
            // a "redacted" copy that redacted nothing.
            if (byPage.isEmpty()) {
                throw ApiException.nothingChanged("None of the redaction boxes are on this document's pages. No credit was used.");
            }

            for (Map.Entry<Integer, List<java.awt.geom.Rectangle2D.Float>> entry : byPage.entrySet()) {
                PDPage page = doc.getPage(entry.getKey());

                // Delete the covered content first. Drawing a black box on top of it only hides
                // it from the eye — the glyphs stay in the content stream and come straight back
                // out with copy/paste or any text extractor, which is the opposite of what a
                // redaction tool promises.
                PdfRedactor.removeContent(doc, page, entry.getValue());

                try (PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    cs.setNonStrokingColor(Color.BLACK);
                    for (java.awt.geom.Rectangle2D.Float box : entry.getValue()) {
                        cs.addRect(box.x, box.y, box.width, box.height);
                    }
                    cs.fill();
                }
            }

            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Duplicates selected pages by inserting {@code count} copies after each selected page.
     * Uses importPage() — required when copying pages across PDDocument instances.
     */
    /**
     * Largest page count a duplicate may produce.
     *
     * <p>The copy count came straight from the client with no upper bound anywhere, so
     * {@code {"0": 500000}} against a one-page PDF built a half-million-page document in heap and
     * then saved it into a ByteArrayOutputStream. The endpoint is free, so that was a 30-byte
     * request that took the instance down. Matched to the global page cap: a duplicate cannot
     * produce a document larger than one the service would accept as input.
     */
    private static final int MAX_DUPLICATED_PAGES = 2000;

    /**
     * Largest number of outline entries any bookmark walk will follow.
     *
     * <p>PDFBox's {@code getNextSibling()} is a bare {@code /Next} dictionary lookup with no loop
     * detection, so a crafted PDF whose {@code /Next} points back at itself makes a sibling walk
     * run forever. Both walks here were unguarded: one pinned a Tomcat worker, and the other
     * appended a map per iteration so it exhausted the heap as well. Both endpoints are free and
     * neither is admission-controlled, so a couple of hundred requests could pin every worker.
     *
     * <p>A visited-set on the underlying COS dictionary is the precise fix for a cycle; this
     * ceiling additionally bounds a chain that is merely absurdly long rather than circular.
     */
    private static final int MAX_OUTLINE_ITEMS = 10_000;

    /** Largest depth a nested outline will be followed to, bounding recursion. */
    private static final int MAX_OUTLINE_DEPTH = 64;

    /**
     * Advances a sibling walk, returning null once the chain repeats or runs too long.
     *
     * <p>{@code seen} holds the COS dictionaries already visited — object identity on the parsed
     * dictionary, which is what actually distinguishes one outline node from another.
     */
    private static PDOutlineItem nextOutlineSibling(PDOutlineItem item,
                                                    Set<COSDictionary> seen) {
        PDOutlineItem next = item.getNextSibling();
        if (next == null) return null;
        if (seen.size() >= MAX_OUTLINE_ITEMS) return null;
        return seen.add(next.getCOSObject()) ? next : null;
    }

    /**
     * Closes every document, letting none of them stop the others from being closed.
     *
     * <p>A failure while closing one page's document is not worth losing the rest of them to:
     * each holds a scratch file, and leaking the remainder is strictly worse than logging.
     */
    private static void closeQuietly(List<PDDocument> documents) {
        for (PDDocument document : documents) {
            try {
                document.close();
            } catch (IOException e) {
                log.warn("Could not close a split page document: {}", e.getMessage());
            }
        }
    }

    /** Rejects a duplicate whose result would exceed {@link #MAX_DUPLICATED_PAGES}. */
    private static void checkDuplicateTotal(long totalPages) {
        if (totalPages > MAX_DUPLICATED_PAGES) {
            throw ApiException.badRequest("That would produce " + totalPages
                    + " pages; the limit is " + MAX_DUPLICATED_PAGES + ".");
        }
    }

    public static byte[] duplicatePages(Path pdfPath, List<Integer> pageIndices, int count) throws IOException {
        if (count < 0) {
            throw ApiException.badRequest("count cannot be negative.");
        }
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            int total = src.getNumberOfPages();
            long selected = 0;
            for (int i = 0; i < total; i++) {
                if (pageIndices.contains(i)) selected++;
            }
            checkDuplicateTotal(total + selected * (long) count);

            for (int i = 0; i < total; i++) {
                out.importPage(src.getPage(i));
                if (pageIndices.contains(i)) {
                    for (int c = 0; c < count; c++) {
                        out.importPage(src.getPage(i));
                    }
                }
            }

            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Duplicates pages with an independent copy count per page.
     * {@code pageCounts} maps a 0-indexed page number to the number of extra
     * copies to insert directly after it (0/absent = leave as-is).
     */
    public static byte[] duplicatePages(Path pdfPath, Map<Integer, Integer> pageCounts) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            int total = src.getNumberOfPages();
            long result = total;
            for (Map.Entry<Integer, Integer> entry : pageCounts.entrySet()) {
                Integer copies = entry.getValue();
                if (copies == null) continue;
                if (copies < 0) {
                    throw ApiException.badRequest(
                            "Copy count for page " + entry.getKey() + " cannot be negative.");
                }
                if (entry.getKey() != null && entry.getKey() >= 0 && entry.getKey() < total) {
                    result += copies;
                }
            }
            checkDuplicateTotal(result);

            for (int i = 0; i < total; i++) {
                out.importPage(src.getPage(i));
                Integer copies = pageCounts.get(i);
                if (copies != null) {
                    for (int c = 0; c < copies; c++) {
                        out.importPage(src.getPage(i));
                    }
                }
            }

            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Strips identifying metadata from a PDF: the document information
     * dictionary (title, author, subject, keywords, creator, producer, dates)
     * and any XMP metadata stream.
     */
    public static byte[] removeMetadata(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            doc.setDocumentInformation(new PDDocumentInformation());
            doc.getDocumentCatalog().setMetadata(null);
            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /** Extracts embedded raster images from every page and returns them zipped as PNGs. */
    public static byte[] extractImages(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipBaos)) {
            int count = 0;
            for (PDPage page : doc.getPages()) {
                PDResources res = page.getResources();
                if (res == null) continue;
                for (COSName name : res.getXObjectNames()) {
                    try {
                        PDXObject xobj = res.getXObject(name);
                        if (xobj instanceof PDImageXObject img) {
                            BufferedImage bi = img.getImage();
                            if (bi == null) continue;
                            ByteArrayOutputStream imgBaos = new ByteArrayOutputStream();
                            ImageIO.write(bi, "png", imgBaos);
                            zip.putNextEntry(new ZipEntry("image_" + (count + 1) + ".png"));
                            zip.write(imgBaos.toByteArray());
                            zip.closeEntry();
                            // Incremented only once the entry is actually written. It used to be
                            // incremented first, with the write inside the same catch, so a
                            // failed write still counted — which got the archive past the
                            // count == 0 guard below and returned a truncated zip as a success.
                            count++;
                        }
                    } catch (Exception ignore) {
                        // Skip images PDFBox/ImageIO can't decode (e.g. exotic colour spaces).
                    }
                }
            }
            zip.finish();
            if (count == 0) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NOTHING_TO_EXTRACT",
                    "This PDF contains no embedded images. Pages drawn with text or vector "
                            + "graphics have no images to pull out.");
            return zipBaos.toByteArray();
        }
    }

    /**
     * Removes potentially unsafe / tracking content: document-level JavaScript,
     * embedded files, open/additional actions, and all metadata — leaving the
     * visible page content intact.
     */
    public static byte[] sanitizePdf(Path pdfPath) throws IOException {
        return sanitizePdf(pdfPath, new SanitizePdfRequest());
    }

    /**
     * Sanitizes selectively.
     *
     * <p>The one-argument form is all-or-nothing, which meant someone who wanted the author's name
     * off a document also lost the form they had filled in. The defaults on
     * {@link SanitizePdfRequest} reproduce the old behaviour exactly, so this is a widening, not a
     * change.
     *
     * <p>The /Names tree carries both JavaScript and EmbeddedFiles, so it can only be dropped
     * wholesale when both are being removed; otherwise the individual sub-entries go.
     */
    public static byte[] sanitizePdf(Path pdfPath, SanitizePdfRequest opts) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDDocumentCatalog cat = doc.getDocumentCatalog();
            COSDictionary catDict = cat.getCOSObject();

            if (opts.isRemoveActions()) {
                cat.setOpenAction(null);
                catDict.removeItem(COSName.getPDFName("AA"));
                catDict.removeItem(COSName.getPDFName("OpenAction"));
            }

            if (opts.isRemoveJavaScript() && opts.isRemoveEmbeddedFiles()) {
                catDict.removeItem(COSName.getPDFName("Names"));
            } else {
                COSBase namesBase = catDict.getDictionaryObject(COSName.getPDFName("Names"));
                if (namesBase instanceof COSDictionary names) {
                    if (opts.isRemoveJavaScript()) names.removeItem(COSName.getPDFName("JavaScript"));
                    if (opts.isRemoveEmbeddedFiles()) names.removeItem(COSName.getPDFName("EmbeddedFiles"));
                }
            }

            if (opts.isRemoveMetadata()) {
                cat.setMetadata(null);
                doc.setDocumentInformation(new PDDocumentInformation());
            }

            if (opts.isRemoveForms()) {
                cat.setAcroForm(null);
            }

            if (opts.isRemoveAnnotations() || opts.isRemoveExternalLinks() || opts.isRemoveForms()) {
                for (PDPage page : doc.getPages()) {
                    List<PDAnnotation> keep = new ArrayList<>();
                    for (PDAnnotation a : page.getAnnotations()) {
                        if (opts.isRemoveAnnotations()) continue;
                        // A widget annotation is the on-page half of a form field; leaving it
                        // behind after dropping the AcroForm produces a field that is drawn but
                        // belongs to nothing.
                        if (opts.isRemoveForms() && a instanceof PDAnnotationWidget) continue;
                        if (opts.isRemoveExternalLinks() && a instanceof PDAnnotationLink link
                                && link.getAction() instanceof PDActionURI) {
                            continue;
                        }
                        keep.add(a);
                    }
                    page.setAnnotations(keep);
                }
            }

            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Splits a PDF into multiple parts, each at most {@code maxBytes} in size,
     * returned as a ZIP. Pages are measured individually and packed greedily; a
     * single page larger than the limit becomes its own part.
     */
    public static byte[] splitBySize(Path pdfPath, long maxBytes) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath)) {
            // Splitter returns independent single-page documents (safe clones).
            // Splitter hands back one open PDDocument per page, each with its own scratch
            // file. close() used to sit at the end of the loop body, so a failure part-way
            // through — a save error, or the heap giving out — leaked the current document and
            // every one still to come.
            List<PDDocument> pages = new Splitter().split(src);
            List<byte[]> pageBytes = new ArrayList<>();
            try {
                for (PDDocument p : pages) {
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    p.save(b, CompressParameters.NO_COMPRESSION);
                    pageBytes.add(b.toByteArray());
                }
            } finally {
                closeQuietly(pages);
            }

            ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(zipBaos)) {
                int i = 0, part = 0;
                while (i < pageBytes.size()) {
                    List<byte[]> group = new ArrayList<>();
                    long acc = 0;
                    while (i < pageBytes.size() && (group.isEmpty() || acc + pageBytes.get(i).length <= maxBytes)) {
                        acc += pageBytes.get(i).length;
                        group.add(pageBytes.get(i));
                        i++;
                    }
                    PDFMergerUtility merger = new PDFMergerUtility();
                    ByteArrayOutputStream chunk = new ByteArrayOutputStream();
                    merger.setDestinationStream(chunk);
                    for (byte[] pb : group) merger.addSource(new RandomAccessReadBuffer(pb));
                    merger.mergeDocuments(null);
                    part++;
                    zip.putNextEntry(new ZipEntry("part_" + part + ".pdf"));
                    zip.write(chunk.toByteArray());
                    zip.closeEntry();
                }
            }
            return zipBaos.toByteArray();
        }
    }

    /**
     * Mirrors (flips) pages horizontally or vertically, preserving vector quality
     * by re-drawing each page as a form under a mirror matrix. {@code pageIndices}
     * empty = all pages; listed pages are flipped, the rest copied unchanged.
     */
    /**
     * Turns a caller's page selection into a test.
     *
     * <p>An absent or empty selection means every page — the behaviour these tools had before they
     * could be restricted, so a caller that sends nothing sees no change. Shared so that "which
     * pages?" means the same thing in every tool that asks.
     *
     * @param pages 0-indexed page numbers
     */
    private static IntPredicate pageSelector(List<Integer> pages) {
        if (pages == null || pages.isEmpty()) return index -> true;
        Set<Integer> selected = new HashSet<>(pages);
        return selected::contains;
    }

    public static byte[] mirrorPdf(Path pdfPath, boolean horizontal, List<Integer> pageIndices) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            LayerUtility lu = new LayerUtility(out);
            boolean all = (pageIndices == null || pageIndices.isEmpty());
            int total = src.getNumberOfPages();
            for (int i = 0; i < total; i++) {
                PDRectangle box = src.getPage(i).getMediaBox();
                PDFormXObject form = lu.importPageAsForm(src, i);
                PDPage outPage = new PDPage(new PDRectangle(box.getWidth(), box.getHeight()));
                out.addPage(outPage);
                try (PDPageContentStream cs = new PDPageContentStream(out, outPage)) {
                    if (all || pageIndices.contains(i)) {
                        Matrix m = horizontal
                                ? new Matrix(-1, 0, 0, 1, box.getWidth(), 0)
                                : new Matrix(1, 0, 0, -1, 0, box.getHeight());
                        cs.transform(m);
                    }
                    cs.drawForm(form);
                }
            }
            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /** Resizes every page to a standard size, scaling content to fit and centering it. */
    /**
     * Re-lays every selected page onto a standard page size, centred and scaled to fit.
     *
     * @param pages 0-indexed pages to resize; empty or absent resizes the whole document.
     */
    public static byte[] resizePageSize(Path pdfPath, float targetW, float targetH,
                                        List<Integer> pages) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            LayerUtility lu = new LayerUtility(out);
            IntPredicate resized = pageSelector(pages);
            int total = src.getNumberOfPages();
            for (int i = 0; i < total; i++) {
                PDRectangle box = src.getPage(i).getMediaBox();
                PDFormXObject form = lu.importPageAsForm(src, i);
                boolean resize = resized.test(i);
                float pageW = resize ? targetW : box.getWidth();
                float pageH = resize ? targetH : box.getHeight();
                PDPage outPage = new PDPage(new PDRectangle(pageW, pageH));
                out.addPage(outPage);
                float scale = Math.min(pageW / box.getWidth(), pageH / box.getHeight());
                float tx = (pageW - box.getWidth() * scale) / 2f;
                float ty = (pageH - box.getHeight() * scale) / 2f;
                try (PDPageContentStream cs = new PDPageContentStream(out, outPage)) {
                    cs.transform(new Matrix(scale, 0, 0, scale, tx, ty));
                    cs.drawForm(form);
                }
            }
            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /** Scales page size and content uniformly by {@code factor}. */
    /**
     * Scales page dimensions by a factor.
     *
     * @param pages 0-indexed pages to scale; empty or absent scales the whole document. Pages
     *              outside the selection keep their original size and content.
     */
    public static byte[] scalePdf(Path pdfPath, float factor, List<Integer> pages) throws IOException {
        if (factor <= 0) factor = 1f;
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            LayerUtility lu = new LayerUtility(out);
            IntPredicate scaled = pageSelector(pages);
            int total = src.getNumberOfPages();
            for (int i = 0; i < total; i++) {
                PDRectangle box = src.getPage(i).getMediaBox();
                PDFormXObject form = lu.importPageAsForm(src, i);
                float pageFactor = scaled.test(i) ? factor : 1f;
                PDPage outPage = new PDPage(new PDRectangle(box.getWidth() * pageFactor, box.getHeight() * pageFactor));
                out.addPage(outPage);
                try (PDPageContentStream cs = new PDPageContentStream(out, outPage)) {
                    cs.transform(new Matrix(pageFactor, 0, 0, pageFactor, 0, 0));
                    cs.drawForm(form);
                }
            }
            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Inserts {@code insertPath} into {@code basePath} after the 0-indexed page
     * {@code afterPage} (-1 = at the very start). Splices via single-page clones +
     * merge so no source document is mutated.
     */
    public static byte[] insertPdf(Path basePath, Path insertPath, int afterPage) throws IOException {
        List<byte[]> basePages = pagesToBytes(basePath);
        List<byte[]> insertPages = pagesToBytes(insertPath);
        int pos = Math.max(-1, Math.min(afterPage, basePages.size() - 1));

        List<byte[]> ordered = new ArrayList<>();
        for (int i = 0; i <= pos; i++) ordered.add(basePages.get(i));
        ordered.addAll(insertPages);
        for (int i = pos + 1; i < basePages.size(); i++) ordered.add(basePages.get(i));

        PDFMergerUtility merger = new PDFMergerUtility();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        merger.setDestinationStream(baos);
        for (byte[] pb : ordered) merger.addSource(new RandomAccessReadBuffer(pb));
        merger.mergeDocuments(null);
        return baos.toByteArray();
    }

    // Splits a document into independent single-page PDFs (as bytes).
    private static List<byte[]> pagesToBytes(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath)) {
            List<byte[]> result = new ArrayList<>();
            // Same shape as splitBySize: close() in the loop body leaked every remaining
            // document if one save failed.
            List<PDDocument> pages = new Splitter().split(doc);
            try {
                for (PDDocument page : pages) {
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    page.save(b, CompressParameters.NO_COMPRESSION);
                    result.add(b.toByteArray());
                }
            } finally {
                closeQuietly(pages);
            }
            return result;
        }
    }

    /** Extracts embedded/attached files into a ZIP; throws if the PDF has none. */
    public static byte[] extractEmbeddedFiles(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipBaos)) {
            PDDocumentNameDictionary names = doc.getDocumentCatalog().getNames();
            int[] count = {0};
            if (names != null && names.getEmbeddedFiles() != null) {
                writeEmbeddedNode(names.getEmbeddedFiles(), zip, count);
            }
            zip.finish();
            if (count[0] == 0) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NOTHING_TO_EXTRACT",
                    "This PDF has no file attachments.");
            return zipBaos.toByteArray();
        }
    }

    /** Total bytes any one extraction archive may hold uncompressed. */
    private static final long MAX_EXTRACTED_BYTES = 256L * 1024 * 1024;

    /** Deepest name tree an attachment walk will follow, bounding recursion. */
    private static final int MAX_NAME_TREE_DEPTH = 64;

    /**
     * Makes a safe ZIP entry name out of one taken from the document.
     *
     * <p>An embedded file's name is whatever the PDF says it is. Used verbatim, an attachment
     * named {@code ../../../../home/user/.ssh/authorized_keys} produced an archive that writes
     * outside the extraction directory on any client that extracts naively — a zip slip we were
     * handing out, built from an uploaded file. {@code extractFonts} already reduced its names
     * this way; attachments did not.
     */
    private static String safeZipEntryName(String raw, int ordinal, Set<String> taken) {
        String name = raw == null ? "" : raw;
        // Both separators: the producer may be on either platform, and only stripping '/' would
        // leave a Windows-style traversal intact.
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        // Leading dots are dropped so neither ".." nor a hidden file can survive the reduction.
        while (name.startsWith(".")) name = name.substring(1);
        if (name.isBlank()) name = "attachment_" + ordinal;

        // Made unique rather than skipped. Reducing the name can map two distinct attachments
        // onto one — "notes/x.txt" and "scans/x.txt" both become "x.txt" — and a repeated entry
        // name makes ZipOutputStream.putNextEntry throw, which would fail the whole extraction.
        // extractFonts skips its duplicates because a font repeated across pages really is the
        // same font; two attachments are two files and both have to come out.
        if (taken.add(name)) return name;
        final int dot = name.lastIndexOf('.');
        final String base = dot <= 0 ? name : name.substring(0, dot);
        final String ext = dot <= 0 ? "" : name.substring(dot);
        for (int n = 2; ; n++) {
            final String candidate = base + " (" + n + ")" + ext;
            if (taken.add(candidate)) return candidate;
        }
    }

    private static void writeEmbeddedNode(PDNameTreeNode<PDComplexFileSpecification> node,
                                          ZipOutputStream zip, int[] count) throws IOException {
        writeEmbeddedNode(node, zip, count, new long[]{0}, new HashSet<>(), new HashSet<>(), 0);
    }

    /**
     * Writes one name-tree node's attachments, then its children.
     *
     * <p>{@code written} caps the uncompressed total: {@code PDEmbeddedFile.toByteArray()}
     * inflates a Flate stream with no ceiling of its own, so a few-kilobyte PDF can declare a
     * multi-gigabyte attachment and exhaust the heap. {@code seen} stops a {@code /Kids} that
     * points back at an ancestor, which recursed until the stack gave out.
     */
    private static void writeEmbeddedNode(PDNameTreeNode<PDComplexFileSpecification> node,
                                          ZipOutputStream zip, int[] count, long[] written,
                                          Set<COSDictionary> seen, Set<String> takenNames,
                                          int depth) throws IOException {
        if (node == null || depth > MAX_NAME_TREE_DEPTH) return;
        if (!seen.add(node.getCOSObject())) return;

        Map<String, PDComplexFileSpecification> map = node.getNames();
        if (map != null) {
            for (Map.Entry<String, PDComplexFileSpecification> e : map.entrySet()) {
                PDComplexFileSpecification spec = e.getValue();
                PDEmbeddedFile ef = spec != null ? spec.getEmbeddedFile() : null;
                if (ef == null) continue;
                String filename = spec.getFilename();
                if (filename == null || filename.isBlank()) filename = e.getKey();

                byte[] content = ef.toByteArray();
                written[0] += content.length;
                if (written[0] > MAX_EXTRACTED_BYTES) {
                    throw ApiException.tooLarge("This PDF's attachments exceed the "
                            + (MAX_EXTRACTED_BYTES / (1024 * 1024)) + " MB extraction limit.");
                }
                count[0]++;
                zip.putNextEntry(new ZipEntry(safeZipEntryName(filename, count[0], takenNames)));
                zip.write(content);
                zip.closeEntry();
            }
        }
        if (node.getKids() != null) {
            for (PDNameTreeNode<PDComplexFileSpecification> kid : node.getKids()) {
                writeEmbeddedNode(kid, zip, count, written, seen, takenNames, depth + 1);
            }
        }
    }

    /**
     * Produces a read-only analysis report: page/word/character counts, blank,
     * duplicate and landscape page lists, embedded image/font/attachment counts
     * and file size. Returns a plain map (serialised as JSON).
     */
    public static Map<String, Object> analyzePdf(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath)) {
            Map<String, Object> r = new LinkedHashMap<>();
            int total = doc.getNumberOfPages();
            r.put("pageCount", total);
            r.put("fileSizeBytes", Files.size(pdfPath));

            PDFRenderer renderer = new PDFRenderer(doc);
            PDFTextStripper stripper = new PDFTextStripper();
            int chars = 0, words = 0;
            List<Integer> landscape = new ArrayList<>();
            List<Integer> blank = new ArrayList<>();
            Map<String, List<Integer>> hashes = new LinkedHashMap<>();

            for (int i = 0; i < total; i++) {
                PDRectangle box = doc.getPage(i).getMediaBox();
                if (box.getWidth() > box.getHeight()) landscape.add(i + 1);

                stripper.setStartPage(i + 1);
                stripper.setEndPage(i + 1);
                String pageText = stripper.getText(doc);
                chars += pageText.length();
                String trimmed = pageText.trim();
                if (!trimmed.isEmpty()) words += trimmed.split("\\s+").length;

                try {
                    BufferedImage img = renderer.renderImageWithDPI(i, 72, ImageType.GRAY);
                    if (isBlankPage(img, 0.99f)) blank.add(i + 1);
                } catch (Exception ignore) { /* skip un-renderable page */ }

                long contentLen = 0;
                try (var cs = doc.getPage(i).getContents()) {
                    if (cs != null) contentLen = cs.readAllBytes().length;
                } catch (Exception ignore) { /* no content */ }
                String h = pageText.hashCode() + "_" + contentLen;
                hashes.computeIfAbsent(h, k -> new ArrayList<>()).add(i + 1);
            }
            r.put("wordCount", words);
            r.put("characterCount", chars);
            r.put("landscapePages", landscape);
            r.put("blankPages", blank);

            List<List<Integer>> dupGroups = new ArrayList<>();
            for (List<Integer> g : hashes.values()) if (g.size() > 1) dupGroups.add(g);
            r.put("duplicatePageGroups", dupGroups);

            int imageCount = 0, fontCount = 0;
            for (PDPage page : doc.getPages()) {
                PDResources res = page.getResources();
                if (res == null) continue;
                for (COSName n : res.getXObjectNames()) {
                    try {
                        if (res.getXObject(n) instanceof PDImageXObject) imageCount++;
                    } catch (Exception ignore) {}
                }
                for (COSName ignored : res.getFontNames()) fontCount++;
            }
            r.put("imageCount", imageCount);
            r.put("fontCount", fontCount);

            int attachments = 0;
            PDDocumentNameDictionary names = doc.getDocumentCatalog().getNames();
            if (names != null && names.getEmbeddedFiles() != null && names.getEmbeddedFiles().getNames() != null) {
                attachments = names.getEmbeddedFiles().getNames().size();
            }
            r.put("attachmentCount", attachments);
            r.put("encrypted", doc.isEncrypted());
            return r;
        }
    }

    /**
     * Replaces base pages {@code from}..{@code to} (1-indexed, inclusive) with all
     * pages of {@code replPath}. Splices via single-page clones + merge.
     */
    public static byte[] replacePages(Path basePath, Path replPath, int from, int to) throws IOException {
        List<byte[]> basePages = pagesToBytes(basePath);
        List<byte[]> replPages = pagesToBytes(replPath);
        int n = basePages.size();
        int f = Math.max(1, Math.min(from, n));
        int t = Math.max(f, Math.min(to, n));

        List<byte[]> ordered = new ArrayList<>();
        for (int i = 0; i < f - 1; i++) ordered.add(basePages.get(i)); // pages before the range
        ordered.addAll(replPages);                                     // the replacement
        for (int i = t; i < n; i++) ordered.add(basePages.get(i));     // pages after the range

        PDFMergerUtility merger = new PDFMergerUtility();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        merger.setDestinationStream(baos);
        for (byte[] pb : ordered) merger.addSource(new RandomAccessReadBuffer(pb));
        merger.mergeDocuments(null);
        return baos.toByteArray();
    }

    /** Extracts embedded font programs (page + AcroForm resources) into a ZIP. */
    public static byte[] extractFonts(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipBaos)) {
            int[] count = {0};
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (PDPage page : doc.getPages()) extractFontsFromResources(page.getResources(), zip, count, seen);
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            if (form != null) extractFontsFromResources(form.getDefaultResources(), zip, count, seen);
            zip.finish();
            if (count[0] == 0) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NOTHING_TO_EXTRACT",
                    "This PDF has no embedded fonts. It may rely on fonts installed on the "
                            + "reader's system instead.");
            return zipBaos.toByteArray();
        }
    }

    private static void extractFontsFromResources(PDResources res, ZipOutputStream zip, int[] count, java.util.Set<String> seen) {
        if (res == null) return;
        for (COSName name : res.getFontNames()) {
            try {
                PDFont font = res.getFont(name);
                if (font == null) continue;
                PDFontDescriptor fd = font.getFontDescriptor();
                if (fd == null) continue;
                PDStream ff = null;
                String ext = "";
                if (fd.getFontFile2() != null) { ff = fd.getFontFile2(); ext = ".ttf"; }
                else if (fd.getFontFile3() != null) { ff = fd.getFontFile3(); ext = ".otf"; }
                else if (fd.getFontFile() != null) { ff = fd.getFontFile(); ext = ".pfb"; }
                if (ff == null) continue;
                String base = font.getName() != null ? font.getName() : ("font_" + (count[0] + 1));
                base = base.replaceAll("[^a-zA-Z0-9._-]", "_");
                if (!seen.add(base + ext)) continue; // de-dupe repeated fonts
                count[0]++;
                zip.putNextEntry(new ZipEntry(base + ext));
                zip.write(ff.toByteArray());
                zip.closeEntry();
            } catch (Exception ignore) {
                // Skip fonts that can't be read.
            }
        }
    }

    /**
     * Turns a PDF into a fillable form by adding real interactive AcroForm
     * fields. Supported types: text, multiline, date (a text field), checkbox,
     * dropdown, radio (grouped by field name) and signature. Coordinates arrive
     * top-left origin in PDF points and are flipped to PDFBox's bottom-left.
     *
     * NeedAppearances is enabled so readers generate field appearances; some
     * mobile viewers render these more faithfully than others.
     */
    public static byte[] createForm(Path pdfPath, List<FormFieldSpec> specs) throws IOException {
        return createForm(pdfPath, specs, false);
    }

    public static byte[] createForm(Path pdfPath, List<FormFieldSpec> specs, boolean replaceExisting)
            throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            if (replaceExisting) removeFormFields(doc);

            // Fields are added to the document's own form when it has one. Replacing it left the
            // existing fields as orphan widgets that no reader could fill any more.
            PDAcroForm existing = doc.getDocumentCatalog().getAcroForm();
            PDAcroForm acro = existing != null ? existing : new PDAcroForm(doc);
            // An XFA form takes precedence in Acrobat, which would then never show the fields
            // added here.
            acro.getCOSObject().removeItem(COSName.XFA);
            doc.getDocumentCatalog().setAcroForm(acro);
            Set<String> takenNames = new HashSet<>();
            if (existing != null) {
                for (PDField field : existing.getFieldTree()) takenNames.add(field.getFullyQualifiedName());
            }
            Set<String> existingNames = Set.copyOf(takenNames);

            if (specs == null) specs = new ArrayList<>();

            // Helvetica is WinAnsi-only, and every character above U+00FF used to be dropped on
            // its way to the page — so a Hindi author's captions vanished and the response was
            // a 200. The Unicode face is only embedded when the document actually needs it, so
            // an all-Latin form is unchanged.
            FormFonts fonts = FormFonts.prepare(doc, acro, needsUnicodeFont(specs));
            if (acro.getDefaultAppearance() == null || acro.getDefaultAppearance().isBlank()) {
                acro.setDefaultAppearance("/" + FormFonts.LATIN_RESOURCE + " 0 Tf 0 g");
            }
            acro.setNeedAppearances(true);

            // Radio options share one field, grouped by name; everything else is standalone.
            Map<String, List<FormFieldSpec>> radioGroups = new LinkedHashMap<>();
            for (FormFieldSpec f : specs) {
                if ("radio".equalsIgnoreCase(f.getType())) {
                    radioGroups.computeIfAbsent(safeName(f.getName(), "radio"), k -> new ArrayList<>()).add(f);
                }
            }
            Set<String> builtGroups = new HashSet<>();

            // Calculation order: a reader runs calculations in the order named by /CO, so a
            // total that depends on a subtotal has to come after it.
            List<PDField> calculationOrder = new ArrayList<>();

            // Values the client asked for that the document would not take. Collected rather
            // than swallowed: the request used to return 200 with the field silently empty.
            List<String> rejectedValues = new ArrayList<>();

            // Conditional visibility, keyed by the *parent* whose value drives it. Built before
            // any field so a parent's validate action can carry its children's logic in the one
            // action slot it has.
            Map<String, List<FormFieldSpec>> childrenByParent = conditionalChildren(specs);

            // In the client's order, which is the tab order: widgets are added to each page's
            // annotations as they are built, and readers tab through them in that order. Radio
            // groups used to be built after everything else, so they were always tabbed last.
            int auto = 0;
            for (FormFieldSpec f : specs) {
                if ("radio".equalsIgnoreCase(f.getType())) {
                    String group = safeName(f.getName(), "radio");
                    if (builtGroups.add(group)) {
                        buildRadioGroup(doc, acro, group, radioGroups.get(group),
                                childrenByParent.get(group), takenNames);
                    }
                    continue;
                }
                String type = f.getType() == null ? "text" : f.getType().toLowerCase();
                // An unrecognised type used to fall through to the text branch, so a typo'd
                // "combobox" shipped as a text box while the editor showed a dropdown.
                if (!FormFieldSpec.TYPES.contains(type)) {
                    throw ApiException.badRequest("Unknown field type '" + f.getType()
                            + "'. Accepted types: "
                            + String.join(", ", new TreeSet<>(FormFieldSpec.TYPES)) + ".");
                }
                String name = claimName(safeName(f.getName(), type + "_" + (auto++)), takenNames);
                PDPage page = doc.getPage(clampPage(f.getPage(), doc));
                PDRectangle rect = toRect(f, page);

                switch (type) {
                    case "checkbox": {
                        PDCheckBox cb = new PDCheckBox(acro);
                        setFieldName(cb, name);
                        acro.getFields().add(cb);
                        placeWidget(cb, page, rect, f);
                        applyCommonTraits(cb, f);
                        boolean on = Boolean.TRUE.equals(f.getChecked()) || isTruthy(f.getValue());
                        // The on-state was hardcoded "Yes", so a checkbox could never export
                        // "Y", "1" or "Male" however the author named it. COSName-safe, like the
                        // radio on-states.
                        String onState = safeName(f.getExportValue(), "Yes")
                                .replaceAll("[^A-Za-z0-9_]", "_");
                        // Build real On/Off appearance streams so the box renders and toggles.
                        buildToggleAppearance(doc, cb.getWidgets().get(0), onState, false, on, f);
                        cb.getCOSObject().setName(COSName.V, on ? onState : "Off");
                        cb.getCOSObject().setName(COSName.getPDFName("DV"), on ? onState : "Off");
                        // A toggle has no validate event, so the fields it shows or hides were
                        // never updated when it was clicked.
                        addMouseUpScript(doc, cb.getWidgets().get(0),
                                toggleShowHide(name, childrenByParent.get(name)));
                        break;
                    }
                    case "dropdown": {
                        PDComboBox combo = new PDComboBox(acro);
                        setFieldName(combo, name);
                        acro.getFields().add(combo);
                        setChoiceOptions(combo, f);
                        // The Edit flag: a combo the filler may type into instead of being held
                        // to the listed options.
                        if (Boolean.TRUE.equals(f.getEditable())) combo.setEdit(true);
                        if (Boolean.TRUE.equals(f.getSortOptions())) combo.setSort(true);
                        if (Boolean.TRUE.equals(f.getDoNotSpellCheck())) combo.setDoNotSpellCheck(true);
                        placeWidget(combo, page, rect, f);
                        applyVariableTextTraits(combo, f, fonts);
                        applyCommonTraits(combo, f);
                        setChoiceValue(combo, f, name, rejectedValues);
                        applyFieldActions(doc, combo, f, showHide(childrenByParent.get(name), "event.value"));
                        if (f.getCalculation() != null) calculationOrder.add(combo);
                        break;
                    }
                    case "pushbutton": {
                        PDPushButton button = new PDPushButton(acro);
                        setFieldName(button, name);
                        acro.getFields().add(button);
                        placeWidget(button, page, rect, f);
                        applyCommonTraits(button, f);
                        applyButtonAction(doc, button, f);
                        buildButtonAppearance(doc, button.getWidgets().get(0), f);
                        break;
                    }
                    case "signature": {
                        PDSignatureField sig = new PDSignatureField(acro);
                        setFieldName(sig, name);
                        acro.getFields().add(sig);
                        placeWidget(sig, page, rect, f);
                        applyCommonTraits(sig, f);
                        break;
                    }
                    case "listbox": {
                        PDListBox list = new PDListBox(acro);
                        setFieldName(list, name);
                        acro.getFields().add(list);
                        setChoiceOptions(list, f);
                        list.setMultiSelect(Boolean.TRUE.equals(f.getMultiSelect()));
                        if (Boolean.TRUE.equals(f.getSortOptions())) list.setSort(true);
                        if (Boolean.TRUE.equals(f.getDoNotSpellCheck())) list.setDoNotSpellCheck(true);
                        placeWidget(list, page, rect, f);
                        applyVariableTextTraits(list, f, fonts);
                        applyCommonTraits(list, f);
                        setChoiceValue(list, f, name, rejectedValues);
                        applyFieldActions(doc, list, f, showHide(childrenByParent.get(name), "event.value"));
                        if (f.getCalculation() != null) calculationOrder.add(list);
                        break;
                    }
                    default: { // text, multiline, date, number, email, phone
                        PDTextField tf = new PDTextField(acro);
                        setFieldName(tf, name);
                        acro.getFields().add(tf);
                        if ("multiline".equals(type)) tf.setMultiline(true);
                        if (Boolean.TRUE.equals(f.getPassword())) tf.setPassword(true);
                        if (Boolean.TRUE.equals(f.getDoNotSpellCheck())) tf.setDoNotSpellCheck(true);
                        if (Boolean.TRUE.equals(f.getDoNotScroll())) tf.setDoNotScroll(true);
                        applyVariableTextTraits(tf, f, fonts);
                        applyTextTraits(tf, f, "multiline".equals(type));
                        placeWidget(tf, page, rect, f);
                        applyCommonTraits(tf, f);
                        if (f.getValue() != null && !f.getValue().isBlank()) {
                            try {
                                tf.setValue(f.getValue());
                                // /DV as well as /V, so "Reset form" in a reader restores the
                                // default the author set instead of blanking the field.
                                tf.setDefaultValue(f.getValue());
                            } catch (Exception incompatible) {
                                rejectedValues.add(name);
                            }
                        }
                        applyFieldActions(doc, tf, f, showHide(childrenByParent.get(name), "event.value"));
                        if (f.getCalculation() != null) calculationOrder.add(tf);
                    }
                }
                drawFieldLabel(doc, f, page, rect);
            }

            // /CO. A reader evaluates calculations in this order, so a total that depends on a
            // subtotal has to come after it. The list was declared and never populated, so the
            // key was absent and the order was whatever the reader picked.
            if (!calculationOrder.isEmpty()) acro.setCalcOrder(dependencyOrder(calculationOrder, specs));

            recordConditions(acro, specs);
            writeInitialVisibilityScript(doc, acro);
            wireExistingParents(doc, acro, childrenByParent, existingNames);

            if (!rejectedValues.isEmpty()) {
                throw ApiException.badRequest("These fields would not accept the default value given: "
                        + String.join(", ", rejectedValues) + ".");
            }

            // Text and choice fields can be auto-generated; buttons we built above.
            try { acro.refreshAppearances(); } catch (Exception ignore) {}

            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    /**
     * Builds one radio group from its options, in the order given.
     *
     * <p>Field-level traits (required, read-only, tooltip, no-export, in-unison) describe the
     * question rather than one circle, so they are taken from every option: they used to come
     * from the first alone, and setting them on any other option did nothing.
     */
    private static void buildRadioGroup(PDDocument doc, PDAcroForm acro, String groupName,
                                        List<FormFieldSpec> options, List<FormFieldSpec> children,
                                        Set<String> takenNames) throws IOException {
        PDRadioButton radio = new PDRadioButton(acro);
        setFieldName(radio, claimName(groupName, takenNames));
        acro.getFields().add(radio);

        List<PDAnnotationWidget> widgets = new ArrayList<>();
        List<String> exports = new ArrayList<>();
        // On-states have to be distinct within the group: two kids sharing one means
        // selecting either selects both.
        Set<String> takenStates = new LinkedHashSet<>();
        String selected = "Off";
        String showHide = toggleShowHide(groupName, children);
        int idx = 0;
        for (FormFieldSpec f : options) {
            PDPage page = doc.getPage(clampPage(f.getPage(), doc));
            String onState = uniqueOnState(
                    safeName(f.getExportValue(), "opt" + idx), "opt" + idx, takenStates);
            // One value per group: only the first option marked as the default is selected,
            // where every marked option used to show a dot while the value named the last.
            boolean on = Boolean.TRUE.equals(f.getChecked()) && "Off".equals(selected);
            if (on) selected = onState;

            PDAnnotationWidget w = new PDAnnotationWidget();
            w.setRectangle(toRect(f, page));
            w.setPage(page);
            applyWidgetVisibility(w, f);
            w.getCOSObject().setItem(COSName.PARENT, radio.getCOSObject());
            page.getAnnotations().add(w);
            buildToggleAppearance(doc, w, onState, true, on, f);
            addMouseUpScript(doc, w, showHide);
            // Per option, not per group: "Savings" belongs beside its own circle.
            drawFieldLabel(doc, f, page, w.getRectangle());

            widgets.add(w);
            exports.add(onState);
            idx++;
        }
        // Reversed so the first option's tooltip wins; the flags only ever switch on.
        for (int i = options.size() - 1; i >= 0; i--) applyCommonTraits(radio, options.get(i));
        if (options.stream().anyMatch(o -> Boolean.TRUE.equals(o.getRadiosInUnison()))) {
            radio.setRadiosInUnison(true);
        }
        radio.setWidgets(widgets);
        radio.setExportValues(exports);
        radio.getCOSObject().setName(COSName.V, selected);
        // /DV too, so a reader's "Reset form" returns to the author's choice.
        radio.getCOSObject().setName(COSName.getPDFName("DV"), selected);
    }

    /**
     * Removes every form field and every widget, for a client sending the whole form back
     * edited. All widgets, not only the fields' own: older create-form output left widgets that
     * no field referenced, and they stayed on the page through every edit.
     */
    private static void removeFormFields(PDDocument doc) throws IOException {
        for (PDPage page : doc.getPages()) {
            List<PDAnnotation> annotations = page.getAnnotations();
            if (annotations.removeIf(a -> a instanceof PDAnnotationWidget)) page.setAnnotations(annotations);
        }
        PDAcroForm acro = doc.getDocumentCatalog().getAcroForm();
        if (acro == null) return;
        acro.setFields(new ArrayList<>());
        acro.getCOSObject().removeItem(COSName.CO);
    }

    /** Reserves [name] for a new root field, refusing one the document already uses. */
    private static String claimName(String name, Set<String> taken) {
        if (!taken.add(name)) {
            throw ApiException.badRequest("This PDF already has a field named '" + name
                    + "'. Rename the new field.");
        }
        return name;
    }

    /** Sets a field's name, reporting the one PDF naming rule as a client error. */
    private static void setFieldName(PDField field, String name) {
        try {
            field.setPartialName(name);
        } catch (IllegalArgumentException periodInName) {
            throw ApiException.badRequest("Field names cannot contain a period: '" + name + "'.");
        }
    }

    /**
     * Orders calculated fields so each comes after every calculated field it reads.
     *
     * <p>/CO used to follow placement order, so a total placed above its subtotal computed
     * from the subtotal's previous value. Cycles keep their placement order.
     */
    private static List<PDField> dependencyOrder(List<PDField> calculated, List<FormFieldSpec> specs) {
        Map<String, PDField> byName = new LinkedHashMap<>();
        for (PDField field : calculated) byName.put(field.getPartialName(), field);
        Map<String, List<String>> inputs = new HashMap<>();
        for (FormFieldSpec f : specs) {
            if (f.getCalculation() == null || f.getCalculation().getFields() == null) continue;
            inputs.put(safeName(f.getName(), ""), f.getCalculation().getFields());
        }
        List<PDField> ordered = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> inProgress = new HashSet<>();
        for (String name : byName.keySet()) {
            visitCalculation(name, byName, inputs, visited, inProgress, ordered);
        }
        return ordered;
    }

    private static void visitCalculation(String name, Map<String, PDField> byName,
                                         Map<String, List<String>> inputs, Set<String> visited,
                                         Set<String> inProgress, List<PDField> ordered) {
        if (visited.contains(name) || !inProgress.add(name)) return;
        for (String input : inputs.getOrDefault(name, List.of())) {
            if (byName.containsKey(input)) visitCalculation(input, byName, inputs, visited, inProgress, ordered);
        }
        inProgress.remove(name);
        visited.add(name);
        ordered.add(byName.get(name));
    }

    /** Runs [script] when the widget is clicked, for toggles, which have no validate event. */
    private static void addMouseUpScript(PDDocument doc, PDAnnotationWidget widget, String script) {
        if (script == null || script.isBlank()) return;
        PDAnnotationAdditionalActions actions = new PDAnnotationAdditionalActions();
        actions.setU(javascript(doc, script));
        widget.setActions(actions);
    }

    /** The show/hide script for a toggle named [name], read from the field's current value. */
    private static String toggleShowHide(String name, List<FormFieldSpec> children) {
        return showHide(children, "this.getField(\"" + jsString(name) + "\").value");
    }

    /**
     * A face for a push button: fill, border and centred caption.
     *
     * <p>Buttons had no appearance stream and relied on the reader synthesising one from /MK,
     * which many mobile readers do not do, so the button was simply invisible.
     */
    private static void buildButtonAppearance(PDDocument doc, PDAnnotationWidget widget, FormFieldSpec f)
            throws IOException {
        PDRectangle r = widget.getRectangle();
        float w = r.getWidth(), h = r.getHeight();
        float borderWidth = f.getBorderWidth() == null ? 1f : Math.max(0f, f.getBorderWidth());
        PDAppearanceStream ap = new PDAppearanceStream(doc);
        PDResources resources = new PDResources();
        ap.setResources(resources);
        ap.setBBox(new PDRectangle(w, h));
        String caption = f.getCaption() == null || f.getCaption().isBlank() ? f.getLabel() : f.getCaption();
        try (PDPageContentStream cs = new PDPageContentStream(doc, ap)) {
            if (!"none".equalsIgnoreCase(String.valueOf(f.getBackgroundColor()))) {
                cs.setNonStrokingColor(rgb(f.getBackgroundColor(), 0.88f));
                cs.addRect(0, 0, w, h);
                cs.fill();
            }
            if (borderWidth > 0) {
                cs.setStrokingColor(rgb(f.getBorderColor(), 0.45f));
                cs.setLineWidth(borderWidth);
                cs.addRect(borderWidth / 2, borderWidth / 2, w - borderWidth, h - borderWidth);
                cs.stroke();
            }
            if (caption != null && !caption.isBlank()) {
                PDFont font = FormFonts.isLatin1(caption)
                        ? new PDType1Font(Standard14Fonts.FontName.HELVETICA)
                        : FormFonts.loadForPageText(doc);
                String text = font instanceof PDType1Font ? toWinAnsi(caption) : caption.trim();
                float size = f.getFontSize() != null && f.getFontSize() > 0
                        ? f.getFontSize() : Math.min(12f, h * 0.6f);
                float textWidth = font.getStringWidth(text) / 1000f * size;
                while (textWidth > w - 4 && size > 4) {
                    size -= 0.5f;
                    textWidth = font.getStringWidth(text) / 1000f * size;
                }
                cs.beginText();
                cs.setFont(font, size);
                cs.setNonStrokingColor(rgb(f.getTextColor(), 0f));
                cs.newLineAtOffset((w - textWidth) / 2f, (h - size * 0.7f) / 2f);
                cs.showText(text);
                cs.endText();
            }
        }
        PDAppearanceDictionary dict = new PDAppearanceDictionary();
        dict.setNormalAppearance(ap);
        widget.setAppearance(dict);
    }

    /**
     * Traits any field can carry, whatever its type.
     *
     * <p>These were applied only inside the text-field branch, so a tooltip or a read-only flag
     * set on a checkbox, radio, dropdown, listbox or signature was accepted by the API, shown in
     * the editor as though it had taken effect, and then silently dropped. Required was the same
     * for radio and dropdown.
     */
    private static void applyCommonTraits(PDField field, FormFieldSpec f) {
        if (f.getTooltip() != null && !f.getTooltip().isBlank()) {
            field.getCOSObject().setString(COSName.TU, f.getTooltip());
        }
        if (Boolean.TRUE.equals(f.getReadOnly())) field.setReadOnly(true);
        if (Boolean.TRUE.equals(f.getRequired())) field.setRequired(true);
        if (Boolean.TRUE.equals(f.getNoExport())) field.setNoExport(true);
    }

    /**
     * Applies the presentation traits a text field can carry: tooltip, read-only, character
     * cap, comb cells and justification.
     *
     * <p>Comb is only set when the spec actually permits it — with a MaxLen and not on a
     * multiline field — because a comb flag without a length makes readers draw nothing.
     */
    private static void applyTextTraits(PDTextField tf, FormFieldSpec f, boolean multiline) {
        if (f.getMaxLength() != null && f.getMaxLength() > 0) {
            tf.setMaxLen(f.getMaxLength());
            if (Boolean.TRUE.equals(f.getComb()) && !multiline) tf.setComb(true);
        }
    }

    /**
     * Writes the field's format, validation and calculation rules into the document as
     * JavaScript additional-actions.
     *
     * <p>Best effort on purpose: desktop readers honour these, most mobile ones ignore script
     * entirely. The app evaluates the same rules itself, so the document is never the only
     * thing enforcing them — this simply means a form opened on a laptop behaves the way its
     * author designed it.
     */
    private static void applyFieldActions(PDDocument doc, PDTerminalField field, FormFieldSpec f,
                                          String showHideChildren) {
        String format = f.getFormat() == null ? "" : f.getFormat();
        String keystroke = null, formatScript = null;
        if ("date".equals(format) || (f.getDateFormat() != null && !f.getDateFormat().isBlank())) {
            // A date field was previously just a text box, so every filler typed a different
            // shape of date. AFDate_* gives the reader a picker and a consistent format.
            String mask = f.getDateFormat() == null || f.getDateFormat().isBlank()
                    ? "dd/mm/yyyy" : f.getDateFormat();
            keystroke = "AFDate_KeystrokeEx(\"" + mask + "\");";
            formatScript = "AFDate_FormatEx(\"" + mask + "\");";
        } else if ("email".equals(format)) {
            // The DTO carried format=email and only date and number were ever handled, so an
            // email field produced a plain text box while the inspector displayed a badge
            // saying it validated.
            keystroke = "AFSpecial_KeystrokeEx(\"\");";
            formatScript = null;
        } else if ("phone".equals(format)) {
            // Digits and the usual separators only. This was AFSpecial_Keystroke(0), which is the
            // US ZIP code mask, not a phone one, and even the phone mask (2) forces the US
            // "(555) 555-5555" shape that rejects Indian and international numbers.
            keystroke = PHONE_KEYSTROKE;
            formatScript = null;
        } else if ("number".equals(format)) {
            // nDec, sepStyle, negStyle, currStyle, strCurrency, bCurrencyPrepend.
            //
            // Defaults are 0 decimals and no separator. This used to be hardcoded to
            // AFNumber_Keystroke(2,0,...), so *every* number field rendered "123,456.00" —
            // correct for an amount and wrong for a PIN, a quantity or an account number, with
            // no control anywhere to change it. sepStyle 0 groups digits, 1 does not.
            int decimals = f.getDecimalPlaces() == null ? 0 : Math.max(0, Math.min(4, f.getDecimalPlaces()));
            int sepStyle = Boolean.TRUE.equals(f.getGroupDigits()) ? 0 : 1;
            keystroke = "AFNumber_Keystroke(" + decimals + "," + sepStyle + ",0,0,\"\",true);";
            formatScript = "AFNumber_Format(" + decimals + "," + sepStyle + ",0,0,\"\",true);";
        }

        // Validation: pattern and numeric range. The range half is new — `min`/`max` were
        // offered in the editor, stored in the draft and enforced by the in-app runtime, but
        // never reached the PDF, so a form filled in any other reader ignored them entirely.
        StringBuilder validateBuilder = new StringBuilder();
        if ("email".equals(format)) {
            validateBuilder.append("if (event.value && !/^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$/.test(event.value)) {")
                    .append(" app.alert(\"That is not a valid email address.\"); event.rc = false; }");
        }
        if (f.getMinLength() != null && f.getMinLength() > 0) {
            // Enforced by the in-app runtime all along, but never put on the wire, so a form
            // filled in any other reader ignored it.
            validateBuilder.append("if (event.value && event.value.length < ").append(f.getMinLength())
                    .append(") { app.alert(\"Enter at least ").append(f.getMinLength())
                    .append(" characters.\"); event.rc = false; }");
        }
        if (f.getValidationPattern() != null && !f.getValidationPattern().isBlank()) {
            String pattern = f.getValidationPattern().replace("\\", "\\\\").replace("\"", "\\\"");
            validateBuilder.append("if (event.value && !(new RegExp(\"").append(pattern)
                    .append("\").test(event.value))) {")
                    .append(" app.alert(\"That value is not in the expected format.\"); event.rc = false; }");
        }
        if (f.getMin() != null || f.getMax() != null) {
            validateBuilder.append("if (event.value !== \"\") { var v = parseFloat(event.value);");
            if (f.getMin() != null) {
                validateBuilder.append(" if (v < ").append(f.getMin())
                        .append(") { app.alert(\"Minimum is ").append(f.getMin())
                        .append(".\"); event.rc = false; }");
            }
            if (f.getMax() != null) {
                validateBuilder.append(" if (v > ").append(f.getMax())
                        .append(") { app.alert(\"Maximum is ").append(f.getMax())
                        .append(".\"); event.rc = false; }");
            }
            validateBuilder.append(" }");
        }
        // Children that appear or disappear with this field's value. One action slot, so it
        // shares the validate script rather than needing one of its own.
        if (showHideChildren != null && !showHideChildren.isBlank()) {
            validateBuilder.append(showHideChildren);
        }
        String validate = validateBuilder.length() == 0 ? null : validateBuilder.toString();

        String calculate = null;
        FormFieldSpec.CalculationSpec calc = f.getCalculation();
        if (calc != null && calc.getFields() != null && !calc.getFields().isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (String n : calc.getFields()) {
                if (names.length() > 0) names.append(", ");
                names.append('"').append(n.replace("\"", "")).append('"');
            }
            String fn = calc.getFunction() == null ? "SUM" : calc.getFunction();
            calculate = "AFSimple_Calculate(\"" + fn + "\", new Array(" + names + "));";
        }

        if (keystroke == null && formatScript == null && validate == null && calculate == null) return;

        PDFormFieldAdditionalActions actions = new PDFormFieldAdditionalActions();
        if (keystroke != null) actions.setK(javascript(doc, keystroke));
        if (formatScript != null) actions.setF(javascript(doc, formatScript));
        if (validate != null) actions.setV(javascript(doc, validate));
        if (calculate != null) actions.setC(javascript(doc, calculate));
        field.setActions(actions);
    }

    /**
     * Font size and justification, which live in /DA and /Q on any variable-text field.
     *
     * <p>Both were applied only in the text branch. A dropdown or list box is a
     * {@link PDVariableText} too, so the API accepted a font size and an alignment for one and
     * dropped them — six controls the editor hid for choice fields purely because of that.
     */
    private static void applyVariableTextTraits(PDVariableText field, FormFieldSpec f, FormFonts fonts) {
        float size = f.getFontSize() == null ? 0f : f.getFontSize();
        String resource = fonts.resourceFor(fieldText(f));
        field.setDefaultAppearance("/" + resource + " " + size + " Tf " + textColourOperator(f));
        if (f.getAlignment() != null && f.getAlignment() >= 0 && f.getAlignment() <= 2) {
            field.setQ(f.getAlignment());
        }
    }

    /**
     * Options for a choice field, with their export values when the client sent them.
     *
     * <p>Only the display list was ever set, so the exported value was forced to be the text
     * shown — "United Kingdom" rather than "GB".
     */
    private static void setChoiceOptions(PDChoice field, FormFieldSpec f) {
        List<String> display = f.getOptions();
        if (display == null || display.isEmpty()) return;
        List<String> exports = f.getOptionValues();
        if (exports != null && exports.size() == display.size()) {
            field.setOptions(exports, display);
        } else {
            field.setOptions(display);
        }
    }

    /**
     * The default selection for a choice field, written to /V and /DV.
     *
     * <p>A value outside the options used to disappear inside {@code catch (Exception ignore)},
     * so the form opened with nothing selected and a 200 said everything was fine.
     */
    private static void setChoiceValue(PDChoice field, FormFieldSpec f, String name, List<String> rejected) {
        if (f.getValue() == null || f.getValue().isBlank()) return;
        try {
            field.setValue(f.getValue());
            field.setDefaultValue(f.getValue());
        } catch (Exception incompatible) {
            rejected.add(name);
        }
    }

    /**
     * A COSName-safe on-state that no sibling in the group already holds.
     *
     * <p>The sanitiser maps everything outside [A-Za-z0-9_] to '_', so "A/B" and "A-B" both
     * became "A_B" — and a Hindi group's localized export values all collapsed to "___", which
     * made selecting one option select the whole group.
     */
    private static String uniqueOnState(String requested, String fallback, Set<String> taken) {
        String base = requested.replaceAll("[^A-Za-z0-9_]", "_");
        if (base.isBlank() || base.chars().allMatch(c -> c == '_')) base = fallback;
        String candidate = base;
        int n = 2;
        while (!taken.add(candidate)) {
            candidate = base + "_" + (n++);
        }
        return candidate;
    }

    private static PDActionJavaScript javascript(PDDocument doc, String source) {
        return new PDActionJavaScript(source);
    }

    /**
     * Show/hide scripts for conditional fields, grouped by the parent that drives them.
     *
     * <p>{@code FormFieldSpec.condition} was sent by the editor and read nowhere: conditional
     * visibility worked inside the app and was simply absent from the produced PDF, so a form
     * opened in any reader showed every field at once.
     */
    private static Map<String, List<FormFieldSpec>> conditionalChildren(List<FormFieldSpec> specs) {
        Map<String, List<FormFieldSpec>> byParent = new LinkedHashMap<>();
        for (FormFieldSpec child : specs) {
            FormFieldSpec.Condition c = child.getCondition();
            if (c == null || c.getParentField() == null || c.getParentField().isBlank()) continue;
            if (child.getName() == null || child.getName().isBlank()) continue;
            byParent.computeIfAbsent(c.getParentField().trim(), k -> new ArrayList<>()).add(child);
        }
        return byParent;
    }

    /** Shows or hides each of [children] by testing [valueExpression], the parent's value. */
    private static String showHide(List<FormFieldSpec> children, String valueExpression) {
        if (children == null || children.isEmpty()) return null;
        StringBuilder script = new StringBuilder();
        for (FormFieldSpec child : children) {
            script.append(" try { var t = this.getField(\"")
                    .append(jsString(child.getName().trim()))
                    .append("\"); if (t) t.display = (")
                    .append(conditionPredicate(valueExpression, child.getCondition()))
                    .append(") ? display.visible : display.hidden; } catch (e) {}");
        }
        return script.toString();
    }

    /** Name-tree key of the document-open script that applies every recorded condition. */
    private static final String VISIBILITY_SCRIPT_NAME = "pdfStudioFormVisibility";

    /**
     * A document-level script that applies every condition once when the file is opened.
     *
     * <p>Without it a conditional field would stay visible until its parent was touched, which
     * is the opposite of what the author asked for. Built from the conditions recorded on the
     * finished form rather than from one request, so fields added earlier keep theirs and a
     * replaced form does not keep the old one's.
     */
    private static void writeInitialVisibilityScript(PDDocument doc, PDAcroForm acro) {
        StringBuilder script = new StringBuilder();
        for (PDField field : acro.getFieldTree()) {
            FormFieldSpec.Condition c = recordedCondition(field);
            if (c == null) continue;
            script.append("try { var p = this.getField(\"").append(jsString(c.getParentField()))
                    .append("\"); var t = this.getField(\"").append(jsString(field.getFullyQualifiedName()))
                    .append("\"); if (p && t) { var v = p.value; t.display = (")
                    .append(conditionPredicate("v", c))
                    .append(") ? display.visible : display.hidden; } } catch (e) {}\n");
        }
        PDDocumentNameDictionary names = doc.getDocumentCatalog().getNames();
        if (names == null && script.length() == 0) return;
        if (names == null) names = new PDDocumentNameDictionary(doc.getDocumentCatalog());
        PDJavascriptNameTreeNode tree = names.getJavaScript();
        if (tree == null) tree = new PDJavascriptNameTreeNode();
        Map<String, PDActionJavaScript> entries = new LinkedHashMap<>();
        try {
            Map<String, PDActionJavaScript> existing = tree.getNames();
            if (existing != null) entries.putAll(existing);
        } catch (IOException ignore) {
            // No existing tree to merge; ours becomes the only entry.
        }
        if (script.length() == 0) {
            if (entries.remove(VISIBILITY_SCRIPT_NAME) == null) return;
        } else {
            entries.put(VISIBILITY_SCRIPT_NAME, new PDActionJavaScript(script.toString()));
        }
        if (entries.isEmpty()) {
            names.setJavascript(null);
        } else {
            tree.setNames(entries);
            names.setJavascript(tree);
        }
        doc.getDocumentCatalog().setNames(names);
    }

    /** The condition this API recorded on [field], or null when it has none or it is unreadable. */
    private static FormFieldSpec.Condition recordedCondition(PDField field) {
        String json = field.getCOSObject().getString(CONDITION_KEY);
        if (json == null) return null;
        try {
            Map<?, ?> rule = new ObjectMapper().readValue(json, Map.class);
            Object parent = rule.get("parent");
            if (!(parent instanceof String p) || p.isBlank()) return null;
            FormFieldSpec.Condition c = new FormFieldSpec.Condition();
            c.setParentField(p);
            c.setOperator(rule.get("operator") instanceof String op ? op : null);
            c.setValue(rule.get("value") instanceof String v ? v : null);
            return c;
        } catch (IOException malformed) {
            return null;
        }
    }

    /**
     * Wires show/hide for children whose parent was already in the document. The parent was not
     * built by this request, so nothing else would attach the script that reacts to it.
     * Appended after any action the field already runs, so its own behaviour is kept.
     */
    private static void wireExistingParents(PDDocument doc, PDAcroForm acro,
                                            Map<String, List<FormFieldSpec>> childrenByParent,
                                            Set<String> existingNames) {
        for (Map.Entry<String, List<FormFieldSpec>> entry : childrenByParent.entrySet()) {
            if (!existingNames.contains(entry.getKey())) continue;
            PDField parent = acro.getField(entry.getKey());
            if (parent instanceof PDCheckBox || parent instanceof PDRadioButton) {
                String script = toggleShowHide(parent.getFullyQualifiedName(), entry.getValue());
                for (PDAnnotationWidget w : ((PDTerminalField) parent).getWidgets()) {
                    PDAnnotationAdditionalActions actions = w.getActions() == null
                            ? new PDAnnotationAdditionalActions() : w.getActions();
                    actions.setU(chained(actions.getU(), javascript(doc, script)));
                    w.setActions(actions);
                }
            } else if (parent instanceof PDVariableText field) {
                PDFormFieldAdditionalActions actions = field.getActions() == null
                        ? new PDFormFieldAdditionalActions() : field.getActions();
                actions.setV(chained(actions.getV(), javascript(doc, showHide(entry.getValue(), "event.value"))));
                field.setActions(actions);
            }
        }
    }

    /** [added] run after [existing] through its /Next chain, or alone when there is none. */
    private static PDAction chained(PDAction existing, PDAction added) {
        if (existing == null) return added;
        List<PDAction> next = existing.getNext() == null ? new ArrayList<>() : new ArrayList<>(existing.getNext());
        next.add(added);
        existing.setNext(next);
        return existing;
    }

    /** Field-dictionary key holding a field's visibility condition as JSON. */
    private static final COSName CONDITION_KEY = COSName.getPDFName("PDFCraftCondition");

    /**
     * Stores each condition on its field in a form readers ignore but get-form-fields returns,
     * so a filling app can show and hide fields itself. Mobile readers do not run the scripts.
     */
    private static void recordConditions(PDAcroForm acro, List<FormFieldSpec> specs) throws IOException {
        ObjectMapper json = new ObjectMapper();
        for (FormFieldSpec child : specs) {
            FormFieldSpec.Condition c = child.getCondition();
            if (c == null || c.getParentField() == null || c.getParentField().isBlank()) continue;
            PDField field = acro.getField(safeName(child.getName(), ""));
            if (field == null) continue;
            Map<String, String> rule = new LinkedHashMap<>();
            rule.put("parent", c.getParentField().trim());
            rule.put("operator", c.getOperator() == null ? "equals" : c.getOperator());
            rule.put("value", c.getValue() == null ? "" : c.getValue());
            field.getCOSObject().setString(CONDITION_KEY, json.writeValueAsString(rule));
        }
    }

    /** A JavaScript boolean testing [valueExpression] against the condition. */
    private static String conditionPredicate(String valueExpression, FormFieldSpec.Condition c) {
        String operator = c.getOperator() == null ? "equals" : c.getOperator();
        String literal = '"' + jsString(c.getValue() == null ? "" : c.getValue()) + '"';
        return switch (operator) {
            case "notEquals" -> "String(" + valueExpression + ") != " + literal;
            case "contains" -> "String(" + valueExpression + ").indexOf(" + literal + ") >= 0";
            case "isEmpty" -> "String(" + valueExpression + ") == \"\"";
            case "isNotEmpty" -> "String(" + valueExpression + ") != \"\"";
            case "greaterThan" -> "parseFloat(" + valueExpression + ") > parseFloat(" + literal + ")";
            case "lessThan" -> "parseFloat(" + valueExpression + ") < parseFloat(" + literal + ")";
            default -> "String(" + valueExpression + ") == " + literal;
        };
    }

    /** Escapes a value for embedding in a double-quoted JavaScript string. */
    private static String jsString(String raw) {
        return raw.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
    }

    /**
     * What a push button does when clicked, and what it says on its face.
     *
     * <p>{@link PDAnnotationWidget#setAction} was called nowhere in this file, so submit, reset,
     * print and open-a-link buttons could not be produced at all.
     */
    private static void applyButtonAction(PDDocument doc, PDPushButton button, FormFieldSpec f)
            throws IOException {
        PDAnnotationWidget w = button.getWidgets().get(0);
        String caption = f.getCaption() == null || f.getCaption().isBlank()
                ? f.getLabel() : f.getCaption();
        if (caption != null && !caption.isBlank()) {
            PDAppearanceCharacteristicsDictionary mk = w.getAppearanceCharacteristics();
            if (mk == null) {
                mk = new PDAppearanceCharacteristicsDictionary(new COSDictionary());
                w.setAppearanceCharacteristics(mk);
            }
            mk.setNormalCaption(toWinAnsi(caption));
        }
        String action = f.getAction() == null ? "" : f.getAction().toLowerCase();
        String target = f.getActionTarget();
        switch (action) {
            case "submit" -> {
                if (target == null || target.isBlank()) {
                    throw ApiException.badRequest(
                            "A submit button needs an action_target (the URL to submit to).");
                }
                PDActionSubmitForm submit = new PDActionSubmitForm();
                PDFileSpecification spec = PDFileSpecification.createFS(new COSString(target));
                submit.setFile(spec);
                w.setAction(submit);
            }
            case "reset" -> w.setAction(new PDActionResetForm());
            case "print" -> w.setAction(javascript(doc, "this.print();"));
            case "uri" -> {
                if (target == null || target.isBlank()) {
                    throw ApiException.badRequest(
                            "A link button needs an action_target (the URL to open).");
                }
                PDActionURI uri = new PDActionURI();
                uri.setURI(target);
                w.setAction(uri);
            }
            default -> throw ApiException.badRequest("Unknown button action '" + f.getAction()
                    + "'. Accepted actions: print, reset, submit, uri.");
        }
    }

    /**
     * Builds On + Off normal appearance streams for a checkbox/radio widget so it
     * renders and toggles in any viewer (not just ones that honour NeedAppearances).
     *
     * <p>The tick and the dot are drawn as paths rather than set as ZapfDingbats text. The
     * conventional trick — showing "4" or "l" in ZapfDingbats — asks PDFBox to map the
     * *Unicode* characters '4' and 'l' through ZapfDingbatsEncoding, where they have no glyph,
     * so every checkbox threw "U+0034 ('.notdef') is not available in the font ZapfDingbats"
     * and took the whole create-form request down with it. Paths also render identically in
     * viewers that substitute fonts.
     */
    private static void buildToggleAppearance(PDDocument doc, PDAnnotationWidget widget, String onState,
                                              boolean radio, boolean on, FormFieldSpec f) throws IOException {
        PDRectangle r = widget.getRectangle();
        float w = r.getWidth(), h = r.getHeight();
        ToggleStyle style = ToggleStyle.of(f);

        // Visible border/box.
        PDBorderStyleDictionary bs = new PDBorderStyleDictionary();
        bs.setWidth(style.borderWidth());
        bs.setStyle(PDBorderStyleDictionary.STYLE_SOLID);
        widget.setBorderStyle(bs);
        PDAppearanceCharacteristicsDictionary mk = new PDAppearanceCharacteristicsDictionary(new COSDictionary());
        widget.getCOSObject().setItem(COSName.MK, mk.getCOSObject());

        PDAppearanceStream onAp = buildToggleStream(doc, w, h, radio, true, style);
        PDAppearanceStream offAp = buildToggleStream(doc, w, h, radio, false, style);

        PDAppearanceDictionary ap = new PDAppearanceDictionary();
        COSDictionary normal = new COSDictionary();
        normal.setItem(COSName.getPDFName(onState), onAp.getCOSObject());
        normal.setItem(COSName.Off, offAp.getCOSObject());
        ap.getCOSObject().setItem(COSName.N, normal);
        widget.setAppearance(ap);
        widget.getCOSObject().setName(COSName.AS, on ? onState : "Off");
    }

    /**
     * Border and fill of a checkbox or radio. They were hardcoded 1pt black with no fill, while
     * the editor offered colours for every field.
     */
    private record ToggleStyle(float borderWidth, PDColor border, PDColor fill, PDColor glyph) {
        static ToggleStyle of(FormFieldSpec f) {
            float width = f == null || f.getBorderWidth() == null ? 1f : Math.max(0f, f.getBorderWidth());
            String bg = f == null ? null : f.getBackgroundColor();
            PDColor fill = bg == null || "none".equalsIgnoreCase(bg) ? null : rgb(bg, 1f);
            return new ToggleStyle(width, rgb(f == null ? null : f.getBorderColor(), 0f), fill,
                    rgb(f == null ? null : f.getTextColor(), 0f));
        }
    }

    private static PDAppearanceStream buildToggleStream(PDDocument doc, float w, float h, boolean radio,
                                                        boolean drawGlyph, ToggleStyle style) throws IOException {
        PDAppearanceStream ap = new PDAppearanceStream(doc);
        ap.setResources(new PDResources());
        ap.setBBox(new PDRectangle(w, h));
        try (PDPageContentStream cs = new PDPageContentStream(doc, ap)) {
            if (style.fill() != null) {
                cs.setNonStrokingColor(style.fill());
                if (radio) addCircle(cs, w / 2f, h / 2f, Math.min(w, h) / 2f - 0.75f);
                else cs.addRect(0.75f, 0.75f, w - 1.5f, h - 1.5f);
                cs.fill();
            }
            if (style.borderWidth() > 0) {
                cs.setStrokingColor(style.border());
                cs.setLineWidth(style.borderWidth());
                if (radio) addCircle(cs, w / 2f, h / 2f, Math.min(w, h) / 2f - 0.75f);
                else cs.addRect(0.75f, 0.75f, w - 1.5f, h - 1.5f);
                cs.stroke();
            }
            cs.setStrokingColor(style.glyph());
            cs.setNonStrokingColor(style.glyph());
            if (drawGlyph) {
                final float cx = w / 2f, cy = h / 2f, side = Math.min(w, h);
                if (radio) {
                    // Filled dot, sized so it never touches the ring around it.
                    addCircle(cs, cx, cy, side * 0.22f);
                    cs.fill();
                } else {
                    // Tick: a short down-stroke into a longer up-stroke, inset from the border.
                    cs.setLineWidth(Math.max(0.8f, side * 0.12f));
                    cs.setLineCapStyle(1);   // round, so the corner reads as a tick not a wedge
                    cs.setLineJoinStyle(1);
                    cs.moveTo(cx - side * 0.24f, cy + side * 0.02f);
                    cs.lineTo(cx - side * 0.06f, cy - side * 0.17f);
                    cs.lineTo(cx + side * 0.26f, cy + side * 0.21f);
                    cs.stroke();
                }
            }
        }
        return ap;
    }

    // Approximates a circle with four bezier curves.
    private static void addCircle(PDPageContentStream cs, float cx, float cy, float rad) throws IOException {
        float k = 0.5523f * rad;
        cs.moveTo(cx - rad, cy);
        cs.curveTo(cx - rad, cy + k, cx - k, cy + rad, cx, cy + rad);
        cs.curveTo(cx + k, cy + rad, cx + rad, cy + k, cx + rad, cy);
        cs.curveTo(cx + rad, cy - k, cx + k, cy - rad, cx, cy - rad);
        cs.curveTo(cx - k, cy - rad, cx - rad, cy - k, cx - rad, cy);
        cs.closePath();
    }

    /**
     * Lists a PDF's existing (terminal) AcroForm fields as JSON-friendly maps.
     *
     * <p>Carries what a filling screen needs to present each field properly: its real type
     * (including the format a text field was given), display and exported options, flags,
     * tooltip, and where it sits, as fractions of the visible page with a top-left origin.
     */
    public static List<Map<String, Object>> getFormFields(PDDocument doc) {
        List<Map<String, Object>> result = new ArrayList<>();
        PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
        if (form == null) return result;
        for (PDField field : form.getFieldTree()) {
            if (!(field instanceof PDTerminalField terminal)) continue;
            // One malformed third-party field used to fail the whole listing.
            try {
                result.add(describeField(doc, terminal));
            } catch (RuntimeException malformed) {
                log.warn("get-form-fields: skipped unreadable field '{}' ({})",
                        field.getFullyQualifiedName(), malformed.toString());
            }
        }
        return result;
    }

    private static Map<String, Object> describeField(PDDocument doc, PDTerminalField field) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", field.getFullyQualifiedName());
        String type;
        if (field instanceof PDCheckBox cb) {
            type = "checkbox";
            m.put("on_value", onValueOf(cb));
        } else if (field instanceof PDRadioButton rb) {
            type = "radio";
            m.put("options", new ArrayList<>(rb.getExportValues().isEmpty()
                    ? rb.getOnValues() : rb.getExportValues()));
            m.put("widgets", describeRadioWidgets(doc, rb));
        } else if (field instanceof PDChoice choice) {
            type = choice instanceof PDListBox ? "listbox" : "dropdown";
            m.put("options", choice.getOptionsDisplayValues());
            m.put("option_values", choice.getOptionsExportValues());
            if (choice.isMultiSelect()) m.put("multi_select", true);
            if (choice instanceof PDComboBox combo && combo.isEdit()) m.put("editable", true);
        } else if (field instanceof PDSignatureField) {
            type = "signature";
        } else if (field instanceof PDPushButton) {
            type = "pushbutton";
        } else if (field instanceof PDTextField tf) {
            type = tf.isMultiline() ? "multiline" : "text";
            if (tf.getMaxLen() > 0) m.put("max_length", tf.getMaxLen());
            if (tf.isComb()) m.put("comb", true);
            if (tf.isPassword()) m.put("password", true);
            type = describeTextFormat(tf, type, m);
        } else {
            type = "text";
        }
        m.put("type", type);
        String tooltip = field.getAlternateFieldName();
        if (tooltip != null && !tooltip.isBlank()) m.put("tooltip", tooltip);
        if (field.isRequired()) m.put("required", true);
        if (field.isReadOnly()) m.put("read_only", true);
        m.put("value", valueOf(field));
        describePlacement(doc, field, m);
        describeRules(field, m);
        return m;
    }

    /**
     * A checkbox's on-state, read defensively: PDFBox's {@code getOnValue} assumes a first
     * widget whose normal appearance is a state dictionary, and throws on anything else.
     */
    private static String onValueOf(PDCheckBox checkbox) {
        for (PDAnnotationWidget w : checkbox.getWidgets()) {
            PDAppearanceDictionary ap = w.getAppearance();
            if (ap == null || ap.getNormalAppearance() == null || !ap.getNormalAppearance().isSubDictionary()) continue;
            for (COSName state : ap.getNormalAppearance().getSubDictionary().keySet()) {
                if (!COSName.Off.equals(state)) return state.getName();
            }
        }
        return "";
    }

    /**
     * The field's value as a client sends it back. For a choice field PDFBox's string form is a
     * bracketed list ("[A]", "[]"), which filled straight back in as literal text.
     */
    private static String valueOf(PDField field) {
        try {
            if (field instanceof PDChoice choice) return String.join("\n", choice.getValue());
            return field.getValueAsString();
        } catch (Exception unreadable) {
            return "";
        }
    }

    /**
     * Reads a text field's keystroke script to tell number, date, email and phone fields from
     * plain text, so a filling screen can offer the right keyboard or a date picker.
     */
    private static String describeTextFormat(PDTextField tf, String fallback, Map<String, Object> m) {
        PDFormFieldAdditionalActions aa = tf.getActions();
        if (aa == null) return fallback;
        String keystroke = scriptOf(aa.getK());
        String validate = scriptOf(aa.getV());
        java.util.regex.Matcher date = java.util.regex.Pattern
                .compile("AFDate_(?:Keystroke|Format)Ex\\(\"([^\"]*)\"").matcher(keystroke);
        if (date.find()) {
            m.put("date_format", date.group(1));
            return "date";
        }
        java.util.regex.Matcher number = java.util.regex.Pattern
                .compile("AFNumber_Keystroke\\(\\s*(\\d{1,2})\\b").matcher(keystroke);
        if (number.find()) {
            m.put("decimals", Integer.parseInt(number.group(1)));
            return "number";
        }
        if (keystroke.contains(PHONE_KEYSTROKE_MARK) || keystroke.contains("AFSpecial_Keystroke(2)")) return "phone";
        if (validate.contains("valid email address")) return "email";
        return fallback;
    }

    private static final java.util.regex.Pattern SIMPLE_CALCULATE = java.util.regex.Pattern
            .compile("AFSimple_Calculate\\(\\s*\"(\\w+)\"\\s*,\\s*new Array\\(([^)]*)\\)");

    /** The field's AFSimple_Calculate rule and recorded visibility condition, if any. */
    @SuppressWarnings("unchecked")
    private static void describeRules(PDField field, Map<String, Object> m) {
        if (field instanceof PDTerminalField terminal && terminal.getActions() != null) {
            java.util.regex.Matcher calc = SIMPLE_CALCULATE.matcher(scriptOf(terminal.getActions().getC()));
            if (calc.find()) {
                List<String> inputs = new ArrayList<>();
                java.util.regex.Matcher name = java.util.regex.Pattern.compile("\"([^\"]*)\"").matcher(calc.group(2));
                while (name.find()) inputs.add(name.group(1));
                m.put("calculation", Map.of("function", calc.group(1), "fields", inputs));
            }
        }
        String condition = field.getCOSObject().getString(CONDITION_KEY);
        if (condition != null) {
            try {
                m.put("condition", new ObjectMapper().readValue(condition, Map.class));
            } catch (IOException malformed) {
                // Written by this API; anything unreadable is simply not reported.
            }
        }
    }

    private static String scriptOf(org.apache.pdfbox.pdmodel.interactive.action.PDAction action) {
        return action instanceof PDActionJavaScript js && js.getAction() != null ? js.getAction() : "";
    }

    /** Each radio option's on-state, page and rectangle, so an editor can rebuild the group. */
    private static List<Map<String, Object>> describeRadioWidgets(PDDocument doc, PDRadioButton radio) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (PDAnnotationWidget w : radio.getWidgets()) {
            Map<String, Object> m = new LinkedHashMap<>();
            String onState = null;
            PDAppearanceDictionary ap = w.getAppearance();
            if (ap != null && ap.getNormalAppearance() != null && ap.getNormalAppearance().isSubDictionary()) {
                for (COSName state : ap.getNormalAppearance().getSubDictionary().keySet()) {
                    if (!COSName.Off.equals(state)) onState = state.getName();
                }
            }
            m.put("on_value", onState);
            placementOf(doc, w, m);
            out.add(m);
        }
        return out;
    }

    /** The first widget's page index and rectangle, as fractions of the page's visible area. */
    private static void describePlacement(PDDocument doc, PDTerminalField field, Map<String, Object> m) {
        if (field.getWidgets().isEmpty()) return;
        placementOf(doc, field.getWidgets().get(0), m);
    }

    private static void placementOf(PDDocument doc, PDAnnotationWidget w, Map<String, Object> m) {
        int index = pageIndexOf(doc, w);
        if (index < 0) return;
        PDPage page = doc.getPage(index);
        PDRectangle box = page.getCropBox();
        PDRectangle r = w.getRectangle();
        if (r == null || box.getWidth() <= 0 || box.getHeight() <= 0) return;
        m.put("page", index);
        m.put("rect", Map.of(
                "left", (r.getLowerLeftX() - box.getLowerLeftX()) / box.getWidth(),
                "top", (box.getUpperRightY() - r.getUpperRightY()) / box.getHeight(),
                "width", r.getWidth() / box.getWidth(),
                "height", r.getHeight() / box.getHeight()));
    }

    /** The index of the page [w] sits on, from /P or else by search; -1 when it is on none. */
    private static int pageIndexOf(PDDocument doc, PDAnnotationWidget w) {
        PDPage page = w.getPage();
        int index = page == null ? -1 : doc.getPages().indexOf(page);
        for (int i = 0; i < doc.getNumberOfPages() && index < 0; i++) {
            try {
                for (PDAnnotation a : doc.getPage(i).getAnnotations()) {
                    if (a.getCOSObject() == w.getCOSObject()) {
                        index = i;
                        break;
                    }
                }
            } catch (IOException ignore) {
                // An unreadable annotation list cannot contain the widget we are looking for.
            }
        }
        return index;
    }

    /** The /Rotate of [w]'s page as 0, 90, 180 or 270. */
    private static int pageRotation(PDDocument doc, PDAnnotationWidget w) {
        int index = pageIndexOf(doc, w);
        if (index < 0) return 0;
        int rotation = ((doc.getPage(index).getRotation() % 360) + 360) % 360;
        return rotation % 90 == 0 ? rotation : 0;
    }

    /**
     * Maps an upright [width] x [height] box onto a widget rectangle on a page turned by
     * [rotation], the way readers place a rotated widget's appearance.
     */
    private static Matrix uprightMatrix(int rotation, float width, float height) {
        float tx = switch (rotation) {
            case 90 -> height;
            case 180 -> width;
            default -> 0f;
        };
        float ty = switch (rotation) {
            case 180 -> height;
            case 270 -> width;
            default -> 0f;
        };
        return Matrix.getRotateInstance(Math.toRadians(rotation), tx, ty);
    }

    /** Fills the given field values (by fully-qualified name), flattening the form if asked. */
    public static byte[] fillFlatten(Path pdfPath, Map<String, String> values) throws IOException {
        return fillFlatten(pdfPath, values, null, true);
    }

    public static byte[] fillFlatten(Path pdfPath, Map<String, String> values, boolean flatten)
            throws IOException {
        return fillFlatten(pdfPath, values, null, flatten);
    }

    public static byte[] fillFlatten(Path pdfPath, Map<String, String> values,
                                     Map<String, String> signatures, boolean flatten)
            throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            // A drawn signature with nowhere to go was silently dropped.
            List<String> rejected = new ArrayList<>(unusableSignatureFields(form, signatures));
            if (form == null) rejectIfAny(rejected);
            if (form != null) {
                form.setNeedAppearances(false);
                List<PDField> filled = new ArrayList<>();
                if (values != null) {
                    // A field whose value will not set is reported, not swallowed: flattening
                    // is irreversible, so baking in an empty field is worse than failing.
                    //
                    // Signatures and push buttons hold no text value — PDFBox refuses one for
                    // either — and get-form-fields lists them, so clients send them. Skipped.
                    for (Map.Entry<String, String> e : values.entrySet()) {
                        PDField field = form.getField(e.getKey());
                        if (field == null || e.getValue() == null) continue;
                        if (field instanceof PDSignatureField || field instanceof PDPushButton) continue;
                        try {
                            if (field instanceof PDChoice choice && choice.isMultiSelect()) {
                                choice.setValue(e.getValue().isEmpty() ? List.of()
                                        : List.of(e.getValue().split("\n")));
                            } else {
                                field.setValue(e.getValue());
                            }
                            filled.add(field);
                        } catch (Exception incompatible) {
                            rejected.add(e.getKey());
                        }
                    }
                }
                rejectIfAny(rejected);
                regenerateOrFail(form, filled);
                // Plus any field the producer left for the reader to draw (NeedAppearances):
                // turning that flag off would otherwise leave them with nothing to show. The
                // user did not fill these, so one PDFBox cannot draw does not fail the request.
                for (PDField field : form.getFieldTree()) {
                    if (!(field instanceof PDTerminalField) || filled.contains(field)) continue;
                    if (field instanceof PDSignatureField || field instanceof PDPushButton) continue;
                    if (field.getWidgets().stream().anyMatch(w -> w.getAppearance() == null)) {
                        regenerateBestEffort(form, field);
                    }
                }
                drawSignatures(doc, form, signatures);
                if (flatten) {
                    stripDataEntryStyling(form);
                    form.flatten();
                }
            }
            doc.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    private static void rejectIfAny(List<String> rejected) {
        if (rejected.isEmpty()) return;
        throw ApiException.badRequest("These fields would not accept the value given: "
                + String.join(", ", rejected) + ".");
    }

    /** Names of drawn signatures whose field is missing or is not a signature field. */
    private static List<String> unusableSignatureFields(PDAcroForm form, Map<String, String> signatures) {
        if (signatures == null) return List.of();
        List<String> unusable = new ArrayList<>();
        for (Map.Entry<String, String> e : signatures.entrySet()) {
            if (e.getValue() == null || e.getValue().isBlank()) continue;
            if (form == null || !(form.getField(e.getKey()) instanceof PDSignatureField)) unusable.add(e.getKey());
        }
        return unusable;
    }

    /** Signature images are small drawings; anything far larger is not one. */
    private static final int MAX_SIGNATURE_BYTES = 512 * 1024;
    private static final int MAX_SIGNATURES = 20;

    /**
     * Draws each supplied PNG into its signature field's widget, scaled to fit and centred.
     *
     * <p>This is a visible signature, not a cryptographic one: it becomes the widget's
     * appearance, so it shows while the form stays fillable and is baked in when flattened.
     */
    private static void drawSignatures(PDDocument doc, PDAcroForm form, Map<String, String> signatures)
            throws IOException {
        if (signatures == null) return;
        if (signatures.size() > MAX_SIGNATURES) {
            throw ApiException.badRequest("At most " + MAX_SIGNATURES + " signatures can be placed at once.");
        }
        for (Map.Entry<String, String> e : signatures.entrySet()) {
            PDField field = form.getField(e.getKey());
            if (!(field instanceof PDSignatureField) || e.getValue() == null || e.getValue().isBlank()) continue;
            byte[] png;
            try {
                png = java.util.Base64.getDecoder().decode(e.getValue());
            } catch (IllegalArgumentException notBase64) {
                throw ApiException.badRequest("The signature for '" + e.getKey() + "' is not a valid image.");
            }
            if (png.length > MAX_SIGNATURE_BYTES) {
                throw ApiException.badRequest("The signature for '" + e.getKey() + "' is too large.");
            }
            ImageBounds.requireWithinLimit(png, "The signature for '" + e.getKey() + "'");
            PDImageXObject image;
            try {
                image = PDImageXObject.createFromByteArray(doc, png, e.getKey());
            } catch (IOException | IllegalArgumentException unreadable) {
                throw ApiException.badRequest("The signature for '" + e.getKey() + "' is not a valid image.");
            }
            for (PDAnnotationWidget w : field.getWidgets()) {
                PDRectangle r = w.getRectangle();
                if (r == null) continue;
                // On a rotated page the box is laid out upright, as the reader sees it, and the
                // matrix turns it back onto the widget's rectangle.
                int rotation = pageRotation(doc, w);
                boolean quarterTurn = rotation == 90 || rotation == 270;
                float boxW = quarterTurn ? r.getHeight() : r.getWidth();
                float boxH = quarterTurn ? r.getWidth() : r.getHeight();
                float scale = Math.min(boxW / image.getWidth(), boxH / image.getHeight());
                float iw = image.getWidth() * scale, ih = image.getHeight() * scale;
                PDAppearanceStream ap = new PDAppearanceStream(doc);
                ap.setResources(new PDResources());
                ap.setBBox(new PDRectangle(boxW, boxH));
                if (rotation != 0) ap.setMatrix(uprightMatrix(rotation, boxW, boxH).createAffineTransform());
                try (PDPageContentStream cs = new PDPageContentStream(doc, ap)) {
                    cs.drawImage(image, (boxW - iw) / 2f, (boxH - ih) / 2f, iw, ih);
                }
                PDAppearanceDictionary dict = new PDAppearanceDictionary();
                dict.setNormalAppearance(ap);
                w.setAppearance(dict);
            }
        }
    }

    /**
     * Rebuilds the appearance of [fields], failing the request if that is impossible.
     *
     * <p>A swallowed failure here left the value without an appearance, and flattening then
     * baked in an empty box with a 200.
     */
    private static void regenerateOrFail(PDAcroForm form, List<PDField> fields) {
        for (PDField field : fields) {
            try {
                form.refreshAppearances(List.of(field));
            } catch (Exception e) {
                throw ApiException.badRequest("The form could not display the value of '"
                        + field.getFullyQualifiedName() + "' (" + e.getMessage()
                        + "). Characters outside the form's font are a common cause.");
            }
        }
    }

    /** Rebuilds [field]'s appearance if PDFBox can, leaving it as the producer made it otherwise. */
    private static void regenerateBestEffort(PDAcroForm form, PDField field) {
        try {
            form.refreshAppearances(List.of(field));
        } catch (Exception e) {
            log.warn("fill-flatten: could not draw unfilled field '{}' ({})",
                    field.getFullyQualifiedName(), e.getMessage());
        }
    }

    /** Marker inside {@link #PHONE_KEYSTROKE} by which get-form-fields recognises a phone field. */
    private static final String PHONE_KEYSTROKE_MARK = "/^[0-9+()\\-\\s]*$/";
    private static final String PHONE_KEYSTROKE =
            "if (!event.willCommit && event.change && !" + PHONE_KEYSTROKE_MARK
                    + ".test(event.change)) event.rc = false;";

    /**
     * Whether anything in the request needs more than WinAnsi.
     *
     * <p>Values, options and tooltips as well as captions: a default value the font cannot
     * encode fails on {@code setValue}, which used to disappear into a swallowed exception.
     */
    private static boolean needsUnicodeFont(List<FormFieldSpec> specs) {
        List<String> texts = new ArrayList<>();
        for (FormFieldSpec f : specs) {
            texts.add(f.getLabel());
            texts.add(f.getValue());
            texts.add(f.getTooltip());
            texts.add(f.getCaption());
            if (f.getOptions() != null) texts.addAll(f.getOptions());
            if (f.getOptionValues() != null) texts.addAll(f.getOptionValues());
        }
        return FormFonts.anyNeedsUnicode(texts);
    }

    /** Every piece of text a field has to be able to render, for picking its /DA font. */
    private static String fieldText(FormFieldSpec f) {
        StringBuilder all = new StringBuilder();
        if (f.getValue() != null) all.append(f.getValue());
        if (f.getOptions() != null) f.getOptions().forEach(all::append);
        return all.toString();
    }

    private static String safeName(String v, String fallback) {
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }

    private static boolean isTruthy(String v) {
        return v != null && (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on") || v.equalsIgnoreCase("yes") || v.equals("1"));
    }

    private static int clampPage(int p, PDDocument doc) {
        return Math.max(0, Math.min(p, doc.getNumberOfPages() - 1));
    }

    // Converts a top-left-origin rect (PDF points) to a PDFBox bottom-left rect.
    /** Default caption size, matched by the editor's canvas preview. */
    private static final float LABEL_DEFAULT_SIZE = 9f;
    /** Gap between the widget and its caption, in points. Also matched by the editor. */
    private static final float LABEL_GAP = 4f;

    /**
     * Draws a field's visible caption onto the page, as real page content.
     *
     * <p>Static text rather than an annotation, so it prints, survives flattening and shows in
     * every reader. {@code /TU} does none of those things: it is hover help, invisible on paper
     * and ignored by most mobile readers, which left a radio group as three identical circles
     * with nothing to say which was which.
     *
     * <p>A toggle's caption sits to its right, vertically centred on it, because that is how
     * printed forms set them out; everything else gets its caption above the box. Silently does
     * nothing when there is no label — the common case, where the document prints its own.
     */
    private static void drawFieldLabel(PDDocument doc, FormFieldSpec f, PDPage page, PDRectangle rect)
            throws IOException {
        String label = f.getLabel();
        if (label == null || label.isBlank()) return;

        float size = (f.getLabelSize() == null || f.getLabelSize() <= 0)
                ? LABEL_DEFAULT_SIZE : f.getLabelSize();
        // Helvetica cannot encode anything above U+00FF, so a Devanagari caption used to be
        // written as nothing at all. Hind is subset here because a caption is fixed text.
        PDFont font;
        String text;
        if (FormFonts.isLatin1(label)) {
            font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            text = toWinAnsi(label);
        } else {
            font = FormFonts.loadForPageText(doc);
            text = label;
        }
        if (text.isBlank()) return;

        // Where the caption goes is the author's choice; "right" is the default because that is
        // how a printed form sets out a checkbox.
        String where = f.getLabelPosition() == null ? "right" : f.getLabelPosition().toLowerCase();
        float textWidth = font.getStringWidth(text) / 1000f * size;
        // Centre the cap height on the widget rather than the baseline, which would sit low.
        float centredY = rect.getLowerLeftY() + (rect.getHeight() - size * 0.7f) / 2f;
        float x, y;
        switch (where) {
            case "left" -> {
                x = rect.getLowerLeftX() - LABEL_GAP - textWidth;
                y = centredY;
            }
            case "above" -> {
                x = rect.getLowerLeftX();
                y = rect.getUpperRightY() + LABEL_GAP;
            }
            case "below" -> {
                x = rect.getLowerLeftX();
                y = rect.getLowerLeftY() - LABEL_GAP - size * 0.7f;
            }
            default -> {
                x = rect.getLowerLeftX() + rect.getWidth() + LABEL_GAP;
                y = centredY;
            }
        }
        // Keep it on the page: a caption pushed past any edge is simply lost.
        PDRectangle visible = visibleBox(page);
        float maxY = visible.getUpperRightY() - size;
        float maxX = Math.max(visible.getLowerLeftX(), visible.getUpperRightX() - textWidth);
        if (y > maxY) y = maxY;
        if (y < visible.getLowerLeftY()) y = visible.getLowerLeftY();
        if (x > maxX) x = maxX;
        if (x < visible.getLowerLeftX()) x = visible.getLowerLeftX();

        try (PDPageContentStream cs = new PDPageContentStream(
                doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(0f, 0f, 0f);
            cs.newLineAtOffset(x, y);
            cs.showText(text);
            cs.endText();
        }
    }

    /** Drops characters the Standard-14 WinAnsi encoding cannot represent. */
    private static String toWinAnsi(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= 32 && c <= 126) out.append(c);
            else if (c >= 160 && c <= 255) out.append(c);
        }
        return out.toString().trim();
    }

    private static PDRectangle toRect(FormFieldSpec f, PDPage page) {
        PDRectangle visible = visibleBox(page);
        float pdfY = visible.getUpperRightY() - f.getY() - f.getHeight();
        return new PDRectangle(visible.getLowerLeftX() + f.getX(), pdfY, f.getWidth(), f.getHeight());
    }

    /**
     * The part of a page a reader shows, which is what every client positions against.
     *
     * <p>The app renders pages through their crop box and sends positions as fractions or points
     * of that. Resolving them against the media box put boxes in the wrong place on any cropped
     * page — including pages this API's own Crop tool produced — and a redaction box in the
     * wrong place leaves the content it was meant to remove.
     */
    static PDRectangle visibleBox(PDPage page) {
        return page.getCropBox();
    }

    // Positions a single-widget terminal field's widget on a page.
    private static void placeWidget(PDField field, PDPage page, PDRectangle rect) throws IOException {
        placeWidget(field, page, rect, null);
    }

    private static void placeWidget(PDField field, PDPage page, PDRectangle rect, FormFieldSpec f)
            throws IOException {
        PDAnnotationWidget w = field.getWidgets().get(0);
        w.setRectangle(rect);
        w.setPage(page);
        applyWidgetVisibility(w, f);
        // An empty text field carried no border or background, so in any reader that does not
        // synthesise one it was completely invisible — the person filling the form could not
        // see where to type. Toggles draw their own box in buildToggleAppearance; everything
        // else gets a light outline and tint here.
        if (!(field instanceof PDCheckBox) && !(field instanceof PDRadioButton)
                && !(field instanceof PDPushButton)) {
            styleDataEntryWidget(w, f);
        }
        page.getAnnotations().add(w);
    }

    /**
     * Whether a widget shows and prints.
     *
     * <p>{@code setPrinted(true)} was unconditional, so a screen-only field — an instruction
     * box, a field only there to drive a calculation — could not be expressed at all.
     */
    private static void applyWidgetVisibility(PDAnnotationWidget w, FormFieldSpec f) {
        if (f != null && Boolean.TRUE.equals(f.getHidden())) {
            w.setHidden(true);
            w.setPrinted(false);
            return;
        }
        w.setPrinted(f == null || !Boolean.TRUE.equals(f.getNoPrint()));
        if (f != null && f.getRotation() != null && f.getRotation() % 90 == 0) {
            PDAppearanceCharacteristicsDictionary mk = w.getAppearanceCharacteristics();
            if (mk == null) {
                mk = new PDAppearanceCharacteristicsDictionary(new COSDictionary());
                w.setAppearanceCharacteristics(mk);
            }
            mk.setRotation(f.getRotation());
        }
    }

    /**
     * Removes the fill-time styling from every data-entry widget, so flattening does not stamp
     * it into the page.
     *
     * <p>{@link #styleDataEntryWidget} gives text and choice fields a light grey background and
     * a grey outline, because an empty field with neither is invisible in readers that do not
     * synthesise one — the person filling the form cannot see where to type. That is right while
     * the form is fillable and wrong the moment it is flattened: {@code flatten()} bakes each
     * widget's appearance stream into the page, leaving grey boxes across a finished document.
     *
     * <p>Clearing {@code /MK} alone is not enough, because the grey is already inside the
     * generated appearance stream. The appearance has to be dropped and rebuilt as well.
     *
     * <p>Toggles are deliberately left alone: their appearance streams are hand-built vector
     * paths (see {@link #buildToggleStream}), regenerating them has broken before, and a ticked
     * or unticked box is meaningful content in a flattened form rather than fill-time decoration.
     */
    private static void stripDataEntryStyling(PDAcroForm acroForm) {
        for (PDField field : acroForm.getFieldTree()) {
            // Signatures and buttons keep their own appearance: there is nothing to regenerate
            // a signed signature from, and a button's face is its content.
            if (field instanceof PDCheckBox || field instanceof PDRadioButton
                    || field instanceof PDSignatureField || field instanceof PDPushButton) continue;
            Map<PDAnnotationWidget, COSBase> previous = new LinkedHashMap<>();
            for (PDAnnotationWidget w : field.getWidgets()) {
                if (!stripDefaultDataEntryStyling(w)) continue;
                // Force regeneration from the (now unstyled) characteristics.
                previous.put(w, w.getCOSObject().getDictionaryObject(COSName.AP));
                w.getCOSObject().removeItem(COSName.AP);
            }
            if (previous.isEmpty()) continue;
            try {
                acroForm.refreshAppearances(List.of(field));
            } catch (Exception e) {
                // Grey but legible beats a value flattened into nothing.
                previous.forEach((w, ap) -> w.getCOSObject().setItem(COSName.AP, ap));
                log.warn("flatten: kept the styled appearance of '{}' ({})",
                        field.getFullyQualifiedName(), e.getMessage());
            }
        }
    }

    /**
     * Removes the grey fill and the grey outline {@link #styleDataEntryWidget} defaults to,
     * each on its own: an author may keep one default while choosing the other, or have no
     * fill at all. Colours an author chose, and any other producer's styling, are part of the
     * form's design and stay.
     *
     * @return whether anything was removed
     */
    private static boolean stripDefaultDataEntryStyling(PDAnnotationWidget w) {
        PDAppearanceCharacteristicsDictionary mk = w.getAppearanceCharacteristics();
        if (mk == null) return false;
        boolean changed = false;
        if (isGrey(mk.getBackground(), DEFAULT_FIELD_FILL)) {
            mk.getCOSObject().removeItem(COSName.BG);
            changed = true;
        }
        if (isGrey(mk.getBorderColour(), DEFAULT_FIELD_BORDER)) {
            mk.getCOSObject().removeItem(COSName.BC);
            PDBorderStyleDictionary none = new PDBorderStyleDictionary();
            none.setWidth(0);
            w.setBorderStyle(none);
            changed = true;
        }
        if (mk.getCOSObject().size() == 0) w.getCOSObject().removeItem(COSName.MK);
        return changed;
    }

    private static boolean isGrey(PDColor colour, float level) {
        if (colour == null) return false;
        float[] c = colour.getComponents();
        if (c.length == 1) return Math.abs(c[0] - level) < 0.005f;
        if (c.length != 3) return false;
        for (float v : c) if (Math.abs(v - level) >= 0.005f) return false;
        return true;
    }

    /**
     * Gives a data-entry widget its outline and fill.
     *
     * <p>The defaults — a mid grey outline on a very light grey fill — are visible on white
     * paper without competing with the document's own content once printed. They used to be the
     * only option; the author can now set either, and {@code background_color: "none"} leaves
     * the box transparent for a form printed over existing ruled lines.
     */
    private static void styleDataEntryWidget(PDAnnotationWidget w, FormFieldSpec f) {
        float width = f == null || f.getBorderWidth() == null ? 1f : Math.max(0f, f.getBorderWidth());
        PDBorderStyleDictionary border = new PDBorderStyleDictionary();
        border.setWidth(width);
        border.setStyle(borderStyleName(f == null ? null : f.getBorderStyle()));
        w.setBorderStyle(border);

        PDAppearanceCharacteristicsDictionary mk = w.getAppearanceCharacteristics();
        if (mk == null) {
            mk = new PDAppearanceCharacteristicsDictionary(new COSDictionary());
            w.setAppearanceCharacteristics(mk);
        }
        if (width > 0) {
            mk.setBorderColour(rgb(f == null ? null : f.getBorderColor(), DEFAULT_FIELD_BORDER));
        }
        String background = f == null ? null : f.getBackgroundColor();
        if (!"none".equalsIgnoreCase(String.valueOf(background))) {
            mk.setBackground(rgb(background, DEFAULT_FIELD_FILL));
        }
    }

    /** Grey levels of a data-entry widget's default fill and outline. */
    private static final float DEFAULT_FIELD_FILL = 0.96f;
    private static final float DEFAULT_FIELD_BORDER = 0.45f;

    private static String borderStyleName(String style) {
        if (style == null) return PDBorderStyleDictionary.STYLE_SOLID;
        return switch (style.toLowerCase()) {
            case "dashed" -> PDBorderStyleDictionary.STYLE_DASHED;
            case "beveled" -> PDBorderStyleDictionary.STYLE_BEVELED;
            case "inset" -> PDBorderStyleDictionary.STYLE_INSET;
            case "underline" -> PDBorderStyleDictionary.STYLE_UNDERLINE;
            default -> PDBorderStyleDictionary.STYLE_SOLID;
        };
    }

    /** #RRGGBB to a device-RGB colour, or a grey of [fallback] when it is missing or malformed. */
    private static PDColor rgb(String hex, float fallback) {
        float[] grey = {fallback, fallback, fallback};
        if (hex == null) return new PDColor(grey, PDDeviceRGB.INSTANCE);
        String value = hex.trim().replace("#", "");
        if (value.length() != 6) return new PDColor(grey, PDDeviceRGB.INSTANCE);
        try {
            return new PDColor(new float[]{
                    Integer.parseInt(value.substring(0, 2), 16) / 255f,
                    Integer.parseInt(value.substring(2, 4), 16) / 255f,
                    Integer.parseInt(value.substring(4, 6), 16) / 255f,
            }, PDDeviceRGB.INSTANCE);
        } catch (NumberFormatException malformed) {
            return new PDColor(grey, PDDeviceRGB.INSTANCE);
        }
    }

    /** The text colour operator for a /DA string. Black unless the author chose otherwise. */
    private static String textColourOperator(FormFieldSpec f) {
        String hex = f == null ? null : f.getTextColor();
        if (hex == null) return "0 g";
        String value = hex.trim().replace("#", "");
        if (value.length() != 6) return "0 g";
        try {
            float r = Integer.parseInt(value.substring(0, 2), 16) / 255f;
            float g = Integer.parseInt(value.substring(2, 4), 16) / 255f;
            float b = Integer.parseInt(value.substring(4, 6), 16) / 255f;
            return r + " " + g + " " + b + " rg";
        } catch (NumberFormatException malformed) {
            return "0 g";
        }
    }

    /**
     * Reads the document outline (bookmarks) and returns a flat list of bookmark maps
     * with keys: title, pageIndex, children (recursive).
     */
    public static List<Map<String, Object>> getBookmarks(PDDocument doc) throws IOException {
        PDDocumentOutline outline = doc.getDocumentCatalog().getDocumentOutline();
        if (outline == null) return List.of();
        return collectOutlineItems(outline.getFirstChild(), doc);
    }

    private static List<Map<String, Object>> collectOutlineItems(PDOutlineItem item, PDDocument doc)
            throws IOException {
        return collectOutlineItems(item, doc, new HashSet<>(), 0);
    }

    /**
     * Walks an outline subtree, refusing to revisit a node or to nest beyond
     * {@link #MAX_OUTLINE_DEPTH}.
     *
     * <p>{@code seen} is shared across the whole traversal rather than per level, so a child
     * pointing back at an ancestor terminates too — a cycle through {@code /First} is as
     * reachable as one through {@code /Next}, and this used to recurse until the stack gave out.
     */
    private static List<Map<String, Object>> collectOutlineItems(PDOutlineItem item, PDDocument doc,
                                                                 Set<COSDictionary> seen, int depth)
            throws IOException {
        List<Map<String, Object>> result = new ArrayList<>();
        if (item == null || depth > MAX_OUTLINE_DEPTH) return result;
        if (!seen.add(item.getCOSObject())) return result;
        while (item != null) {
            Map<String, Object> entry = new java.util.LinkedHashMap<>();
            entry.put("title", item.getTitle() != null ? item.getTitle() : "");
            PDPage page = item.findDestinationPage(doc);
            entry.put("pageIndex", page != null ? doc.getPages().indexOf(page) : 0);
            entry.put("children", collectOutlineItems(item.getFirstChild(), doc, seen, depth + 1));
            result.add(entry);
            item = nextOutlineSibling(item, seen);
        }
        return result;
    }

    /**
     * Replaces the document outline with bookmarks parsed from {@code bookmarksJson}.
     * Expected JSON: List<{title, pageIndex, children[]}>.
     * Uses a local ObjectMapper since this is a static utility method.
     */
    @SuppressWarnings("unchecked")
    public static byte[] editBookmarks(PDDocument doc, String bookmarksJson) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        List<Map<String, Object>> bookmarkList = mapper.readValue(bookmarksJson, List.class);

        PDDocumentOutline outline = new PDDocumentOutline();
        doc.getDocumentCatalog().setDocumentOutline(outline);
        buildOutlineItems(outline, bookmarkList, doc, mapper);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        doc.save(baos, CompressParameters.NO_COMPRESSION);
        return baos.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void buildOutlineItems(PDOutlineNode parent, List<Map<String, Object>> items, PDDocument doc, ObjectMapper mapper) {
        for (Map<String, Object> item : items) {
            PDOutlineItem outlineItem = new PDOutlineItem();
            outlineItem.setTitle((String) item.getOrDefault("title", ""));

            Object pageIdxObj = item.get("pageIndex");
            int pageIndex = pageIdxObj instanceof Number num ? num.intValue() : 0;
            if (pageIndex >= 0 && pageIndex < doc.getNumberOfPages()) {
                PDPageFitWidthDestination dest = new PDPageFitWidthDestination();
                dest.setPage(doc.getPage(pageIndex));
                outlineItem.setDestination(dest);
            }

            parent.addLast(outlineItem);

            Object childrenObj = item.get("children");
            if (childrenObj instanceof List<?> children && !children.isEmpty()) {
                buildOutlineItems(outlineItem, (List<Map<String, Object>>) children, doc, mapper);
            }
        }
    }

    /**
     * Removes pages where >= threshold fraction of pixels are near-white (>= 240 grayscale).
     * Renders at 72 DPI for speed. Returns original bytes if all or no pages would be removed.
     */
    /**
     * Result of a blank-page removal, so the caller can distinguish "removed nothing"
     * from "removed several" — returning only the bytes made a no-op look like a success.
     */
    public record BlankPageResult(byte[] document, int removed) {}

    /** @return the cleaned document plus how many pages were dropped. */
    public static BlankPageResult removeBlankPagesDetailed(Path pdfPath, float threshold) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath)) {
            PDFRenderer renderer = new PDFRenderer(src);
            List<Integer> keepPages = new ArrayList<>();
            for (int i = 0; i < src.getNumberOfPages(); i++) {
                BufferedImage img = renderer.renderImageWithDPI(i, 72, ImageType.GRAY);
                if (!isBlankPage(img, threshold)) keepPages.add(i);
            }
            final int removed = src.getNumberOfPages() - keepPages.size();
            if (keepPages.isEmpty() || removed == 0) {
                return new BlankPageResult(Files.readAllBytes(pdfPath), 0);
            }
            try (PDDocument out = new PDDocument();
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                for (int idx : keepPages) out.importPage(src.getPage(idx));
                out.save(baos, CompressParameters.NO_COMPRESSION);
                return new BlankPageResult(baos.toByteArray(), removed);
            }
        }
    }

    public static byte[] removeBlankPages(Path pdfPath, float threshold) throws IOException {
        try (PDDocument src = PdfDocuments.load(pdfPath)) {
            PDFRenderer renderer = new PDFRenderer(src);
            List<Integer> keepPages = new ArrayList<>();
            for (int i = 0; i < src.getNumberOfPages(); i++) {
                BufferedImage img = renderer.renderImageWithDPI(i, 72, ImageType.GRAY);
                if (!isBlankPage(img, threshold)) keepPages.add(i);
            }
            // Nothing to remove — hand back the original bytes unchanged.
            if (keepPages.isEmpty() || keepPages.size() == src.getNumberOfPages()) {
                return Files.readAllBytes(pdfPath);
            }
            try (PDDocument out = new PDDocument();
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                for (int idx : keepPages) out.importPage(src.getPage(idx));
                out.save(baos, CompressParameters.NO_COMPRESSION);
                return baos.toByteArray();
            }
        }
    }

    private static boolean isBlankPage(BufferedImage img, float threshold) {
        int total = img.getWidth() * img.getHeight();
        if (total == 0) return true;
        int whiteCount = 0;
        int[] pixels = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
        for (int px : pixels) {
            if (((px >> 16) & 0xFF) >= 240) whiteCount++;
        }
        return (float) whiteCount / total >= threshold;
    }

    /**
     * Removes embedded page thumbnails and re-saves the document to reduce file size.
     */
    public static byte[] optimizePdf(Path pdfPath) throws IOException {
        try (PDDocument doc = PdfDocuments.load(pdfPath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            for (PDPage page : doc.getPages()) {
                page.getCOSObject().removeItem(COSName.THUMB);
            }
            doc.save(baos);
            return baos.toByteArray();
        }
    }

    /**
     * Tiles nUp (2 or 4) input pages onto each output sheet.
     * 2-up: landscape A4, side by side. 4-up: portrait A4, 2×2 grid.
     *
     * Places each input page as a **vector form** (LayerUtility.importPageAsForm)
     * rather than a rasterised image, so text stays selectable/searchable and the
     * output stays crisp and small. Aspect ratio is preserved within each cell.
     */
    public static byte[] nUpPdf(Path pdfPath, int nUp) throws IOException {
        if (nUp != 2 && nUp != 4) nUp = 2;
        try (PDDocument src = PdfDocuments.load(pdfPath);
             PDDocument out = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            LayerUtility lu = new LayerUtility(out);
            int total = src.getNumberOfPages();
            int cols = 2;
            int rows = nUp == 4 ? 2 : 1;
            float outW = nUp == 4 ? 595f : 842f;
            float outH = nUp == 4 ? 842f : 595f;
            float cellW = outW / cols;
            float cellH = outH / rows;

            for (int i = 0; i < total; i += nUp) {
                PDPage outPage = new PDPage(new PDRectangle(outW, outH));
                out.addPage(outPage);
                try (PDPageContentStream cs = new PDPageContentStream(out, outPage)) {
                    for (int j = 0; j < nUp && i + j < total; j++) {
                        PDRectangle box = src.getPage(i + j).getCropBox();
                        PDFormXObject form = lu.importPageAsForm(src, i + j);
                        int col = j % cols;
                        int row = j / cols;
                        float x = col * cellW;
                        float y = outH - (row + 1) * cellH;
                        float sw = box.getWidth(), sh = box.getHeight();
                        float scale = Math.min(cellW / sw, cellH / sh);
                        float drawW = sw * scale, drawH = sh * scale;
                        float tx = x + (cellW - drawW) / 2f;
                        float ty = y + (cellH - drawH) / 2f;
                        cs.saveGraphicsState();
                        // Scale the page-form into the cell, offsetting for the crop-box origin.
                        cs.transform(new Matrix(scale, 0, 0, scale,
                                tx - box.getLowerLeftX() * scale,
                                ty - box.getLowerLeftY() * scale));
                        cs.drawForm(form);
                        cs.restoreGraphicsState();
                    }
                }
            }
            out.save(baos, CompressParameters.NO_COMPRESSION);
            return baos.toByteArray();
        }
    }

    public static byte[] mergePdf(String outputFileName, List<MultipartFile> files) throws Exception {
        PDFMergerUtility merger = new PDFMergerUtility();
        // No setDestinationFileName: it was handed the caller's raw, unsanitized out_file_name.
        // PDFMergerUtility writes to the stream when one is set and ignores the filename, so it
        // did nothing today — but it is a client-controlled path one line-reorder away from an
        // arbitrary file write, and the result is returned as bytes, so it was never needed.
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        merger.setDestinationStream(outputStream);
        merger.setDocumentMergeMode(PDFMergerUtility.DocumentMergeMode.OPTIMIZE_RESOURCES_MODE);
        merger.setAcroFormMergeMode(PDFMergerUtility.AcroFormMergeMode.JOIN_FORM_FIELDS_MODE);

        final List<File> tempFiles = new ArrayList<>();
        for (MultipartFile file : files) {
            final File tempFile = File.createTempFile("merge-", ".pdf");
            // transferTo() moves the spooled part, and a move will not overwrite, so the file
            // createTempFile just made has to be removed first (see TempFiles.of).
            Files.deleteIfExists(tempFile.toPath());
            try {
                file.transferTo(tempFile);
            } catch (IllegalStateException | IOException moveUnavailable) {
                try (InputStream in = file.getInputStream()) {
                    Files.copy(in, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            tempFiles.add(tempFile);
            merger.addSource(tempFile);
        }
        try {
            merger.mergeDocuments(null);
        } finally {
            // Previously every merge left one temp file per input behind for the OS to reap.
            for (File t : tempFiles) {
                try { Files.deleteIfExists(t.toPath()); } catch (IOException ignored) { /* best effort */ }
            }
        }

        final byte[] bytes = outputStream.toByteArray();
        outputStream.close();
        return bytes;
    }

}
