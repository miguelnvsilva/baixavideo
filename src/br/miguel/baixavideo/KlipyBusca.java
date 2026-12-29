package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.text.InputType;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Janela de busca do KLIPY. As miniaturas ficam so na memoria e somem ao fechar. */
final class KlipyBusca {
    interface Escolheu { void escolheu(byte[] imagem); }

    private final Base tela;
    private final Escolheu escolheu;
    private final List<Klipy.Item> itens = new ArrayList<Klipy.Item>();
    private final ExecutorService rede = Executors.newFixedThreadPool(4);
    private final LruCache<String, Bitmap> miniaturas = new LruCache<String, Bitmap>(16 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private String chave, tipo = Klipy.FIGURINHAS, busca = "";
    private int pagina, pedido;
    private boolean temMais, carregando;
    private volatile boolean fechou;
    private Dialog janela;
    private EditText campo;
    private TextView recado;
    private Button figurinhas, memes;
    private BaseAdapter grade;

    KlipyBusca(Base tela, Escolheu escolheu) { this.tela = tela; this.escolheu = escolheu; }

    void abrir() {
        chave = tela.prefs.getString("klipy", "");
        if (chave.isEmpty()) pedirChave(""); else montar();
    }

    private void pedirChave(String motivo) {
        final EditText e = new EditText(tela);
        e.setHint("Chave da API");
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        FrameLayout f = new FrameLayout(tela);
        f.setPadding(tela.dp(20), 0, tela.dp(20), 0);
        f.addView(e);
        new AlertDialog.Builder(tela).setTitle("Chave do KLIPY").setMessage(motivo + "A busca precisa de uma chave, que é grátis. Crie em partner.klipy.com, na parte API Keys, e use o botão de copiar de lá: a chave costuma ser comprida.").setView(f)
                .setPositiveButton("Usar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
                    chave = Klipy.limparChave(e.getText().toString());
                    if (chave.isEmpty()) return;
                    tela.prefs.edit().putString("klipy", chave).apply();
                    montar();
                } })
                .setNeutralButton("Abrir o site", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
                    tela.abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://partner.klipy.com/")));
                } }).setNegativeButton("Cancelar", null).show();
    }

    private void montar() {
        janela = new Dialog(tela, R.style.Tema);
        LinearLayout l = new LinearLayout(tela);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(tela.dp(16), tela.dp(12), tela.dp(16), 0);
        l.setBackgroundColor(tela.getColor(R.color.fundo));

        campo = new EditText(tela);
        campo.setHint("Search KLIPY"); // o KLIPY exige este texto, em ingles mesmo
        campo.setSingleLine(true);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        campo.setTextSize(16);
        campo.setTextColor(tela.getColor(R.color.texto));
        campo.setHintTextColor(tela.getColor(R.color.suave));
        campo.setBackground(tela.fundo(R.color.cartao, R.color.linha));
        campo.setPadding(tela.dp(14), 0, tela.dp(14), 0);
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView v, int a, KeyEvent e) {
            if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true;
            busca = campo.getText().toString().trim();
            ((InputMethodManager) tela.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0);
            recomecar();
            return true;
        } });
        l.addView(campo, new LinearLayout.LayoutParams(-1, tela.dp(52)));

        LinearLayout abas = new LinearLayout(tela);
        figurinhas = aba("Figurinhas", Klipy.FIGURINHAS, abas);
        memes = aba("Memes", Klipy.MEMES, abas);
        l.addView(abas, tela.margem(8));
        recado = tela.texto("", 15, R.color.suave);
        recado.setGravity(Gravity.CENTER);
        l.addView(recado, tela.margem(8));

        GridView g = new GridView(tela);
        g.setNumColumns(3);
        g.setVerticalSpacing(tela.dp(8));
        g.setHorizontalSpacing(tela.dp(8));
        g.setAdapter(grade = new Grade());
        g.setOnItemClickListener(new AdapterView.OnItemClickListener() { @Override public void onItemClick(AdapterView<?> a, View v, int i, long id) { escolher(itens.get(i)); } });
        g.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int s) { }
            @Override public void onScroll(AbsListView v, int primeiro, int visiveis, int total) {
                if (total > 0 && primeiro + visiveis >= total - 3 && temMais && !carregando) carregar();
            }
        });
        l.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
        Button trocar = tela.botao("Trocar chave", false);
        trocar.setBackground(null);
        trocar.setTextSize(14);
        trocar.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { trocarChave(""); } });
        l.addView(trocar, new LinearLayout.LayoutParams(-1, tela.dp(48)));
        TextView marca = tela.texto("Powered by KLIPY", 13, R.color.suave);
        marca.setGravity(Gravity.CENTER);
        marca.setPadding(0, tela.dp(8), 0, tela.dp(8));
        l.addView(marca);

        janela.setContentView(l);
        janela.getWindow().setLayout(-1, -1);
        janela.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        janela.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface d) {
            fechou = true;
            rede.shutdown();
            miniaturas.evictAll();
        } });
        janela.show();
        recomecar();
    }

    /** A chave antiga so sai quando a nova entra, a nao ser que o KLIPY tenha recusado. */
    private void trocarChave(String motivo) {
        if (!motivo.isEmpty()) tela.prefs.edit().remove("klipy").apply();
        janela.dismiss();
        new KlipyBusca(tela, escolheu).pedirChave(motivo);
    }

    private Button aba(String nome, final String t, LinearLayout onde) {
        Button b = tela.botao(nome, false);
        b.setBackground(null);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (tipo.equals(t)) return;
            tipo = t;
            recomecar();
        } });
        onde.addView(b, new LinearLayout.LayoutParams(0, tela.dp(48), 1));
        return b;
    }

    private void recomecar() {
        figurinhas.setTextColor(tela.getColor(tipo.equals(Klipy.FIGURINHAS) ? R.color.texto : R.color.suave));
        memes.setTextColor(tela.getColor(tipo.equals(Klipy.MEMES) ? R.color.texto : R.color.suave));
        itens.clear();
        grade.notifyDataSetChanged();
        pagina = 0;
        carregar();
    }

    private void carregar() {
        carregando = true;
        final int meu = ++pedido, qual = pagina + 1;
        final String t = tipo, q = busca;
        if (qual == 1) dizer("Buscando…");
        rede.execute(new Runnable() { @Override public void run() {
            Klipy.Pagina p = null;
            String erro = null;
            try { p = Klipy.buscar(chave, t, q, qual); }
            catch (Exception e) { erro = explicar(e); }
            final Klipy.Pagina veio = p;
            final String falha = erro;
            tela.runOnUiThread(new Runnable() { @Override public void run() {
                if (fechou || meu != pedido) return;
                carregando = false;
                if (veio == null) {
                    temMais = false;
                    dizer(falha);
                    if (falha.contains("chave")) trocarChave(falha + "\n\n");
                    return;
                }
                pagina = qual;
                temMais = veio.temMais && !veio.itens.isEmpty();
                itens.addAll(veio.itens);
                grade.notifyDataSetChanged();
                dizer(itens.isEmpty() ? "Nada encontrado. Tente outra palavra." : null);
            } });
        } });
    }

    private void dizer(String s) {
        recado.setVisibility(s == null ? View.GONE : View.VISIBLE);
        if (s != null) recado.setText(s);
    }

    private static String explicar(Exception e) {
        // so as mensagens escritas em Klipy.java aparecem; as do sistema podem trazer o endereco com a chave
        String m = String.valueOf(e.getMessage());
        return e.getClass() == java.io.IOException.class && (m.contains("KLIPY") || m.startsWith("Muitas") || m.startsWith("Imagem")) ? m
                : "Não consegui falar com o KLIPY. Veja a internet e tente de novo.";
    }

    private void escolher(final Klipy.Item i) {
        dizer("Baixando…");
        final String t = tipo, q = busca;
        rede.execute(new Runnable() { @Override public void run() {
            byte[] b = null;
            String erro = null;
            try { b = Klipy.baixar(i.imagem); } catch (Exception e) { erro = explicar(e); }
            final byte[] imagem = b;
            final String falha = erro;
            tela.runOnUiThread(new Runnable() { @Override public void run() {
                if (fechou) return;
                if (imagem == null) { dizer(falha); return; }
                janela.dismiss();
                escolheu.escolheu(imagem);
            } });
            if (b != null) try { Klipy.usou(chave, t, i.slug, q); } catch (Exception semAviso) { }
        } });
    }

    private final class Grade extends BaseAdapter {
        @Override public int getCount() { return itens.size(); }
        @Override public Object getItem(int i) { return itens.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View v, ViewGroup g) {
            final ImageView m = v != null ? (ImageView) v : new ImageView(tela);
            if (v == null) {
                m.setLayoutParams(new AbsListView.LayoutParams(-1, tela.dp(108)));
                m.setPadding(tela.dp(6), tela.dp(6), tela.dp(6), tela.dp(6));
                m.setBackground(tela.fundo(R.color.cartao, R.color.linha));
            }
            final Klipy.Item t = itens.get(i);
            final String url = t.miniatura;
            m.setContentDescription(t.titulo);
            m.setTag(url);
            Bitmap b = miniaturas.get(url);
            m.setImageBitmap(b);
            if (b == null) rede.execute(new Runnable() { @Override public void run() {
                if (fechou || !url.equals(m.getTag())) return; // ja rolou para longe
                try {
                    byte[] d = Klipy.baixar(url);
                    final Bitmap n = BitmapFactory.decodeByteArray(d, 0, d.length);
                    if (n == null) return;
                    miniaturas.put(url, n);
                    tela.runOnUiThread(new Runnable() { @Override public void run() { if (url.equals(m.getTag())) m.setImageBitmap(n); } });
                } catch (Exception semImagem) { }
            } });
            return m;
        }
    }
}
