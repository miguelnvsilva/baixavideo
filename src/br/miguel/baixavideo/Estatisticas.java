package br.miguel.baixavideo;

import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.io.OutputStream;
import java.util.*;

/** Roda cada consulta de assets/consultas.sql e desenha o resultado: a primeira coluna e o nome, a ultima e o valor. */
public class Estatisticas extends Base {
    private static final int MAXIMO = 6;
    private String exportando;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) exportando = b.getString("exportando");
        cabecalho("Estatísticas");
        col.addView(texto("Toque num gráfico para destacar outro valor.", 15, R.color.suave), margem(4));
        Historico banco = Historico.de(this);
        for (String[] q : Comando.consultas(banco.ler("consultas.sql"))) col.addView(quadro(q[0], q[1], banco.consultar(q[1])), margem(14));
        if (prefs.getBoolean("dono", false)) exportar();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("exportando", exportando); }

    private View quadro(String titulo, String consulta, List<String[]> linhas) {
        LinearLayout c = cartao();
        c.setPadding(dp(16), dp(6), dp(16), dp(16));
        LinearLayout topo = new LinearLayout(this);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.setMinimumHeight(dp(48));
        TextView t = texto(titulo, 17, R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        topo.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        final Button verSql = botao("Ver SQL", false);
        verSql.setBackground(null);
        verSql.setTextSize(14);
        verSql.setTextColor(getColor(R.color.grafico));
        verSql.setPadding(dp(12), 0, 0, 0);
        topo.addView(verSql, new LinearLayout.LayoutParams(-2, dp(48)));
        c.addView(topo);

        final LinearLayout detalhe = new LinearLayout(this);
        detalhe.setOrientation(LinearLayout.VERTICAL);
        detalhe.setVisibility(View.GONE);
        TextView sql = texto(consulta, 13, R.color.suave);
        sql.setTypeface(Typeface.MONOSPACE);
        sql.setTextIsSelectable(true);
        detalhe.addView(sql, margem(12));
        verSql.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean abrir = detalhe.getVisibility() == View.GONE;
                detalhe.setVisibility(abrir ? View.VISIBLE : View.GONE);
                verSql.setText(abrir ? "Fechar" : "Ver SQL");
            }
        });

        String coluna = linhas.get(0)[linhas.get(0).length - 1];
        boolean porDia = linhas.get(0)[0].equals("Dia");
        List<String[]> dados = new ArrayList<String[]>(linhas.subList(1, linhas.size()));
        double soma = 0;
        for (String[] l : dados) soma += valor(l);
        if (dados.isEmpty() || porDia && soma == 0) {
            c.addView(texto(porDia ? "Nenhum download nos últimos 14 dias." : "Ainda sem dados.", 15, R.color.suave));
        } else {
            boolean colunas = coluna.equals("Downloads") && !porDia;
            if (!porDia && !colunas) Collections.sort(dados, new Comparator<String[]>() {
                @Override public int compare(String[] x, String[] y) { return Double.compare(valor(y), valor(x)); }
            });
            if (colunas) Collections.sort(dados, new Comparator<String[]>() { // da maior qualidade para a menor
                @Override public int compare(String[] x, String[] y) {
                    List<String> o = Arrays.asList(Comando.QUALIDADES);
                    return o.indexOf(x[0]) - o.indexOf(y[0]);
                }
            });
            // quantidades se somam; porcentagem e tempo medio nao, entao mostra o maior
            boolean somavel = coluna.equals("Downloads") || coluna.startsWith("MB");
            String[] maior = dados.get(0);
            for (String[] l : dados) if (valor(l) > valor(maior)) maior = l;
            TextView grande = texto(somavel ? comUnidade(coluna.equals("Downloads") ? String.valueOf(Math.round(soma)) : String.format(BR, "%.1f", soma), coluna)
                    : comUnidade(maior[maior.length - 1], coluna), 30, R.color.texto);
            grande.setTypeface(Typeface.DEFAULT_BOLD);
            c.addView(grande);
            c.addView(texto(porDia ? "nos últimos 14 dias" : somavel ? "no total" : valor(maior) == 0 ? "nenhum registro" : "é o maior, em " + nome(maior[0]), 14, R.color.suave));
            int n = porDia ? dados.size() : Math.min(MAXIMO, dados.size());
            String[] nomes = new String[n], textos = new String[n];
            double[] v = new double[n];
            for (int i = 0; i < n; i++) {
                String[] l = dados.get(i);
                nomes[i] = nome(l[0]);
                textos[i] = comUnidade(l[l.length - 1], coluna);
                v[i] = valor(l);
            }
            c.addView(new Grafico(this, porDia ? Grafico.LINHA : colunas ? Grafico.COLUNAS : Grafico.BARRAS, nomes, v, textos, -1), margem(16));
            if (dados.size() > n) c.addView(texto("E mais " + (dados.size() - n) + ". A lista completa está em Ver SQL.", 13, R.color.suave));
            detalhe.addView(tabela(linhas), margem(12));
        }
        c.addView(detalhe);
        return c;
    }

    private static double valor(String[] l) {
        try { return Double.parseDouble(l[l.length - 1].replace(".", "").replace(',', '.')); }
        catch (NumberFormatException vazio) { return 0; }
    }

    private static String comUnidade(String v, String coluna) {
        return coluna.startsWith("%") ? v + "%" : coluna.startsWith("MB") ? v + " MB" : coluna.equals("Segundos") ? v + " s" : v;
    }

    /** Como o valor guardado no banco aparece para a pessoa. */
    private static String nome(String s) {
        String[][] n = {{"max", "Máxima"}, {"mp3", "MP3"}, {"audio", "Áudio"}, {"video", "Vídeo"}, {"outro", "Outro"},
                {"leve", "Leve"}, {"media", "Média"}, {"forte", "Forte"}};
        for (String[] x : n) if (x[0].equals(s)) return x[1];
        return s.matches("\\d+") ? s + "p" : s;
    }

    private View tabela(List<String[]> linhas) {
        TableLayout tab = new TableLayout(this);
        for (int i = 0; i < linhas.size(); i++) {
            TableRow r = new TableRow(this);
            String[] l = linhas.get(i);
            for (int j = 0; j < l.length; j++) {
                TextView c = texto(l[j], i == 0 ? 13 : 15, i == 0 ? R.color.suave : R.color.texto);
                c.setPadding(0, dp(4), j == l.length - 1 ? 0 : dp(12), dp(4));
                if (j > 0) c.setGravity(Gravity.END);
                r.addView(c);
            }
            tab.addView(r);
        }
        tab.setColumnStretchable(0, true);
        tab.setColumnShrinkable(0, true);
        return tab;
    }

    private void exportar() {
        LinearLayout c = cartao();
        c.setPadding(dp(16), dp(14), dp(16), dp(6));
        c.addView(tituloCartao("Exportar para o Power BI"));
        c.addView(texto("Visível apenas no modo dono. Salve os dois arquivos e relacione-os por download_id.", 14, R.color.suave));
        LinearLayout botoes = new LinearLayout(this);
        for (final String[] q : Comando.consultas(Historico.de(this).ler("exportar.sql")))
            acao(botoes, q[0] + ".csv", new Runnable() {
                @Override public void run() {
                    exportando = q[1];
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
                                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, q[0] + ".csv"), 1);
                    } catch (ActivityNotFoundException e) { aviso("Nenhum app de arquivos encontrado"); }
                }
            });
        c.addView(botoes);
        col.addView(c, margem(14));
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (res != RESULT_OK || d == null || d.getData() == null || exportando == null) return;
        final Uri u = d.getData();
        final String sql = exportando;
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() {
            @Override public void run() {
                String m;
                try {
                    OutputStream o = app.getContentResolver().openOutputStream(u, "wt");
                    if (o == null) throw new IOException("não abre");
                    int n = Historico.de(app).exportar(sql, o);
                    m = "Arquivo salvo com " + n + (n == 1 ? " linha" : " linhas");
                } catch (Exception e) {
                    m = "Algo deu errado: " + e.getMessage();
                }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(app, msg, Toast.LENGTH_LONG).show(); } });
            }
        });
    }
}
