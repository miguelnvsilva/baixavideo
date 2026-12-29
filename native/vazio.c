// O ncnn cita estas funcoes do Android, mas o ampliador le arquivos comuns e nao passa por elas.
#include <stdarg.h>
#include <stdio.h>
void* AAssetManager_open(void* m, const char* n, int o) { return 0; }
int AAsset_read(void* a, void* b, unsigned long n) { return -1; }
const void* AAsset_getBuffer(void* a) { return 0; }
long AAsset_seek(void* a, long o, int d) { return -1; }
long AAsset_getLength(void* a) { return 0; }
void AAsset_close(void* a) {}
int __android_log_vprint(int p, const char* t, const char* f, va_list l) { return vprintf(f, l) + printf("\n"); }
int __android_log_print(int p, const char* t, const char* f, ...) { va_list l; va_start(l, f); int n = __android_log_vprint(p, t, f, l); va_end(l); return n; }
long long AAsset_getRemainingLength64(void* a) { return 0; }
/* o ncnn procuraria o Vulkan com estas; sem elas, usa so o processador */
void* dlopen(const char* n, int o) { return 0; }
void* dlsym(void* b, const char* n) { return 0; }
char* dlerror(void) { return "sem bibliotecas"; }
int dlclose(void* b) { return 0; }
