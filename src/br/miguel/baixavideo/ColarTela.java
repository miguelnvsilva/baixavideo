package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Coloca figurinhas em cima de uma foto. Elas vem do teclado do celular ou da busca no KLIPY. */
public class ColarTela extends Base {
    private static final int LADO = 1024;
    private final ExecutorService fila = Executors.newSingleThreadExecutor();
    private File arquivo;
    private String nome;
    private long origem;
    private Palco palco;
    private TextView recado;
    private Button fundo;
    private CampoFigurinha campo;
    private boolean salvo = true;
    private int fazendo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Colocar figurinha");
        col.addView(texto("Escolha uma foto e coloque figurinhas em cima. O fundo delas sai sozinho, e a foto original não muda.", 15, R.color.suave), margem(4));
        Button e = botao("Escolher foto", true);
        e.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 1); }
            catch (ActivityNotFoundException x) { aviso("Nenhum app de arquivos encontrado"); }
        } });
        LinearLayout.LayoutParams p = margem(20);
        p.height = dp(52);
        col.addView(e, p);
        Intent i = getIntent();
        if (b == null && Intent.ACTION_SEND.equals(i.getAction()) && (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u == null) aviso("Não recebi a foto"); else abrirFoto(u, i.getLongExtra(MidiaTela.ORIGEM, 0));
        }
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (cod == 1 && res == RESULT_OK && d != null && d.getData() != null) abrirFoto(d.getData(), 0);
    }

    @Override protected void onDestroy() {
        fila.shutdown();
        if (arquivo != null) arquivo.delete();
        super.onDestroy();
    }

    private boolean fechada() { return isFinishing() || isDestroyed(); }

    private void abrirFoto(final Uri u, long id) {
        if ("file".equals(u.getScheme())) { aviso("Abra a foto pela galeria"); return; }
        origem = id;
        final ProgressDialog espera = ProgressDialog.show(this, null, "Abrindo a foto…", true, false);
        fila.execute(new Runnable() { @Override public void run() {
            Bitmap b = null;
            String n = null;
            File f = null;
            try {
                n = Midia.ler(ColarTela.this, u).nome;
                f = File.createTempFile("foto", null, getCacheDir());
                InputStream in = getContentResolver().openInputStream(u);
                if (in == null) throw new IOException("não abre");
                Pacote.copiar(in, new FileOutputStream(f));
                b = Imagem.reduzida(f, 3000000);
            } catch (Exception naoAbre) {
            } catch (OutOfMemoryError grande) { }
            final Bitmap foto = b;
            final String nomeFoto = n;
            final File copia = f;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (fechada()) { if (copia != null) copia.delete(); return; }
                espera.dismiss();
                if (foto == null) {
                    if (copia != null) copia.delete();
                    aviso("Não foi possível abrir esta foto");
                    return;
                }
                arquivo = copia;
                nome = nomeFoto;
                montar(foto);
            } });
        } });
    }

    private void montar(Bitmap foto) {
        LinearLayout tudo = new LinearLayout(this);
        tudo.setOrientation(LinearLayout.VERTICAL);
        LinearLayout topo = new LinearLayout(this);
        topo.setPadding(dp(8), dp(4), dp(16), dp(4));
        topo.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton v = new ImageButton(this);
        v.setImageResource(R.drawable.voltar);
        v.setColorFilter(getColor(R.color.texto));
        v.setBackground(null);
        v.setContentDescription("Voltar");
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { onBackPressed(); } });
        topo.addView(v, new LinearLayout.LayoutParams(dp(48), dp(48)));
        topo.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        fundo = botao("Voltar o fundo", false);
        fundo.setBackground(null);
        fundo.setTextSize(15);
        fundo.setVisibility(View.INVISIBLE);
        fundo.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) {
            Palco.Figura f = palco.escolhida;
            if (f == null) return;
            f.mostraFundo = !f.mostraFundo;
            palco.escolher(f);
        } });
        topo.addView(fundo, new LinearLayout.LayoutParams(-2, dp(48)));
        Button s = botao("Salvar", true);
        s.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { salvar(); } });
        topo.addView(s, new LinearLayout.LayoutParams(-2, dp(44)));
        tudo.addView(topo);

        palco = new Palco(this, foto, new Palco.Mudou() { @Override public void mudou() {
            Palco.Figura f = palco.escolhida;
            salvo = false;
            fundo.setVisibility(f != null && f.semFundo != null ? View.VISIBLE : View.INVISIBLE);
            if (f != null) fundo.setText(f.mostraFundo ? "Tirar o fundo" : "Voltar o fundo");
        } });
        tudo.addView(palco, new LinearLayout.LayoutParams(-1, 0, 1));

        recado = texto("Escolha de onde vem a figurinha", 14, R.color.suave);
        recado.setGravity(Gravity.CENTER);
        recado.setPadding(dp(16), dp(8), dp(16), dp(8));
        tudo.addView(recado);

        campo = new CampoFigurinha(this, new CampoFigurinha.Chegou() { @Override public void chegou(InputContentInfo i) { doTeclado(i); } });
        campo.setHint("No teclado, abra as figurinhas ou GIFs");
        campo.setTextSize(15);
        campo.setTextColor(getColor(R.color.texto));
        campo.setHintTextColor(getColor(R.color.suave));
        campo.setBackground(fundo(R.color.cartao, R.color.linha));
        campo.setPadding(dp(14), 0, dp(14), 0);
        campo.setSingleLine(true);
        campo.setVisibility(View.GONE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.setMargins(dp(16), 0, dp(16), dp(8));
        tudo.addView(campo, p);

        LinearLayout baixo = new LinearLayout(this);
        baixo.setPadding(dp(16), 0, dp(16), dp(16));
        Button t = botao("Teclado", false), k = botao("KLIPY", false);
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { abrirTeclado(); } });
        k.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) {
            fecharTeclado();
            new KlipyBusca(ColarTela.this, new KlipyBusca.Escolheu() { @Override public void escolheu(byte[] imagem) { por(imagem); } }).abrir();
        } });
        baixo.addView(t, new LinearLayout.LayoutParams(0, dp(52), 1));
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(52), 1);
        q.leftMargin = dp(12);
        baixo.addView(k, q);
        tudo.addView(baixo);
        setContentView(tudo);
    }

    private void abrirTeclado() {
        if (!CampoFigurinha.funciona()) { aviso("Seu Android não deixa receber figurinha do teclado. Use o KLIPY."); return; }
        campo.setVisibility(View.VISIBLE);
        campo.requestFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(campo, 0);
    }

    private void fecharTeclado() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0);
        campo.setText("");
        campo.setVisibility(View.GONE);
    }

    private void doTeclado(final InputContentInfo i) {
        // alguns teclados chamam fora da thread da tela
        runOnUiThread(new Runnable() { @Override public void run() {
            if (fechada()) { i.releasePermission(); return; }
            fecharTeclado();
            comecou();
            fila.execute(new Runnable() { @Override public void run() {
                byte[] b = null;
                try {
                    InputStream in = getContentResolver().openInputStream(i.getContentUri());
                    ByteArrayOutputStream o = new ByteArrayOutputStream();
                    if (in != null) Pacote.copiar(in, o);
                    b = o.toByteArray();
                } catch (Exception naoAbre) {
                } catch (OutOfMemoryError grande) {
                } finally {
                    try { i.releasePermission(); } catch (RuntimeException jaFoi) { }
                }
                preparar(b);
            } });
        } });
    }

    /** Recebe a figurinha que veio do KLIPY. */
    private void por(final byte[] imagem) {
        if (fechada()) return;
        comecou();
        fila.execute(new Runnable() { @Override public void run() { preparar(imagem); } });
    }

    private void comecou() { fazendo++; recado.setText("Tirando o fundo da figurinha…"); }

    /** Abre a figurinha e tira o fundo. Roda fora da thread da tela. */
    private void preparar(byte[] imagem) {
        Palco.Figura f = null;
        boolean falhou = false;
        try {
            Bitmap b = imagem == null ? null : abrir(imagem);
            if (b != null) {
                f = new Palco.Figura();
                f.original = b;
                try { f.semFundo = Imagem.tirarFundo(this, b); }
                catch (Exception e) { falhou = true; }
            }
        } catch (OutOfMemoryError e) { falhou = f != null; }
        final Palco.Figura pronta = f;
        final boolean comFundo = falhou;
        runOnUiThread(new Runnable() { @Override public void run() {
            if (fechada()) return;
            fazendo--;
            if (pronta != null) palco.por(pronta);
            recado.setText(fazendo > 0 ? "Tirando o fundo da figurinha…"
                    : pronta == null ? "Não foi possível abrir essa figurinha. Tente outra."
                    : comFundo ? "Não deu para tirar o fundo dessa. Ela entrou como veio."
                    : "Um dedo arrasta. Com dois, você muda o tamanho e gira.");
        } });
    }

    /** De um GIF ou figurinha animada, vale o primeiro quadro. */
    private static Bitmap abrir(byte[] d) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(d, 0, d.length, o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / s > LADO) s *= 2;
        o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inSampleSize = s;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    private void salvar() {
        if (fazendo > 0) { aviso("Espere a figurinha ficar pronta"); return; }
        if (palco.figuras.isEmpty()) { aviso("Coloque uma figurinha primeiro"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { salvar(); } })) return;
        fecharTeclado();
        final List<Palco.Figura> fs = new ArrayList<Palco.Figura>(palco.figuras);
        final ProgressDialog espera = ProgressDialog.show(this, null, "Salvando…", true, false);
        fila.execute(new Runnable() { @Override public void run() {
            Uri u = null;
            String mime = null, erro = null;
            File pasta = new File(getCacheDir(), "colando");
            try {
                Bitmap b = null;
                for (long pontos = 16000000; b == null; pontos /= 2) try { b = desenhar(fs, pontos); }
                catch (OutOfMemoryError grande) { if (pontos < 3000000) throw grande; }
                pasta.mkdirs();
                File f = new File(pasta, Comando.nomeSaida(nome, " (figurinha)", b.hasAlpha() ? ".png" : ".jpg"));
                Imagem.salvar(b, f);
                b.recycle();
                mime = Galeria.mime(f.getName());
                u = Galeria.salvar(ColarTela.this, f, mime);
                String n = f.getName();
                try { Historico.de(ColarTela.this).converteu(origem, n.substring(0, n.lastIndexOf('.')), mime, u, f.length(), null, 0); }
                catch (RuntimeException semBanco) { }
            } catch (Exception e) { erro = Comando.explicarArquivo(String.valueOf(e.getMessage()), false);
            } catch (OutOfMemoryError e) { erro = "Faltou memória para salvar esta foto.";
            } finally { Pacote.apagar(pasta); }
            final Uri uri = u;
            final String tipo = mime, falha = erro;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (fechada()) return;
                espera.dismiss();
                salvou(uri, tipo, falha);
            } });
        } });
    }

    private Bitmap desenhar(List<Palco.Figura> fs, long pontos) throws IOException {
        Bitmap b = Imagem.reduzida(arquivo, pontos);
        boolean transparente = b.hasAlpha();
        if (!b.isMutable()) {
            Bitmap c = b.copy(Bitmap.Config.ARGB_8888, true);
            b.recycle();
            if (c == null) throw new OutOfMemoryError();
            b = c;
        }
        Palco.pintar(new Canvas(b), fs, b.getWidth(), b.getHeight(), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        b.setHasAlpha(transparente);
        return b;
    }

    private void salvou(final Uri u, final String mime, String erro) {
        AlertDialog.Builder d = new AlertDialog.Builder(this);
        if (erro != null) { d.setTitle("Não foi possível salvar").setMessage(erro).setPositiveButton("Fechar", null).show(); return; }
        salvo = true;
        d.setTitle("Foto pronta").setMessage("Salva em Pictures/BaixaVideo. A original continua como estava.").setNeutralButton("Continuar", null);
        if (u != null) d.setNegativeButton("Abrir", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { ver(u, mime); } })
                .setPositiveButton("Compartilhar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { compartilhar(u, mime); } });
        d.show();
    }

    @Override public void onBackPressed() {
        if (campo != null && campo.getVisibility() == View.VISIBLE) { fecharTeclado(); return; }
        if (palco == null || salvo || palco.figuras.isEmpty()) { voltar(); return; }
        new AlertDialog.Builder(this).setTitle("Sair sem salvar?").setMessage("As figurinhas que você colocou vão se perder.")
                .setPositiveButton("Sair", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { voltar(); } })
                .setNegativeButton("Ficar", null).show();
    }
}
