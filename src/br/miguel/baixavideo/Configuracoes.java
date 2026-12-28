package br.miguel.baixavideo;

import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;

public class Configuracoes extends Base {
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
                    @Override public void feita(int i) { prefs.edit().putInt("qualidade", i).apply(); qual.setText(Comando.NOMES[i]); }
                });
            }
        });
        final TextView motor = linha("Atualizar motor", "Use se um site parar de baixar");
        clique(motor, new Runnable() { @Override public void run() { atualizarMotor(motor); } });
        clique(linha("Código do projeto", "github.com/" + Atualizador.REPO), new Runnable() {
            @Override public void run() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + Atualizador.REPO))); }
        });
        col.addView(texto("BaixaVideo " + Atualizador.instalada(this), 14, R.color.suave), margem(24));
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
