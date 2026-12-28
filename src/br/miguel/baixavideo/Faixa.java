package br.miguel.baixavideo;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Linha do tempo com miniaturas e duas alcas, para marcar o comeco e o fim do trecho. */
final class Faixa extends View {
    static final int QUADROS = 8;
    static final int COMECO = 1, FIM = 2, AGULHA = 3;

    interface Mudou {
        void pegou(int qual);
        void mexeu(int qual, double onde);
        void soltou(int qual);
    }

    private static final double MINIMO = 0.5;
    final double total;
    double a, b;
    private double agora;
    private final Mudou aviso;
    private final Bitmap[] quadros = new Bitmap[QUADROS];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Rect corte = new Rect();
    private final float dp;
    private float folga;
    private int pegou;

    Faixa(Context c, double total, Mudou m) {
        super(c);
        this.total = total;
        b = total;
        aviso = m;
        dp = getResources().getDisplayMetrics().density;
    }

    void agora(double s) { agora = s; invalidate(); }
    double onde() { return Math.max(a, Math.min(agora, b)); }
    void quadro(int i, Bitmap q) { quadros[i] = q; invalidate(); }

    /** Muda o comeco ou o fim, sem deixar o trecho curto demais. Devolve onde ficou. */
    double por(int qual, double s) {
        if (qual == COMECO) agora = a = Math.max(0, Math.min(s, b - MINIMO));
        else if (qual == FIM) agora = b = Math.min(total, Math.max(s, a + MINIMO));
        else agora = Math.max(a, Math.min(s, b));
        invalidate();
        return agora;
    }

    private float margem() { return 18 * dp; }
    private float x(double s) { return (float) (margem() + s / total * (getWidth() - 2 * margem())); }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(76 * dp)); }

    private void caixa(Canvas c, float x1, float y1, float x2, float y2, int cor) {
        p.setColor(cor);
        r.set(x1, y1, x2, y2);
        c.drawRect(r, p);
    }

    @Override protected void onDraw(Canvas c) {
        float topo = 8 * dp, base = getHeight() - 8 * dp, x0 = x(0), x1 = x(total), xa = x(a), xb = x(b), l = (x1 - x0) / QUADROS;
        caixa(c, x0, topo, x1, base, getContext().getColor(R.color.trilho));
        for (int i = 0; i < QUADROS; i++) {
            Bitmap q = quadros[i];
            if (q == null) continue;
            // recorta o meio do quadro, sem esticar
            float prop = l / (base - topo);
            int lq = Math.min(q.getWidth(), Math.round(q.getHeight() * prop)), aq = Math.min(q.getHeight(), Math.round(q.getWidth() / prop));
            corte.set((q.getWidth() - lq) / 2, (q.getHeight() - aq) / 2, (q.getWidth() + lq) / 2, (q.getHeight() + aq) / 2);
            r.set(x0 + i * l, topo, x0 + (i + 1) * l, base);
            p.setColor(0xFF000000);
            c.drawBitmap(q, corte, r, p);
        }
        int escuro = getContext().getColor(R.color.fundo) & 0xFFFFFF | 0xB8000000; // o que fica de fora
        caixa(c, x0, topo, xa, base, escuro);
        caixa(c, xb, topo, x1, base, escuro);

        int cor = getContext().getColor(R.color.grafico);
        caixa(c, xa, topo - 3 * dp, xb, topo, cor);
        caixa(c, xa, base, xb, base + 3 * dp, cor);
        alca(c, xa - 16 * dp, xa, topo - 3 * dp, base + 3 * dp, cor, true);
        alca(c, xb, xb + 16 * dp, topo - 3 * dp, base + 3 * dp, cor, false);

        float x = x(Math.max(a, Math.min(agora, b)));
        p.setColor(0xFF000000);
        r.set(x - 2.5f * dp, dp, x + 2.5f * dp, getHeight() - dp);
        c.drawRoundRect(r, 2.5f * dp, 2.5f * dp, p);
        p.setColor(0xFFFFFFFF);
        r.set(x - 1.5f * dp, 2 * dp, x + 1.5f * dp, getHeight() - 2 * dp);
        c.drawRoundRect(r, 1.5f * dp, 1.5f * dp, p);
    }

    /** Alca com uma setinha apontando para fora. */
    private void alca(Canvas c, float x1, float x2, float y1, float y2, int cor, boolean esquerda) {
        p.setColor(cor);
        r.set(x1, y1, x2, y2);
        c.drawRoundRect(r, 5 * dp, 5 * dp, p);
        r.set(esquerda ? (x1 + x2) / 2 : x1, y1, esquerda ? x2 : (x1 + x2) / 2, y2);
        c.drawRect(r, p);
        float x = (x1 + x2) / 2, y = (y1 + y2) / 2, d = (esquerda ? 2 : -2) * dp;
        Path s = new Path();
        s.moveTo(x + d, y - 6 * dp);
        s.lineTo(x - d, y);
        s.lineTo(x + d, y + 6 * dp);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * dp);
        c.drawPath(s, p);
        p.setStyle(Paint.Style.FILL);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                float ca = x(a) - 8 * dp, cb = x(b) + 8 * dp, da = Math.abs(x - ca), db = Math.abs(x - cb);
                // perto de uma alca, pega ela; no resto, anda com a agulha
                pegou = Math.min(da, db) > 24 * dp ? AGULHA : da <= db ? COMECO : FIM;
                folga = pegou == COMECO ? x - x(a) : pegou == FIM ? x - x(b) : 0; // para a alca nao pular ao encostar
                getParent().requestDisallowInterceptTouchEvent(true);
                aviso.pegou(pegou);
                if (pegou == AGULHA) andar(x);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pegou != 0) andar(x);
                return true;
            default:
                int q = pegou;
                pegou = 0;
                if (q != 0) aviso.soltou(q);
                return true;
        }
    }

    private void andar(float x) {
        aviso.mexeu(pegou, por(pegou, (x - folga - margem()) / (getWidth() - 2 * margem()) * total));
    }
}
