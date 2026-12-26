package com.skipclient.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skipclient.client.cosmetic.Cosmetics;
import com.skipclient.client.cosmetic.CosmeticsLayer;
import com.skipclient.client.gui.ClickGuiScreen;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.gui.HudEditScreen;
import com.skipclient.client.gui.MainMenuScreen;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.ModuleManager;
import com.skipclient.client.module.impl.Alerts;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.Extras;
import com.skipclient.client.module.impl.FpsModules;
import com.skipclient.client.module.impl.HudWidgets;
import com.skipclient.client.module.impl.MoreHud;
import com.skipclient.client.module.impl.MusicHud;
import com.skipclient.client.module.impl.Sounds;
import com.skipclient.client.module.impl.Visuals;
import com.skipclient.client.module.impl.ZoomModule;
import com.skipclient.client.music.Media;
import com.skipclient.client.music.MusicPlayer;
import com.skipclient.client.music.Spotify;
import com.skipclient.client.online.Online;
import com.skipclient.client.sky.SkyboxManager;
import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Tex;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.lwjgl.glfw.GLFW;

import java.util.Set;

public class SkipClientClient implements ClientModInitializer {
    public static final ModuleManager MODULES = new ModuleManager();
    private static final Set<String> ON_BY_DEFAULT = Set.of("FPS", "Coordinates", "Keystrokes", "Active Modules", "Notifications", "Zoom", "Now Playing", "UI Sounds", "Main Menu", "Skip Online",
            "Quick Chat 1", "Quick Chat 2", "Quick Chat 3", "Copy Coords", "Next Config");
    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(Tex.id("main"));

    private static KeyMapping key(String name, int glfw) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.skipclient." + name, InputConstants.Type.KEYSYM, glfw, KEYS));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        HudWidgets.init();
        HudWidgets.create().forEach(MODULES::register);
        MoreHud.create().forEach(MODULES::register);
        MusicHud.create().forEach(MODULES::register);
        FpsModules.create().forEach(MODULES::register);
        MODULES.register(new Visuals.ToggleSprint());
        MODULES.register(new ZoomModule());
        Extras.create().forEach(MODULES::register);
        Visuals.create().forEach(MODULES::register);
        Effects.create().forEach(MODULES::register);
        Sounds.create().forEach(MODULES::register);
        Cosmetics.create().forEach(MODULES::register);
        MODULES.register(new Online());
        for (Module m : MODULES.getModules()) if (ON_BY_DEFAULT.contains(m.name)) m.setEnabled(true);

        // foldery powstaja przy pierwszym starcie
        MusicPlayer.dir();
        SkyboxManager.dir();
        Config.dir();
        for (String s : new String[]{"cape", "sounds", "totems", "weapons", "images", "waypoints"}) Files2.dir(s);

        KeyMapping gui = key("open_gui", GLFW.GLFW_KEY_RIGHT_SHIFT), edit = key("edit_hud", GLFW.GLFW_KEY_RIGHT_CONTROL), zoom = key("zoom", GLFW.GLFW_KEY_C);
        KeyMapping prev = key("music_prev", GLFW.GLFW_KEY_LEFT_BRACKET), next = key("music_next", GLFW.GLFW_KEY_RIGHT_BRACKET), pause = key("music_pause", GLFW.GLFW_KEY_BACKSLASH);

        ClientLifecycleEvents.CLIENT_STARTED.register(c -> {
            SkyboxManager.rescan();
            Config.load();
            LauncherLink.start();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            Config.shutdown();
            LauncherLink.save();
            Spotify.INSTANCE.disconnect();
            MusicPlayer.INSTANCE.shutdown();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, c) -> c.execute(Config::joined));
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (c.screen instanceof TitleScreen && Effects.MainMenu.on()) c.setScreen(new MainMenuScreen());
            LauncherLink.tick(c);
            while (gui.consumeClick()) if (c.screen == null) c.setScreen(new ClickGuiScreen());
            while (edit.consumeClick()) if (c.screen == null) c.setScreen(new HudEditScreen());
            while (prev.consumeClick()) Media.previous();
            while (next.consumeClick()) Media.next();
            while (pause.consumeClick()) Media.toggle();
            ZoomModule.held = zoom.isDown() && c.screen == null;
            MusicPlayer.INSTANCE.tick();
            Media.tick();
            HudWidgets.tick();
            MODULES.tick();
        });

        Effects.CleanHud.register();
        HudElementRegistry.addFirst(Tex.id("ambient"), (g, tick) -> MODULES.renderUnder(g));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, old -> (g, tick) -> {
            if (!Visuals.customCrosshair) old.render(g, tick);
        });
        HudRenderCallback.EVENT.register((g, tick) -> {
            Draw.frame();
            HudWidgets.Clicks.poll();
            MODULES.render(g);
            Alerts.render(g);
        });

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer) helper.register(new CosmeticsLayer((AvatarRenderer) renderer));
        });
    }
}
