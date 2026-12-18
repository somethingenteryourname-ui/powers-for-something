package dev.powerroulette.client;

import dev.powerroulette.effect.Effect;
import dev.powerroulette.effect.Roulette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/** The panel in the top-left corner, the spinning reel, and the big reveal banner. */
public final class RouletteHud {

    private RouletteHud() {
    }

    private static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    /** Rainbow color that moves over time. */
    private static int rainbow(double offset) {
        double t = System.currentTimeMillis() / 600.0 + offset;
        int r = (int) (Math.sin(t) * 127 + 128);
        int g = (int) (Math.sin(t + 2.1) * 127 + 128);
        int b = (int) (Math.sin(t + 4.2) * 127 + 128);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;
        if (ClientRoulette.active) panel(ctx, tr);
        if (ClientRoulette.active) countdown(ctx, tr);
        if (ClientRoulette.spinning()) reel(ctx, tr, mc);
        if (ClientRoulette.revealed != null) reveal(ctx, tr);
    }

    // ------------------------------------------------------------------ the panel

    private static void panel(DrawContext ctx, TextRenderer tr) {
        int x = 4, y = 4, w = 184;
        Effect e = ClientRoulette.current;
        int secs = ClientRoulette.secondsToSwap();
        boolean spinning = ClientRoulette.spinning() || (e == null && ClientRoulette.ticksLeft <= Roulette.SPIN);

        List<OrderedText> desc = e == null ? List.of() : tr.wrapLines(Text.literal(e.description), w - 12);
        int lines = Math.min(3, desc.size());
        int h = e == null ? 34 : 30 + lines * 10 + (e.ability != null ? 12 : 0) + 12;
        int col = e == null ? rainbow(0) : opaque(e.color);

        ctx.fill(x, y, x + w, y + h, 0xA0000000);
        ctx.fill(x, y, x + 2, y + h, col);
        ctx.fill(x, y, x + w, y + 1, argb(160, col));

        if (e == null) {
            String title = spinning ? "\u2726 THE ROULETTE IS SPINNING \u2726" : "\u2726 POWER ROULETTE \u2726";
            ctx.drawText(tr, Text.literal(title), x + 6, y + 5, rainbow(0.5), true);
            String sub = spinning ? "What will you get...?" : "First roll in " + secs + "s";
            ctx.drawText(tr, Text.literal(sub), x + 6, y + 18, 0xFFCCCCCC, true);
            return;
        }

        // kind + tier
        String kind = e.good() ? "\u2726 SUPER POWER" : "\u2620 CURSE";
        ctx.drawText(tr, Text.literal(kind), x + 6, y + 4, e.good() ? 0xFFFFD54F : 0xFFFF5555, true);
        String tierLabel = e.tier.label;
        int tierCol = e.tier.rank == 4 ? (e.good() ? rainbow(0) : ((System.currentTimeMillis() / 300) % 2 == 0 ? 0xFFFF0000 : 0xFF880000))
                : opaque(e.tier.color);
        ctx.drawText(tr, Text.literal(tierLabel), x + w - 5 - tr.getWidth(tierLabel), y + 4, tierCol, true);

        // name, a bit bigger
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x + 6, y + 15);
        ctx.getMatrices().scale(1.25f, 1.25f);
        ctx.drawText(tr, Text.literal(e.name), 0, 0, col, true);
        ctx.getMatrices().popMatrix();

        int ry = y + 29;
        for (int i = 0; i < lines; i++) {
            ctx.drawText(tr, desc.get(i), x + 6, ry, 0xFFBBBBBB, true);
            ry += 10;
        }

        // the active ability
        if (e.ability != null) {
            String key = PowerRouletteClient.abilityKey.getBoundKeyLocalizedText().getString();
            String label = "[" + key + "] " + e.abilityName;
            if (tr.getWidth(label) > w - 62) label = tr.trimToWidth(label, w - 68) + "..";
            int cd = ClientRoulette.cooldown;
            ctx.drawText(tr, Text.literal(label), x + 6, ry + 1, cd > 0 ? 0xFFAAAAAA : 0xFFFFFFFF, true);
            int barW = 46, bx = x + w - 6 - barW, by = ry;
            ctx.fill(bx, by, bx + barW, by + 10, 0xFF222222);
            if (cd <= 0) {
                ctx.fill(bx, by, bx + barW, by + 10, col);
                ctx.drawText(tr, Text.literal("READY"), bx + (barW - tr.getWidth("READY")) / 2, by + 1, 0xFFFFFFFF, true);
            } else {
                float f = ClientRoulette.cooldownTotal <= 0 ? 1f : 1f - cd / (float) ClientRoulette.cooldownTotal;
                ctx.fill(bx, by, bx + Math.round(barW * Math.max(0, Math.min(1, f))), by + 10, 0xFF5A5A5A);
                String s = String.format("%.1fs", cd / 20f);
                ctx.drawText(tr, Text.literal(s), bx + (barW - tr.getWidth(s)) / 2, by + 1, 0xFFFF8080, true);
            }
            ry += 12;
        }

        // time until the next swap
        int total = Math.max(1, ClientRoulette.interval - Roulette.SPIN);
        int left = Math.max(0, ClientRoulette.ticksLeft - Roulette.SPIN);
        float f = left / (float) total;
        boolean warn = secs <= 5;
        boolean blink = (System.currentTimeMillis() / 250) % 2 == 0;
        String t = warn ? "SWAP IN " + secs + "!" : "Next swap " + secs + "s";
        int tcol = warn ? (blink ? 0xFFFF4444 : 0xFFFFFFFF) : 0xFF999999;
        ctx.drawText(tr, Text.literal(t), x + 6, ry + 2, tcol, true);
        int bx = x + 10 + tr.getWidth(t), bw = x + w - 6 - bx;
        ctx.fill(bx, ry + 4, bx + bw, ry + 8, 0xFF222222);
        ctx.fill(bx, ry + 4, bx + Math.round(bw * f), ry + 8, warn ? tcol : col);
    }

    // ------------------------------------------------------------------ 3, 2, 1...

    private static void countdown(DrawContext ctx, TextRenderer tr) {
        if (ClientRoulette.spinning() || ClientRoulette.revealed != null) return;
        int left = ClientRoulette.ticksLeft - Roulette.SPIN;
        if (left <= 0 || left > 60) return;
        int n = (left + 19) / 20;
        float inSecond = 1f - ((left % 20) / 20f); // 0 at the start of each number, 1 at its end
        float scale = 3.2f - inSecond * 1.2f;
        int alpha = (int) (255 * (1f - inSecond * 0.6f));
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        String s = String.valueOf(n);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(sw / 2f, sh / 2f - 46);
        ctx.getMatrices().scale(scale, scale);
        ctx.drawText(tr, Text.literal(s), -tr.getWidth(s) / 2, -4, argb(alpha, n == 1 ? 0xFF4444 : 0xFFD54F), true);
        ctx.getMatrices().popMatrix();
    }

    // ------------------------------------------------------------------ the reel

    private static void reel(DrawContext ctx, TextRenderer tr, MinecraftClient mc) {
        List<Effect> reel = ClientRoulette.reel;
        if (reel.isEmpty()) return;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        int boxW = 230, rowH = 20, rows = 5;
        int boxH = rowH * rows;
        int x1 = sw / 2 - boxW / 2, x2 = x1 + boxW;
        int cy = sh / 2 - 40;
        int y1 = cy - boxH / 2, y2 = y1 + boxH;
        float t = ClientRoulette.spinProgress();
        boolean landed = t >= 1f;

        // frame with rainbow lights that chase around it
        ctx.fill(x1 - 4, y1 - 16, x2 + 4, y2 + 4, 0xE0101018);
        ctx.fill(x1 - 4, y1 - 16, x2 + 4, y1 - 15, rainbow(0));
        ctx.fill(x1 - 4, y2 + 3, x2 + 4, y2 + 4, rainbow(1.5));
        for (int i = 0; i < 12; i++) {
            int lx = x1 - 2 + i * (boxW + 4) / 11;
            int on = (int) ((System.currentTimeMillis() / 70 + i) % 3);
            ctx.fill(lx - 1, y1 - 14, lx + 2, y1 - 11, on == 0 ? 0xFFFFFFFF : rainbow(i * 0.5));
            ctx.fill(lx - 1, y2, lx + 2, y2 + 3, on == 1 ? 0xFFFFFFFF : rainbow(i * 0.5 + 1));
        }
        String title = landed ? "\u2605 RESULT \u2605" : "\u2726 POWER ROULETTE \u2726";
        ctx.drawCenteredTextWithShadow(tr, Text.literal(title), sw / 2, y1 - 9, landed ? 0xFFFFFFFF : rainbow(0.3));

        double pos = ClientRoulette.reelPosition();
        int base = (int) Math.floor(pos);
        double frac = pos - base;

        // click each time a new row passes the middle (faster clicks while it spins fast)
        if (base != ClientRoulette.lastReelIndex && mc.player != null) {
            ClientRoulette.lastReelIndex = base;
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 0.6f, 1.0f + (float) (base % 3) * 0.15f);
        }

        ctx.enableScissor(x1, y1, x2, y2);
        // the middle row (where it lands)
        int midTop = cy - rowH / 2;
        for (int k = -3; k <= 3; k++) {
            int idx = base + k;
            if (idx < 0 || idx >= reel.size()) continue;
            Effect e = reel.get(idx);
            double rowY = cy + (k - frac) * rowH;
            int ty = (int) Math.round(rowY) - 4;
            double dist = Math.abs(k - frac);
            int alpha = (int) (255 * Math.max(0.25, 1 - dist * 0.32));
            int band = e.good() ? 0x1F5F2F : 0x5F1F1F;
            ctx.fill(x1, (int) Math.round(rowY - rowH / 2.0) + 1, x2, (int) Math.round(rowY + rowH / 2.0) - 1, argb(alpha / 2, band));
            String label = (e.good() ? "\u2726 " : "\u2620 ") + e.name;
            ctx.drawCenteredTextWithShadow(tr, Text.literal(label), sw / 2, ty, argb(alpha, e.color));
        }
        ctx.disableScissor();

        // selector arrows and lines around the middle row
        int selCol = landed ? ((System.currentTimeMillis() / 120) % 2 == 0 ? 0xFFFFFFFF : opaque(ClientRoulette.spinResult.color)) : 0xFFFFD54F;
        ctx.fill(x1, midTop, x2, midTop + 1, selCol);
        ctx.fill(x1, midTop + rowH - 1, x2, midTop + rowH, selCol);
        ctx.drawText(tr, Text.literal("\u25B6"), x1 + 4, cy - 4, selCol, true);
        ctx.drawText(tr, Text.literal("\u25C0"), x2 - 10, cy - 4, selCol, true);
        if (landed) {
            // a quick white flash when it lands
            long since = System.currentTimeMillis() - ClientRoulette.spinStart - ClientRoulette.spinMillis;
            int a = (int) (200 - since * 0.8);
            if (a > 0) ctx.fill(x1, midTop, x2, midTop + rowH, argb(a, 0xFFFFFF));
        }
    }

    // ------------------------------------------------------------------ the reveal banner

    private static void reveal(DrawContext ctx, TextRenderer tr) {
        Effect e = ClientRoulette.revealed;
        long ms = System.currentTimeMillis() - ClientRoulette.revealStart;
        float t = ms / (float) ClientRoulette.REVEAL_MILLIS;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        float in = Math.min(1f, ms / 250f);
        float out = t > 0.8f ? Math.max(0f, 1f - (t - 0.8f) / 0.2f) : 1f;
        float a = in * out;

        // screen tint: gold for powers, red for curses, stronger for higher tiers
        int tint = e.good() ? 0xFFC400 : 0xB00000;
        int tintA = (int) ((40 + e.tier.rank * 22) * a * Math.max(0.3f, 1f - ms / 1200f));
        ctx.fill(0, 0, sw, sh, argb(tintA, tint));
        if (!e.good() && e.tier.rank >= 3) {
            // dark edges for nasty curses
            int edge = (int) (150 * a);
            for (int i = 0; i < 6; i++) {
                int ea = edge / (i + 1);
                ctx.fill(0, i * 6, sw, i * 6 + 6, argb(ea, 0x000000));
                ctx.fill(0, sh - i * 6 - 6, sw, sh - i * 6, argb(ea, 0x000000));
            }
        }

        // headline pops in big, then settles
        float pop = ms < 300 ? 1.6f - (ms / 300f) * 0.6f : 1f;
        String head = e.good() ? "SUPER POWER!" : "CURSED!";
        int headCol = e.good() ? (e.tier.rank == 4 ? rainbow(0) : 0xFFFFD54F) : 0xFFFF3B3B;
        int cy = sh / 2 - 70;
        // shake the headline for brutal curses
        float jx = 0, jy = 0;
        if (!e.good() && e.tier.rank >= 3 && ms < 1200) {
            jx = (float) (Math.sin(ms * 0.13) * 3 * (1 - ms / 1200f));
            jy = (float) (Math.cos(ms * 0.17) * 2 * (1 - ms / 1200f));
        }
        drawScaled(ctx, tr, head, sw / 2f + jx, cy + jy, 3.0f * pop, argb((int) (255 * a), headCol));
        drawScaled(ctx, tr, e.name, sw / 2f, cy + 34, 2.0f, argb((int) (255 * a), e.color));
        int tierCol = e.tier.rank == 4 && e.good() ? rainbow(1) : opaque(e.tier.color);
        drawScaled(ctx, tr, "- " + e.tier.label + " -", sw / 2f, cy + 54, 1.2f, argb((int) (255 * a), tierCol));
        List<OrderedText> lines = tr.wrapLines(Text.literal(e.description), 260);
        int ly = cy + 68;
        for (OrderedText line : lines) {
            int lw = tr.getWidth(line);
            ctx.drawText(tr, line, sw / 2 - lw / 2, ly, argb((int) (230 * a), 0xDDDDDD), true);
            ly += 10;
        }
        if (e.ability != null) {
            String key = PowerRouletteClient.abilityKey.getBoundKeyLocalizedText().getString();
            String s = "Press [" + key + "] for " + e.abilityName;
            ctx.drawCenteredTextWithShadow(tr, Text.literal(s), sw / 2, ly + 4, argb((int) (255 * a), 0xFFFF55));
        }
    }

    private static void drawScaled(DrawContext ctx, TextRenderer tr, String s, float cx, float y, float scale, int color) {
        if ((color >>> 24) < 8) return;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, y);
        ctx.getMatrices().scale(scale, scale);
        ctx.drawText(tr, Text.literal(s), -tr.getWidth(s) / 2, 0, color, true);
        ctx.getMatrices().popMatrix();
    }
}
