package com.skipclient.client.mc;

/** Stara gra trzyma puste miejsce jako null, nowa jako pusty stos. */
public final class ItemStack {
    public static final ItemStack EMPTY = new ItemStack((net.minecraft.item.ItemStack) null);

    public final net.minecraft.item.ItemStack raw;

    public ItemStack(net.minecraft.item.ItemStack raw) { this.raw = raw; }
    public ItemStack(Item item) { this(item.raw() == null ? null : new net.minecraft.item.ItemStack(item.raw(), 1, item.meta())); }

    public boolean isEmpty() { return raw == null; }
    public boolean is(Item item) { return item.fits(raw); }
    public boolean is(ItemTags tag) { return tag.fits(raw); }
    public Item getItem() { return new Item(raw == null ? null : raw.getItem()); }
    public int getCount() { return raw == null ? 0 : raw.count; }
    public boolean isDamageableItem() { return raw != null && raw.isDamageable(); }
    public int getMaxDamage() { return raw == null ? 0 : raw.getMaxDamage(); }
    public int getDamageValue() { return raw == null ? 0 : raw.getDamage(); }
    public Component getHoverName() { return new Component(raw == null ? "" : raw.getCustomName()); }
}
