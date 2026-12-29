package br.miguel.baixavideo;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Antes de um lado, depois do outro. Arraste para mudar a divisao. */
final class Comparar extends View {
    private final Bitmap antes, depois;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect tudo = new Rect();
    private final float dp;
    private float meio = 0.5f;

    Comparar(Context c, Bitmap antes, Bitmap depois) {
        super(c);
        this.antes = antes;
        this.depois = depois;
        dp = getResources().getDisplayMetrics().density;
        setContentDescription("Comparação da imagem, antes à esquerda e depois à direita");
    }

    @Override protected void onMeasure(int w, int h) { int l = MeasureSpec.getSize(w); setMeasuredDimension(l, l); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float x = w * meio;
        tudo.set(0, 0, w, h);
        c.drawColor(getContext().getColor(R.color.linha));
        c.save();
        c.clipRect(x, 0, w, h);
        c.drawBitmap(depois, null, tudo, p);
        c.restore();
        c.save();
        c.clipRect(0, 0, x, h);
        c.drawBitmap(antes, null, tudo, p);
        c.restore();
        p.setColor(0xFFFFFFFF);
        c.drawRect(x - dp, 0, x + dp, h, p);
        c.drawCircle(x, h / 2f, 14 * dp, p);
        p.setColor(0xFF161618);
        p.setStrokeWidth(2 * dp);
        p.setStyle(Paint.Style.STROKE);
        for (int s = -1; s <= 1; s += 2) {
            c.drawLine(x + s * 8 * dp, h / 2f, x + s * 4 * dp, h / 2f - 4 * dp, p);
            c.drawLine(x + s * 8 * dp, h / 2f, x + s * 4 * dp, h / 2f + 4 * dp, p);
        }
        p.setStyle(Paint.Style.FILL);
        if (x > 80 * dp) etiqueta(c, "Antes", 8 * dp);
        if (w - x > 80 * dp) etiqueta(c, "Depois", -8 * dp);
    }

    /** x negativo conta a partir da direita. */
    private void etiqueta(Canvas c, String s, float x) {
        p.setTextSize(13 * getResources().getDisplayMetrics().scaledDensity);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        float l = p.measureText(s) + 16 * dp, a = p.getTextSize() + 10 * dp, i = x < 0 ? getWidth() + x - l : x;
        p.setColor(0xB3161618);
        c.drawRoundRect(new RectF(i, 8 * dp, i + l, 8 * dp + a), 6 * dp, 6 * dp, p);
        p.setColor(0xFFFFFFFF);
        c.drawText(s, i + 8 * dp, 8 * dp + a - 7.5f * dp, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        meio = Math.max(0, Math.min(1, e.getX() / getWidth()));
        invalidate();
        return true;
    }
}
