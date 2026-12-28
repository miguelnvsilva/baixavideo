package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.io.File;

public class AtualizarTela extends Base {
    private TextView status, notas;
    private ProgressBar barra;
    private Button acao;
    private Atualizador.Versao nova;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        cabecalho("Atualizar app");
        col.addView(texto("Versão instalada: " + Atualizador.instalada(this), 15, R.color.suave), margem(4));
        status = texto("", 18, R.color.texto);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(status, margem(24));
        barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        col.addView(barra, margem(8));
        notas = texto("", 15, R.color.suave);
        col.addView(notas, margem(8));
        acao = botao("", true);
        LinearLayout.LayoutParams p = margem(20);
        p.height = dp(52);
        col.addView(acao, p);
        acao.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (nova == null) procurar(); else baixar(); }
        });
        procurar();
    }

    private void estado(String s, int cor, String botao, boolean andando) {
        status.setText(s);
        status.setTextColor(getColor(cor));
        barra.setVisibility(andando ? View.VISIBLE : View.GONE);
        barra.setIndeterminate(andando);
        acao.setVisibility(botao == null ? View.GONE : View.VISIBLE);
        acao.setText(botao);
    }

    private void procurar() {
        nova = null;
        notas.setText("");
        estado("Procurando versão nova…", R.color.texto, null, true);
        final Context app = getApplicationContext();
        new Thread() {
            @Override public void run() {
                try {
                    final Atualizador.Versao v = Atualizador.ultima();
                    runOnUiThread(new Runnable() { @Override public void run() { achou(v); } });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { falhou("Não consegui procurar. Veja a internet.", e, "Tentar de novo"); }
                    });
                }
            }
        }.start();
    }

    private void falhou(String s, Exception e, String botao) {
        estado(s, R.color.erro, botao, false);
        notas.setText(e.getMessage());
    }

    private void achou(Atualizador.Versao v) {
        prefs.edit().putString("ultima", v.nome).putLong("olhou", System.currentTimeMillis()).apply();
        if (!Comando.maisNova(v.nome, Atualizador.instalada(this))) {
            estado("Você já está na versão mais nova.", R.color.texto, "Procurar de novo", false);
        } else if (v.url == null) {
            estado("A versão " + v.nome + " saiu, mas ainda está sem o APK.", R.color.texto, "Procurar de novo", false);
        } else {
            nova = v;
            notas.setText(v.notas);
            estado("Saiu a versão " + v.nome, R.color.texto, String.format(BR, "Baixar e instalar (%.0f MB)", v.tamanho / 1048576.0), false);
        }
    }

    /** O Android pede uma permissao, uma vez so, para este app poder instalar a atualizacao. */
    private boolean podeInstalar() {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { // API 26, por reflexao
            return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(getPackageManager());
        } catch (Exception e) {
            return true;
        }
    }

    private void baixar() {
        for (Tarefa t : Servico.TAREFAS) if (!t.acabou()) { aviso("Espere os downloads terminarem"); return; }
        if (!podeInstalar()) {
            new AlertDialog.Builder(this).setTitle("Falta uma permissão")
                    .setMessage("Na próxima tela, ative a permissão para o BaixaVideo instalar atualizações. Depois volte e toque em Baixar e instalar.")
                    .setPositiveButton("Continuar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            abrir(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + getPackageName())));
                        }
                    }).setNegativeButton("Cancelar", null).show();
            return;
        }
        final Atualizador.Versao v = nova;
        final Context app = getApplicationContext();
        estado("Baixando a versão " + v.nome + "…", R.color.texto, null, true);
        new Thread() {
            @Override public void run() {
                try {
                    File f = Atualizador.baixar(app, v, new Atualizador.Progresso() {
                        @Override public void em(final int pct) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    barra.setIndeterminate(false);
                                    barra.setProgress(pct);
                                    status.setText("Baixando a versão " + v.nome + ": " + pct + "%");
                                }
                            });
                        }
                    });
                    Atualizador.instalar(app, f);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { estado("Confirme a instalação na janela do Android.", R.color.texto, "Tentar de novo", false); }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { falhou("Não consegui atualizar.", e, "Tentar de novo"); } });
                }
            }
        }.start();
    }
}
