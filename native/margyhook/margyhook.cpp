#include <jni.h>
#include <dlfcn.h>

#include <cstdint>
#include <mutex>
#include <string>
#include <unordered_map>

#include "lsplant.hpp"

extern "C" {
#include "xdl.h"
void *xdl_dsym_prefix(void *handle, const char *symbol, size_t *symbol_size);
}

namespace {

using hook_fn = void *(*)(void *, void *, void **, uint32_t, ...);
using unhook_fn = int (*)(void *);
using errno_fn = int (*)();

extern "C" __attribute__((noinline, used, visibility("hidden"))) int margyhook_probe(int value) {
    volatile int total = value;
    for (int i = 0; i < 4; i++) total = total * 3 + i;
    return total;
}

extern "C" __attribute__((noinline, used, visibility("hidden"))) int margyhook_probe_proxy(int value) {
    return value;
}

constexpr uint32_t multi_mode = 4;

hook_fn sh_hook = nullptr;
unhook_fn sh_unhook = nullptr;
errno_fn sh_errno = nullptr;

std::mutex stubs_lock;
std::unordered_map<void *, void *> stubs;
void *art = nullptr;
int state = 0;

void *inline_hook(void *target, void *replacement) {
    void *original = nullptr;
    void *stub = sh_hook(target, replacement, &original, multi_mode);
    if (stub == nullptr) return nullptr;
    std::lock_guard<std::mutex> hold(stubs_lock);
    stubs[target] = stub;
    return original;
}

bool inline_unhook(void *target) {
    void *stub;
    {
        std::lock_guard<std::mutex> hold(stubs_lock);
        auto found = stubs.find(target);
        if (found == stubs.end()) return false;
        stub = found->second;
        stubs.erase(found);
    }
    return sh_unhook(stub) == 0;
}

void *resolve(std::string_view name) {
    std::string symbol(name);
    void *found = xdl_sym(art, symbol.c_str(), nullptr);
    return found != nullptr ? found : xdl_dsym(art, symbol.c_str(), nullptr);
}

void *resolve_prefix(std::string_view name) {
    std::string symbol(name);
    void *found = xdl_sym(art, symbol.c_str(), nullptr);
    return found != nullptr ? found : xdl_dsym_prefix(art, symbol.c_str(), nullptr);
}

bool bind_shadowhook() {
    if (sh_hook != nullptr) return true;
    void *library = dlopen("libshadowhook.so", RTLD_NOW | RTLD_NOLOAD);
    if (library == nullptr) library = dlopen("libshadowhook.so", RTLD_NOW);
    if (library == nullptr) return false;
    auto got_errno = reinterpret_cast<errno_fn>(dlsym(library, "shadowhook_get_errno"));
    auto got_unhook = reinterpret_cast<unhook_fn>(dlsym(library, "shadowhook_unhook"));
    auto got_hook = reinterpret_cast<hook_fn>(dlsym(library, "shadowhook_hook_func_addr_2"));
    if (got_errno == nullptr || got_unhook == nullptr || got_hook == nullptr) return false;
    sh_errno = got_errno;
    sh_unhook = got_unhook;
    sh_hook = got_hook;
    return true;
}

int probe_shadowhook() {
    void *original = nullptr;
    void *stub = sh_hook(reinterpret_cast<void *>(margyhook_probe), reinterpret_cast<void *>(margyhook_probe_proxy), &original, multi_mode);
    if (stub == nullptr) return sh_errno();
    sh_unhook(stub);
    return 0;
}

}

extern "C" JNIEXPORT jint JNICALL
Java_cat_narezany_margyt_Lsp_start(JNIEnv *env, jclass) {
    if (state == 1 || state == -3) return state;
    if (!bind_shadowhook()) {
        state = -1;
        return state;
    }
    int probed = probe_shadowhook();
    if (probed == 1 || probed == 2) {
        state = -4;
        return state;
    }
    if (probed != 0) {
        state = -5;
        return state;
    }
    if (art == nullptr) art = xdl_open("libart.so", XDL_DEFAULT);
    if (art == nullptr) {
        state = -2;
        return state;
    }
    lsplant::InitInfo info{
        .inline_hooker = inline_hook,
        .inline_unhooker = inline_unhook,
        .art_symbol_resolver = resolve,
        .art_symbol_prefix_resolver = resolve_prefix,
        .generated_class_name = "MargyHook_",
        .generated_source_name = "MargyHook",
    };
    state = lsplant::Init(env, info) ? 1 : -3;
    return state;
}

extern "C" JNIEXPORT jobject JNICALL
Java_cat_narezany_margyt_Lsp_hook(JNIEnv *env, jclass, jobject target, jobject hooker, jobject callback) {
    if (state != 1) return nullptr;
    return lsplant::Hook(env, target, hooker, callback);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_cat_narezany_margyt_Lsp_unhook(JNIEnv *env, jclass, jobject target) {
    if (state != 1) return JNI_FALSE;
    return lsplant::UnHook(env, target) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_cat_narezany_margyt_Lsp_deoptimize(JNIEnv *env, jclass, jobject method) {
    if (state != 1) return JNI_FALSE;
    return lsplant::Deoptimize(env, method) ? JNI_TRUE : JNI_FALSE;
}
