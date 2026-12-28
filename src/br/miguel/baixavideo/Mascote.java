package br.miguel.baixavideo;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import java.util.Random;

/** O Play: um gatinho com um balao de fala, que olha sozinho o que esta acontecendo no app. */
final class Mascote extends LinearLayout {
    private static final int DORMINDO = R.drawable.play_dormindo, CORRENDO = R.drawable.play_correndo, FELIZ = R.drawable.play_feliz,
            TRISTE = R.drawable.play_triste, REI = R.drawable.play_rei;
    private static final String[] FALAS = {"Miau!", "Oi! Eu sou o Play.", "Cole um link e eu busco o vídeo.", "Carinho eu aceito. Link também.",
            "Meça suas ações, parça.", "Trabalho em troca de sachê.", "Estou de olho nos seus downloads.", "Aceito doações em sachê.",
            "Tem uma ideia? Conte em Configurações, Sugestão."};
    private final Base tela;
    private final ImageView gato;
    private final TextView balao;
    private ObjectAnimator movimento;
    private int humor;
    private long falaAte;
    private int ultimaFala = -1, hoje, versao = -1;

    private final Runnable olhar = new Runnable() {
        @Override public void run() {
            atualizar();
            postDelayed(this, 700);
        }
    };

    static boolean ligado(Context c) { return c.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("mascote", true); }

    Mascote(Base t) {
        super(t);
        tela = t;
        setGravity(Gravity.CENTER_VERTICAL);
        gato = new ImageView(t);
        addView(gato, new LayoutParams(t.dp(92), t.dp(92)));
        balao = t.texto("", 15, R.color.texto);
        balao.setPadding(t.dp(14), t.dp(10), t.dp(14), t.dp(10));
        balao.setBackground(t.fundo(R.color.cartao, R.color.linha));
        LayoutParams p = new LayoutParams(-2, -2);
        p.leftMargin = t.dp(10);
        addView(balao, p);
        setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { responder(); } });
    }

    /** Chamar no onResume: a pessoa pode ter escondido o mascote ou pode ter virado o dia. */
    void conferir() {
        setVisibility(ligado(tela) ? VISIBLE : GONE);
        versao = -1;
        atualizar();
    }

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(olhar);
        if (v == VISIBLE) { post(olhar); mover(); }
        else if (movimento != null) movimento.cancel();
    }

    private void atualizar() {
        if (getVisibility() != VISIBLE || SystemClock.elapsedRealtime() < falaAte) return;
        if (versao != Historico.versao) {
            versao = Historico.versao;
            hoje = Historico.de(tela).baixadosHoje();
        }
        String ganhou = tela.prefs.getString("ganhou", null);
        int faltam = 0;
        Tarefa ultima = null;
        for (Tarefa t : Servico.TAREFAS) {
            if (!t.acabou()) faltam++;
            else if (t.estado != Tarefa.CANCELADO && (ultima == null || t.id > ultima.id)) ultima = t;
        }
        if (faltam > 0) mostrar(CORRENDO, faltam == 1 ? "Já estou buscando!" : "Faltam " + faltam + ". Estou a caminho!");
        else if (ganhou != null) mostrar(REI, "Conquistamos o ícone " + ganhou + "! Veja em Ícones.");
        else if (ultima != null && ultima.estado == Tarefa.ERRO) mostrar(TRISTE, "Algo deu errado. Vamos tentar de novo?");
        else if (ultima != null) mostrar(FELIZ, "Prontinho!");
        else if (hoje > 0) mostrar(FELIZ, hoje == 1 ? "Já baixamos 1 vídeo hoje!" : "Já baixamos " + hoje + " vídeos hoje!");
        else mostrar(DORMINDO, "Zzz… cole um link para me acordar.");
    }

    private void mostrar(int novo, String fala) {
        if (!fala.contentEquals(balao.getText())) {
            balao.setText(fala);
            setContentDescription("Play, o mascote: " + fala);
        }
        if (novo == humor) return;
        humor = novo;
        gato.setImageResource(novo);
        pular();
        mover();
    }

    private void responder() {
        int n;
        do n = new Random().nextInt(FALAS.length); while (n == ultimaFala);
        ultimaFala = n;
        falaAte = 0;
        if (humor == DORMINDO) mostrar(FELIZ, FALAS[n]); else { mostrar(humor, FALAS[n]); pular(); }
        falaAte = SystemClock.elapsedRealtime() + 3500;
    }

    private void pular() {
        gato.animate().cancel();
        gato.setScaleX(0.85f);
        gato.animate().scaleX(1).setDuration(350).setInterpolator(new OvershootInterpolator(3)).start();
    }

    /** Respira parado, ou balanca quando esta correndo. */
    private void mover() {
        if (movimento != null) movimento.cancel();
        gato.setScaleY(1);
        gato.setTranslationX(0);
        boolean corre = humor == CORRENDO;
        gato.setPivotX(tela.dp(46)); // os pes ficam no lugar
        gato.setPivotY(tela.dp(92));
        movimento = corre ? ObjectAnimator.ofFloat(gato, "translationX", -tela.dp(3), tela.dp(3)) : ObjectAnimator.ofFloat(gato, "scaleY", 1f, 1.035f);
        movimento.setDuration(corre ? 260 : humor == DORMINDO ? 1900 : 1100);
        movimento.setRepeatMode(ValueAnimator.REVERSE);
        movimento.setRepeatCount(ValueAnimator.INFINITE);
        movimento.setInterpolator(new AccelerateDecelerateInterpolator());
        movimento.start();
    }
}
