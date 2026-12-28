package br.miguel.baixavideo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;

public class Configuracoes extends Base {
    private static final int SALVAR = 1, ABRIR = 2;
    /** Formulario do app; o fim preenche a pergunta "Versao do app". */
    private static final String SUGESTOES = "https://docs.google.com/forms/d/e/1FAIpQLSfQUqH5Mz32BFoB2qKBJqwVsSvSNYtPaXTBmRUka3HL8nXCQg/viewform?usp=pp_url&entry.1414314873=";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Configurações");
        final TextView tema = linha("Tema", TEMAS[prefs.getInt("tema", 0)]);
        clique(tema, new Runnable() {
            @Override public void run() {
                escolher("Tema", TEMAS, prefs.getInt("tema", 0), new Escolha() {
                    @Override public void feita(int i) {
                        if (i == prefs.getInt("tema", 0)) return;
                        prefs.edit().putInt("tema", i).apply();
                        recreate();
                    }
                });
            }
        });
        final TextView qual = linha("Qualidade padrão", Comando.NOMES[qualidade()]);
        clique(qual, new Runnable() {
            @Override public void run() {
                escolher("Qualidade padrão", Comando.NOMES, qualidade(), new Escolha() {
                    @Override public void feita(int i) { guardarQualidade(i); qual.setText(Comando.NOMES[i]); }
                });
            }
        });
        final String[] modos = {"Sozinho, no Wi-Fi", "Só quando eu mandar"};
        final TextView atualizar = linha("Atualizar o app", modos[Atualizador.sozinho(this) ? 0 : 1]);
        clique(atualizar, new Runnable() {
            @Override public void run() {
                escolher("Atualizar o app", modos, Atualizador.sozinho(Configuracoes.this) ? 0 : 1, new Escolha() {
                    @Override public void feita(int i) {
                        prefs.edit().putBoolean("sozinho", i == 0).apply();
                        Atualizador.agendar(Configuracoes.this);
                        atualizar.setText(modos[i]);
                    }
                });
            }
        });
        final TextView mascote = linha("Play, o mascote", Mascote.ligado(this) ? "Aparecendo" : "Escondido");
        clique(mascote, new Runnable() {
            @Override public void run() {
                boolean agora = !Mascote.ligado(Configuracoes.this);
                prefs.edit().putBoolean("mascote", agora).apply();
                mascote.setText(agora ? "Aparecendo" : "Escondido");
            }
        });
        final TextView motor = linha("Atualizar motor", "Use se um site parar de baixar");
        clique(motor, new Runnable() { @Override public void run() { atualizarMotor(motor); } });
        clique(linha("Fazer backup", "Salva histórico, tags e estatísticas num arquivo"), new Runnable() {
            @Override public void run() {
                String dia = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                pedirArquivo(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                        .putExtra(Intent.EXTRA_TITLE, "baixavideo-" + dia + ".backup"), SALVAR);
            }
        });
        clique(linha("Restaurar backup", "Troca o histórico atual pelo do arquivo"), new Runnable() {
            @Override public void run() { pedirArquivo(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), ABRIR); }
        });
        clique(linha("Mandar sugestão", "Ideia, problema ou elogio. Não precisa se identificar"), new Runnable() {
            @Override public void run() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(SUGESTOES + Uri.encode(Atualizador.instalada(Configuracoes.this))))); }
        });
        clique(linha("Código do projeto", "github.com/" + Atualizador.REPO), new Runnable() {
            @Override public void run() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + Atualizador.REPO))); }
        });
        col.addView(texto("BaixaVideo " + Atualizador.instalada(this), 14, R.color.suave), margem(24));
    }

    private void pedirArquivo(Intent i, int cod) {
        for (Tarefa t : Servico.TAREFAS) if (!t.acabou()) { aviso("Espere os downloads terminarem"); return; }
        try { startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), cod); }
        catch (ActivityNotFoundException e) { aviso("Nenhum app de arquivos encontrado"); }
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (res != RESULT_OK || d == null || d.getData() == null) return;
        final Uri u = d.getData();
        if (cod == SALVAR) {
            backup(u, true);
        } else if (cod == ABRIR) {
            new AlertDialog.Builder(this).setTitle("Restaurar este backup?")
                    .setMessage("O histórico, as tags e as estatísticas de agora serão substituídos. Os vídeos do celular não mudam. Se o Android pedir acesso aos vídeos, é para achar os arquivos do histórico.")
                    .setPositiveButton("Restaurar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface x, int w) {
                            comMidia(new Runnable() { @Override public void run() { backup(u, false); } });
                        }
                    }).setNegativeButton("Cancelar", null).show();
        }
    }

    /** Usa a fila dos downloads, para nunca mexer no banco enquanto um download grava nele. */
    private void backup(final Uri u, final boolean salvar) {
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() {
            @Override public void run() {
                String m;
                try {
                    if (salvar) {
                        OutputStream o = app.getContentResolver().openOutputStream(u, "wt");
                        if (o == null) throw new IOException("não abre");
                        Historico.de(app).salvarBackup(o);
                    } else {
                        InputStream i = app.getContentResolver().openInputStream(u);
                        if (i == null) throw new IOException("não abre");
                        Historico.de(app).restaurar(i);
                    }
                    m = salvar ? "Backup salvo" : "Backup restaurado";
                } catch (Exception e) {
                    m = "Não deu certo: " + e.getMessage();
                }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(app, msg, Toast.LENGTH_LONG).show(); } });
            }
        });
    }

    private void clique(TextView valor, final Runnable r) {
        ((View) valor.getParent()).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
    }

    /** Devolve o texto do valor, que fica embaixo do titulo. */
    private TextView linha(String titulo, String valor) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.setBackground(toque(fundo(R.color.cartao, R.color.linha)));
        l.setFocusable(true);
        TextView t = texto(titulo, 16, R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);
        TextView v = texto(valor, 14, R.color.suave);
        l.addView(v);
        col.addView(l, margem(12));
        return v;
    }

    private void atualizarMotor(final TextView v) {
        final View l = (View) v.getParent();
        l.setEnabled(false);
        v.setText("Atualizando…");
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() {
            @Override public void run() {
                String m;
                try { m = "Atualizado: yt-dlp " + new Motor(app).atualizar(); }
                catch (Throwable e) { m = "Não consegui atualizar: " + e.getMessage(); }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { l.setEnabled(true); v.setText(msg); } });
            }
        });
    }
}
