package com.skipclient.client.mc;

/** Przedmiot po nazwie, bo klient startuje, zanim gra wczyta swoje przedmioty. meta -1 = kazdy rodzaj. */
public final class Item {
    private final String id;
    private final int meta;
    private net.minecraft.item.Item raw;

    Item(String id, int meta) {
        this.id = id;
        this.meta = meta;
    }

    Item(net.minecraft.item.Item raw) {
        this(null, -1);
        this.raw = raw;
    }

    /** null = nie ma takiego w tej wersji gry. */
    net.minecraft.item.Item raw() {
        if (raw == null && id != null) raw = net.minecraft.item.Item.getFromId(id);
        return raw;
    }

    int meta() { return Math.max(0, meta); }
    boolean fits(net.minecraft.item.ItemStack s) { return s != null && raw() != null && s.getItem() == raw() && (meta < 0 || s.getData() == meta); }
}
