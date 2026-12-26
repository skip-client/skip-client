package com.skipclient.client.mc;

/** Piksele ARGB czekajace na wgranie do karty. */
public record NativeImage(int[] argb, int width, int height) {}
