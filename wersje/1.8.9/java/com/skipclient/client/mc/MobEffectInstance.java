package com.skipclient.client.mc;

import net.minecraft.entity.effect.StatusEffectInstance;

public record MobEffectInstance(StatusEffectInstance raw) {
    public int getDuration() { return raw.getDuration(); }
    public int getAmplifier() { return raw.getAmplifier(); }
    public boolean isInfiniteDuration() { return raw.isPermanent(); }
}
