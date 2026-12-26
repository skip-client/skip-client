package com.skipclient.client.mc;

/** Tekst z gry, juz bez kolorow. */
public record Component(String text) {
    public String getString() { return text; }
}
