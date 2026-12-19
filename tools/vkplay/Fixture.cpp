// Test-only Win64 SDK substitute. Never package this file or its DLL.
#include <cstdint>
#include <cstdio>
#include <cstring>

struct Callback {
    virtual void run(void *) = 0;
    virtual void run(void *, bool, uint64_t) = 0;
    virtual int size() = 0;
};

static Callback *received, *stored;
static bool requested, sent;
static int handle;

static void trace(const char *text) {
    FILE *f;
    if (!fopen_s(&f, "fixture.txt", "a")) {
        fprintf(f, "%s\n", text);
        fclose(f);
    }
}

#define API extern "C" __declspec(dllexport)
API bool SteamAPI_Init() { trace("init"); return true; }
API void SteamAPI_Shutdown() { trace("shutdown"); }
API void *SteamAPI_SteamUser_v023() { return &handle; }
API void *SteamAPI_SteamUtils_v010() { return &handle; }
API void *SteamAPI_SteamUserStats_v012() { return &handle; }
API uint32_t SteamAPI_ISteamUtils_GetAppID(void*) { return 2049204; }
API uint64_t SteamAPI_ISteamUser_GetSteamID(void*) { return 0x0110000100002711ULL; }
API bool SteamAPI_ISteamUser_BLoggedOn(void*) { return true; }
API void SteamAPI_RegisterCallback(Callback *c, int type) {
    if (type == 1101) received = c;
    if (type == 1102) stored = c;
}
API void SteamAPI_UnregisterCallback(Callback*) { trace("unregister"); }
API bool SteamAPI_ISteamUserStats_RequestCurrentStats(void*) {
    trace("request");
    return requested = received && stored;
}
API bool SteamAPI_ISteamUserStats_GetAchievement(void*, const char *name, bool *known) {
    trace("read");
    *known = false;
    return true;
}
API bool SteamAPI_ISteamUserStats_SetAchievement(void*, const char *name) { trace(name); return true; }
API bool SteamAPI_ISteamUserStats_StoreStats(void*) { trace("store"); return sent = true; }
API void SteamAPI_RunCallbacks() {
    unsigned char event[24] = {0xb4,0x44,0x1f,1,0,0,0,0, 1,0,0,0, 0x11,0x27,0,0,1,0,0x10,1, 0xcc,0xcc,0xcc,0xcc};
    if (requested && received->size()==24) {
        requested = false;
        trace("1101");
        received->run(event);
    }
    if (sent && stored->size()==16) {
        sent = false;
        trace("1102");
        stored->run(event);
    }
}
