package com.wrist.deepseek.util;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;

/** Draws a radical with an overline covering the whole radicand. */
public class SqrtSpan extends ReplacementSpan {
    private final String content;
    private final float pad;
    private final int color;

    public SqrtSpan(String content, float pad, int color) {
        this.content = clean(content);
        this.pad = pad;
        this.color = color;
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\uE001", "").replace("\uE002", "/")
                .replace("\uE003", "").replace("\uE004", "")
                .replace("\uE005", "");
    }

    private TextPaint paintFor(Paint paint) {
        TextPaint tp = new TextPaint(paint);
        tp.setTextSize(paint.getTextSize());
        tp.setStyle(Paint.Style.FILL);
        if (color != 0) tp.setColor(color);
        return tp;
    }

    @Override
    public int getSize(Paint paint, CharSequence text, int start, int end,
                       Paint.FontMetricsInt fm) {
        TextPaint tp = paintFor(paint);
        float w = tp.measureText("√") + tp.measureText(content) + pad * 2;
        Paint.FontMetrics f = tp.getFontMetrics();
        if (fm != null) {
            fm.ascent = (int) Math.floor(f.ascent) - 1;
            fm.descent = (int) Math.ceil(f.descent);
            fm.top = fm.ascent;
            fm.bottom = fm.descent;
        }
        return (int) Math.ceil(w);
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int start, int end,
                     float x, int top, int y, int bottom, Paint paint) {
        TextPaint tp = paintFor(paint);
        float radicalW = tp.measureText("√");
        float contentX = x + pad + radicalW;
        canvas.drawText("√", x + pad, y, tp);
        canvas.drawText(content, contentX, y, tp);

        Paint line = new Paint(tp);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.2f, tp.getTextSize() * 0.08f));
        float lineY = y + tp.getFontMetrics().ascent + 1f;
        canvas.drawLine(contentX - radicalW * 0.15f, lineY,
                contentX + tp.measureText(content) + pad * 0.4f, lineY, line);
    }
}
