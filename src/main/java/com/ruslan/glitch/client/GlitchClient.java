package com.ruslan.glitch.client;

import com.ruslan.glitch.GlitchMod;
import com.ruslan.glitch.block.ModBlocks;
import com.ruslan.glitch.entity.GlitchEntity;
import com.ruslan.glitch.entity.GlitchMinionEntity;
import com.ruslan.glitch.network.ScarePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.Random;

/**
 * Клиент: рендер Глича и приспешников, скримеры и помехи.
 * variant: 0 лицо (одно из 8, случайная раскладка), 1 короткие помехи, 2 тяжёлые помехи (финал), 3 белая вспышка (победа),
 * 4 лёгкая тряска, 5 сильные помехи с дрожью, 6 САМЫЙ СТРАШНЫЙ скример (финал и очень редкие моменты),
 * 7 ложная ошибка игры, 8 глаза во тьме.
 */
public class GlitchClient implements ClientModInitializer {
    private static final Identifier[] FACES = {
            GlitchMod.id("textures/gui/scare_0.png"), GlitchMod.id("textures/gui/scare_1.png"),
            GlitchMod.id("textures/gui/scare_2.png"), GlitchMod.id("textures/gui/scare_3.png"),
            GlitchMod.id("textures/gui/scare_4.png"), GlitchMod.id("textures/gui/scare_5.png"),
            GlitchMod.id("textures/gui/scare_6.png"), GlitchMod.id("textures/gui/scare_7.png")
    };
    private static final Identifier FINAL_FACE = GlitchMod.id("textures/gui/scare_final.png");
    private static final Random RAND = new Random();

    private static int ticksLeft = 0;
    private static int total = 1;
    private static int variant = 0;
    private static int face = 0;
    private static int layout = 0;
    private static long seed = 0;
    private static boolean loud = false;
    private static float shakeAmp = 0f;
    private static float lastDx = 0f;
    private static float lastDy = 0f;

    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.STATIC_GLASS, RenderLayer.getTranslucent());
        EntityRendererRegistry.register(GlitchMod.GLITCH, ctx ->
                new GlitchRenderer<GlitchEntity>(ctx, GlitchMod.id("textures/entity/glitch.png"), 30));
        EntityRendererRegistry.register(GlitchMod.MINION, ctx ->
                new GlitchRenderer<GlitchMinionEntity>(ctx, GlitchMod.id("textures/entity/glitch_minion.png"), 12));

        ClientPlayNetworking.registerGlobalReceiver(ScarePayload.ID, (payload, context) ->
                trigger(context.client(), payload.durationTicks(), payload.variant()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) {
                // снимаем прошлую тряску, затем добавляем новую (так камера не уходит в сторону)
                client.player.setYaw(client.player.getYaw() - lastDx);
                client.player.setPitch(client.player.getPitch() - lastDy);
                lastDx = 0f;
                lastDy = 0f;
                if (ticksLeft > 0 && shakeAmp > 0f) {
                    float k = shakeAmp * Math.min(1f, ticksLeft / 10f);
                    float dx = (RAND.nextFloat() - 0.5f) * 2f * k;
                    float dy = (RAND.nextFloat() - 0.5f) * 2f * k;
                    float pitch = client.player.getPitch();
                    dy = MathHelper.clamp(pitch + dy, -90f, 90f) - pitch;
                    client.player.setYaw(client.player.getYaw() + dx);
                    client.player.setPitch(pitch + dy);
                    lastDx = dx;
                    lastDy = dy;
                }
            }
            if (ticksLeft > 0) ticksLeft--;
        });

        TitleFx.register();
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> render(ctx));
    }

    /** Каждый скример случайный: другое лицо, раскладка, звук и немного другая длительность. */
    private static void trigger(MinecraftClient client, int duration, int v) {
        loud = v == 0 && duration >= 12;
        ticksLeft = Math.max(2, duration + (loud ? RAND.nextInt(12) : 0));
        total = ticksLeft;
        variant = v;
        shakeAmp = switch (v) {
            case 4 -> 1.2f;
            case 5 -> 2.4f;
            case 6 -> 5.0f;
            case 8 -> 0.8f;
            default -> loud ? 2.2f : 0f;
        };
        face = RAND.nextInt(FACES.length);
        layout = RAND.nextInt(4);
        seed = RAND.nextLong();

        var sm = client.getSoundManager();
        switch (v) {
            case 0 -> {
                if (loud) {
                    SoundEvent[] pool = {
                            SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundEvents.ENTITY_ENDERMAN_SCREAM,
                            SoundEvents.ENTITY_GHAST_SCREAM, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE,
                            SoundEvents.ENTITY_WARDEN_ROAR
                    };
                    sm.play(PositionedSoundInstance.master(pool[RAND.nextInt(pool.length)], 0.5f + RAND.nextFloat() * 0.7f, 0.65f));
                    sm.play(PositionedSoundInstance.master(pool[RAND.nextInt(pool.length)], 0.4f + RAND.nextFloat() * 0.5f, 0.45f));
                } else {
                    sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDERMAN_STARE, 0.3f, 0.3f));
                }
            }
            case 1 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDERMAN_STARE, 0.5f + RAND.nextFloat() * 0.4f, 0.4f));
            case 2 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_ROAR, 0.5f, 0.4f));
            case 4 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.6f, 0.4f));
            case 5 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDERMAN_STARE, 0.4f, 0.4f));
            case 6 -> { // самый страшный: три слоя звука сразу
                sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.0f));
                sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.8f));
                sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_WITHER_SPAWN, 0.5f, 0.6f));
            }
            case 7 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDERMAN_STARE, 0.5f, 0.4f));
            case 8 -> sm.play(PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.8f, 0.5f));
            default -> sm.play(PositionedSoundInstance.master(SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.8f, 0.8f));
        }
    }

    private static void bands(DrawContext ctx, int w, int h, int count, int maxAlpha) {
        int[] colors = {0xFFFFFF, 0x00FFFF, 0xFF00FF, 0xFF0000, 0x000000};
        for (int i = 0; i < count; i++) {
            int y = RAND.nextInt(h);
            int bh = 1 + RAND.nextInt(Math.max(2, h / 25));
            int x = RAND.nextInt(Math.max(1, w / 2));
            int bw = w / 4 + RAND.nextInt(Math.max(1, w / 2));
            int alpha = 40 + RAND.nextInt(maxAlpha);
            ctx.fill(x, y, Math.min(w, x + bw), Math.min(h, y + bh), (alpha << 24) | colors[RAND.nextInt(colors.length)]);
        }
    }

    private static void drawFace(DrawContext ctx, Identifier tex, int x, int y, int fw, int fh) {
        ctx.drawTexture(tex, x, y, fw, fh, 0, 0, 256, 256, 256, 256);
    }

    private static void renderFace(DrawContext ctx, Identifier tex, int w, int h) {
        int size = Math.min(w, h);
        int jx = RAND.nextInt(17) - 8, jy = RAND.nextInt(17) - 8;
        switch (layout) {
            case 0 -> drawFace(ctx, tex, (w - size) / 2 + jx, (h - size) / 2 + jy, size, size);
            case 1 -> { // огромное лицо, часть за краем экрана
                int big = (int) (Math.max(w, h) * 1.6);
                drawFace(ctx, tex, (w - big) / 2 + RAND.nextInt(w / 4 + 1) - w / 8,
                        (h - big) / 2 + RAND.nextInt(h / 4 + 1) - h / 8, big, big);
            }
            case 2 -> { // четыре лица
                drawFace(ctx, tex, 0, 0, w / 2, h / 2);
                drawFace(ctx, tex, w / 2, 0, w / 2, h / 2);
                drawFace(ctx, tex, 0, h / 2, w / 2, h / 2);
                drawFace(ctx, tex, w / 2, h / 2, w / 2, h / 2);
            }
            default -> { // растянутое по ширине лицо в случайном месте
                int fh = h / 2;
                drawFace(ctx, tex, jx, RAND.nextInt(Math.max(1, h - fh)), w, fh);
            }
        }
    }

    private static void render(DrawContext ctx) {
        if (ticksLeft <= 0) return;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        float progress = ticksLeft / (float) total; // 1 -> 0

        switch (variant) {
            case 0 -> {
                boolean flash = !loud; // короткий кадр-вспышка: без чёрного фона
                if (!flash) ctx.fill(0, 0, w, h, 0xFF000000);
                if (flash || ticksLeft % (2 + layout) != 0) renderFace(ctx, FACES[face], w, h);
                if (RAND.nextInt(6) == 0) ctx.fill(0, 0, w, h, 0x78FFFFFF);
                bands(ctx, w, h, flash ? 10 : 16, 130);
            }
            case 1 -> bands(ctx, w, h, 6 + RAND.nextInt(6), 90);
            case 2 -> {
                int dark = (int) ((1f - progress) * 140);
                ctx.fill(0, 0, w, h, (Math.min(200, dark + 30) << 24));
                bands(ctx, w, h, 30, 160);
            }
            case 4 -> {
                if (RAND.nextInt(4) == 0) bands(ctx, w, h, 3, 60);
            }
            case 5 -> {
                bands(ctx, w, h, 10, 110);
                if (RAND.nextInt(5) == 0) ctx.fill(0, 0, w, h, RAND.nextBoolean() ? 0x2800FFFF : 0x28FF00FF);
            }
            case 6 -> { // самый страшный скример
                ctx.fill(0, 0, w, h, 0xFF000000);
                if (ticksLeft % 7 != 0) {
                    int big = (int) (Math.max(w, h) * (1.0 + (1f - progress) * 0.25));
                    drawFace(ctx, FINAL_FACE, (w - big) / 2 + RAND.nextInt(25) - 12, (h - big) / 2 + RAND.nextInt(25) - 12, big, big);
                }
                if (RAND.nextInt(4) == 0) ctx.fill(0, 0, w, h, 0x60FF0000);
                if (RAND.nextInt(9) == 0) ctx.fill(0, 0, w, h, 0xA0FFFFFF);
                bands(ctx, w, h, 26, 160);
            }
            case 7 -> { // ложная ошибка игры
                var tr = MinecraftClient.getInstance().textRenderer;
                ctx.fill(0, 0, w, h, 0xFF000000);
                String[] lines = {"Internal Exception: io.netty.handler.codec.DecoderException:",
                        "java.lang.IllegalStateException: Glitch is already here", "", "Connection lost"};
                for (int i = 0; i < lines.length; i++) {
                    ctx.drawCenteredTextWithShadow(tr, lines[i], w / 2, h / 2 - 30 + i * 14, i == 3 ? 0xFFFF5555 : 0xFFFFFFFF);
                }
                if (ticksLeft < 10) ctx.fill(0, 0, w, h, (int) ((1f - ticksLeft / 10f) * 255) << 24);
            }
            case 8 -> { // глаза во тьме
                ctx.fill(0, 0, w, h, 0xEB000000);
                Random er = new Random(seed + ticksLeft / 6);
                int n = 6 + (total - ticksLeft) / 8;
                for (int i = 0; i < n; i++) {
                    int ex = er.nextInt(Math.max(1, w - 30)), ey = er.nextInt(Math.max(1, h - 10)), s = 3 + er.nextInt(5);
                    ctx.fill(ex, ey, ex + s * 2, ey + s, 0xFF00FFFF);
                    ctx.fill(ex + s * 3, ey, ex + s * 5, ey + s, 0xFFFF00FF);
                }
            }
            default -> {
                int alpha = (int) (progress * 230);
                ctx.fill(0, 0, w, h, (alpha << 24) | 0xFFFFFF);
            }
        }
    }
}
