package com.pubgcolorbot;

interface ITouchInjector {
    void tap(int x, int y) = 1;
    void swipe(int x1, int y1, int x2, int y2, int durationMs) = 2;
    void moveTo(int x, int y) = 3;
    void lift() = 4;
    boolean isConnected() = 5;
    void destroy() = 16777114;
}