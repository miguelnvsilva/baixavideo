package br.miguel.baixavideo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;

public class Configuracoes extends Base {
    private LinearLayout par;
    private static final int SALVAR = 1, ABRIR = 2;
    /** Formulario do app; o fim preenche a pergunta "Versao do app". */
    private static final String SUGESTOES = "https://docs.google.com/forms/d/e/1FAIpQLSfQUqH5Mz32BFoB2qKBJqwVsSvSNYtPaXTBmRUka3HL8nXCQg/viewform?usp=pp_url&entry.1414314873=";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Configurações");
        final TextView tema = linha(R.drawable.contraste, 2, "Tema", TEMAS[prefs.getInt("tema", 0)]);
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
        final TextView qual = linha(R.drawable.hq, 3, "Qualidade", Comando.NOMES[qualidade()]);
        clique(qual, new Runnable() {
            @Override public void run() {
                escolher("Qualidade padrão", Comando.NOMES, qualidade(), new Escolha() {
                    @Override public void feita(int i) { guardarQualidade(i); qual.setText(Comando.NOMES[i]); }
                });
            }
        });
        final String[] modos = {"Automática, no Wi-Fi", "Manual"};
        final TextView atualizar = linha(R.drawable.renovar, 4, "Atualização", modos[Atualizador.sozinho(this) ? 0 : 1]);
        clique(atualizar, new Runnable() {
            @Override public void run() {
                escolher("Atualização do app", modos, Atualizador.sozinho(Configuracoes.this) ? 0 : 1, new Escolha() {
                    @Override public void feita(int i) {
                        prefs.edit().putBoolean("sozinho", i == 0).apply();
                        Atualizador.agendar(Configuracoes.this);
                        atualizar.setText(modos[i]);
                    }
                });
            }
        });
        final TextView motor = linha(R.drawable.chave, 1, "Atualizar motor", "Se um site falhar");
        clique(motor, new Runnable() { @Override public void run() { atualizarMotor(motor); } });
        clique(linha(R.drawable.salvar, 3, "Fazer backup", "Salvar em arquivo"), new Runnable() {
            @Override public void run() {
                String dia = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                pedirArquivo(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                        .putExtra(Intent.EXTRA_TITLE, "baixavideo-" + dia + ".backup"), SALVAR);
            }
        });
        clique(linha(R.drawable.restaurar, 1, "Restaurar", "Recuperar backup"), new Runnable() {
            @Override public void run() { pedirArquivo(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), ABRIR); }
        });
        final TextView mascote = linha(R.drawable.pata, 2, "Mascote", Mascote.ligado(this) ? "Visível" : "Oculto");
        clique(mascote, new Runnable() {
            @Override public void run() {
                boolean agora = !Mascote.ligado(Configuracoes.this);
                prefs.edit().putBoolean("mascote", agora).apply();
                mascote.setText(agora ? "Visível" : "Oculto");
            }
        });
        clique(linha(R.drawable.figurinha, 3, "Figurinhas", "Play no WhatsApp"), new Runnable() {
            @Override public void run() { ir(FigurinhasTela.class); }
        });
        clique(linha(R.drawable.conversa, 2, "Sugestão", "Envie sua ideia"), new Runnable() {
            @Override public void run() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(SUGESTOES + Uri.encode(Atualizador.instalada(Configuracoes.this))))); }
        });
        clique(linha(R.drawable.codigo, 2, "Código do projeto", "github.com/" + Atualizador.REPO), new Runnable() {
            @Override public void run() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + Atualizador.REPO))); }
        });
        if (Atualizador.dono(this)) {
            clique(linha(R.drawable.grafico, 5, "Painel do app", "Downloads por versão"), new Runnable() {
                @Override public void run() { ir(PainelTela.class); }
            });
            clique(linha(R.drawable.banco, 2, "Saúde do banco", "Conferência e falhas"), new Runnable() {
                @Override public void run() { ir(SaudeTela.class); }
            });
        }
        col.addView(texto("BaixaVideo " + Atualizador.instalada(this), 14, R.color.suave), margem(24));
    }

    private void pedirArquivo(Intent i, int cod) {
        for (Tarefa t : Servico.TAREFAS) if (!t.acabou()) { aviso("Aguarde os downloads terminarem"); return; }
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
                    .setMessage("Seu histórico, tags e estatísticas atuais serão substituídos. Os vídeos do celular não mudam. O acesso aos vídeos serve apenas para localizar os arquivos do histórico.")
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
                    m = "Algo deu errado: " + e.getMessage();
                }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(app, msg, Toast.LENGTH_LONG).show(); } });
            }
        });
    }

    private void clique(TextView valor, final Runnable r) {
        ((View) valor.getParent()).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
    }

    /** Quadrados de dois em dois, como no inicio. Devolve o texto de baixo, que mostra o valor atual. */
    private TextView linha(int icone, int borda, String titulo, String valor) {
        LinearLayout b = bloco(icone, borda, titulo, valor, false);
        b.setPadding(dp(14), dp(12), dp(10), dp(12));
        b.setMinimumHeight(dp(108));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        if (par == null) {
            par = new LinearLayout(this);
            par.addView(b, p);
            col.addView(par, margem(12));
        } else {
            p.leftMargin = dp(12);
            par.addView(b, p);
            par = null;
        }
        return (TextView) b.getChildAt(2);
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
                catch (Throwable e) { m = "Não foi possível atualizar: " + e.getMessage(); }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { l.setEnabled(true); v.setText(msg); } });
            }
        });
    }
}
