package br.miguel.baixavideo;

import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.*;
import java.util.List;

/** Modo dono: quantas vezes cada versao foi baixada, segundo o GitHub. */
public class PainelTela extends Base {
    private static final int MAXIMO = 8;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Painel do app");
        col.addView(texto("Visível apenas no modo dono.", 15, R.color.suave), margem(4));
        final LinearLayout c = cartao();
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        col.addView(c, margem(14));
        final TextView espera = texto("Buscando no GitHub…", 15, R.color.suave);
        c.addView(espera);
        new Thread() {
            @Override public void run() {
                List<Atualizador.Versao> vs = null;
                String erro = null;
                try { vs = Atualizador.publicas(); } catch (Exception e) { erro = "Não foi possível buscar: " + e.getMessage(); }
                final List<Atualizador.Versao> achadas = vs;
                final String falha = erro;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (achadas == null) espera.setText(falha);
                        else { c.removeAllViews(); mostrar(c, achadas); }
                    }
                });
            }
        }.start();
    }

    private void mostrar(LinearLayout c, List<Atualizador.Versao> vs) {
        c.addView(tituloCartao("Downloads por versão"));
        if (vs.isEmpty()) { c.addView(texto("Nenhuma versão publicada.", 15, R.color.suave)); return; }
        int soma = 0, n = Math.min(MAXIMO, vs.size());
        for (Atualizador.Versao v : vs) soma += v.baixada;
        TextView grande = texto(String.valueOf(soma), 30, R.color.texto);
        grande.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(grande, margem(6));
        c.addView(texto("no total, em " + vs.size() + (vs.size() == 1 ? " versão" : " versões"), 14, R.color.suave));
        String[] nomes = new String[n], textos = new String[n];
        double[] valores = new double[n];
        for (int i = 0; i < n; i++) {
            nomes[i] = vs.get(i).nome;
            valores[i] = vs.get(i).baixada;
            textos[i] = String.valueOf(vs.get(i).baixada);
        }
        c.addView(new Grafico(this, Grafico.BARRAS, nomes, valores, textos, -1), margem(16));
        c.addView(texto("O número é de downloads, não de pessoas: cada atualização e cada repetição conta. As versões de teste ficam de fora.", 13, R.color.suave), margem(12));
    }
}
