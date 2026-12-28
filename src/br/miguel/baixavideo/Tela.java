package br.miguel.baixavideo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Tela extends Activity {
    private final Handler relogio = new Handler(Looper.getMainLooper());
    private final List<Linha> linhas = new ArrayList<Linha>();
    private static final int PAGINA = 30;
    private static final Locale BR = new Locale("pt", "BR");
    private EditText campo, busca;
    private Spinner qualidade;
    private LinearLayout lista, historico, topoHistorico;
    private TextView vazio;
    private Button mais;
    private int limite = PAGINA, versaoVista;
    private Button atualizar;
    private SharedPreferences prefs;
    private Runnable esperandoPermissao;

    private final Runnable passo = new Runnable() {
        @Override public void run() {
            desenhar();
            relogio.postDelayed(this, 400);
        }
    };

    /** Um cartao da lista. */
    private static final class Linha {
        Tarefa t;
        int estado = -1;
        TextView titulo, status;
        ProgressBar barra;
        LinearLayout botoes, cartao;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(24));

        TextView nome = texto("BaixaVideo", 28, R.color.texto);
        nome.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(nome);
        col.addView(texto("Cole o link ou use Compartilhar no TikTok, X, Facebook ou YouTube.", 15, R.color.suave));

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
                        : Comando.acharLink(String.valueOf(c.getItemAt(0).coerceToText(Tela.this)));
                if (l == null) aviso("Não tem link copiado"); else campo.setText(l);
            }
        });
        caixa.addView(colar, new LinearLayout.LayoutParams(-2, dp(52)));
        col.addView(caixa, margem(20));

        LinearLayout linha = new LinearLayout(this);
        qualidade = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, Comando.NOMES);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        qualidade.setAdapter(ad);
        qualidade.setSelection(Math.min(prefs.getInt("qualidade", 0), Comando.NOMES.length - 1));
        qualidade.setContentDescription("Qualidade");
        linha.addView(qualidade, new LinearLayout.LayoutParams(0, dp(52), 1));
        Button baixar = botao("Baixar", true);
        baixar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { baixar(campo.getText().toString()); }
        });
        linha.addView(baixar, new LinearLayout.LayoutParams(0, dp(52), 1));
        col.addView(linha, margem(12));

        Button conv = botao("Converter vídeo do celular em MP3", false);
        conv.setBackground(fundo(R.color.cartao, R.color.linha));
        conv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE);
                try { startActivityForResult(i, 1); }
                catch (ActivityNotFoundException e) { aviso("Nenhum app de arquivos encontrado"); }
            }
        });
        LinearLayout.LayoutParams pc = margem(12);
        pc.height = dp(52);
        col.addView(conv, pc);

        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        col.addView(lista, margem(0));

        topoHistorico = new LinearLayout(this);
        topoHistorico.setGravity(Gravity.CENTER_VERTICAL);
        TextView h = texto("Histórico", 20, R.color.texto);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        topoHistorico.addView(h, new LinearLayout.LayoutParams(0, -2, 1));
        Button est = botao("Estatísticas", false);
        est.setBackground(null);
        est.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(Tela.this, Estatisticas.class)); }
        });
        topoHistorico.addView(est, new LinearLayout.LayoutParams(-2, dp(48)));
        Button limpar = botao("Limpar", false);
        limpar.setBackground(null);
        limpar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(Tela.this).setTitle("Limpar o histórico?")
                        .setMessage("A lista, as tags e as estatísticas são apagadas. Os arquivos continuam no celular.")
                        .setPositiveButton("Limpar", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) { Historico.de(Tela.this).limpar(); desenhar(); }
                        }).setNegativeButton("Cancelar", null).show();
            }
        });
        topoHistorico.addView(limpar, new LinearLayout.LayoutParams(-2, dp(48)));
        col.addView(topoHistorico, margem(20));

        busca = new EditText(this);
        busca.setHint("Buscar por nome, link ou tag");
        busca.setTextColor(getColor(R.color.texto));
        busca.setHintTextColor(getColor(R.color.suave));
        busca.setSingleLine(true);
        busca.setBackground(fundo(R.color.cartao, R.color.linha));
        busca.setPadding(dp(14), 0, dp(14), 0);
        busca.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) { limite = PAGINA; carregarHistorico(); }
        });
        LinearLayout.LayoutParams pb = margem(4);
        pb.height = dp(48);
        col.addView(busca, pb);
        vazio = texto("", 15, R.color.suave);
        col.addView(vazio, margem(12));
        historico = new LinearLayout(this);
        historico.setOrientation(LinearLayout.VERTICAL);
        col.addView(historico, margem(0));
        mais = botao("Mostrar mais", false);
        mais.setBackground(null);
        mais.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { limite += PAGINA; carregarHistorico(); }
        });
        col.addView(mais, margem(4));

        atualizar = botao("Atualizar motor", false);
        atualizar.setBackground(null);
        atualizar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { atualizarMotor(); }
        });
        col.addView(atualizar, margem(12));

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(col);
        setContentView(rolagem);
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) receber(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        receber(i);
    }

    @Override protected void onResume() { super.onResume(); relogio.post(passo); }
    @Override protected void onPause() { relogio.removeCallbacks(passo); super.onPause(); }

    /** Veio do menu Compartilhar: ja comeca, com a ultima qualidade usada. */
    private void receber(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        if (i.getType() != null && i.getType().startsWith("video/")) {
            Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u == null) aviso("Não recebi o vídeo"); else converter(u, 0);
        } else {
            baixar(i.getStringExtra(Intent.EXTRA_TEXT));
        }
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (cod == 1 && res == RESULT_OK && d != null && d.getData() != null) converter(d.getData(), 0);
    }

    private void converter(final Uri u, final long id) {
        if ("file".equals(u.getScheme())) { aviso("Abra o vídeo pela galeria"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { converter(u, id); } })) return;
        String nome = null;
        try {
            Cursor c = getContentResolver().query(u, new String[] {"_display_name"}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) nome = c.getString(0);
                c.close();
            }
        } catch (RuntimeException semNome) { }
        Servico.converter(this, u, nome == null ? "audio.mp4" : nome, id);
        desenhar();
    }

    /** Devolve false se precisou pedir permissao; nesse caso repete a acao depois que voce permitir. */
    private boolean permissoes(Runnable acao) {
        if (Build.VERSION.SDK_INT < 29 && falta("android.permission.WRITE_EXTERNAL_STORAGE")) {
            esperandoPermissao = acao;
            requestPermissions(new String[] {"android.permission.WRITE_EXTERNAL_STORAGE"}, 1);
            return false;
        }
        if (Build.VERSION.SDK_INT >= 33 && falta("android.permission.POST_NOTIFICATIONS") && !prefs.getBoolean("pediu", false)) {
            prefs.edit().putBoolean("pediu", true).apply();
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
        }
        return true;
    }

    private void baixar(String entrada) {
        final String url = Comando.acharLink(entrada);
        if (url == null) { aviso("Cole um link que comece com http"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { baixar(url); } })) return;
        int q = qualidade.getSelectedItemPosition();
        prefs.edit().putInt("qualidade", q).apply();
        Servico.baixar(this, url, Comando.QUALIDADES[q]);
        campo.setText("");
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0);
        desenhar();
    }

    private boolean falta(String p) { return checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int cod, String[] ps, int[] r) {
        if (cod != 1) return;
        Runnable acao = esperandoPermissao;
        esperandoPermissao = null;
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED && acao != null) acao.run();
        else aviso("Sem essa permissão não consigo salvar o vídeo");
    }

    private void atualizarMotor() {
        atualizar.setEnabled(false);
        atualizar.setText("Atualizando…");
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() {
            @Override public void run() {
                String m;
                try { m = "Motor atualizado: " + new Motor(app).atualizar(); }
                catch (Throwable e) { m = "Não consegui atualizar: " + e.getMessage(); }
                final String msg = m;
                relogio.post(new Runnable() {
                    @Override public void run() {
                        atualizar.setEnabled(true);
                        atualizar.setText("Atualizar motor");
                        Toast.makeText(app, msg, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void desenhar() {
        // tarefas novas entram no topo
        for (int i = Servico.TAREFAS.size() - 1; i >= 0; i--) {
            Tarefa t = Servico.TAREFAS.get(i);
            if (t.estado == Tarefa.PRONTO) { Servico.TAREFAS.remove(i); continue; } // ja esta no historico
            boolean tem = false;
            for (Linha l : linhas) if (l.t == t) tem = true;
            if (!tem) linhas.add(criar(t));
        }
        for (int i = linhas.size() - 1; i >= 0; i--) {
            if (Servico.TAREFAS.contains(linhas.get(i).t)) continue;
            lista.removeView(linhas.get(i).cartao);
            linhas.remove(i);
        }
        if (versaoVista != Historico.versao) carregarHistorico();
        for (Linha l : linhas) {
            int e = l.t.estado;
            l.status.setText(l.t.status());
            l.barra.setIndeterminate(e != Tarefa.BAIXANDO || l.t.pct < 0);
            if (l.t.pct >= 0) l.barra.setProgress((int) l.t.pct);
            if (e == l.estado) continue;
            boolean acabavel = l.estado == -1 || l.t.acabou();
            l.estado = e;
            l.titulo.setText(l.t.titulo);
            l.barra.setVisibility(l.t.acabou() ? View.GONE : View.VISIBLE);
            l.status.setTextColor(getColor(e == Tarefa.ERRO ? R.color.erro : R.color.suave));
            if (acabavel) montarBotoes(l);
        }
    }

    private Linha criar(Tarefa t) {
        Linha l = new Linha();
        l.t = t;
        LinearLayout c = cartao();
        l.cartao = c;
        l.titulo = tituloCartao("");
        l.status = texto("", 14, R.color.suave);
        l.barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        l.barra.setMax(100);
        l.botoes = new LinearLayout(this);
        c.addView(l.titulo);
        c.addView(l.status);
        c.addView(l.barra);
        c.addView(l.botoes);
        lista.addView(c, 0, margem(12));
        return l;
    }

    private void montarBotoes(final Linha l) {
        final Tarefa t = l.t;
        l.botoes.removeAllViews();
        if (!t.acabou()) {
            acao(l.botoes, "Cancelar", new Runnable() { @Override public void run() { t.cancelar(); } });
        } else if (t.estado == Tarefa.ERRO || t.estado == Tarefa.CANCELADO) {
            acao(l.botoes, "Tentar de novo", new Runnable() { @Override public void run() {
                Servico.TAREFAS.remove(t);
                if (t.origem != null) converter(t.origem, t.origemId); else baixar(t.url);
            } });
            acao(l.botoes, "Remover", new Runnable() { @Override public void run() { Servico.TAREFAS.remove(t); desenhar(); } });
            if (t.detalhe != null) acao(l.botoes, "Detalhe", new Runnable() {
                @Override public void run() {
                    new AlertDialog.Builder(Tela.this).setTitle("Detalhe técnico").setMessage(t.detalhe)
                            .setPositiveButton("Copiar", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("erro", t.detalhe));
                                }
                            }).setNegativeButton("Fechar", null).show();
                }
            });
        }
    }

    private void acao(LinearLayout onde, String nome, final Runnable r) {
        Button b = botao(nome, false);
        b.setBackground(null);
        b.setPadding(0, 0, dp(20), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        onde.addView(b, new LinearLayout.LayoutParams(-2, dp(48)));
    }

    private LinearLayout cartao() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(6));
        c.setBackground(fundo(R.color.cartao, R.color.linha));
        return c;
    }

    private TextView tituloCartao(String s) {
        TextView t = texto(s, 16, R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private void carregarHistorico() {
        versaoVista = Historico.versao;
        String q = busca.getText().toString();
        List<Historico.Item> itens = Historico.de(this).buscar(q, limite + 1);
        boolean temMais = itens.size() > limite;
        if (temMais) itens.remove(limite);
        boolean semNada = itens.isEmpty() && q.trim().isEmpty();
        topoHistorico.setVisibility(semNada ? View.GONE : View.VISIBLE);
        busca.setVisibility(semNada ? View.GONE : View.VISIBLE);
        vazio.setText(semNada ? "O que você baixar ou converter aparece aqui." : "Nada encontrado.");
        vazio.setVisibility(itens.isEmpty() ? View.VISIBLE : View.GONE);
        mais.setVisibility(temMais ? View.VISIBLE : View.GONE);
        historico.removeAllViews();
        for (final Historico.Item i : itens) {
            LinearLayout c = cartao();
            c.addView(tituloCartao(i.nome));
            String tipo = i.video() ? "Vídeo" : "audio".equals(i.tipo) ? "Áudio" : "Arquivo";
            c.addView(texto(tipo + String.format(BR, " · %.1f MB · ", i.mb) + dataBr(i.data), 14, R.color.suave));
            if (!i.tags.isEmpty()) c.addView(texto("Tags: " + i.tags, 14, R.color.destaque));
            LinearLayout botoes = new LinearLayout(this);
            acao(botoes, "Abrir", new Runnable() {
                @Override public void run() { if (existe(i)) abrir(new Intent(Intent.ACTION_VIEW).setDataAndType(i.uri, mime(i))); }
            });
            acao(botoes, "Compartilhar", new Runnable() {
                @Override public void run() {
                    if (!existe(i)) return;
                    Intent e = new Intent(Intent.ACTION_SEND).setType(mime(i)).putExtra(Intent.EXTRA_STREAM, i.uri);
                    e.setClipData(ClipData.newRawUri("", i.uri));
                    abrir(Intent.createChooser(e.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartilhar"));
                }
            });
            acao(botoes, "Mais", new Runnable() { @Override public void run() { menu(i); } });
            c.addView(botoes);
            historico.addView(c, margem(12));
        }
    }

    private void menu(final Historico.Item i) {
        final String mp3 = "Converter em MP3", link = "Copiar link", tags = "Editar tags", tirar = "Tirar do histórico", apagar = "Apagar arquivo";
        final List<String> op = new ArrayList<String>();
        if (i.video()) op.add(mp3);
        op.add(tags);
        if (i.link != null) op.add(link);
        op.add(tirar);
        op.add(apagar);
        new AlertDialog.Builder(this).setItems(op.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                String s = op.get(w);
                if (s.equals(mp3)) {
                    if (existe(i)) converter(i.uri, i.id);
                } else if (s.equals(link)) {
                    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("link", i.link));
                    aviso("Link copiado");
                } else if (s.equals(tags)) {
                    editarTags(i);
                } else if (s.equals(tirar)) {
                    Historico.de(Tela.this).remover(i.id);
                    desenhar();
                } else {
                    apagar(i);
                }
            }
        }).show();
    }

    private static String dataBr(String d) {
        return d.length() < 16 ? d : d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) + " " + d.substring(11, 16);
    }

    private String mime(Historico.Item i) {
        String m = i.uri == null ? null : getContentResolver().getType(i.uri);
        return m != null ? m : i.video() ? "video/*" : "audio".equals(i.tipo) ? "audio/*" : "*/*";
    }

    private void editarTags(final Historico.Item i) {
        final EditText e = new EditText(this);
        e.setText(i.tags);
        e.setSelection(i.tags.length());
        e.setHint("engraçado, receita");
        e.setSingleLine(true);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        f.addView(e);
        new AlertDialog.Builder(this).setTitle("Tags").setMessage("Separe com vírgula.").setView(f)
                .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Historico.de(Tela.this).etiquetar(i.id, Comando.tags(e.getText().toString()));
                        desenhar();
                    }
                }).setNegativeButton("Cancelar", null).show();
    }

    private void apagar(final Historico.Item i) {
        new AlertDialog.Builder(this).setTitle("Apagar do celular?").setMessage(i.nome + "\n\nNão dá pra desfazer.")
                .setPositiveButton("Apagar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            if (i.uri != null) getContentResolver().delete(i.uri, null, null);
                        } catch (RuntimeException e) {
                            aviso("O Android não deixou. Apague pela galeria.");
                            return;
                        }
                        Historico.de(Tela.this).remover(i.id);
                        desenhar();
                    }
                }).setNegativeButton("Cancelar", null).show();
    }

    /** O arquivo pode ter sido apagado pela galeria. */
    private boolean existe(final Historico.Item i) {
        try {
            if (i.uri != null) {
                getContentResolver().openFileDescriptor(i.uri, "r").close();
                return true;
            }
        } catch (Exception sumiu) { }
        new AlertDialog.Builder(this).setMessage("Esse arquivo não está mais no celular.")
                .setPositiveButton("Tirar do histórico", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { Historico.de(Tela.this).remover(i.id); desenhar(); }
                }).setNegativeButton("Fechar", null).show();
        return false;
    }

    private void abrir(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch (ActivityNotFoundException e) { aviso("Nenhum app abre esse arquivo"); }
    }

    private void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout.LayoutParams margem(int topo) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topo);
        return p;
    }

    private TextView texto(String s, int tamanho, int cor) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamanho);
        t.setTextColor(getColor(cor));
        return t;
    }

    private Button botao(String s, boolean cheio) {
        Button b = new Button(this, null, 0, android.R.style.Widget_Material_Button_Borderless);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(getColor(cheio ? R.color.sobre : R.color.destaque));
        if (cheio) b.setBackground(fundo(R.color.destaque, R.color.destaque));
        return b;
    }

    private GradientDrawable fundo(int cor, int borda) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(cor));
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), getColor(borda));
        return g;
    }
}
