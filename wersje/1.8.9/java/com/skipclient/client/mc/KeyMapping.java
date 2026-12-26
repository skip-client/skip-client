package com.skipclient.client.mc;

import net.minecraft.client.option.KeyBinding;

public record KeyMapping(KeyBinding raw) {
    public boolean isDown() { return raw.isPressed(); }
    public void setDown(boolean on) { KeyBinding.setKeyPressed(raw.getCode(), on); }
    public boolean consumeClick() { return raw.wasPressed(); }
}
