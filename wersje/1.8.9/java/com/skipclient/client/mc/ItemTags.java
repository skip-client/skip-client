package com.skipclient.client.mc;

import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;

public enum ItemTags {
    SWORDS, AXES;

    boolean fits(net.minecraft.item.ItemStack s) { return s != null && (this == SWORDS ? s.getItem() instanceof SwordItem : s.getItem() instanceof AxeItem); }
}
