package br.miguel.baixavideo;

import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Toque no video para tocar o trecho, que se repete. Mexer nas alcas nao para a reproducao. */
public class CortarTela extends MidiaTela {
    private static final double PASSO = 0.1;
    private final Handler relogio = new Handler(Looper.getMainLooper());
    private LinearLayout painel;
    private View explicacao, escolher;
    private Faixa faixa;
    private VideoView tocador;
    private MediaPlayer interno;
    private TextView inicio, fim;
    private ImageView play;
    private Button ok;
    private boolean tocando;
    private long ultimoPulo;

    private final Runnable vigia = new Runnable() {
        @Override public void run() {
            if (!tocando || tocador == null) return;
            // logo depois de um pulo o tocador ainda responde a posicao antiga
            if (tocador.isPlaying() && SystemClock.elapsedRealtime() - ultimoPulo > 300) {
                double agora = tocador.getCurrentPosition() / 1000.0;
                if (agora >= faixa.b) irPara(faixa.a); else faixa.agora(agora);
            }
            relogio.postDelayed(this, 40);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Cortar");
        explicacao = texto("Escolha um vídeo ou MP3 e marque o trecho. O original não é alterado.", 15, R.color.suave);
        col.addView(explicacao, margem(4));
        escolher = botaoEscolher("Escolher arquivo", "video/*", "audio/*");
        painel = new LinearLayout(this);
        painel.setOrientation(LinearLayout.VERTICAL);
        col.addView(painel, margem(0));
        pronto(b);
    }

    @Override protected void onPause() {
        pausar();
        interno = null; // ao sair da tela o VideoView solta o tocador; ao voltar, onPrepared entrega outro
        super.onPause();
    }
    @Override protected void onDestroy() { fechar(); super.onDestroy(); }

    @Override boolean minha(Tarefa t) { return t.tipo == Tarefa.CORTAR; }
    @Override void repetir(Tarefa t) { cortar(t.origem, t.titulo, t.origemId, t.qualidade, t.ini, t.fim); }

    private void fechar() {
        relogio.removeCallbacks(vigia);
        tocando = false;
        if (tocador != null) tocador.stopPlayback();
        tocador = null;
        interno = null;
        faixa = null;
        painel.removeAllViews();
        explicacao.setVisibility(View.VISIBLE);
        escolher.setVisibility(View.VISIBLE);
    }

    @Override void escolheu(final Midia m) {
        fechar();
        if (m.seg < 1) { aviso("Não consegui ler a duração desse arquivo"); return; }
        explicacao.setVisibility(View.GONE);
        escolher.setVisibility(View.GONE);

        LinearLayout topo = new LinearLayout(this);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        TextView nome = tituloCartao(m.nome);
        nome.setMaxLines(1);
        topo.addView(nome, new LinearLayout.LayoutParams(0, -2, 1));
        Button trocar = botao("Trocar", false);
        trocar.setBackground(null);
        trocar.setPadding(dp(16), 0, 0, 0);
        trocar.setTextColor(getColor(R.color.grafico));
        trocar.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pausar(); escolher.performClick(); } });
        topo.addView(trocar, new LinearLayout.LayoutParams(-2, dp(48)));
        painel.addView(topo);

        tocador = new VideoView(this);
        final FrameLayout tela = new FrameLayout(this);
        tela.setBackgroundColor(0xFF000000);
        tela.addView(tocador, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        play = new ImageView(this);
        play.setImageResource(R.drawable.play);
        play.setColorFilter(0xFFFFFFFF);
        play.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bola = new GradientDrawable();
        bola.setShape(GradientDrawable.OVAL);
        bola.setColor(0x99000000);
        play.setBackground(bola);
        tela.addView(play, new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER));
        tela.setContentDescription("Tocar ou pausar o trecho");
        tela.setFocusable(true);
        tela.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (tocando) pausar(); else tocar(); }
        });
        LinearLayout.LayoutParams pt = margem(4);
        pt.height = dp(m.audio() ? 104 : m.altura > m.largura ? 320 : 200);
        painel.addView(tela, pt);

        final VideoView este = tocador;
        tocador.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer p) {
                if (este != tocador) return;
                interno = p;
                irPara(faixa.a);
            }
        });
        tocador.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer p) { // o trecho vai ate o fim do arquivo: recomeca
                if (este != tocador || !tocando) return;
                irPara(faixa.a);
                este.start();
            }
        });
        tocador.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer p, int x, int y) { // ainda da para cortar, so sem ver antes
                if (este == tocador) { pausar(); tela.setVisibility(View.GONE); }
                return true;
            }
        });

        faixa = new Faixa(this, m.seg, new Faixa.Mudou() {
            @Override public void pegou(int qual) { if (tocando && tocador != null) tocador.pause(); }
            @Override public void mexeu(int qual, double onde) {
                if (SystemClock.elapsedRealtime() - ultimoPulo > 80) irPara(onde);
                escrever();
            }
            @Override public void soltou(int qual) {
                // no fim, volta um pouco para dar para ver onde o trecho termina
                irPara(!tocando || qual == Faixa.AGULHA ? faixa.onde() : qual == Faixa.COMECO ? faixa.a : Math.max(faixa.a, faixa.b - 1.5));
                if (tocando && tocador != null) tocador.start();
            }
        });
        painel.addView(faixa, margem(10));
        tocador.setVideoURI(m.uri);

        LinearLayout tempos = new LinearLayout(this);
        inicio = ajuste(tempos, "Início", Faixa.COMECO);
        tempos.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        fim = ajuste(tempos, "Fim", Faixa.FIM);
        painel.addView(tempos, margem(6));

        ok = botao("", true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cortar(m.uri, m.nome, m.id, m.audio() ? "audio" : "video", faixa.a, faixa.b); }
        });
        LinearLayout.LayoutParams p = margem(16);
        p.height = dp(52);
        painel.addView(ok, p);
        TextView dica = texto("Arraste as pontas vermelhas para escolher o trecho. Toque no " + (m.audio() ? "play" : "vídeo") + " para ver como fica.", 14, R.color.suave);
        dica.setGravity(Gravity.CENTER);
        painel.addView(dica, margem(10));
        escrever();
        if (!m.audio()) miniaturas(m.uri, faixa);
    }

    private void miniaturas(final Uri u, final Faixa f) {
        final int lado = dp(64);
        new Thread() {
            @Override public void run() {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                try {
                    r.setDataSource(getApplicationContext(), u);
                    for (int i = 0; i < Faixa.QUADROS && f == faixa; i++) {
                        Bitmap g = r.getFrameAtTime((long) ((i + 0.5) * f.total / Faixa.QUADROS * 1e6), MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                        if (g == null) continue;
                        float e = Math.min(1, (float) lado / Math.min(g.getWidth(), g.getHeight()));
                        final Bitmap q = Bitmap.createScaledBitmap(g, Math.max(1, Math.round(g.getWidth() * e)), Math.max(1, Math.round(g.getHeight() * e)), true);
                        if (q != g) g.recycle();
                        final int n = i;
                        runOnUiThread(new Runnable() { @Override public void run() { f.quadro(n, q); } });
                    }
                } catch (RuntimeException semMiniatura) {
                } finally {
                    try { r.release(); } catch (Exception jaFoi) { }
                }
            }
        }.start();
    }

    /** Nome, tempo e os botoes de menos e mais, para acertar com precisao. */
    private TextView ajuste(LinearLayout onde, String nome, int qual) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(fundo(R.color.cartao, R.color.linha));
        c.addView(passo("−", nome + " um pouco antes", qual, -PASSO), new LinearLayout.LayoutParams(dp(44), dp(56)));
        LinearLayout meio = new LinearLayout(this);
        meio.setOrientation(LinearLayout.VERTICAL);
        TextView n = texto(nome, 12, R.color.suave), t = texto("", 16, R.color.texto);
        n.setGravity(Gravity.CENTER);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        meio.addView(n);
        meio.addView(t);
        c.addView(meio, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(passo("+", nome + " um pouco depois", qual, PASSO), new LinearLayout.LayoutParams(dp(44), dp(56)));
        onde.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        return t;
    }

    private Button passo(String s, String descricao, final int qual, final double quanto) {
        Button b = botao(s, false);
        b.setBackground(null);
        b.setTextSize(20);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setContentDescription(descricao);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                double onde = faixa.por(qual, (qual == Faixa.COMECO ? faixa.a : faixa.b) + quanto);
                if (!tocando || qual == Faixa.COMECO) irPara(onde); // tocando, o fim novo vale sem interromper
                escrever();
            }
        });
        return b;
    }

    private void escrever() {
        inicio.setText(Comando.tempo(faixa.a));
        fim.setText(Comando.tempo(faixa.b));
        double d = faixa.b - faixa.a;
        ok.setText("Cortar " + (d < 60 ? String.format(BR, "%.1f segundos", d) : Comando.tempo(d)));
    }

    private void irPara(double seg) {
        if (tocador == null) return;
        ultimoPulo = SystemClock.elapsedRealtime();
        int ms = Math.max(1, (int) (seg * 1000));
        if (Build.VERSION.SDK_INT >= 26 && interno != null) {
            try { // seekTo(ms, SEEK_CLOSEST), API 26: vai ao ponto exato, e nao so ao quadro-chave anterior
                MediaPlayer.class.getMethod("seekTo", long.class, int.class).invoke(interno, (long) ms, 3);
                return;
            } catch (Exception usaOComum) { }
        }
        tocador.seekTo(ms);
    }

    private void tocar() {
        if (tocador == null) return;
        tocando = true;
        play.setVisibility(View.GONE);
        double onde = faixa.onde();
        irPara(onde > faixa.b - 0.3 ? faixa.a : onde);
        tocador.start();
        relogio.removeCallbacks(vigia);
        relogio.post(vigia);
    }

    private void pausar() {
        relogio.removeCallbacks(vigia);
        tocando = false;
        if (tocador == null) return;
        if (tocador.isPlaying()) tocador.pause();
        play.setVisibility(View.VISIBLE);
    }

    private void cortar(final Uri u, final String nome, final long id, final String tipo, final double a, final double b) {
        if (!permissoes(new Runnable() { @Override public void run() { cortar(u, nome, id, tipo, a, b); } })) return;
        fechar();
        Servico.cortar(this, u, nome, id, tipo, a, b);
        desenhar();
    }
}
