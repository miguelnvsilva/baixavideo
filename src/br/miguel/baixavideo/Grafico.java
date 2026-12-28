package br.miguel.baixavideo;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Grafico simples com um valor em destaque. Toque para destacar outro. */
final class Grafico extends View {
    static final int LINHA = 0, COLUNAS = 1, BARRAS = 2;
    private final int tipo;
    private final String[] nomes, textos;
    private final double[] v;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp, sp;
    private double maior;
    private int sel;

    /** destaque: posicao, ou -1 para o maior valor. */
    Grafico(Context c, int tipo, String[] nomes, double[] valores, String[] textos, int destaque) {
        super(c);
        this.tipo = tipo;
        this.nomes = nomes;
        this.textos = textos;
        v = valores;
        dp = getResources().getDisplayMetrics().density;
        sp = getResources().getDisplayMetrics().scaledDensity;
        StringBuilder d = new StringBuilder("Gráfico. ");
        for (int i = 0; i < v.length; i++) {
            if (v[i] > maior) { maior = v[i]; sel = i; }
            d.append(nomes[i]).append(": ").append(textos[i]).append(". ");
        }
        if (destaque >= 0) sel = destaque;
        setContentDescription(d);
    }

    private int cor(int id) { return getContext().getColor(id); }
    private float linha() { return 13 * sp * 1.35f; }
    /** Altura de cada barra deitada com o texto em cima. */
    private float passo() { return linha() + 22 * dp; }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(tipo == BARRAS ? passo() * v.length : 130 * dp + 2 * linha()));
    }

    private void escrever(Canvas c, String s, float x, float base, int cor, boolean forte, Paint.Align onde) {
        t.setTextSize(13 * sp);
        t.setColor(cor(cor));
        t.setTypeface(forte ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setTextAlign(onde);
        c.drawText(s, x, base, t);
    }

    /** Texto centrado em x, sem sair da tela. */
    private void centrado(Canvas c, String s, float x, float base, int cor, boolean forte) {
        t.setTextSize(13 * sp);
        t.setTypeface(forte ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        float m = t.measureText(s) / 2;
        escrever(c, s, Math.max(m, Math.min(getWidth() - m, x)), base, cor, forte, Paint.Align.CENTER);
    }

    private String caber(String s, float largura) {
        t.setTextSize(13 * sp);
        t.setTypeface(Typeface.DEFAULT);
        if (t.measureText(s) <= largura) return s;
        while (s.length() > 1 && t.measureText(s + "…") > largura) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    @Override protected void onDraw(Canvas c) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (tipo == BARRAS) barras(c);
        else if (tipo == COLUNAS) colunas(c);
        else linha(c);
    }

    private void barras(Canvas c) {
        for (int i = 0; i < v.length; i++) {
            float y = i * passo(), fim = getWidth();
            t.setTextSize(13 * sp);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            float valor = t.measureText(textos[i]);
            escrever(c, textos[i], fim, y + 13 * sp, R.color.texto, true, Paint.Align.RIGHT);
            escrever(c, caber(nomes[i], fim - valor - 12 * dp), 0, y + 13 * sp, R.color.suave, false, Paint.Align.LEFT);
            float topo = y + linha();
            p.setColor(cor(R.color.linha));
            r.set(0, topo, fim, topo + 8 * dp);
            c.drawRoundRect(r, 4 * dp, 4 * dp, p);
            if (v[i] <= 0) continue;
            p.setColor(cor(i == sel ? R.color.grafico : R.color.trilho));
            r.set(0, topo, Math.max(8 * dp, (float) (fim * v[i] / maior)), topo + 8 * dp);
            c.drawRoundRect(r, 4 * dp, 4 * dp, p);
        }
    }

    private void colunas(Canvas c) {
        float topo = linha() + 6 * dp, chao = getHeight() - linha() - 6 * dp, vao = (float) getWidth() / v.length, l = Math.min(22 * dp, vao * 0.5f);
        p.setColor(cor(R.color.linha));
        c.drawRect(0, chao, getWidth(), chao + dp, p);
        for (int i = 0; i < v.length; i++) {
            float x = vao * (i + 0.5f), y = maior > 0 ? (float) (chao - (chao - topo) * v[i] / maior) : chao;
            if (v[i] > 0) {
                p.setColor(cor(i == sel ? R.color.grafico : R.color.trilho));
                c.save();
                c.clipRect(x - l, 0, x + l, chao); // so o topo e arredondado
                r.set(x - l / 2, Math.min(y, chao - 3 * dp), x + l / 2, chao + 8 * dp);
                c.drawRoundRect(r, 4 * dp, 4 * dp, p);
                c.restore();
            }
            if (i == sel) centrado(c, textos[i], x, y - 6 * dp, R.color.texto, true);
            centrado(c, caber(nomes[i], vao - 4 * dp), x, getHeight() - 5 * dp, i == sel ? R.color.texto : R.color.suave, i == sel);
        }
    }

    private float px(int i) { return 8 * dp + (getWidth() - 16 * dp) * (v.length > 1 ? (float) i / (v.length - 1) : 0.5f); }

    private void linha(Canvas c) {
        float topo = linha() + 22 * dp, chao = getHeight() - linha() - 8 * dp;
        float[] y = new float[v.length];
        for (int i = 0; i < v.length; i++) y[i] = maior > 0 ? (float) (chao - (chao - topo) * v[i] / maior) : chao;
        Path curva = new Path();
        curva.moveTo(px(0), y[0]);
        for (int i = 1; i < v.length; i++) { // com os apoios na mesma altura dos pontos, a curva nunca passa do valor real
            float m = (px(i - 1) + px(i)) / 2;
            curva.cubicTo(m, y[i - 1], m, y[i], px(i), y[i]);
        }
        Path area = new Path(curva);
        area.lineTo(px(v.length - 1), chao);
        area.lineTo(px(0), chao);
        area.close();
        int cor = cor(R.color.grafico) & 0xFFFFFF;
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(0, topo, 0, chao, 0x59000000 | cor, 0x05000000 | cor, Shader.TileMode.CLAMP));
        c.drawPath(area, p);
        p.setShader(null);
        p.setColor(cor(R.color.linha));
        c.drawRect(px(0), chao, px(v.length - 1), chao + dp, p);
        p.setColor(cor(R.color.grafico));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * dp);
        c.drawPath(curva, p);
        p.setStyle(Paint.Style.FILL);

        float x = px(sel);
        p.setColor(cor(R.color.cartao));
        c.drawCircle(x, y[sel], 7 * dp, p);
        p.setColor(cor(R.color.grafico));
        c.drawCircle(x, y[sel], 5 * dp, p);
        String s = nomes[sel] + ": " + textos[sel];
        t.setTextSize(13 * sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        float m = t.measureText(s) / 2 + 8 * dp, meio = Math.max(m, Math.min(getWidth() - m, x)), b = y[sel] - 14 * dp;
        p.setColor(cor(R.color.linha));
        r.set(meio - m, b - linha() - 2 * dp, meio + m, b);
        c.drawRoundRect(r, 6 * dp, 6 * dp, p);
        escrever(c, s, meio, b - 6 * dp, R.color.texto, true, Paint.Align.CENTER);

        int pulo = Math.max(1, (int) Math.ceil((v.length - 1) / 4.0));
        for (int i = v.length - 1; i >= 0; i -= pulo) centrado(c, nomes[i], px(i), getHeight() - 5 * dp, R.color.suave, false);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_CANCEL) return true;
        int i = tipo == BARRAS ? (int) (e.getY() / passo()) : tipo == COLUNAS ? (int) (e.getX() * v.length / getWidth())
                : Math.round((e.getX() - 8 * dp) / (getWidth() - 16 * dp) * (v.length - 1));
        i = Math.max(0, Math.min(v.length - 1, i));
        if (i != sel) { sel = i; invalidate(); }
        return true;
    }
}
