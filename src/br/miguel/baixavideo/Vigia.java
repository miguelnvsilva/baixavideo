package br.miguel.baixavideo;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.File;

/** O Android chama de tempos em tempos, no Wi-Fi: baixa a versao nova e instala se ninguem estiver usando o app. */
public class Vigia extends JobService {
    private volatile boolean parar;

    @Override public boolean onStartJob(final JobParameters p) {
        parar = false;
        final Context app = getApplicationContext();
        new Thread() {
            @Override public void run() {
                boolean deNovo = false;
                try {
                    final Atualizador.Versao v = Atualizador.ultima(app);
                    final SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
                    prefs.edit().putString("ultima", v.nome).putLong("olhou", System.currentTimeMillis()).apply();
                    // sem o sha nao da para conferir o arquivo; e cada versao so e tentada uma vez, para nao ficar insistindo
                    if (Comando.maisNova(v.nome, Atualizador.instalada(app)) && v.url != null && v.sha != null && !v.nome.equals(prefs.getString("tentou", ""))) {
                        final File f = Atualizador.baixar(app, v, new Atualizador.Progresso() {
                            @Override public void em(int pct) { if (parar) throw new RuntimeException("sem Wi-Fi"); }
                        });
                        prefs.edit().putString("tentou", v.nome).apply();
                        new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() { pronta(app, f); } });
                    }
                } catch (Exception e) {
                    deNovo = true;
                }
                if (!parar) jobFinished(p, deNovo);
            }
        }.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { parar = true; return true; }

    private static void pronta(final Context c, final File f) {
        boolean ocupado = Base.visiveis > 0;
        for (Tarefa t : Servico.TAREFAS) ocupado |= !t.acabou();
        if (ocupado || !Atualizador.podeInstalar(c)) { pedirToque(c); return; }
        new Thread() {
            @Override public void run() {
                try { Atualizador.instalar(c, f); } catch (Exception e) { pedirToque(c); }
            }
        }.start();
    }

    static void pedirToque(Context c) {
        Atualizador.avisar(c, "Nova versão do BaixaVideo", "Pronta para instalar. Toque para continuar.", Atualizador.telaInstalar(c));
    }
}
