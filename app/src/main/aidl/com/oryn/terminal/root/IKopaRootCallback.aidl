package com.oryn.terminal.root;

oneway interface IKopaRootCallback {
    void onOutput(int sessionId, in byte[] data, boolean stderr);
    void onExit(int sessionId, int code);
}
