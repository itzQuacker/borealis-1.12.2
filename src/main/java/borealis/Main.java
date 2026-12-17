package borealis;

import borealis.client.Borealis;

public class Main {

    private static boolean initialized = false;

    public static void init() {
        if (initialized || borealis.client.Variant.vanilla()) return; // the build without Borealis
        initialized = true;

        Borealis.instance = new Borealis();
        Borealis.instance.init();
    }
}