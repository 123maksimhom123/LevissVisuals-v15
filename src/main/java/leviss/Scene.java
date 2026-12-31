package leviss;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.EntityHitResult;

public final class Scene {
    static LivingEntity target, dead;
    static long hitAt, promptUntil, fxAt;
    static int streak;
    static PlayerSkin victim;
    static void attack(Minecraft mc) {
        if (mc.hitResult instanceof EntityHitResult r && r.getEntity() instanceof LivingEntity e) {
            target = e; hitAt = System.currentTimeMillis();
        }
    }

    static void tick(Minecraft mc) {
        if (active && (mc.player == null || mc.screen != null || mc.player.hurtTime > 0
                || time() > 5f)) stop(mc);
        if (mc.player == null) return;
        if (active) animate(mc);
        long now = System.currentTimeMillis();
        if (target != null && target != dead && target.level() == mc.level && target.isDeadOrDying() && now - hitAt < 4000) {
            dead = target; spot = dead.position(); streak = now - fxAt < 15000 ? streak + 1 : 1; fxAt = now;
            victim = dead instanceof AbstractClientPlayer p ? p.getSkin() : null;
            if (Config.sliceOwned) promptUntil = now + 5000;
            if (Config.Mod.KILLFX.on) mc.player.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.4f, 1.6f);
        }
        long age = now - fxAt;
        if (Config.Mod.KILLFX.on && dead != null && dead.level() == mc.level && age < 1200)
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8 + age / 150.0, r = 0.4 + age / 700.0;
                var type = i % 2 == 0 ? net.minecraft.core.particles.ParticleTypes.END_ROD
                    : net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME;
                mc.level.addParticle(type, dead.getX() + Math.cos(a) * r, dead.getY() + age / 500.0,
                    dead.getZ() + Math.sin(a) * r, 0, 0.05, 0);
                if (age < 100) mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    dead.getX(), dead.getY() + 1, dead.getZ(), Math.cos(a) * 1.5, 0.2, Math.sin(a) * 1.5);
            }
        if (now < promptUntil && mc.screen == null && InputConstants.isKeyDown(mc.getWindow(), 257)) {
            promptUntil = 0; play(mc);
        }
    }

    static void prompt(GuiGraphics g, Minecraft mc) {
        long age = System.currentTimeMillis() - fxAt;
        if (Config.Mod.KILLFX.on && age < 1500) {
            float k = 1 + 2 * Math.max(0, 1 - age / 200f);
            g.pose().pushMatrix();
            g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 4f);
            g.pose().scale(2 * k, 2 * k);
            g.drawCenteredString(mc.font, streak > 1 ? "KILL x" + streak : "KILL", 0, -4, Config.accent(0));
            g.pose().popMatrix();
            if (age < 120) g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x40FFFFFF);
        }
        long left = promptUntil - System.currentTimeMillis();
        if (left <= 0) return;
        int x = g.guiWidth() / 2, y = g.guiHeight() - 70;
        Ui.round(g, x - 100, y, 200, 22, 6, 0xE0101018);
        g.drawCenteredString(mc.font, "Програти анімацію? Натисни ENTER", x, y + 6, 0xFFFFFFFF);
        Ui.rect(g, x - 96, y + 18, (int) (192 * left / 5000), 2, Config.accent(0));
    }

    public static boolean active;
    private static long start;
    private static float baseYaw;
    private static int step;
    private static CameraType before;
    private static Vec3 spot;

    private static float time() { return (System.currentTimeMillis() - start) / 1000f; }

    private static float smooth(float from, float to) {
        float k = Math.max(0, Math.min(1, (time() - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    static void play(Minecraft mc) {
        if (mc.player == null || active) return;
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        baseYaw = mc.player.getYRot();
        if (spot == null || spot.distanceTo(mc.player.position()) > 16)
            spot = mc.player.position().add(Vec3.directionFromRotation(0, baseYaw).scale(5));
        start = System.currentTimeMillis();
        step = 0;
        active = true;
    }

    static void stop(Minecraft mc) {
        active = false;
        mc.options.setCameraType(before);
    }

    /** Camera orbit: face the player, swing to the side, then behind for the dash. */
    public static float yaw() {
        return baseYaw + 180 - 90 * smooth(0, 1.6f) - 90 * smooth(1.6f, 2.1f) - 35 * smooth(2.8f, 4.5f);
    }
    public static float pitch() { return 5 + 20 * smooth(0, 1.6f) - 12 * smooth(1.6f, 2.1f); }

    private static void animate(Minecraft mc) {
        var p = mc.player;
        float t = time();
        if (t < 1.8f) for (int i = 0; i < 4; i++) {
            double a = t * 8 + i * Math.PI / 2;
            mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX() + Math.cos(a), p.getY() + t * 0.9,
                p.getZ() + Math.sin(a), 0, 0.1, 0);
        }
        if (step == 0 && t > 1.9f) {
            step = 1;
            p.swing(InteractionHand.MAIN_HAND);
            p.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 1.7f);
            Vec3 from = p.position().add(0, 1, 0), to = spot.add(0, 1, 0);
            for (int i = 0; i <= 60; i++) {
                Vec3 v = from.lerp(to.add(to.subtract(from).scale(0.4)), i / 60.0);
                double zig = (i / 4 % 2) * 0.3 - 0.15;
                mc.level.addParticle(ParticleTypes.END_ROD, v.x, v.y + zig, v.z, 0, 0, 0);
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, v.x, v.y - zig, v.z, 0, 0, 0);
            }
        }
        if (step == 1 && t > 2.5f) {
            step = 2;
            for (int i = 0; i < 50; i++) {
                double a = i * 0.7;
                mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 1.4, spot.z,
                    Math.cos(a) * 0.2, (i % 5) * 0.05, Math.sin(a) * 0.2);
            }
        }
    }

    /** Overlay while the scene plays. Returns true to hide the normal HUD. */
    static boolean overlay(GuiGraphics g, Minecraft mc) {
        if (!active) return false;
        float t = time();
        int w = g.guiWidth(), h = g.guiHeight();
        if (t > 1.9f && t < 2.05f) g.fill(0, 0, w, h, 0x90FFFFFF);
        if (t > 2.6f) {
            float k = smooth(2.6f, 3.8f);
            g.pose().pushMatrix();
            g.pose().translate(w * (0.65f - 0.15f * k), h * 0.3f + (h * 0.55f - 20) * k * k);
            g.pose().scale(1 + 2.5f * k, 1 + 2.5f * k);
            g.pose().rotate(k * 6.53f);
            if (victim != null) PlayerFaceRenderer.draw(g, victim, -16, -16, 32);
            else g.fill(-16, -16, 16, 16, 0xFF5FA052);
            g.pose().popMatrix();
        }
        g.fill(0, 0, w, h / 9, 0xFF000000);
        g.fill(0, h - h / 9, w, h, 0xFF000000);
        if (t > 3.4f) g.drawCenteredString(mc.font, "Блискавичний розріз", w / 2, h / 9 + 12, Config.accent(0));
        return true;
    }
}
