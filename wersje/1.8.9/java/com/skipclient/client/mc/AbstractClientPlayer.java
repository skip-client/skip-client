package com.skipclient.client.mc;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.AbstractClientPlayerEntity;

public final class AbstractClientPlayer extends LivingEntity {
    private final AbstractClientPlayerEntity who;
    private final Inventory inventory;
    private final FoodData food = new FoodData();

    AbstractClientPlayer(AbstractClientPlayerEntity raw) {
        super(raw);
        who = raw;
        inventory = new Inventory();
    }

    public final class Inventory {
        public int getContainerSize() { return who.inventory.getInvSize(); }
        public ItemStack getItem(int slot) { return new ItemStack(who.inventory.getInvStack(slot)); }
    }

    public final class FoodData {
        public int getFoodLevel() { return who.getHungerManager().getFoodLevel(); }
        public float getSaturationLevel() { return who.getHungerManager().getSaturationLevel(); }
    }

    public GameProfile getGameProfile() { return who.getGameProfile(); }
    public Inventory getInventory() { return inventory; }
    public FoodData getFoodData() { return food; }
    public int experienceLevel() { return who.experienceLevel; }
    public float experienceProgress() { return who.experienceProgress; }

    public ItemStack getItemBySlot(EquipmentSlot s) {
        return switch (s) {
            case HEAD -> new ItemStack(who.inventory.getArmor(3));
            case CHEST -> new ItemStack(who.inventory.getArmor(2));
            case LEGS -> new ItemStack(who.inventory.getArmor(1));
            case FEET -> new ItemStack(who.inventory.getArmor(0));
            case MAINHAND -> getMainHandItem();
            case OFFHAND -> getOffhandItem();
        };
    }

    /** Nie ma tu przerwy miedzy ciosami ani elytry. */
    public float getAttackStrengthScale(float partial) { return 1; }
    public boolean isFallFlying() { return false; }
}
