package com.vishnu.pdf_studio_api.pdfstudioapi.util;

import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.*;

/**
 * Suggests where a printed form expects answers, so an author starts from a reviewed draft
 * rather than placing every field by hand.
 *
 * <p>Looks for the three ways paper forms mark a blank: runs of underscores in the text,
 * drawn lines and boxes, and a "Label:" with empty space after it. Each candidate is named and
 * typed from the nearest label to its left ("Date of birth" becomes a date field). These are
 * suggestions only — the editor shows them for the author to keep, move or delete.
 */
public final class FormFieldDetector {

    /** Detection is per page and costs CPU; forms longer than this are mostly continuation pages. */
    public static final int MAX_PAGES = 10;

    /** Past this many suggestions a page is a table or a drawing, not a form, and reviewing them would be useless. */
    static final int MAX_CANDIDATES_PER_PAGE = 150;

    private static final float MIN_BLANK_WIDTH = 40f;
    private static final float FIELD_HEIGHT = 16f;
    /** Segments whose baselines are this close are one printed line. */
    private static final float SAME_LINE_TOLERANCE = 2f;

    private FormFieldDetector() {
    }

    /** A suggested field, with its rectangle in PDF user space. */
    public record Candidate(String type, String name, String tooltip, int page, PDRectangle rect) {
    }

    public static List<Map<String, Object>> detectAsJson(PDDocument doc) throws IOException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Candidate c : detect(doc)) {
            PDRectangle box = doc.getPage(c.page()).getCropBox();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", c.type());
            m.put("name", c.name());
            if (c.tooltip() != null) m.put("tooltip", c.tooltip());
            m.put("page", c.page());
            m.put("rect", Map.of(
                    "left", (c.rect().getLowerLeftX() - box.getLowerLeftX()) / box.getWidth(),
                    "top", (box.getUpperRightY() - c.rect().getUpperRightY()) / box.getHeight(),
                    "width", c.rect().getWidth() / box.getWidth(),
                    "height", c.rect().getHeight() / box.getHeight()));
            out.add(m);
        }
        return out;
    }

    public static List<Candidate> detect(PDDocument doc) throws IOException {
        List<Candidate> all = new ArrayList<>();
        Set<String> names = new HashSet<>();
        int pages = Math.min(doc.getNumberOfPages(), MAX_PAGES);
        for (int i = 0; i < pages; i++) {
            PDPage page = doc.getPage(i);
            List<Line> lines = textLines(doc, i);
            List<Rectangle2D> blanks = new ArrayList<>();
            List<Rectangle2D> boxes = new ArrayList<>();
            blanks.addAll(underscoreRuns(lines));
            GraphicsCollector graphics = new GraphicsCollector(page);
            graphics.processPage(page);
            blanks.addAll(graphics.underlines);
            boxes.addAll(graphics.boxes);
            for (Rectangle2D gap : colonGaps(lines, page.getCropBox())) {
                // "Invoice No: 1234" set in a different size can sit on its own baseline.
                if (!overlapsText(gap, lines)) blanks.add(gap);
            }

            List<Rectangle2D> taken = new ArrayList<>();
            for (Rectangle2D box : boxes) {
                if (taken.size() >= MAX_CANDIDATES_PER_PAGE) break;
                if (overlapsText(box, lines) || overlapsAny(box, taken)) continue;
                boolean square = Math.abs(box.getWidth() - box.getHeight()) < 3 && box.getWidth() <= 24;
                String label = labelLeftOf(box, lines, square);
                String type = square ? "checkbox" : typeFor(label, box.getHeight() > 40);
                taken.add(box);
                all.add(candidate(type, label, i, box, names));
            }
            for (Rectangle2D blank : blanks) {
                if (taken.size() >= MAX_CANDIDATES_PER_PAGE) break;
                Rectangle2D field = new Rectangle2D.Float((float) blank.getX(), (float) blank.getY(),
                        (float) blank.getWidth(), FIELD_HEIGHT);
                if (overlapsAny(field, taken)) continue;
                String label = labelLeftOf(field, lines, false);
                taken.add(field);
                all.add(candidate(typeFor(label, false), label, i, field, names));
            }
        }
        return all;
    }

    private static Candidate candidate(String type, String label, int page, Rectangle2D r, Set<String> names) {
        String base = label == null ? type : slug(label);
        if (base.isEmpty()) base = type;
        String name = base;
        for (int n = 2; !names.add(name); n++) name = base + "_" + n;
        return new Candidate(type, name, label, page, new PDRectangle(
                (float) r.getX(), (float) r.getY(), (float) r.getWidth(), (float) r.getHeight()));
    }

    // ── Text ────────────────────────────────────────────────────────────────────

    /** One character, positioned in PDF user space like the graphics it is compared with. */
    private record Glyph(String text, float x, float width) {
        float right() {
            return x + width;
        }
    }

    /** One printed line: its characters left to right, and its baseline in user space. */
    private record Line(List<Glyph> chars, float baseline) {
        String text() {
            StringBuilder s = new StringBuilder();
            for (Glyph g : chars) s.append(g.text());
            return s.toString();
        }
    }

    /**
     * The page's text as printed lines. The stripper reports one segment per word, so segments
     * on one baseline are joined, with a space where the producer left a gap and two where the
     * gap is wide enough to separate two labels.
     *
     * <p>{@link TextPosition} coordinates are relative to the crop box, while the graphics are
     * in user space, so the crop box origin is added back here.
     */
    private static List<Line> textLines(PDDocument doc, int pageIndex) throws IOException {
        List<Line> lines = new ArrayList<>();
        PDRectangle crop = doc.getPage(pageIndex).getCropBox();
        float originX = crop.getLowerLeftX();
        float top = crop.getUpperRightY();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String text, List<TextPosition> positions) {
                if (positions.isEmpty()) return;
                // getYDirAdj is measured down from the top of the crop box.
                float baseline = top - positions.get(0).getYDirAdj();
                List<Glyph> glyphs = new ArrayList<>(positions.size());
                for (TextPosition t : positions) {
                    glyphs.add(new Glyph(t.getUnicode(), originX + t.getXDirAdj(), t.getWidthDirAdj()));
                }
                Line last = lines.isEmpty() ? null : lines.get(lines.size() - 1);
                if (last == null || Math.abs(last.baseline() - baseline) > SAME_LINE_TOLERANCE) {
                    lines.add(new Line(glyphs, baseline));
                    return;
                }
                Glyph previous = last.chars().get(last.chars().size() - 1);
                float gap = glyphs.get(0).x() - previous.right();
                float space = Math.max(1f, positions.get(0).getWidthOfSpace());
                last.chars().add(new Glyph(gap > 3 * space ? "  " : " ", previous.right(), Math.max(0f, gap)));
                last.chars().addAll(glyphs);
            }
        };
        stripper.setSortByPosition(true);
        stripper.setStartPage(pageIndex + 1);
        stripper.setEndPage(pageIndex + 1);
        stripper.getText(doc);
        return lines;
    }

    private static List<Rectangle2D> underscoreRuns(List<Line> lines) {
        List<Rectangle2D> out = new ArrayList<>();
        for (Line line : lines) {
            Glyph start = null, end = null;
            int run = 0;
            for (Glyph t : line.chars()) {
                if ("_".equals(t.text())) {
                    if (start == null) start = t;
                    end = t;
                    run++;
                } else {
                    if (run >= 4) out.add(spanOf(start, end, line.baseline()));
                    start = end = null;
                    run = 0;
                }
            }
            if (run >= 4) out.add(spanOf(start, end, line.baseline()));
        }
        out.removeIf(r -> r.getWidth() < MIN_BLANK_WIDTH);
        return out;
    }

    private static Rectangle2D spanOf(Glyph start, Glyph end, float baseline) {
        return new Rectangle2D.Float(start.x(), baseline, end.right() - start.x(), FIELD_HEIGHT);
    }

    /** "Name:" with nothing after it on the line, leaving room to write. */
    private static List<Rectangle2D> colonGaps(List<Line> lines, PDRectangle page) {
        List<Rectangle2D> out = new ArrayList<>();
        float rightMargin = page.getUpperRightX() - 36;
        for (Line line : lines) {
            String text = line.text().stripTrailing();
            if (!text.endsWith(":")) continue;
            // The label is the line's last phrase; earlier ones belong to blanks of their own.
            String label = text.substring(text.lastIndexOf("  ") + 1).trim();
            if (label.length() < 3 || label.length() > 40) continue;
            Glyph last = lastVisible(line);
            float x = last.right() + 6;
            float width = Math.min(220, rightMargin - x);
            if (width < 80) continue;
            out.add(new Rectangle2D.Float(x, line.baseline() - 3, width, FIELD_HEIGHT));
        }
        return out;
    }

    private static Glyph lastVisible(Line line) {
        for (int i = line.chars().size() - 1; i > 0; i--) {
            if (!line.chars().get(i).text().isBlank()) return line.chars().get(i);
        }
        return line.chars().get(0);
    }

    /** The text immediately to the left of [r] on its line, or just above it. */
    private static String labelLeftOf(Rectangle2D r, List<Line> lines, boolean toggle) {
        String best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Line line : lines) {
            double dy = Math.abs(line.baseline() - (r.getY() + (toggle ? r.getHeight() / 4 : 2)));
            if (dy > Math.max(10, r.getHeight())) continue;
            StringBuilder label = new StringBuilder();
            double gap = Double.MAX_VALUE;
            for (Glyph t : line.chars()) {
                if (t.right() > r.getX() + 1 || "_".equals(t.text())) continue;
                label.append(t.text());
                if (!t.text().isBlank()) gap = r.getX() - t.right();
            }
            String text = clean(label.toString());
            if (text.isEmpty() || gap > 200) continue;
            if (gap + dy < bestDistance) {
                bestDistance = gap + dy;
                best = text;
            }
        }
        // Checkbox captions usually sit to the right instead.
        if (best == null && toggle) {
            for (Line line : lines) {
                if (Math.abs(line.baseline() - r.getY()) > 8) continue;
                StringBuilder label = new StringBuilder();
                for (Glyph t : line.chars()) {
                    if (t.x() >= r.getMaxX() && t.x() - r.getMaxX() < 150) label.append(t.text());
                }
                String text = clean(label.toString());
                if (!text.isEmpty()) return text;
            }
        }
        return best;
    }

    /** The last phrase of [raw]: a line often holds two labels, and only the nearer one names the blank. */
    private static String clean(String raw) {
        String text = raw.replace("_", " ").replaceAll("\\s{2,}", "  ").trim();
        String[] parts = text.split("  ");
        text = parts[parts.length - 1].replaceAll("[:.\\s]+$", "").trim();
        return text.length() > 60 ? text.substring(text.length() - 60).trim() : text;
    }

    private static boolean overlapsText(Rectangle2D r, List<Line> lines) {
        Rectangle2D inner = new Rectangle2D.Double(r.getX() + 2, r.getY() + 2, r.getWidth() - 4, r.getHeight() - 4);
        for (Line line : lines) {
            for (Glyph t : line.chars()) {
                if (t.text().isBlank() || "_".equals(t.text())) continue;
                if (inner.contains(t.x() + t.width() / 2, line.baseline() + 2)) return true;
            }
        }
        return false;
    }

    private static boolean overlapsAny(Rectangle2D r, List<Rectangle2D> others) {
        for (Rectangle2D o : others) {
            Rectangle2D i = r.createIntersection(o);
            if (i.getWidth() > 0 && i.getHeight() > 0
                    && i.getWidth() * i.getHeight() > 0.3 * Math.min(area(r), area(o))) return true;
        }
        return false;
    }

    private static double area(Rectangle2D r) {
        return r.getWidth() * r.getHeight();
    }

    static String typeFor(String label, boolean tall) {
        if (tall) return "multiline";
        if (label == null) return "text";
        String l = label.toLowerCase(Locale.ROOT);
        if (l.contains("signature") || l.startsWith("sign") || l.contains("हस्ताक्षर")) return "signature";
        if (l.contains("date") || l.contains("dob") || l.contains("तारीख") || l.contains("तिथि")) return "date";
        if (l.contains("email") || l.contains("e-mail")) return "email";
        if (l.contains("phone") || l.contains("mobile") || l.contains("मोबाइल")) return "phone";
        if (l.contains("amount") || l.contains("total") || l.contains("qty") || l.contains("quantity")
                || l.matches(".*\\bage\\b.*")) return "number";
        return "text";
    }

    /** "Date of birth" → "date_of_birth"; non-Latin labels keep their letters. */
    static String slug(String label) {
        String s = label.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "_")
                .replaceAll("^_+|_+$", "");
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    // ── Graphics ────────────────────────────────────────────────────────────────

    /** Collects stroked or filled rectangles and long horizontal lines from a page's content. */
    private static final class GraphicsCollector extends PDFGraphicsStreamEngine {
        final List<Rectangle2D> boxes = new ArrayList<>();
        final List<Rectangle2D> underlines = new ArrayList<>();
        private final List<Rectangle2D> pendingRects = new ArrayList<>();
        private final List<Point2D[]> pendingLines = new ArrayList<>();
        private Point2D current;

        GraphicsCollector(PDPage page) {
            super(page);
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            double minX = Math.min(Math.min(p0.getX(), p1.getX()), Math.min(p2.getX(), p3.getX()));
            double maxX = Math.max(Math.max(p0.getX(), p1.getX()), Math.max(p2.getX(), p3.getX()));
            double minY = Math.min(Math.min(p0.getY(), p1.getY()), Math.min(p2.getY(), p3.getY()));
            double maxY = Math.max(Math.max(p0.getY(), p1.getY()), Math.max(p2.getY(), p3.getY()));
            pendingRects.add(new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY));
        }

        @Override
        public void moveTo(float x, float y) {
            current = new Point2D.Float(x, y);
        }

        @Override
        public void lineTo(float x, float y) {
            if (current != null) pendingLines.add(new Point2D[]{current, new Point2D.Float(x, y)});
            current = new Point2D.Float(x, y);
        }

        @Override
        public void strokePath() {
            keep(true);
        }

        @Override
        public void fillPath(int windingRule) {
            keep(false);
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            keep(true);
        }

        private void keep(boolean stroked) {
            if (boxes.size() + underlines.size() >= MAX_CANDIDATES_PER_PAGE) {
                endPath();
                return;
            }
            for (Rectangle2D r : pendingRects) {
                double w = r.getWidth(), h = r.getHeight();
                // Thin filled rectangles are how many producers draw rules.
                if (h < 2 && w >= MIN_BLANK_WIDTH) {
                    underlines.add(new Rectangle2D.Double(r.getX(), r.getY() + 1, w, FIELD_HEIGHT));
                } else if (stroked && ((w >= 8 && w <= 24 && Math.abs(w - h) < 3)
                        || (w >= 50 && h >= 12 && h <= 120 && w <= 560))) {
                    boxes.add(r);
                }
            }
            if (stroked) {
                for (Point2D[] l : pendingLines) {
                    double dx = Math.abs(l[1].getX() - l[0].getX());
                    if (Math.abs(l[1].getY() - l[0].getY()) < 1 && dx >= MIN_BLANK_WIDTH && dx <= 560) {
                        underlines.add(new Rectangle2D.Double(Math.min(l[0].getX(), l[1].getX()),
                                l[0].getY() + 1, dx, FIELD_HEIGHT));
                    }
                }
            }
            endPath();
        }

        @Override
        public void endPath() {
            pendingRects.clear();
            pendingLines.clear();
            current = null;
        }

        @Override public void drawImage(PDImage pdImage) { }
        @Override public void clip(int windingRule) { endPath(); }
        @Override public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) { current = new Point2D.Float(x3, y3); }
        @Override public Point2D getCurrentPoint() { return current; }
        @Override public void closePath() { }
        @Override public void shadingFill(COSName shadingName) { }
    }
}
