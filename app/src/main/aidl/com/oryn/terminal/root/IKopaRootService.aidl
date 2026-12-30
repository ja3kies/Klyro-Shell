package com.oryn.terminal.root;

import com.oryn.terminal.root.IKopaRootCallback;

interface IKopaRootService {
    void execStreaming(String command, IKopaRootCallback callback);
    int openShell(IKopaRootCallback callback);
    void writeShellInput(int sessionId, in byte[] data);
    void closeShell(int sessionId);
    void destroy();
}
