package com.skipclient.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Files2;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Bron jako kosmetyk. Zmienia tylko wyglad u Ciebie: obrazenia, zasieg i szybkosc zostaja z prawdziwego przedmiotu. */
public class Weapons {
    static final String[] ALL = {"Katana", "Royal", "Knife", "Karambit", "Butterfly Knife", "Dagger", "Cleaver", "Scythe", "Mace", "Hammer",
            "Battle Axe", "Trident", "Energy", "Inferno", "Frost", "Void", "Candy Cane"};
    private static final Set<String> SHINY = Set.of("Energy", "Inferno", "Frost", "Void");
    private static String[] with(String first) {
        String[] s = new String[ALL.length + 1];
        s[0] = first;
        System.arraycopy(ALL, 0, s, 1, ALL.length);
        return s;
    }

    private static List<String> choices() {
        List<String> l = new ArrayList<>(List.of(with("Off")));
        l.addAll(CustomSprite.files("weapons"));
        return l;
    }

    private static boolean shine(Setting.Mode glow, String weapon) { return glow.index == 0 ? SHINY.contains(weapon) : glow.index == 1; }

    private static class Item extends Module {
        final Setting.Mode glow = new Setting.Mode("Glow", 0, "Auto", "On", "Off");

        Item(String name, String desc) {
            super(name, Category.COSMETIC, desc);
            listed = false;
        }
    }

    static class Skins extends Item {
        final Setting.Choice sword = add(new Setting.Choice("Sword Skin", "Katana", Weapons::choices));
        final Setting.Choice axe = add(new Setting.Choice("Axe Skin", "Battle Axe", Weapons::choices));
        final Setting.Choice mace = add(new Setting.Choice("Mace Skin", "Mace", Weapons::choices));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.6, 1.6, 0.05, 1, "x"));
        final Setting.Slider thick = add(new Setting.Slider("Thickness", 0.5, 2.5, 0.1, 1, "x"));
        final Setting.Bool first = add(new Setting.Bool("First Person", true));
        final Setting.Bool third = add(new Setting.Bool("Third Person", true));

        Skins() {
            super("Weapon Skins", "Miecz w ręce jako nóż, katana, kosa... albo Twój PNG");
            add(glow);
            add(new Setting.Action("Open Weapons Folder", () -> Files2.open(CustomSprite.dir("weapons"))));
        }
    }

    static class Back extends Item {
        final Setting.Mode weapon = add(new Setting.Mode("Weapon", 0, ALL));
        final Setting.Mode second = add(new Setting.Mode("Second Weapon", 0, with("None")));
        final Setting.Mode place = add(new Setting.Mode("Place", 0, "Back", "Hip"));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.6, 0.05, 1, "x"));
        final Setting.Bool hide = add(new Setting.Bool("Hide When Holding Weapon", false));

        Back() {
            super("Back Weapon", "Broń na plecach albo przy pasie");
            add(glow);
        }
    }

    static class Orbit extends Item {
        final Setting.Mode weapon = add(new Setting.Mode("Weapon", 0, with("Mix")));
        final Setting.Slider count = add(new Setting.Slider("Count", 1, 10, 1, 5, ""));
        final Setting.Slider speed = add(new Setting.Slider("Speed", -3, 3, 0.1, 0.8, "x"));
        final Setting.Slider radius = add(new Setting.Slider("Radius", 0.7, 2.2, 0.05, 1.2, ""));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.4, 1.4, 0.05, 0.75, "x"));
        final Setting.Mode point = add(new Setting.Mode("Pointing", 0, "Down", "Up", "Outside"));

        Orbit() {
            super("Orbiting Blades", "Ostrza latające wokół Ciebie");
            add(glow);
        }
    }

    static class Pet extends Item {
        final Setting.Mode type = add(new Setting.Mode("Pet", 0, "Ghost", "Slime", "Duck", "Cat", "Bat", "Robot"));
        final Setting.Mode side = add(new Setting.Mode("Side", 0, "Right", "Left"));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 2, 0.1, 1, "x"));
        final Setting.Slider speed = add(new Setting.Slider("Speed", 0.2, 3, 0.1, 1, "x"));

        Pet() { super("Pet", "Zwierzak latający przy ramieniu"); }
    }

    // ---------- bron w rece ----------

    private static String skinFor(Skins skins, ItemStack s) {
        if (!skins.isEnabled() || s.isEmpty()) return null;
        Setting.Choice m = s.is(ItemTags.SWORDS) ? skins.sword : s.is(ItemTags.AXES) ? skins.axe : s.is(Items.MACE) ? skins.mace : null;
        return m == null || m.is("Off") ? null : m.value;
    }

    /** Rysuje skorke zamiast przedmiotu. false = brak skorki, gra rysuje po swojemu. */
    public static boolean drawHeld(Look look, PoseStack pose, SubmitNodeCollector out, int light, ItemStack stack, boolean firstPerson, boolean left) {
        if (look == null) return false;
        if (look.totem.drawHeld(pose, out, light, stack, firstPerson, left)) return true;
        Skins skins = look.skins;
        String name = skinFor(skins, stack);
        SpriteModel model = name == null ? null : CustomSprite.isFile(name) ? CustomSprite.get("weapons", name) : SpriteModel.get(name);
        if (model == null || !(firstPerson ? skins.first : skins.third).value) return false;
        pose.pushPose();
        // te same ustawienia, ktorych gra uzywa dla zwyklych mieczy
        if (firstPerson) pose.translate((left ? -1 : 1) * 1.13f / 16, 3.2f / 16, 1.13f / 16);
        else pose.translate(0f, 4f / 16, 0.5f / 16);
        pose.mulPose(Axis.YP.rotationDegrees(-90));
        pose.mulPose(Axis.ZP.rotationDegrees(firstPerson ? 25 : 55));
        float s = firstPerson ? 0.68f : 0.85f, k = skins.size.getf();
        pose.scale(s, s, s);
        pose.translate(-0.3f, -0.3f, 0f); // powiekszamy od rekojesci, zeby zostala w dloni
        pose.scale(k, k, k);
        pose.translate(0.3f, 0.3f, 0f);
        model.submit(pose, out, light, shine(skins.glow, name), skins.thick.getf() / 16);
        pose.popPose();
        return true;
    }

    // ---------- na postaci ----------

    /** Uklad tulowia: os Y w dol, plecy w strone +Z. */
    static void onBody(Look look, AbstractClientPlayer who, PoseStack pose, SubmitNodeCollector out, int light) {
        Back back = look.back;
        if (!back.isEnabled()) return;
        ItemStack held = who.getMainHandItem();
        if (back.hide.value && (held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES) || held.is(Items.MACE))) return;
        onBody(look, pose, out, light, back.weapon.get(), 1);
        if (back.second.index > 0) onBody(look, pose, out, light, back.second.get(), -1);
    }

    private static void onBody(Look look, PoseStack pose, SubmitNodeCollector out, int light, String name, int side) {
        Back back = look.back;
        float k = back.size.getf();
        pose.pushPose();
        if (back.place.index == 0) {
            // rekojesc wystaje nad ramieniem, ostrze idzie w dol na skos
            pose.translate(0f, 0.36f, (look.backpack.isEnabled() ? 0.47f : look.cape.isEnabled() ? 0.24f : 0.19f) + (side < 0 ? 0.05f : 0));
            pose.scale(-side * 1.1f * k, 1.1f * k, k);
        } else {
            pose.translate(0.285f * side, 0.93f, 0.10f);
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            pose.mulPose(Axis.ZP.rotationDegrees(-18));
            pose.scale(0.85f * k, 0.85f * k, k);
        }
        SpriteModel.get(name).submit(pose, out, light, shine(back.glow, name), 1f / 16);
        pose.popPose();
    }

    static void around(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        Orbit orbit = look.orbit;
        Pet pet = look.pet;
        if (orbit.isEnabled()) {
            int n = orbit.count.geti();
            float r = orbit.radius.getf(), k = orbit.size.getf();
            for (int i = 0; i < n; i++) {
                String name = orbit.weapon.index == 0 ? ALL[i * 5 % ALL.length] : orbit.weapon.get();
                float a = (t * 70 * orbit.speed.getf() + 360f * i / n) % 360;
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(a));
                pose.translate(0f, 0.55f + (float) Math.sin(t * 2 + i * 1.7) * 0.08f, r);
                if (orbit.point.index == 2) pose.mulPose(Axis.YP.rotationDegrees(-90));
                pose.mulPose(Axis.ZP.rotationDegrees(orbit.point.index == 0 ? 45 : orbit.point.index == 1 ? -135 : -45));
                pose.scale(k, k, k);
                SpriteModel.get(name).submit(pose, out, light, shine(orbit.glow, name), 1f / 16);
                pose.popPose();
            }
        }
        if (pet.isEnabled()) {
            float s = t * pet.speed.getf(), k = 0.5f * pet.size.getf(), side = pet.side.index == 0 ? -1 : 1, w = 1, h = 1;
            switch (pet.type.get()) {
                case "Bat" -> w = 1 + 0.16f * (float) Math.sin(s * 14);
                case "Slime" -> { h = 1 + 0.12f * (float) Math.sin(s * 5); w = 2 - h; }
                default -> { }
            }
            pose.pushPose();
            pose.translate(side * 0.82f, -0.18f + (float) Math.sin(s * 2.2) * 0.09f, 0.05f);
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.sin(s * 0.9) * 22));
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(s * 1.6) * 6));
            pose.scale(k * w, -k * h, k);
            SpriteModel.get("pet_" + pet.type.get()).submit(pose, out, light, false, 0.28f);
            pose.popPose();
        }
    }
}
