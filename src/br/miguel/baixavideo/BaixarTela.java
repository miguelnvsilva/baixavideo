package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class BaixarTela extends ComTarefas {
    private EditText campo;
    private Button qual;
    private Mascote play;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Baixar vídeo");
        col.addView(texto("Cole um ou vários links, ou use Compartilhar direto no app do vídeo.", 15, R.color.suave), margem(4));

        play = new Mascote(this);
        col.addView(play, margem(12));
        LinearLayout caixa = new LinearLayout(this);
        caixa.setGravity(Gravity.CENTER_VERTICAL);
        caixa.setBackground(fundo(R.color.cartao, R.color.linha));
        campo = new EditText(this);
        campo.setHint("Cole o link do vídeo");
        campo.setTextColor(getColor(R.color.texto));
        campo.setHintTextColor(getColor(R.color.suave));
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        campo.setMinHeight(dp(52));
        campo.setMaxLines(6);
        campo.setBackground(null);
        campo.setPadding(dp(14), dp(12), dp(4), dp(12));
        caixa.addView(campo, new LinearLayout.LayoutParams(0, -2, 1));
        Button colar = botao("Colar", false);
        colar.setBackground(null);
        colar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
                List<String> novos = new ArrayList<String>();
                for (int i = 0; c != null && i < c.getItemCount(); i++)
                    novos.addAll(Comando.acharLinks(String.valueOf(c.getItemAt(i).coerceToText(BaixarTela.this))));
                if (novos.isEmpty()) { aviso("Nenhum link copiado"); return; }
                // junta com o que ja estava no campo
                novos.addAll(0, Comando.acharLinks(campo.getText().toString()));
                campo.setText(TextUtils.join("\n", Comando.acharLinks(TextUtils.join("\n", novos))));
                campo.setSelection(campo.length());
            }
        });
        caixa.addView(colar, new LinearLayout.LayoutParams(-2, dp(52)));
        col.addView(caixa, margem(12));

        qual = botao("", false);
        qual.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                escolher("Qualidade", Comando.NOMES, qualidade(), new Escolha() {
                    @Override public void feita(int i) { guardarQualidade(i); mostrarQualidade(); }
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

    @Override protected void onResume() { super.onResume(); play.conferir(); mostrarQualidade(); }

    private void mostrarQualidade() { qual.setText(Comando.NOMES[qualidade()]); }

    @Override boolean minha(Tarefa t) { return t.origem == null; }
    @Override void repetir(Tarefa t) {
        List<String> l = new ArrayList<String>();
        l.add(t.url);
        comecar(l);
    }

    /** Veio do menu Compartilhar: ja comeca, na qualidade escolhida. */
    @Override void receber(Intent i) {
        if (i != null && Intent.ACTION_SEND.equals(i.getAction())) baixar(i.getStringExtra(Intent.EXTRA_TEXT));
    }

    private void baixar(String entrada) {
        List<String> links = Comando.acharLinks(entrada);
        if (links.isEmpty()) { aviso("Cole um link que comece com http"); return; }
        for (Tarefa t : Servico.TAREFAS)
            if (t.url != null && !t.acabou())
                for (int i = links.size() - 1; i >= 0; i--) if (Comando.chave(links.get(i)).equals(Comando.chave(t.url))) links.remove(i);
        if (links.isEmpty()) { aviso("Este link já está na fila"); return; }
        conferirRepetidos(links);
    }

    private void conferirRepetidos(final List<String> links) {
        final List<String> novos = new ArrayList<String>();
        List<String[]> antes = Historico.de(this).baixados();
        String quando = null;
        for (String l : links) {
            String achou = null, chave = Comando.chave(l);
            for (String[] a : antes) if (achou == null && Comando.chave(a[0]).equals(chave)) achou = a[1];
            if (achou == null) novos.add(l); else quando = achou;
        }
        int rep = links.size() - novos.size();
        if (rep == 0) { comecar(links); return; }
        AlertDialog.Builder d = new AlertDialog.Builder(this).setNegativeButton("Cancelar", null);
        if (Mascote.ligado(this)) {
            ImageView v = new ImageView(this);
            v.setImageResource(R.drawable.play_desconfiado);
            v.setPadding(0, dp(8), 0, 0);
            v.setLayoutParams(new FrameLayout.LayoutParams(-1, dp(120)));
            FrameLayout f = new FrameLayout(this);
            f.addView(v);
            d.setView(f);
        }
        if (links.size() == 1) {
            d.setTitle("Vídeo já baixado").setMessage("Você baixou este vídeo em " + quando.substring(8, 10) + "/" + quando.substring(5, 7) + " às " + quando.substring(11, 16) + ".");
        } else {
            d.setTitle("Links repetidos").setMessage((rep == 1 ? "1 dos " : rep + " dos ") + links.size() + " links já foram baixados.");
            if (!novos.isEmpty()) d.setNeutralButton("Apenas os novos", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface x, int w) { comecar(novos); }
            });
        }
        d.setPositiveButton(links.size() == 1 ? "Baixar de novo" : "Baixar todos", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int w) { comecar(links); }
        }).show();
    }

    private void comecar(final List<String> links) {
        if (!permissoes(new Runnable() { @Override public void run() { comecar(links); } })) return;
        for (String l : links) Servico.baixar(this, l, Comando.QUALIDADES[qualidade()]);
        if (links.size() > 1) aviso(links.size() + " vídeos na fila");
        campo.setText("");
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0);
        desenhar();
    }
}
