package br.miguel.baixavideo;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** A foto com as figurinhas em cima. Um dedo arrasta; dois mudam o tamanho e giram. */
final class Palco extends View {
    /** Posicao e tamanho sao partes da foto (0 a 1), para sair igual na tela e na foto salva. */
    static final class Figura {
        /** original: com o fundo. semFundo: null se nao deu para tirar. */
        Bitmap original, semFundo;
        boolean mostraFundo;
        float x = 0.5f, y = 0.5f, largura = 0.4f, giro;
        Bitmap atual() { return mostraFundo || semFundo == null ? original : semFundo; }
    }

    interface Mudou { void mudou(); }

    final List<Figura> figuras = new ArrayList<Figura>();
    Figura escolhida;
    private final Bitmap foto;
    private final Mudou mudou;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF area = new RectF();
    private final float dp;
    private float ax, ay, dist, ang;
    private boolean apagando;

    Palco(Context c, Bitmap foto, Mudou mudou) {
        super(c);
        this.foto = foto;
        this.mudou = mudou;
        dp = getResources().getDisplayMetrics().density;
        setContentDescription("Foto. Arraste as figurinhas para mudar de lugar e use dois dedos para mudar o tamanho e girar");
    }

    void por(Figura f) {
        // alta demais: diminui, para caber na foto
        float alto = f.largura * f.original.getHeight() / f.original.getWidth() * foto.getWidth() / foto.getHeight();
        if (alto > 0.5f) f.largura *= 0.5f / alto;
        figuras.add(f);
        escolher(f);
    }

    void escolher(Figura f) { escolhida = f; invalidate(); mudou.mudou(); }

    void apagar() { figuras.remove(escolhida); escolher(null); }

    /** Desenha as figurinhas numa area do tamanho w por h. Serve para a tela e para salvar. */
    static void pintar(Canvas c, List<Figura> fs, float w, float h, Paint p) {
        for (Figura f : fs) {
            Bitmap b = f.atual();
            float l = f.largura * w / 2, a = l * b.getHeight() / b.getWidth();
            c.save();
            c.translate(f.x * w, f.y * h);
            c.rotate(f.giro);
            c.drawBitmap(b, null, new RectF(-l, -a, l, a), p);
            c.restore();
        }
    }

    private float meiaLargura(Figura f) { return f.largura * area.width() / 2; }
    private float meiaAltura(Figura f) { return meiaLargura(f) * f.original.getHeight() / f.original.getWidth(); }

    /** Para onde vai um ponto da figurinha, contado do meio dela. */
    private float[] naTela(Figura f, float x, float y) {
        double g = Math.toRadians(f.giro), s = Math.sin(g), c = Math.cos(g);
        return new float[] {(float) (area.left + f.x * area.width() + x * c - y * s), (float) (area.top + f.y * area.height() + x * s + y * c)};
    }

    private boolean dentro(Figura f, float tx, float ty) {
        double g = Math.toRadians(-f.giro), dx = tx - area.left - f.x * area.width(), dy = ty - area.top - f.y * area.height();
        double x = dx * Math.cos(g) - dy * Math.sin(g), y = dx * Math.sin(g) + dy * Math.cos(g);
        return Math.abs(x) <= Math.max(24 * dp, meiaLargura(f)) && Math.abs(y) <= Math.max(24 * dp, meiaAltura(f));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float e = Math.min((float) w / foto.getWidth(), (float) h / foto.getHeight()), l = foto.getWidth() * e, a = foto.getHeight() * e;
        area.set((w - l) / 2, (h - a) / 2, (w + l) / 2, (h + a) / 2);
    }

    @Override protected void onDraw(Canvas c) {
        p.setAlpha(255);
        c.save();
        c.clipRect(area);
        c.drawBitmap(foto, null, area, p);
        c.translate(area.left, area.top);
        pintar(c, figuras, area.width(), area.height(), p);
        c.restore();
        if (escolhida == null) return;
        float l = meiaLargura(escolhida), a = meiaAltura(escolhida);
        p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 2; i++) { // escuro por baixo e claro por cima, para aparecer em qualquer foto
            p.setColor(i == 0 ? 0x99000000 : 0xFFFFFFFF);
            p.setStrokeWidth((i == 0 ? 3 : 1.5f) * dp);
            c.save();
            c.translate(area.left + escolhida.x * area.width(), area.top + escolhida.y * area.height());
            c.rotate(escolhida.giro);
            c.drawRect(-l, -a, l, a, p);
            c.restore();
        }
        float[] x = botaoApagar();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFC62828);
        c.drawCircle(x[0], x[1], 14 * dp, p);
        p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(2 * dp);
        c.drawLine(x[0] - 5 * dp, x[1] - 5 * dp, x[0] + 5 * dp, x[1] + 5 * dp, p);
        c.drawLine(x[0] + 5 * dp, x[1] - 5 * dp, x[0] - 5 * dp, x[1] + 5 * dp, p);
    }

    /** No canto da figurinha, mas sempre dentro da tela. */
    private float[] botaoApagar() {
        float[] c = naTela(escolhida, -meiaLargura(escolhida), -meiaAltura(escolhida));
        c[0] = Math.max(16 * dp, Math.min(getWidth() - 16 * dp, c[0]));
        c[1] = Math.max(16 * dp, Math.min(getHeight() - 16 * dp, c[1]));
        return c;
    }

    /** Guarda o meio dos dedos, a distancia e o angulo entre eles. solto: dedo que acabou de sair, ou -1. */
    private void medir(MotionEvent e, int solto) {
        int[] d = new int[2];
        int n = 0;
        for (int i = 0; i < e.getPointerCount() && n < 2; i++) if (i != solto) d[n++] = i;
        if (n == 0) return;
        ax = e.getX(d[0]);
        ay = e.getY(d[0]);
        dist = 0;
        if (n < 2) return;
        float dx = e.getX(d[1]) - ax, dy = e.getY(d[1]) - ay;
        ax += dx / 2;
        ay += dy / 2;
        dist = (float) Math.hypot(dx, dy);
        ang = (float) Math.toDegrees(Math.atan2(dy, dx));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                apagando = false;
                if (escolhida != null) {
                    float[] x = botaoApagar();
                    apagando = Math.hypot(e.getX() - x[0], e.getY() - x[1]) <= 24 * dp;
                }
                if (!apagando && (escolhida == null || !dentro(escolhida, e.getX(), e.getY()))) {
                    Figura f = null;
                    for (Figura g : figuras) if (dentro(g, e.getX(), e.getY())) f = g;
                    if (f != null) { figuras.remove(f); figuras.add(f); } // vem para a frente
                    if (f != escolhida) escolher(f);
                }
                medir(e, -1);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                apagando = false;
                medir(e, -1);
                break;
            case MotionEvent.ACTION_POINTER_UP:
                medir(e, e.getActionIndex());
                break;
            case MotionEvent.ACTION_MOVE:
                if (escolhida == null || apagando) break;
                float x = ax, y = ay, d = dist, g = ang;
                medir(e, -1);
                escolhida.x = Math.max(0, Math.min(1, escolhida.x + (ax - x) / area.width()));
                escolhida.y = Math.max(0, Math.min(1, escolhida.y + (ay - y) / area.height()));
                if (d > 0 && dist > 0) {
                    escolhida.largura = Math.max(0.05f, Math.min(3, escolhida.largura * dist / d));
                    escolhida.giro = (escolhida.giro + ang - g) % 360;
                }
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
                if (apagando) { float[] b = botaoApagar(); if (Math.hypot(e.getX() - b[0], e.getY() - b[1]) <= 24 * dp) apagar(); }
                else if (escolhida != null) mudou.mudou();
                apagando = false;
        }
        return true;
    }
}
