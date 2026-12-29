package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** Ver e editar os dados de um arquivo do historico. */
public class InfoTela extends Base {
    private static final int PERMITIR = 5;
    private long id;
    private Uri uri;
    private Midia midia;
    private String categoria;
    private EditText nome, titulo, artista, album;
    private TextView resumo, cat;
    private ImageView capa;
    private Button salvar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        id = i.getLongExtra("id", 0);
        uri = Uri.parse(b != null ? b.getString("uri") : i.getStringExtra("uri"));
        categoria = b != null ? b.getString("categoria") : i.getStringExtra("categoria");
        cabecalho("Informações");
        capa = new ImageView(this);
        capa.setBackgroundColor(0xFF000000);
        capa.setVisibility(View.GONE);
        LinearLayout.LayoutParams p = margem(12);
        p.height = dp(180);
        col.addView(capa, p);
        resumo = texto("Lendo o arquivo…", 15, R.color.suave);
        col.addView(resumo, margem(12));
        String link = i.getStringExtra("link");
        col.addView(texto("Salvo em " + i.getStringExtra("data") + (link == null ? "" : " · " + Comando.site(link)), 15, R.color.suave));

        nome = campo("Nome do arquivo", i.getStringExtra("nome"));
        rotulo("Categoria");
        cat = texto("", 16, R.color.texto);
        cat.setPadding(dp(14), dp(14), dp(14), dp(14));
        cat.setBackground(toque(fundo(R.color.cartao, R.color.linha)));
        cat.setFocusable(true);
        cat.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { escolherCategoria(); } });
        col.addView(cat, margem(6));
        mostrarCategoria();
        int antes = col.getChildCount();
        titulo = campo("Título", "");
        artista = campo("Artista ou autor", "");
        album = campo("Álbum", "");
        col.addView(texto("Título, artista e álbum ficam dentro do arquivo. Tocadores de música usam esses dados.", 13, R.color.suave), margem(8));
        String mime = getContentResolver().getType(uri);
        if (mime != null && mime.startsWith("image/")) for (int c = antes; c < col.getChildCount(); c++) col.getChildAt(c).setVisibility(View.GONE);

        salvar = botao("Salvar", true);
        salvar.setEnabled(false);
        salvar.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { salvar(); } });
        p = margem(20);
        p.height = dp(52);
        col.addView(salvar, p);
        ler();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("uri", uri.toString());
        b.putString("categoria", categoria);
    }

    private void rotulo(String s) {
        TextView t = texto(s, 14, R.color.suave);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t, margem(18));
    }

    private EditText campo(String nome, String valor) {
        rotulo(nome);
        EditText e = new EditText(this);
        e.setText(valor);
        e.setTextSize(16);
        e.setTextColor(getColor(R.color.texto));
        e.setSingleLine(true);
        e.setBackground(fundo(R.color.cartao, R.color.linha));
        e.setPadding(dp(14), 0, dp(14), 0);
        e.setContentDescription(nome);
        LinearLayout.LayoutParams p = margem(6);
        p.height = dp(48);
        col.addView(e, p);
        return e;
    }

    private void ler() {
        final Uri u = uri;
        new Thread() {
            @Override public void run() {
                final Midia m = Midia.ler(getApplicationContext(), u);
                Bitmap g = null;
                if (m.imagem()) {
                    try {
                        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                        o.inSampleSize = 1;
                        while (Math.max(m.largura, m.altura) / o.inSampleSize > 1200) o.inSampleSize *= 2;
                        InputStream in = getContentResolver().openInputStream(u);
                        try { g = android.graphics.BitmapFactory.decodeStream(in, null, o); } finally { if (in != null) in.close(); }
                    } catch (Exception semCapa) { }
                } else if (!m.audio()) {
                    MediaMetadataRetriever r = new MediaMetadataRetriever();
                    try {
                        r.setDataSource(getApplicationContext(), u);
                        g = r.getFrameAtTime((long) (m.seg * 1e6 / 3));
                        if (g != null && g.getHeight() > 720)
                            g = Bitmap.createScaledBitmap(g, Math.max(1, g.getWidth() * 720 / g.getHeight()), 720, true);
                    } catch (RuntimeException semCapa) {
                    } finally {
                        try { r.release(); } catch (Exception jaFoi) { }
                    }
                }
                final Bitmap q = g;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        midia = m;
                        resumo.setText(m.resumo());
                        titulo.setText(m.titulo);
                        artista.setText(m.artista);
                        album.setText(m.album);
                        capa.setImageBitmap(q);
                        capa.setVisibility(q == null ? View.GONE : View.VISIBLE);
                        salvar.setEnabled(true);
                    }
                });
            }
        }.start();
    }

    private void mostrarCategoria() { cat.setText(categoria == null ? "Sem categoria" : categoria); }

    private void categorizar(String nova) {
        Historico.de(this).categorizar(id, nova);
        categoria = nova;
        mostrarCategoria();
    }

    private List<String> nomes() {
        List<String> r = new ArrayList<String>();
        for (String[] c : Historico.de(this).categorias()) r.add(c[1]);
        return r;
    }

    private void escolherCategoria() {
        final List<String> op = nomes();
        op.add(0, "Sem categoria");
        op.add("Criar categoria…");
        if (op.size() > 2) op.add("Apagar categoria…");
        new AlertDialog.Builder(this).setTitle("Categoria").setSingleChoiceItems(op.toArray(new String[0]), categoria == null ? 0 : op.indexOf(categoria),
                new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        d.dismiss();
                        if (i == 0) categorizar(null);
                        else if (op.get(i).equals("Criar categoria…")) criar();
                        else if (op.get(i).equals("Apagar categoria…")) apagar();
                        else categorizar(op.get(i));
                    }
                }).setNegativeButton("Cancelar", null).show();
    }

    private void criar() {
        final EditText e = new EditText(this);
        e.setHint("Receitas");
        e.setSingleLine(true);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        f.addView(e);
        new AlertDialog.Builder(this).setTitle("Nova categoria").setView(f).setPositiveButton("Criar", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                String n = e.getText().toString().trim();
                if (n.isEmpty()) { aviso("Escreva um nome"); return; }
                for (String c : nomes()) if (Comando.simples(c).equals(Comando.simples(n))) n = c; // ja existe com outra grafia
                categorizar(n);
            }
        }).setNegativeButton("Cancelar", null).show();
    }

    private void apagar() {
        final List<String> op = nomes();
        new AlertDialog.Builder(this).setTitle("Qual categoria apagar?").setItems(op.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int i) {
                final String n = op.get(i);
                new AlertDialog.Builder(InfoTela.this).setTitle("Apagar a categoria " + n + "?").setMessage("Os arquivos dela continuam no celular, sem categoria.")
                        .setPositiveButton("Apagar", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface x, int w) {
                                Historico.de(InfoTela.this).apagarCategoria(n);
                                if (n.equals(categoria)) categoria = null;
                                mostrarCategoria();
                            }
                        }).setNegativeButton("Cancelar", null).show();
            }
        }).setNegativeButton("Cancelar", null).show();
    }

    private static String de(EditText e) { return e.getText().toString().trim(); }

    private void salvar() {
        final String n = Comando.nomeLimpo(de(nome)), t = de(titulo), ar = de(artista), al = de(album);
        if (n.isEmpty()) { aviso("O arquivo precisa de um nome"); return; }
        int p = midia.nome.lastIndexOf('.');
        final String ext = p < 0 ? "" : midia.nome.substring(p);
        final boolean mudouNome = !(n + ext).equals(midia.nome);
        final boolean mudouDados = !t.equals(midia.titulo) || !ar.equals(midia.artista) || !al.equals(midia.album);
        if (!mudouNome && !mudouDados) { aviso("Nenhuma alteração"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { salvar(); } }) || !podeMexer()) return;
        salvar.setEnabled(false);
        salvar.setText("Salvando…");
        final Uri antes = uri;
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() { // a mesma fila dos downloads, para o arquivo nao mudar no meio de outra tarefa
            @Override public void run() {
                Uri u = antes;
                String erro = null, ficou = midia.nome;
                try {
                    if (mudouDados) u = regravar(app, antes, midia, t, ar, al);
                    if (!u.equals(antes)) Historico.de(app).mudou(id, semExtensao(midia.nome), u, tamanho(app, u));
                    if (mudouNome || mudouDados) ficou = Galeria.renomear(app, u, n + ext); // regravado, pode ter ganhado um (1)
                    Historico.de(app).mudou(id, semExtensao(ficou), u, tamanho(app, u));
                } catch (Exception e) {
                    erro = String.valueOf(e.getMessage() != null ? e.getMessage() : e);
                }
                final String falha = erro;
                final Uri nova = u;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        uri = nova;
                        salvar.setText("Salvar");
                        if (falha != null) {
                            new AlertDialog.Builder(InfoTela.this).setTitle("Nem tudo foi salvo").setMessage(falha).setPositiveButton("Fechar", null).show();
                            ler();
                        } else {
                            aviso("Salvo");
                            finish();
                        }
                    }
                });
            }
        });
    }

    private static String semExtensao(String s) { return s.lastIndexOf('.') > 0 ? s.substring(0, s.lastIndexOf('.')) : s; }

    private static long tamanho(Context c, Uri u) throws IOException { return Long.parseLong(Galeria.coluna(c.getContentResolver(), u, "_size")); }

    /** Cria um arquivo novo com os dados e so depois apaga o antigo: se algo falhar no meio, o original continua inteiro. */
    private static Uri regravar(Context c, Uri u, Midia m, String titulo, String artista, String album) throws Exception {
        File pasta = new File(c.getCacheDir(), "dados");
        Pacote.apagar(pasta);
        pasta.mkdirs();
        try {
            File entrada = new File(pasta, "entrada"), saida = new File(pasta, m.nome);
            InputStream in = c.getContentResolver().openInputStream(u);
            if (in == null) throw new IOException("O arquivo não está mais no celular.");
            Pacote.copiar(in, new FileOutputStream(entrada));
            Motor motor = new Motor(c);
            motor.preparar();
            java.lang.Process p = motor.ffmpeg(Comando.argsDados(entrada.getPath(), saida.getPath(), titulo, artista, album));
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            String l, ultima = "";
            while ((l = r.readLine()) != null) if (!l.trim().isEmpty()) ultima = l;
            if (p.waitFor() != 0 || saida.length() < entrada.length() / 2) throw new IOException("Este tipo de arquivo não aceita esses dados. O original não foi alterado.\n\n" + ultima);
            Uri nova = Galeria.salvar(c, saida, Galeria.mime(saida.getName()));
            if (nova == null) throw new IOException("A galeria não aceitou o arquivo.");
            boolean apagou = false;
            try {
                apagou = c.getContentResolver().delete(u, null, null) > 0;
            } finally {
                if (!apagou) c.getContentResolver().delete(nova, null, null); // sem duplicar
            }
            if (!apagou) throw new IOException("O Android não permitiu substituir o arquivo. O original não foi alterado.");
            return nova;
        } finally {
            Pacote.apagar(pasta);
        }
    }

    /** Arquivo salvo antes de uma reinstalacao nao e mais "do app": o Android precisa perguntar a pessoa. */
    private boolean podeMexer() {
        try {
            getContentResolver().openFileDescriptor(uri, "rw").close();
            return true;
        } catch (SecurityException deOutro) {
            if (Build.VERSION.SDK_INT >= 30) {
                try { // MediaStore.createWriteRequest, API 30
                    PendingIntent p = (PendingIntent) MediaStore.class.getMethod("createWriteRequest", ContentResolver.class, Collection.class)
                            .invoke(null, getContentResolver(), Collections.singletonList(uri));
                    startIntentSenderForResult(p.getIntentSender(), PERMITIR, null, 0, 0, 0);
                    return false;
                } catch (Exception semPedido) { }
            }
            aviso("O Android não permite alterar este arquivo");
        } catch (Exception sumiu) {
            aviso("Não foi possível abrir o arquivo");
        }
        return false;
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (cod == PERMITIR && res == RESULT_OK) salvar();
    }
}
