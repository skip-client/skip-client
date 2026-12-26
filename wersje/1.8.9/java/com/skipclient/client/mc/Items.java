package com.skipclient.client.mc;

public final class Items {
    private static final Item NONE = new Item(null, 0);
    public static final Item GOLDEN_APPLE = new Item("golden_apple", 0), ENCHANTED_GOLDEN_APPLE = new Item("golden_apple", 1), ENDER_PEARL = new Item("ender_pearl", -1), ARROW = new Item("arrow", -1),
            EXPERIENCE_BOTTLE = new Item("experience_bottle", -1), OBSIDIAN = new Item("obsidian", -1);
    /** Tych jeszcze nie bylo. */
    public static final Item TOTEM_OF_UNDYING = NONE, END_CRYSTAL = NONE, SHIELD = NONE, MACE = NONE;

    private Items() {}
}
