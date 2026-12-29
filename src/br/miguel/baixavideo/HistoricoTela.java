package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.*;
import android.os.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class HistoricoTela extends Base {
    private static final int PAGINA = 30;
    private EditText busca;
    private LinearLayout itens, filtros;
    private String categoria = "";
    private TextView vazio;
    private Button mais, limpar;
    private int limite = PAGINA;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Histórico");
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
            @Override public void afterTextChanged(Editable e) { limite = PAGINA; carregar(); }
        });
        LinearLayout.LayoutParams pb = margem(16);
        pb.height = dp(48);
        col.addView(busca, pb);
        filtros = new LinearLayout(this);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(filtros);
        col.addView(hs, margem(10));
        vazio = texto("", 15, R.color.suave);
        col.addView(vazio, margem(12));
        itens = new LinearLayout(this);
        itens.setOrientation(LinearLayout.VERTICAL);
        col.addView(itens, margem(0));
        mais = botao("Mostrar mais", false);
        mais.setBackground(null);
        mais.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { limite += PAGINA; carregar(); }
        });
        col.addView(mais, margem(4));

        limpar = botao("Limpar histórico", false);
        limpar.setBackground(null);
        limpar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                limpar();
            }
        });
        col.addView(limpar, margem(12));
    }

    @Override protected void onResume() { super.onResume(); carregar(); }

    private void limpar() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(4), dp(20), 0);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Limpar histórico").setView(l).setNegativeButton("Cancelar", null).create();
        opcao(l, d, "Só a lista", "Limpa esta tela e mantém as estatísticas.", R.color.texto, new Runnable() {
            @Override public void run() { Historico.de(HistoricoTela.this).ocultar(0); carregar(); }
        });
        opcao(l, d, "Apagar tudo", "Remove lista, tags e estatísticas. Não pode ser desfeito.", R.color.erro, new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(HistoricoTela.this).setTitle("Apagar tudo?").setMessage("Esta ação não pode ser desfeita.")
                        .setPositiveButton("Apagar", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface x, int y) { Historico.de(HistoricoTela.this).limpar(); carregar(); }
                        }).setNegativeButton("Cancelar", null).show();
            }
        });
        l.addView(texto("Os arquivos continuam no celular.", 14, R.color.suave), margem(12));
        d.show();
    }

    private void opcao(LinearLayout onde, final AlertDialog d, String titulo, String sub, int cor, final Runnable r) {
        LinearLayout c = cartao();
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        c.setBackground(toque(fundo(R.color.fundo, R.color.linha)));
        TextView t = tituloCartao(titulo);
        t.setTextColor(getColor(cor));
        c.addView(t);
        c.addView(texto(sub, 14, R.color.suave));
        c.setFocusable(true);
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); r.run(); } });
        onde.addView(c, margem(12));
    }

    private void carregar() {
        filtrar();
        String q = busca.getText().toString();
        List<Historico.Item> achados = Historico.de(this).buscar(q, categoria, limite + 1);
        boolean temMais = achados.size() > limite;
        if (temMais) achados.remove(limite);
        boolean semNada = achados.isEmpty() && q.trim().isEmpty() && categoria.isEmpty();
        limpar.setVisibility(Historico.de(this).vazio() ? View.GONE : View.VISIBLE);
        busca.setVisibility(semNada ? View.GONE : View.VISIBLE);
        vazio.setText(semNada ? "O que você baixar ou converter aparece aqui." : "Nada encontrado.");
        vazio.setVisibility(achados.isEmpty() ? View.VISIBLE : View.GONE);
        mais.setVisibility(temMais ? View.VISIBLE : View.GONE);
        itens.removeAllViews();
        for (final Historico.Item i : achados) {
            LinearLayout c = cartao();
            c.addView(tituloCartao(i.nome));
            c.setFocusable(true);
            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { informacoes(i); } });
            String tipo = i.video() ? "Vídeo" : "audio".equals(i.tipo) ? "Áudio" : "imagem".equals(i.tipo) ? "Imagem" : "Arquivo";
            c.addView(texto(tipo + String.format(BR, " · %.1f MB · ", i.mb) + dataBr(i.data), 14, R.color.suave));
            if (i.categoria != null) c.addView(texto(i.categoria, 14, R.color.grafico));
            if (!i.tags.isEmpty()) c.addView(texto("Tags: " + i.tags, 14, R.color.destaque));
            LinearLayout botoes = new LinearLayout(this);
            acao(botoes, "Abrir", new Runnable() {
                @Override public void run() { if (existe(i)) ver(i.uri, mime(i)); }
            });
            acao(botoes, "Compartilhar", new Runnable() {
                @Override public void run() {
                    if (existe(i)) compartilhar(i.uri, mime(i));
                }
            });
            acao(botoes, "Mais", new Runnable() { @Override public void run() { menu(i); } });
            c.addView(botoes);
            itens.addView(c, margem(12));
        }
    }

    /** Botoes com as categorias que tem arquivo. */
    private void filtrar() {
        List<String[]> cs = new ArrayList<String[]>();
        cs.add(new String[] {"", "Todas"});
        for (String[] c : Historico.de(this).categorias()) if (!c[2].equals("0")) cs.add(c);
        boolean existe = false;
        for (String[] c : cs) existe |= c[0].equals(categoria);
        if (cs.size() > 1) cs.add(new String[] {"0", "Sem categoria"});
        if (!existe && !(categoria.equals("0") && cs.size() > 1)) categoria = "";
        filtros.removeAllViews();
        if (cs.size() == 1) return;
        for (final String[] c : cs) {
            Button b = botao(c[1], c[0].equals(categoria));
            b.setTextSize(14);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(16), 0, dp(16), 0);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { categoria = c[0]; limite = PAGINA; carregar(); }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44));
            p.rightMargin = dp(8);
            filtros.addView(b, p);
        }
    }

    private void informacoes(Historico.Item i) {
        if (existe(i)) startActivity(new Intent(this, InfoTela.class).putExtra("id", i.id).putExtra("nome", i.nome).putExtra("uri", i.uri.toString())
                .putExtra("link", i.link).putExtra("data", dataBr(i.data)).putExtra("categoria", i.categoria));
    }

    private void menu(final Historico.Item i) {
        final String info = "Informações", mp3 = "Converter em MP3", cortar = "Cortar", comprimir = "Comprimir", melhorar = "Melhorar imagem", colar = "Colocar figurinha", link = "Copiar link", tags = "Editar tags", tirar = "Tirar da lista", apagar = "Apagar arquivo";
        final List<String> op = new ArrayList<String>();
        op.add(info);
        if (i.video()) op.add(mp3);
        if (i.video() || "audio".equals(i.tipo)) op.add(cortar);
        if (i.video()) op.add(comprimir);
        if ("imagem".equals(i.tipo)) { op.add(melhorar); op.add(colar); }
        op.add(tags);
        if (i.link != null) op.add(link);
        op.add(tirar);
        op.add(apagar);
        new AlertDialog.Builder(this).setItems(op.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                String s = op.get(w);
                if (s.equals(mp3) || s.equals(cortar) || s.equals(comprimir) || s.equals(melhorar) || s.equals(colar)) {
                    Class<?> tela = s.equals(mp3) ? ConverterTela.class : s.equals(cortar) ? CortarTela.class : s.equals(melhorar) ? MelhorarTela.class : s.equals(colar) ? ColarTela.class : ComprimirTela.class;
                    if (existe(i)) startActivity(new Intent(HistoricoTela.this, tela).setAction(Intent.ACTION_SEND)
                            .setPackage(getPackageName()).putExtra(Intent.EXTRA_STREAM, i.uri).putExtra(MidiaTela.ORIGEM, i.id));
                } else if (s.equals(info)) {
                    informacoes(i);
                } else if (s.equals(link)) {
                    copiar("link", i.link);
                } else if (s.equals(tags)) {
                    editarTags(i);
                } else if (s.equals(tirar)) {
                    Historico.de(HistoricoTela.this).ocultar(i.id);
                    carregar();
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
        return m != null ? m : i.video() ? "video/*" : "audio".equals(i.tipo) ? "audio/*" : "imagem".equals(i.tipo) ? "image/*" : "*/*";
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
                        Historico.de(HistoricoTela.this).etiquetar(i.id, Comando.tags(e.getText().toString()));
                        carregar();
                    }
                }).setNegativeButton("Cancelar", null).show();
    }

    private void apagar(final Historico.Item i) {
        new AlertDialog.Builder(this).setTitle("Apagar do celular?").setMessage(i.nome + "\n\nEsta ação não pode ser desfeita.")
                .setPositiveButton("Apagar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            if (i.uri != null) getContentResolver().delete(i.uri, null, null);
                        } catch (RuntimeException e) {
                            aviso("O Android não permitiu. Apague pela galeria.");
                            return;
                        }
                        Historico.de(HistoricoTela.this).remover(i.id);
                        carregar();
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
        new AlertDialog.Builder(this).setTitle("Arquivo não encontrado")
                .setMessage("Ele pode ter sido apagado ou movido. Se ainda estiver na pasta BaixaVideo, toque em Procurar.")
                .setPositiveButton("Procurar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        comMidia(new Runnable() { @Override public void run() { procurar(); } });
                    }
                }).setNeutralButton("Tirar da lista", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { Historico.de(HistoricoTela.this).remover(i.id); carregar(); }
                }).setNegativeButton("Fechar", null).show();
        return false;
    }

    private void procurar() {
        final Context app = getApplicationContext();
        Servico.FILA.execute(new Runnable() {
            @Override public void run() {
                String m;
                try {
                    int n = Historico.de(app).procurarPerdidos();
                    m = n == 0 ? "Todos os arquivos foram encontrados" : n == 1 ? "Falta 1 arquivo, que não está mais no celular" : "Faltam " + n + " arquivos, que não estão mais no celular";
                } catch (RuntimeException e) {
                    m = "Não foi possível procurar: " + e.getMessage();
                }
                final String msg = m;
                runOnUiThread(new Runnable() { @Override public void run() { aviso(msg); carregar(); } });
            }
        });
    }
}
