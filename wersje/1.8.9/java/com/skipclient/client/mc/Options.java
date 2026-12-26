package com.skipclient.client.mc;

import net.minecraft.client.option.GameOptions;

/** Klawisze i widok z opcji gry. Reszta opcji jest w Opts. */
public final class Options {
    public interface Value { void set(int v); }

    private final GameOptions raw;
    public final KeyMapping keyUp, keyLeft, keyDown, keyRight, keyJump, keyShift, keySprint, keyAttack, keyUse;

    Options(GameOptions raw) {
        this.raw = raw;
        keyUp = new KeyMapping(raw.forwardKey);
        keyLeft = new KeyMapping(raw.leftKey);
        keyDown = new KeyMapping(raw.backKey);
        keyRight = new KeyMapping(raw.rightKey);
        keyJump = new KeyMapping(raw.jumpKey);
        keyShift = new KeyMapping(raw.sneakKey);
        keySprint = new KeyMapping(raw.sprintKey);
        keyAttack = new KeyMapping(raw.attackKey);
        keyUse = new KeyMapping(raw.useKey);
    }

    public CameraType getCameraType() { return CameraType.values()[Math.max(0, Math.min(2, raw.perspective))]; }
    public void setCameraType(CameraType t) {
        raw.perspective = t.ordinal();
        net.minecraft.client.MinecraftClient.getInstance().worldRenderer.scheduleTerrainUpdate(); // inaczej gra nie doda chunkow za plecami
    }
    public Value guiScale() { return v -> raw.guiScale = v; }
    public void save() { raw.save(); }
}
