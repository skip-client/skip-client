package com.skipclient.client.mc;

import java.util.ArrayList;
import java.util.List;

public class LivingEntity extends Entity {
    private final net.minecraft.entity.LivingEntity living;

    LivingEntity(net.minecraft.entity.LivingEntity raw) {
        super(raw);
        living = raw;
    }

    public int hurtTime() { return living.hurtTime; }
    public float getHealth() { return living.getHealth(); }
    public boolean isDeadOrDying() { return living.getHealth() <= 0; }
    public ItemStack getMainHandItem() { return new ItemStack(living.getStackInHand()); }
    /** W 1.8.9 jest tylko jedna reka. */
    public ItemStack getOffhandItem() { return ItemStack.EMPTY; }

    @SuppressWarnings("unchecked")
    public List<MobEffectInstance> getActiveEffects() {
        List<MobEffectInstance> l = new ArrayList<>();
        for (Object e : living.getStatusEffectInstances()) l.add(new MobEffectInstance((net.minecraft.entity.effect.StatusEffectInstance) e));
        return l;
    }
}
