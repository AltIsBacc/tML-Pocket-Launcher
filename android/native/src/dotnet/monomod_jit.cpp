#include <cerrno>
#include <cstdint>

// MonoMod.Core's Core60Runtime.NativeJitHookConfig ABI (also used by .NET 10).
// Keep the JIT call on the native stack so CoreCLR can unwind through it.
namespace {
struct AllocMemArgs {
    uint32_t hotSize, coldSize, roSize, exceptionCount, flags;
    void *hot, *hotRW, *cold, *coldRW, *ro, *roRW;
};

using Compile = int (*)(void*, void*, void*, unsigned, uint8_t**, uint32_t*);
using AfterCompile = int (*)(void*, void*, void*, unsigned, uint8_t**, uint32_t*, int, AllocMemArgs*);
using Allocate = void (*)(void*, AllocMemArgs*);

struct HookConfig {
    Compile original, hook;
    AfterCompile notify;
    Allocate originalAllocate, allocateHook;
};

struct Compilation;
thread_local Compilation* current = nullptr;

struct Compilation {
    Compilation* parent = current;
    int savedErrno = errno;
    AllocMemArgs allocation{};
    Compilation() { current = this; }
    ~Compilation() { current = parent; errno = savedErrno; }
};

int compile(void*, void*, void*, unsigned, uint8_t**, uint32_t*);
void allocate(void*, AllocMemArgs*);
HookConfig config{nullptr, compile, nullptr, nullptr, allocate};

int compile(void* jit, void* info, void* method, unsigned flags, uint8_t** entry, uint32_t* size) {
    Compilation call;
    int result = config.original(jit, info, method, flags, entry, size);
    if (result == 0 && !call.parent)
        result = config.notify(jit, info, method, flags, entry, size, result, &call.allocation);
    return result;
}

void allocate(void* info, AllocMemArgs* args) {
    config.originalAllocate(info, args);
    if (current) current->allocation = *args;
}
}

extern "C" __attribute__((visibility("default"))) void* tml_monomod_jit_config(int abi) {
    return abi == 60 ? &config : nullptr;
}
