package br.miguel.baixavideo;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.List;

/** Roda cada consulta de assets/consultas.sql e mostra o resultado. Toque no titulo para ver o SQL. */
public class Estatisticas extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(24));
        TextView h = texto("Estatísticas", 28, R.color.texto);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(h);
        col.addView(texto("Toque num título para ver a consulta SQL.", 15, R.color.suave));
        Historico banco = Historico.de(this);
        for (String[] q : Comando.consultas(banco.ler("consultas.sql"))) {
            TextView t = texto(q[0], 19, R.color.destaque);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setMinHeight(dp(48));
            t.setGravity(Gravity.BOTTOM);
            t.setPadding(0, dp(20), 0, dp(6));
            col.addView(t);
            final TextView sql = texto(q[1], 13, R.color.suave);
            sql.setTypeface(Typeface.MONOSPACE);
            sql.setTextIsSelectable(true);
            sql.setPadding(0, 0, 0, dp(8));
            sql.setVisibility(View.GONE);
            col.addView(sql);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { sql.setVisibility(sql.getVisibility() == View.GONE ? View.VISIBLE : View.GONE); }
            });
            List<String[]> linhas = banco.consultar(q[1]);
            if (linhas.size() < 2) { col.addView(texto("Ainda sem dados.", 15, R.color.suave)); continue; }
            TableLayout tab = new TableLayout(this);
            for (int i = 0; i < linhas.size(); i++) {
                TableRow r = new TableRow(this);
                String[] l = linhas.get(i);
                for (int j = 0; j < l.length; j++) {
                    TextView c = texto(l[j], i == 0 ? 13 : 16, i == 0 ? R.color.suave : R.color.texto);
                    c.setPadding(0, dp(6), dp(12), dp(6));
                    if (j > 0) c.setGravity(Gravity.END);
                    r.addView(c);
                }
                tab.addView(r);
            }
            tab.setColumnStretchable(0, true);
            tab.setColumnShrinkable(0, true);
            col.addView(tab);
        }
        ScrollView s = new ScrollView(this);
        s.addView(col);
        setContentView(s);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView texto(String s, int tamanho, int cor) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamanho);
        t.setTextColor(getColor(cor));
        return t;
    }
}
