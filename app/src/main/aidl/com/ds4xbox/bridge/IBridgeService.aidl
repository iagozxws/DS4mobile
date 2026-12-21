package com.ds4xbox.bridge;

// Todas as chamadas têm ID explícito: o Shizuku exige destroy() = 16777114.
interface IBridgeService {
    void destroy() = 16777114;

    // Carrega a libds4bridge.so. Retorna "" se OK, ou a mensagem de erro.
    String initialize(String nativeLibDir) = 1;

    boolean start() = 2;
    void stop() = 3;
    boolean isRunning() = 4;
    void setConfig(float deadzoneLeft, float deadzoneRight, int flags, int profile) = 5;

    // [LX, LY, RX, RY, LT, RT, hatX, hatY, buttonsMask, running(0/1)]
    int[] readState() = 6;

    String getStatus() = 7;
    String probe() = 8;
}
