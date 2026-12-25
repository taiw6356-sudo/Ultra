package com.example.shizuku;

interface IResolutionService {
    void destroy() = 16777114;
    String execCommand(String cmd) = 1;
    String applyHalfResolutionWithTimer(String targetSize, String targetDensity, String restoreSize, String restoreDensity, int timeoutSeconds) = 2;
    void cancelAutoRestore() = 3;
    String restoreNow(String restoreSize, String restoreDensity) = 4;
    boolean isTimerActive() = 5;
    String getForegroundPackage() = 6;
    String applyHalfResolutionImmediate(String targetSize, String targetDensity, String restoreSize, String restoreDensity) = 7;
    String readSystemRefreshRate(String key) = 8;
    String applyRefreshRate(int hz) = 9;
    String restoreRefreshRate(String savedPeak, String savedMin) = 10;
    int getTimerRemainingSeconds() = 11;
}
