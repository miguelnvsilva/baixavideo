package br.miguel.baixavideo;

import android.os.Bundle;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Modo dono: confere o banco e resume as falhas deste celular. Consultas em assets/saude.sql. */
public class SaudeTela extends Base {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Saúde do banco");
        col.addView(texto("Visível apenas no modo dono. Os dados são deste celular.", 15, R.color.suave), margem(4));
        final TextView espera = texto("Conferindo…", 15, R.color.suave);
        col.addView(espera, margem(14));
        final Historico banco = Historico.de(this);
        new Thread() {
            @Override public void run() {
                final List<String> titulos = new ArrayList<String>();
                final List<List<String[]>> tabelas = new ArrayList<List<String[]>>();
                String erro = null;
                try {
                    titulos.add("Conferência");
                    tabelas.add(banco.saude());
                    for (String[] q : Comando.consultas(banco.ler("saude.sql"))) {
                        titulos.add(q[0]);
                        tabelas.add(banco.consultar(q[1]));
                    }
                } catch (RuntimeException e) { erro = "Não foi possível conferir: " + e.getMessage(); }
                final String falha = erro;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (falha != null) { espera.setText(falha); return; }
                        col.removeView(espera);
                        for (int i = 0; i < tabelas.size(); i++) {
                            LinearLayout c = cartao();
                            c.setPadding(dp(16), dp(14), dp(16), dp(14));
                            c.addView(tituloCartao(titulos.get(i)));
                            if (tabelas.get(i).size() < 2) c.addView(texto("Nenhuma falha registrada.", 15, R.color.suave), margem(6));
                            else c.addView(tabela(tabelas.get(i)), margem(6));
                            col.addView(c, margem(14));
                        }
                    }
                });
            }
        }.start();
    }
}
