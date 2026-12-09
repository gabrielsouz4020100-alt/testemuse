#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "mg_link_setup.h"

typedef struct {
    mgls_t core;
    mgls_config_t config;
    mgls_workspace_t workspace;
    uint8_t identity[6];
    char token[MGLS_SDK_TOKEN_MAX];
    size_t token_size;
    JNIEnv *env;
    jobject platform;
    jmethodID notify, disconnect, random, save, erase, has, event;
} bridge_t;

static jbyteArray bytes(JNIEnv *env, const void *data, size_t size) {
    jbyteArray result = (*env)->NewByteArray(env, (jsize)size);
    if (result) (*env)->SetByteArrayRegion(env, result, 0, (jsize)size, data);
    return result;
}
static bool clear_exception(JNIEnv *env) {
    if (!(*env)->ExceptionCheck(env)) return false;
    (*env)->ExceptionClear(env);
    return true;
}
static void *borrow(void *ctx, size_t need) {
    bridge_t *b = ctx;
    return need <= sizeof(b->workspace) ? &b->workspace : NULL;
}
static void release(void *ctx, void *workspace) { (void)ctx; (void)workspace; }
static int notify(void *ctx, const uint8_t *data, size_t len) {
    bridge_t *b = ctx;
    JNIEnv *env = b->env;
    jbyteArray value = bytes(env, data, len);
    int result = value ? (*env)->CallIntMethod(env, b->platform, b->notify, value) : -1;
    return clear_exception(env) ? -1 : result;
}
static void disconnect(void *ctx) {
    bridge_t *b = ctx;
    (*b->env)->CallVoidMethod(b->env, b->platform, b->disconnect);
    clear_exception(b->env);
}
static int random_bytes(void *ctx, uint8_t *out, size_t len) {
    bridge_t *b = ctx;
    JNIEnv *env = b->env;
    jbyteArray value = (*env)->CallObjectMethod(env, b->platform, b->random, (jint)len);
    if (clear_exception(env) || !value || (*env)->GetArrayLength(env, value) != (jsize)len) return -1;
    (*env)->GetByteArrayRegion(env, value, 0, (jsize)len, (jbyte *)out);
    return clear_exception(env) ? -1 : 0;
}
static int save(void *ctx, const mgls_credentials_t *cred) {
    bridge_t *b = ctx;
    JNIEnv *env = b->env;
    jbyteArray access = bytes(env, cred->access_token, cred->access_len);
    if (clear_exception(env) || !access) return -1;
    jbyteArray refresh = bytes(env, cred->refresh_token, cred->refresh_len);
    if (clear_exception(env) || !refresh) return -1;
    jbyteArray key = bytes(env, cred->k, 32);
    if (clear_exception(env) || !key) return -1;
    bool ok = (*env)->CallBooleanMethod(env, b->platform, b->save, access, refresh, key);
    return clear_exception(env) || !ok ? -1 : 0;
}
static int erase(void *ctx) {
    bridge_t *b = ctx;
    bool ok = (*b->env)->CallBooleanMethod(b->env, b->platform, b->erase);
    return clear_exception(b->env) || !ok ? -1 : 0;
}
static bool set_up(void *ctx) {
    bridge_t *b = ctx;
    bool ok = (*b->env)->CallBooleanMethod(b->env, b->platform, b->has);
    return clear_exception(b->env) || ok;
}
static bool prompt(void *ctx, uint32_t since) {
    (void)ctx;
    return since >= MGLS_RESETUP_PROMPT_MS;
}
static const char *token(void *ctx, size_t *len) {
    bridge_t *b = ctx;
    *len = b->token_size;
    return b->token_size ? b->token : NULL;
}
static void event(void *ctx, enum mgls_event event_code) {
    bridge_t *b = ctx;
    (*b->env)->CallVoidMethod(b->env, b->platform, b->event, (jint)event_code);
    clear_exception(b->env);
}
static void dispose(JNIEnv *env, bridge_t *b) {
    if (!b) return;
    if (b->platform) (*env)->DeleteGlobalRef(env, b->platform);
    volatile char *secret = b->token;
    for (size_t i = 0; i < sizeof(b->token); i++) secret[i] = 0;
    free(b);
}

#define JNI_METHOD(name) Java_com_musegadgets_j8_LinkCore_##name
JNIEXPORT jlong JNICALL JNI_METHOD(create)(JNIEnv *env, jclass cls, jobject platform,
        jbyteArray identity, jbyteArray sdk_token) {
    (void)cls;
    if (!platform || !identity || (*env)->GetArrayLength(env, identity) != 6 || !sdk_token) return 0;
    jsize length = (*env)->GetArrayLength(env, sdk_token);
    if (length < 0 || length > MGLS_SDK_TOKEN_MAX) return 0;
    bridge_t *b = calloc(1, sizeof(*b));
    if (!b) return 0;
    b->env = env;
    b->token_size = (size_t)length;
    b->platform = (*env)->NewGlobalRef(env, platform);
    if (!b->platform) { dispose(env, b); return 0; }
    (*env)->GetByteArrayRegion(env, identity, 0, 6, (jbyte *)b->identity);
    (*env)->GetByteArrayRegion(env, sdk_token, 0, length, (jbyte *)b->token);
    jclass type = (*env)->GetObjectClass(env, platform);
#define GET(field, name, sig) do { \
    b->field = (*env)->GetMethodID(env, type, name, sig); \
    if (!b->field) { dispose(env, b); return 0; } \
} while (0)
    GET(notify, "notifyPairing", "([B)I");
    GET(disconnect, "disconnectPairing", "()V");
    GET(random, "randomBytes", "(I)[B");
    GET(save, "savePairing", "([B[B[B)Z");
    GET(erase, "erasePairing", "()Z");
    GET(has, "hasPairing", "()Z");
    GET(event, "pairingEvent", "(I)V");
#undef GET
    b->config = (mgls_config_t){.ctx=b, .bd_addr=b->identity, .firmware_version="0.1.0",
        .borrow=borrow, .release=release, .notify=notify, .disconnect=disconnect, .random=random_bytes,
        .commit=save, .erase=erase, .sdk_token=token, .event=event, .set_up=set_up, .may_prompt=prompt};
    if (mgls_init(&b->core, &b->config) != MGLS_OK) { dispose(env, b); return 0; }
    return (jlong)(intptr_t)b;
}
#define BRIDGE() bridge_t *b = (bridge_t *)(intptr_t)handle; b->env = env; (void)cls
JNIEXPORT void JNICALL JNI_METHOD(destroy)(JNIEnv *env, jclass cls, jlong handle) {
    BRIDGE(); mgls_abort(&b->core); dispose(env, b);
}
JNIEXPORT void JNICALL JNI_METHOD(connected)(JNIEnv *env, jclass cls, jlong handle, jlong ms) {
    BRIDGE(); mgls_connected(&b->core, (uint32_t)ms);
}
JNIEXPORT void JNICALL JNI_METHOD(disconnected)(JNIEnv *env, jclass cls, jlong handle) {
    BRIDGE(); mgls_disconnected(&b->core);
}
JNIEXPORT void JNICALL JNI_METHOD(mtu)(JNIEnv *env, jclass cls, jlong handle, jint value) {
    BRIDGE(); mgls_mtu_changed(&b->core, (uint16_t)value);
}
JNIEXPORT void JNICALL JNI_METHOD(receive)(JNIEnv *env, jclass cls, jlong handle, jbyteArray value) {
    BRIDGE();
    jsize length = (*env)->GetArrayLength(env, value);
    uint8_t buffer[512];
    if (length <= 0 || (size_t)length > sizeof(buffer)) return;
    (*env)->GetByteArrayRegion(env, value, 0, length, (jbyte *)buffer);
    if (!clear_exception(env)) mgls_rx(&b->core, buffer, (size_t)length);
}
JNIEXPORT void JNICALL JNI_METHOD(poll)(JNIEnv *env, jclass cls, jlong handle, jlong ms) {
    BRIDGE(); mgls_poll(&b->core, (uint32_t)ms);
}
JNIEXPORT jboolean JNICALL JNI_METHOD(confirm)(JNIEnv *env, jclass cls, jlong handle) {
    BRIDGE(); return mgls_confirm_gesture(&b->core);
}
JNIEXPORT jbyteArray JNICALL JNI_METHOD(status)(JNIEnv *env, jclass cls, jlong handle) {
    BRIDGE(); char buffer[64];
    size_t len = mgls_read_status(&b->core, buffer, sizeof(buffer));
    return bytes(env, buffer, len);
}
