package br.miguel.baixavideo;

import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Resposta do instalador do Android, e o aviso de que a versao nova ja esta no lugar. */
public class Instalacao extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        SharedPreferences prefs = c.getSharedPreferences("app", Context.MODE_PRIVATE);
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            Atualizador.agendar(c);
            if (!prefs.getBoolean("instalando", false)) return; // instalado na mao, a pessoa ja sabe
            prefs.edit().remove("instalando").apply();
            Atualizador.avisar(c, "BaixaVideo atualizado", "Agora você está na versão " + Atualizador.instalada(c) + ".", new Intent(c, Inicio.class));
            return;
        }
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_SUCCESS) return;
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (Base.visiveis == 0) Vigia.pedirToque(c); // em segundo plano o Android nao deixa abrir a janela
            else if (confirmar != null) c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        prefs.edit().remove("instalando").apply();
        if (s != PackageInstaller.STATUS_FAILURE_ABORTED && Base.visiveis > 0)
            Toast.makeText(c, "Não foi possível instalar: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
    }
}
