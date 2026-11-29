package com.otoviser.backend.tag.qr.service;

import com.otoviser.backend.common.i18n.Messages;
import com.otoviser.backend.tag.qr.model.LabelSize;
import com.otoviser.backend.tag.qr.model.LabelTheme;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Builds an A4 sheet of identical windshield labels framed by dashed cut lines. */
@Component
@RequiredArgsConstructor
public class QrLabelPdfRenderer {

    private static final int QR_PIXELS = 1200;
    // Windows-1254 covers Turkish letters with the built-in Helvetica, so no font file has to be embedded.
    private static final String ENCODING = "Cp1254";
    private static final Color INK = new Color(29, 26, 36);
    private static final Color MUTED = new Color(110, 104, 120);
    private static final Color LILAC = new Color(124, 58, 237);
    private static final Color LILAC_LIGHT = new Color(196, 181, 253);
    private static final Color CUT_LINE = new Color(190, 186, 198);

    private final QrCodeGenerator qrCodeGenerator;
    private final Messages messages;

    /** @param plate printed under the code, or {@code null} to leave it off */
    public byte[] render(String link, String plate, LabelSize size, LabelTheme theme) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 0, 0, 0, 0);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            document.open();

            Label label = new Label(
                    size,
                    new Palette(theme),
                    new Fonts(
                            BaseFont.createFont(BaseFont.HELVETICA, ENCODING, BaseFont.NOT_EMBEDDED),
                            BaseFont.createFont(BaseFont.HELVETICA_BOLD, ENCODING, BaseFont.NOT_EMBEDDED)),
                    qrImage(link, size),
                    plate,
                    messages.get("label.scan-cta"));

            float pageWidth = PageSize.A4.getWidth();
            float pageHeight = PageSize.A4.getHeight();
            float width = mm(size.getWidthMm());
            float height = mm(size.getHeightMm());
            float gapX = (pageWidth - size.getColumns() * width) / (size.getColumns() + 1);
            float gapY = (pageHeight - size.getRows() * height) / (size.getRows() + 1);

            PdfContentByte canvas = writer.getDirectContent();
            for (int column = 0; column < size.getColumns(); column++) {
                for (int row = 0; row < size.getRows(); row++) {
                    label.draw(canvas, gapX + column * (width + gapX), gapY + row * (height + gapY));
                }
            }
            text(canvas, label.fonts().regular(), 9, MUTED, messages.get("label.cut-hint"), pageWidth / 2, gapY / 2);

            document.close();
            return output.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private Image qrImage(String link, LabelSize size) throws IOException {
        Image image = Image.getInstance(qrCodeGenerator.png(link, QR_PIXELS));
        image.scaleAbsolute(mm(size.getQrMm()), mm(size.getQrMm()));
        return image;
    }

    private record Label(LabelSize size, Palette palette, Fonts fonts, Image qr, String plate, String callToAction) {

        void draw(PdfContentByte canvas, float x, float y) {
            float width = mm(size.getWidthMm());
            float height = mm(size.getHeightMm());
            float qrSize = mm(size.getQrMm());
            float scale = size.getQrMm() / LabelSize.LARGE.getQrMm();
            float radius = mm(4);

            canvas.saveState();
            if (palette.background() != null) {
                canvas.setColorFill(palette.background());
                canvas.roundRectangle(x, y, width, height, radius);
                canvas.fill();
            }
            canvas.setColorStroke(CUT_LINE);
            canvas.setLineWidth(0.8f);
            canvas.setLineDash(5, 4, 0);
            canvas.roundRectangle(x, y, width, height, radius);
            canvas.stroke();
            canvas.restoreState();

            float centerX = x + width / 2;
            float top = y + height;
            text(canvas, fonts.bold(), 10 * scale, palette.brand(), "OTOVISER", centerX, top - mm(10 * scale));

            float qrBottom = top - mm(14 * scale) - qrSize;
            if (palette.background() != null) {
                float pad = mm(3 * scale);
                canvas.saveState();
                canvas.setColorFill(Color.WHITE);
                canvas.roundRectangle(centerX - qrSize / 2 - pad, qrBottom - pad, qrSize + 2 * pad, qrSize + 2 * pad, mm(2));
                canvas.fill();
                canvas.restoreState();
            }
            qr.setAbsolutePosition(centerX - qrSize / 2, qrBottom);
            canvas.addImage(qr);

            text(canvas, fonts.bold(), 13 * scale, palette.text(), callToAction, centerX, qrBottom - mm(8 * scale));
            if (plate != null) {
                drawPlate(canvas, plate, centerX, qrBottom - mm(19 * scale), scale);
            }
        }

        private void drawPlate(PdfContentByte canvas, String value, float centerX, float baseline, float scale) {
            float fontSize = 12 * scale;
            float width = fonts.bold().getWidthPoint(value, fontSize) + mm(8 * scale);
            canvas.saveState();
            canvas.setColorStroke(palette.text());
            canvas.setLineWidth(1f);
            canvas.roundRectangle(centerX - width / 2, baseline - mm(2.2f * scale), width, mm(7.5f * scale), mm(1.5f));
            canvas.stroke();
            canvas.restoreState();
            text(canvas, fonts.bold(), fontSize, palette.text(), value, centerX, baseline);
        }
    }

    private record Palette(Color background, Color text, Color brand) {

        Palette(LabelTheme theme) {
            this(theme == LabelTheme.DARK ? INK : null,
                    theme == LabelTheme.DARK ? Color.WHITE : INK,
                    theme == LabelTheme.DARK ? LILAC_LIGHT : LILAC);
        }
    }

    private static void text(PdfContentByte canvas, BaseFont font, float size, Color color, String value,
                             float centerX, float baseline) {
        canvas.beginText();
        canvas.setFontAndSize(font, size);
        canvas.setColorFill(color);
        canvas.showTextAligned(Element.ALIGN_CENTER, value, centerX, baseline, 0);
        canvas.endText();
    }

    private static float mm(float millimetres) {
        return millimetres * 72f / 25.4f;
    }

    private record Fonts(BaseFont regular, BaseFont bold) {
    }
}
