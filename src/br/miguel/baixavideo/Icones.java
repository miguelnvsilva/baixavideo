package br.miguel.baixavideo;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** Os icones que a pessoa pode usar. Cada um e um activity-alias no AndroidManifest.xml. */
final class Icones {
    static final String[] NOMES = {"Padrão", "Minimalista", "Gatinho", "Neon", "Retrô", "Hacker", "Fogo", "Imperial", "Cachorrinho"};
    static final int[] ARTES = {R.drawable.arte_padrao, R.drawable.arte_minimalista, R.drawable.arte_gatinho, R.drawable.arte_neon,
            R.drawable.arte_retro, R.drawable.arte_hacker, R.drawable.arte_fogo, R.drawable.arte_imperial, R.drawable.arte_cachorrinho};
    // o primeiro se chama Tela para o atalho que ja esta na tela inicial de quem atualizou continuar valendo
    private static final String[] ALIAS = {"Tela", "IconeMinimalista", "IconeGatinho", "IconeNeon", "IconeRetro", "IconeHacker", "IconeFogo", "IconeImperial", "IconeCachorrinho"};

    private Icones() {}

    static int posicao(String nome) {
        for (int i = 0; i < NOMES.length; i++) if (NOMES[i].equals(nome)) return i;
        return -1;
    }

    private static ComponentName alias(Context c, int i) {
        return new ComponentName(c.getPackageName(), "br.miguel.baixavideo." + ALIAS[i]);
    }

    static int atual(Context c) {
        PackageManager pm = c.getPackageManager();
        for (int i = 1; i < ALIAS.length; i++)
            if (pm.getComponentEnabledSetting(alias(c, i)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return i;
        return 0;
    }

    static void usar(Context c, int novo) {
        PackageManager pm = c.getPackageManager();
        // liga o novo antes de desligar o antigo, para o app nunca ficar sem icone
        pm.setComponentEnabledSetting(alias(c, novo), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        for (int i = 0; i < ALIAS.length; i++)
            if (i != novo) pm.setComponentEnabledSetting(alias(c, i), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
    }
}
