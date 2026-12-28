package br.miguel.baixavideo;

import android.content.*;
import android.os.*;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class BaixarTela extends ComTarefas {
    private EditText campo;
    private Button qual;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Baixar vídeo");
        col.addView(texto("Cole o link, ou use Compartilhar direto no app do vídeo.", 15, R.color.suave), margem(4));

        LinearLayout caixa = new LinearLayout(this);
        caixa.setGravity(Gravity.CENTER_VERTICAL);
        caixa.setBackground(fundo(R.color.cartao, R.color.linha));
        campo = new EditText(this);
        campo.setHint("Cole o link do vídeo");
        campo.setTextColor(getColor(R.color.texto));
        campo.setHintTextColor(getColor(R.color.suave));
        campo.setSingleLine(true);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        campo.setBackground(null);
        campo.setPadding(dp(14), 0, dp(4), 0);
        caixa.addView(campo, new LinearLayout.LayoutParams(0, dp(52), 1));
        Button colar = botao("Colar", false);
        colar.setBackground(null);
        colar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
                String l = c == null || c.getItemCount() == 0 ? null
                        : Comando.acharLink(String.valueOf(c.getItemAt(0).coerceToText(BaixarTela.this)));
                if (l == null) aviso("Não tem link copiado"); else campo.setText(l);
            }
        });
        caixa.addView(colar, new LinearLayout.LayoutParams(-2, dp(52)));
        col.addView(caixa, margem(20));

        qual = botao("", false);
        qual.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                escolher("Qualidade", Comando.NOMES, qualidade(), new Escolha() {
                    @Override public void feita(int i) { prefs.edit().putInt("qualidade", i).apply(); mostrarQualidade(); }
                });
            }
        });
        Button baixar = botao("Baixar", true);
        baixar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { baixar(campo.getText().toString()); }
        });
        LinearLayout linha = new LinearLayout(this);
        linha.addView(qual, new LinearLayout.LayoutParams(0, dp(52), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1);
        p.leftMargin = dp(12);
        linha.addView(baixar, p);
        col.addView(linha, margem(12));
        mostrarQualidade();
        pronto(b);
    }

    @Override protected void onResume() { super.onResume(); mostrarQualidade(); }

    private void mostrarQualidade() { qual.setText(Comando.NOMES[qualidade()]); }

    @Override boolean minha(Tarefa t) { return t.origem == null; }
    @Override void repetir(Tarefa t) { baixar(t.url); }

    /** Veio do menu Compartilhar: ja comeca, na qualidade escolhida. */
    @Override void receber(Intent i) {
        if (i != null && Intent.ACTION_SEND.equals(i.getAction())) baixar(i.getStringExtra(Intent.EXTRA_TEXT));
    }

    private void baixar(String entrada) {
        final String url = Comando.acharLink(entrada);
        if (url == null) { aviso("Cole um link que comece com http"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { baixar(url); } })) return;
        Servico.baixar(this, url, Comando.QUALIDADES[qualidade()]);
        campo.setText("");
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0);
        desenhar();
    }
}
