package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Tela que mostra downloads ou conversoes em andamento. */
abstract class ComTarefas extends Base {
    private final Handler relogio = new Handler(Looper.getMainLooper());
    private final List<Linha> linhas = new ArrayList<Linha>();
    LinearLayout lista;

    private final Runnable passo = new Runnable() {
        @Override public void run() {
            desenhar();
            relogio.postDelayed(this, 400);
        }
    };

    /** Um cartao da lista. */
    private static final class Linha {
        Tarefa t;
        int estado = -1;
        TextView titulo, status;
        ProgressBar barra;
        LinearLayout botoes, cartao, extra;
    }

    abstract boolean minha(Tarefa t);
    abstract void repetir(Tarefa t);
    abstract void receber(Intent i);

    /** Chamar no fim do onCreate. */
    void pronto(Bundle b) {
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        col.addView(lista, margem(8));
        desenhar();
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) receber(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        receber(i);
    }

    @Override protected void onResume() { super.onResume(); relogio.post(passo); }
    @Override protected void onPause() { relogio.removeCallbacks(passo); super.onPause(); }

    void desenhar() {
        for (int i = Servico.TAREFAS.size() - 1; i >= 0; i--) {
            Tarefa t = Servico.TAREFAS.get(i);
            if (!minha(t)) continue;
            boolean tem = false;
            for (Linha l : linhas) if (l.t == t) tem = true;
            if (!tem) linhas.add(criar(t));
        }
        for (int i = linhas.size() - 1; i >= 0; i--) {
            if (Servico.TAREFAS.contains(linhas.get(i).t)) continue;
            lista.removeView(linhas.get(i).cartao);
            linhas.remove(i);
        }
        for (Linha l : linhas) {
            int e = l.t.estado;
            l.status.setText(l.t.status());
            l.barra.setIndeterminate(e != Tarefa.BAIXANDO || l.t.pct < 0);
            if (l.t.pct >= 0) l.barra.setProgress((int) l.t.pct);
            if (e == l.estado) continue;
            boolean acabavel = l.estado == -1 || l.t.acabou();
            l.estado = e;
            l.titulo.setText(l.t.titulo);
            l.barra.setVisibility(l.t.acabou() ? View.GONE : View.VISIBLE);
            l.status.setTextColor(getColor(e == Tarefa.ERRO ? R.color.erro : R.color.suave));
            if (acabavel) montarBotoes(l);
            if (e == Tarefa.PRONTO && l.t.depois != null) {
                LinearLayout.LayoutParams p = margem(10);
                p.bottomMargin = dp(4);
                l.cartao.addView(new Comparar(this, l.t.antes, l.t.depois), l.cartao.indexOfChild(l.botoes), p);
                l.cartao.addView(texto("Arraste para comparar. É um pedaço ampliado da imagem.", 13, R.color.suave), l.cartao.indexOfChild(l.botoes));
            }
            if (e == Tarefa.PRONTO && l.t.tipo == Tarefa.COMPRIMIR) {
                Grafico g = new Grafico(this, Grafico.BARRAS, new String[] {"Antes", "Depois"}, new double[] {l.t.mbAntes, l.t.mbDepois},
                        new String[] {Comando.mb(l.t.mbAntes), Comando.mb(l.t.mbDepois)}, 1);
                l.cartao.addView(g, l.cartao.indexOfChild(l.botoes), margem(8));
            }
        }
    }

    private Linha criar(Tarefa t) {
        Linha l = new Linha();
        l.t = t;
        LinearLayout c = cartao();
        l.cartao = c;
        l.titulo = tituloCartao("");
        l.status = texto("", 14, R.color.suave);
        l.barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        l.barra.setMax(100);
        l.botoes = new LinearLayout(this);
        c.addView(l.titulo);
        c.addView(l.status);
        c.addView(l.barra);
        c.addView(l.botoes);
        lista.addView(c, 0, margem(12));
        return l;
    }

    private void copiarDiagnostico(Tarefa t) {
        String formato = t.tipo != Tarefa.BAIXAR ? null : "mp3".equals(t.qualidade) ? "Áudio (MP3)" : "imagem".equals(t.qualidade) ? "Imagem" : "Vídeo, " + t.qualidade;
        String acao = new String[] {"Baixar", "Converter em MP3", "Cortar", "Comprimir", "Melhorar imagem"}[t.tipo];
        copiar("diagnóstico", Comando.diagnostico(Atualizador.instalada(this), Build.VERSION.RELEASE, Build.MANUFACTURER + " " + Build.MODEL,
                acao, formato, t.motor, t.url, t.detalhe));
    }

    private void montarBotoes(final Linha l) {
        final Tarefa t = l.t;
        l.botoes.removeAllViews();
        if (l.extra != null) l.cartao.removeView(l.extra);
        l.extra = null;
        if (!t.acabou()) {
            acao(l.botoes, "Cancelar", new Runnable() { @Override public void run() { t.cancelar(); } });
        } else if (t.estado == Tarefa.PRONTO) {
            if (t.uri != null) {
                acao(l.botoes, "Abrir", new Runnable() { @Override public void run() { ver(t.uri, t.mime); } });
                acao(l.botoes, "Compartilhar", new Runnable() { @Override public void run() { compartilhar(t.uri, t.mime); } });
            }
            acao(l.botoes, "Fechar", new Runnable() { @Override public void run() { Servico.TAREFAS.remove(t); desenhar(); } });
            if (t.tipo == Tarefa.BAIXAR && t.uri != null && t.mime.startsWith("image/")) {
                l.extra = new LinearLayout(this);
                acao(l.extra, "Melhorar imagem", new Runnable() { @Override public void run() {
                    startActivity(new Intent(ComTarefas.this, MelhorarTela.class).setAction(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, t.uri));
                } });
                l.cartao.addView(l.extra);
            }
        } else if (t.estado == Tarefa.ERRO || t.estado == Tarefa.CANCELADO) {
            acao(l.botoes, "Tentar de novo", new Runnable() { @Override public void run() {
                Servico.TAREFAS.remove(t);
                repetir(t);
            } });
            acao(l.botoes, "Remover", new Runnable() { @Override public void run() { Servico.TAREFAS.remove(t); desenhar(); } });
            if (t.detalhe != null) acao(l.botoes, "Detalhe", new Runnable() {
                @Override public void run() {
                    new AlertDialog.Builder(ComTarefas.this).setTitle("Detalhe técnico").setMessage(t.detalhe)
                            .setPositiveButton("Copiar", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    copiar("erro", t.detalhe);
                                }
                            }).setNegativeButton("Fechar", null).show();
                }
            });
            if (t.estado == Tarefa.ERRO && t.detalhe != null) {
                l.extra = new LinearLayout(this);
                l.extra.setOrientation(LinearLayout.VERTICAL);
                acao(l.extra, "Copiar diagnóstico", new Runnable() { @Override public void run() { copiarDiagnostico(t); } });
                TextView nota = texto(t.url != null ? "Para enviar a quem cuida do app. Inclui o link e o modelo do celular."
                        : "Para enviar a quem cuida do app. Inclui o modelo do celular.", 13, R.color.suave);
                nota.setPadding(0, 0, 0, dp(8));
                l.extra.addView(nota);
                l.cartao.addView(l.extra);
            }
        }
    }
}
