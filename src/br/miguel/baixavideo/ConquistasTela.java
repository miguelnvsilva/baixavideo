package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class ConquistasTela extends Base {
    /** SHA-256 do codigo que libera tudo. O codigo em si nao fica aqui, porque o projeto e publico. */
    private static final String SEGREDO = "cfd08126654bcf0b19a02072543e1f54ffb7b58b297c138e6220d33cdf026a7a";
    private EditText busca;
    private TextView resumo;
    private LinearLayout grade;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Ícones");
        resumo = texto("", 15, R.color.suave);
        col.addView(resumo, margem(4));
        busca = new EditText(this);
        busca.setHint("Buscar ícone ou raridade");
        busca.setTextColor(getColor(R.color.texto));
        busca.setHintTextColor(getColor(R.color.suave));
        busca.setSingleLine(true);
        busca.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        busca.setBackground(fundo(R.color.cartao, R.color.linha));
        busca.setPadding(dp(14), 0, dp(14), 0);
        busca.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) {
                if (Comando.sha256(Comando.simples(e.toString())).equals(SEGREDO)) {
                    Historico.de(ConquistasTela.this).liberarTudo();
                    prefs.edit().putBoolean("dono", true).apply();
                    Atualizador.agendar(ConquistasTela.this);
                    aviso("Ícones liberados e modo dono ligado!");
                    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(busca.getWindowToken(), 0);
                    e.clear(); // chama este metodo de novo, ja vazio
                } else {
                    mostrar();
                }
            }
        });
        LinearLayout.LayoutParams pb = margem(16);
        pb.height = dp(48);
        col.addView(busca, pb);
        grade = new LinearLayout(this);
        grade.setOrientation(LinearLayout.VERTICAL);
        col.addView(grade, margem(8));
    }

    @Override protected void onResume() { super.onResume(); prefs.edit().remove("ganhou").apply(); mostrar(); }

    private void mostrar() {
        Historico banco = Historico.de(this);
        banco.conferirConquistas();
        List<Historico.Conquista> todas = banco.conquistas();
        int ganhas = 0, atual = Icones.atual(this);
        for (Historico.Conquista c : todas) if (c.ganhou) ganhas++;
        resumo.setText("Você tem " + ganhas + " de " + todas.size() + ". Use o app para liberar os outros.");
        grade.removeAllViews();
        String q = Comando.simples(busca.getText().toString());
        List<Historico.Conquista> vistas = new ArrayList<Historico.Conquista>();
        for (Historico.Conquista c : todas) if (Comando.simples(c.nome + " " + c.raridade).contains(q)) vistas.add(c);
        if (vistas.isEmpty()) grade.addView(texto("Nenhum ícone com esse nome, parça.", 15, R.color.suave), margem(16));
        for (int i = 0; i < vistas.size(); i += 2) {
            LinearLayout l = new LinearLayout(this);
            l.addView(cartao(vistas.get(i), atual), new LinearLayout.LayoutParams(0, -1, 1));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.leftMargin = dp(12);
            l.addView(i + 1 < vistas.size() ? cartao(vistas.get(i + 1), atual) : new View(this), p);
            grade.addView(l, margem(12));
        }
    }

    private View cartao(final Historico.Conquista c, int atual) {
        final int pos = Icones.posicao(c.nome);
        final boolean emUso = pos == atual;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(12), dp(16), dp(12), dp(14));
        l.setBackground(toque(fundo(R.color.cartao, emUso ? R.color.destaque : R.color.linha)));

        FrameLayout f = new FrameLayout(this);
        ImageView arte = new ImageView(this);
        if (pos >= 0) arte.setImageResource(Icones.ARTES[pos]);
        arte.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.24f); }
        });
        arte.setClipToOutline(true);
        f.addView(arte, new FrameLayout.LayoutParams(dp(96), dp(96)));
        if (!c.ganhou) {
            ColorMatrix cinza = new ColorMatrix();
            cinza.setSaturation(0);
            arte.setColorFilter(new ColorMatrixColorFilter(cinza));
            arte.setAlpha(0.3f);
            ImageView cad = new ImageView(this);
            cad.setImageResource(R.drawable.cadeado);
            cad.setColorFilter(getColor(R.color.texto));
            f.addView(cad, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        }
        l.addView(f, new LinearLayout.LayoutParams(dp(96), dp(96)));

        TextView nome = texto(c.nome, 17, R.color.texto);
        nome.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(10);
        l.addView(nome, p);
        TextView rar = texto(c.raridade, 14, cor(c.raridade));
        rar.setTypeface(Typeface.DEFAULT_BOLD);
        rar.setGravity(Gravity.CENTER);
        l.addView(rar);
        String estado = emUso ? "Em uso" : c.ganhou ? "Toque para usar" : c.feito + " de " + c.meta + " " + c.unidade;
        TextView e = texto(estado, 13, R.color.suave);
        e.setGravity(Gravity.CENTER);
        l.addView(e);
        if (!c.ganhou) {
            ProgressBar b = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            b.setMax(c.meta);
            b.setProgress(c.feito);
            l.addView(b, new LinearLayout.LayoutParams(-1, -2));
        }
        l.setContentDescription(c.nome + ", " + c.raridade + ", " + estado);
        l.setFocusable(true);
        l.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (emUso) aviso("Esse já é o ícone do app");
                else if (!c.ganhou) aviso("Faltam " + (c.meta - c.feito) + " " + c.unidade);
                else trocar(c.nome, pos);
            }
        });
        return l;
    }

    private static int cor(String raridade) {
        return raridade.equals("Raro") ? R.color.raro : raridade.equals("Épico") ? R.color.epico
                : raridade.equals("Lendário") ? R.color.lendario : R.color.suave;
    }

    private void trocar(String nome, final int pos) {
        for (Tarefa t : Servico.TAREFAS) if (!t.acabou()) { aviso("Espere os downloads terminarem"); return; }
        new AlertDialog.Builder(this).setTitle("Usar o ícone " + nome + "?")
                .setMessage("O app pode fechar na hora da troca, é normal. Em alguns celulares o ícone muda de lugar na tela inicial.")
                .setPositiveButton("Usar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Icones.usar(ConquistasTela.this, pos);
                        aviso("Pronto! O ícone novo aparece em alguns segundos.");
                        mostrar();
                    }
                }).setNegativeButton("Cancelar", null).show();
    }
}
