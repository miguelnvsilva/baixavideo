package android.view.inputmethod;

/** So para compilar com o SDK 23: no celular vale a classe do proprio Android (7.1 ou mais novo). Nao entra no APK. */
public final class InputContentInfo {
    public android.net.Uri getContentUri() { throw new RuntimeException(); }
    public void requestPermission() { throw new RuntimeException(); }
    public void releasePermission() { throw new RuntimeException(); }
}
