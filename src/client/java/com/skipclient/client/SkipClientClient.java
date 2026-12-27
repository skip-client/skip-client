package com.skipclient.client;

import com.skipclient.client.cosmetic.Cosmetics;
import com.skipclient.client.gui.ClickGuiScreen;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.gui.HudEditScreen;
import com.skipclient.client.gui.MainMenuScreen;
import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Hooks;
import com.skipclient.client.mc.Keys;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.ModuleManager;
import com.skipclient.client.module.impl.Alerts;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.Extras;
import com.skipclient.client.module.impl.FpsModules;
import com.skipclient.client.module.impl.FreelookModule;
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
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.util.Set;

public class SkipClientClient implements ClientModInitializer {
    public static final String VERSION = FabricLoader.getInstance().getModContainer("skip-client").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    public static final ModuleManager MODULES = new ModuleManager();
    private static final Set<String> ON_BY_DEFAULT = Set.of("FPS", "Coordinates", "Keystrokes", "Active Modules", "Notifications", "Zoom", "Freelook", "Now Playing", "UI Sounds", "Main Menu", "Skip Online",
            "Quick Chat 1", "Quick Chat 2", "Quick Chat 3", "Copy Coords", "Next Config");

    @Override
    public void onInitializeClient() {
        HudWidgets.init();
        HudWidgets.create().forEach(MODULES::register);
        MoreHud.create().forEach(MODULES::register);
        MusicHud.create().forEach(MODULES::register);
        FpsModules.create().forEach(MODULES::register);
        MODULES.register(new Visuals.ToggleSprint());
        MODULES.register(new ZoomModule());
        MODULES.register(new FreelookModule());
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

        Keys.Bind gui = Keys.bind("open_gui", Keys.RIGHT_SHIFT), edit = Keys.bind("edit_hud", Keys.RIGHT_CONTROL), zoom = Keys.bind("zoom", Keys.C), look = Keys.bind("freelook", Keys.LEFT_ALT);
        Keys.Bind prev = Keys.bind("music_prev", Keys.LEFT_BRACKET), next = Keys.bind("music_next", Keys.RIGHT_BRACKET), pause = Keys.bind("music_pause", Keys.BACKSLASH);

        Hooks.game(() -> {
            SkyboxManager.rescan();
            Config.load();
            LauncherLink.start();
        }, () -> {
            Config.shutdown();
            LauncherLink.save();
            Spotify.INSTANCE.disconnect();
            MusicPlayer.INSTANCE.shutdown();
        }, Config::joined, () -> {
            if (Game.onTitle() && Effects.MainMenu.on()) Game.open(new MainMenuScreen());
            LauncherLink.tick();
            while (gui.pressed()) if (Game.screen() == null) Game.open(new ClickGuiScreen());
            while (edit.pressed()) if (Game.screen() == null) Game.open(new HudEditScreen());
            while (prev.pressed()) Media.previous();
            while (next.pressed()) Media.next();
            while (pause.pressed()) Media.toggle();
            ZoomModule.held = zoom.held() && Game.screen() == null;
            boolean clicked = false;
            while (look.pressed()) clicked = true;
            FreelookModule.key(look.held() && Game.screen() == null, clicked && Game.screen() == null);
            MusicPlayer.INSTANCE.tick();
            Media.tick();
            HudWidgets.tick();
            MODULES.tick();
        });

        Effects.CleanHud.register();
        Hooks.hide("Crosshair", () -> Visuals.customCrosshair);
        Hooks.hud(MODULES::renderUnder, g -> {
            Draw.frame();
            HudWidgets.Clicks.poll();
            MODULES.render(g);
            Alerts.render(g);
        });
        Hooks.cosmetics();
    }
}
