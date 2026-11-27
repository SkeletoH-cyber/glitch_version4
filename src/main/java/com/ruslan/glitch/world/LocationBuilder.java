package com.ruslan.glitch.world;

import com.ruslan.glitch.GlitchMod;
import com.ruslan.glitch.block.ModBlocks;
import com.ruslan.glitch.entity.GlitchEntity;
import com.ruslan.glitch.entity.GlitchMinionEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

/** Строит содержимое каждого мира Глича при первом входе. Земля (y=62) приходит из JSON измерения. */
public final class LocationBuilder {
    private static final int F = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final int GROUND = 62;
    private static final int FLOOR = GROUND + 1;

    private static final Block[] COLORS = {
            Blocks.MAGENTA_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.BLACK_CONCRETE,
            Blocks.WHITE_CONCRETE, Blocks.RED_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.ORANGE_CONCRETE
    };

    private LocationBuilder() {}

    private static void set(ServerWorld w, int x, int y, int z, Block b) {
        w.setBlockState(new BlockPos(x, y, z), b.getDefaultState(), F);
    }

    private static void setState(ServerWorld w, int x, int y, int z, BlockState s) {
        w.setBlockState(new BlockPos(x, y, z), s, F);
    }

    private static void fill(ServerWorld w, int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        BlockState s = b.getDefaultState();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    w.setBlockState(m.set(x, y, z), s, F);
    }

    private static Block color(Random r) {
        if (r.nextInt(5) < 2) {
            Block[] own = {ModBlocks.GLITCH_BLOCK, ModBlocks.ERROR_BLOCK, ModBlocks.CORRUPTED_STONE};
            return own[r.nextInt(own.length)];
        }
        return COLORS[r.nextInt(COLORS.length)];
    }

    public static void build(ServerWorld w, int idx) {
        Random r = Random.create(9000L + idx);
        switch (idx) {
            case 0 -> staticPlains(w, r);
            case 1 -> mirrorHall(w, r);
            case 2 -> hollowVillage(w, r);
            case 3 -> torchCorridor(w);
            case 4 -> redWasteland(w, r);
            case 5 -> platforms(w, r);
            case 6 -> pixelDesert(w, r);
            case 7 -> library(w, r);
            case 8 -> blackGarden(w, r);
            case 9 -> corridor(w);
            default -> core(w);
        }
        addStructures(w, idx, r);
    }

    private static void addStructures(ServerWorld w, int idx, Random r) {
        String[] list = switch (idx) {
            case 0 -> new String[]{"obelisk", "obelisk", "arch", "castle", "well", "totem", "graveyard"};
            case 1 -> new String[]{"ring", "ring", "obelisk", "shrine", "totem"};
            case 2 -> new String[]{"ruin", "ruin", "ruin", "obelisk", "well", "graveyard"};
            case 4 -> new String[]{"tower", "tower", "pit", "obelisk", "castle", "gatehouse", "shrine"};
            case 6 -> new String[]{"obelisk", "arch", "pit", "totem", "totem", "wall"};
            case 8 -> new String[]{"ring", "tower", "ruin", "graveyard", "graveyard", "castle", "totem"};
            default -> new String[0];
        };
        for (String name : list) {
            double ang = r.nextDouble() * Math.PI * 2;
            int d = 18 + r.nextInt(50);
            Structures.place(w, new BlockPos((int) (Math.cos(ang) * d), FLOOR, (int) (Math.sin(ang) * d)), name, r);
        }
    }

    // 1. Цветные пятна на земле и столбы-помехи
    private static void staticPlains(ServerWorld w, Random r) {
        for (int i = 0; i < 160; i++) {
            int cx = r.nextInt(161) - 80, cz = r.nextInt(161) - 80, s = 1 + r.nextInt(3);
            fill(w, cx, GROUND, cz, cx + s, GROUND, cz + s, color(r));
        }
        for (int i = 0; i < 80; i++) {
            int x = r.nextInt(151) - 75, z = r.nextInt(151) - 75;
            if (Math.abs(x) < 5 && Math.abs(z) < 5) continue;
            fill(w, x, FLOOR, z, x, FLOOR + 2 + r.nextInt(9), z, color(r));
        }
    }

    // 2. Шахматный зал, колонны и стеклянные "зеркала"
    private static void mirrorHall(ServerWorld w, Random r) {
        for (int x = -90; x <= 90; x++)
            for (int z = -90; z <= 90; z++)
                set(w, x, GROUND, z, ((x + z) & 1) == 0 ? Blocks.WHITE_CONCRETE : Blocks.BLACK_CONCRETE);
        for (int gx = -60; gx <= 60; gx += 10)
            for (int gz = -60; gz <= 60; gz += 10) {
                if (gx == 0 && gz == 0) continue;
                fill(w, gx, FLOOR, gz, gx, FLOOR + 7, gz, r.nextInt(4) == 0 ? ModBlocks.GLITCH_PILLAR : Blocks.QUARTZ_PILLAR);
            }
        for (int i = 0; i < 34; i++) {
            int x = r.nextInt(121) - 60, z = r.nextInt(121) - 60;
            if (Math.abs(x) < 6 && Math.abs(z) < 6) continue;
            Block pane = r.nextInt(3) == 0 ? ModBlocks.STATIC_GLASS : Blocks.GRAY_STAINED_GLASS;
            if (r.nextBoolean()) fill(w, x, FLOOR, z, x + 8, FLOOR + 6, z, pane);
            else fill(w, x, FLOOR, z, x, FLOOR + 6, z + 8, pane);
        }
    }

    // 3. Деревня без жителей: дома, колодцы, фонари
    private static void hollowVillage(ServerWorld w, Random r) {
        for (int ring = 0; ring < 2; ring++) {
            int count = ring == 0 ? 10 : 8;
            int radius = ring == 0 ? 36 : 62;
            for (int i = 0; i < count; i++) {
                double ang = i * Math.PI * 2 / count + ring * 0.3;
                house(w, (int) Math.round(Math.cos(ang) * radius), (int) Math.round(Math.sin(ang) * radius));
            }
        }
        for (int i = 0; i < 6; i++) {
            double ang = i * Math.PI / 3;
            Structures.place(w, new BlockPos((int) Math.round(Math.cos(ang) * 22), FLOOR, (int) Math.round(Math.sin(ang) * 22)), "well", r);
        }
        for (int i = 0; i < 16; i++) {
            double ang = i * Math.PI / 8;
            int x = (int) Math.round(Math.cos(ang) * 26), z = (int) Math.round(Math.sin(ang) * 26);
            fill(w, x, FLOOR, z, x, FLOOR + 2, z, Blocks.OAK_FENCE);
            set(w, x, FLOOR + 3, z, Blocks.SOUL_LANTERN);
        }
    }

    private static void house(ServerWorld w, int hx, int hz) {
        fill(w, hx - 4, FLOOR, hz - 4, hx + 4, FLOOR + 4, hz + 4, Blocks.OAK_PLANKS);
        fill(w, hx - 3, FLOOR, hz - 3, hx + 3, FLOOR + 3, hz + 3, Blocks.AIR);
        fill(w, hx - 4, FLOOR + 5, hz - 4, hx + 4, FLOOR + 5, hz + 4, Blocks.SPRUCE_PLANKS);
        if (Math.abs(hx) >= Math.abs(hz)) {
            int wx = hx + (hx > 0 ? -4 : 4);
            fill(w, wx, FLOOR, hz, wx, FLOOR + 1, hz, Blocks.AIR);
        } else {
            int wz = hz + (hz > 0 ? -4 : 4);
            fill(w, hx, FLOOR, wz, hx, FLOOR + 1, wz, Blocks.AIR);
        }
        set(w, hx + 1, FLOOR + 3, hz + 4, Blocks.GLASS);
        set(w, hx - 1, FLOOR + 3, hz - 4, Blocks.GLASS);
        set(w, hx, FLOOR, hz, ModBlocks.GLITCH_LAMP);
    }

    // 4. Тёмный коридор с красными факелами: через 40 блоков позади появляется Глич
    private static void torchCorridor(ServerWorld w) {
        int len = 210;
        fill(w, -3, GROUND, -4, 3, GROUND, len, Blocks.STONE_BRICKS);
        fill(w, -3, FLOOR, -4, 3, FLOOR + 5, len, Blocks.DEEPSLATE_BRICKS);
        fill(w, -2, FLOOR, -3, 2, FLOOR + 4, len - 1, Blocks.AIR);
        BlockState torch = Blocks.REDSTONE_WALL_TORCH.getDefaultState();
        for (int z = 4; z < len - 2; z += 6) {
            boolean left = ((z / 6) & 1) == 0;
            if (left) setState(w, -2, FLOOR + 2, z, torch.with(HorizontalFacingBlock.FACING, Direction.EAST));
            else setState(w, 2, FLOOR + 2, z, torch.with(HorizontalFacingBlock.FACING, Direction.WEST));
        }
        for (int z = 25; z < len - 10; z += 19) { // трещины в стенах
            set(w, 2, FLOOR + 1, z, Blocks.CRACKED_DEEPSLATE_BRICKS);
            set(w, -2, FLOOR + 3, z + 4, Blocks.CRACKED_DEEPSLATE_BRICKS);
        }
    }

    // 5. Красная пустошь: множество перевёрнутых крестов
    private static void redWasteland(ServerWorld w, Random r) {
        for (int i = 0; i < 30; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            int d = 25 + r.nextInt(62);
            bigCross(w, (int) (Math.cos(ang) * d), (int) (Math.sin(ang) * d), 7 + r.nextInt(4), 2, 2, r.nextBoolean());
        }
        for (int i = 0; i < 90; i++) {
            int x = r.nextInt(161) - 80, z = r.nextInt(161) - 80;
            if (Math.abs(x) < 3 && Math.abs(z) < 3) continue;
            fill(w, x, FLOOR, z, x + r.nextInt(2), FLOOR + r.nextInt(2), z + r.nextInt(2),
                    r.nextInt(6) == 0 ? ModBlocks.GLITCH_BLOCK : Blocks.REDSTONE_BLOCK);
        }
    }

    private static void bigCross(ServerWorld w, int x, int z, int height, int barY, int barHalf, boolean axisX) {
        fill(w, x, FLOOR, z, x, FLOOR + height - 1, z, Blocks.NETHERRACK);
        for (int d = -barHalf; d <= barHalf; d++) {
            if (axisX) set(w, x + d, FLOOR + barY, z, Blocks.NETHERRACK);
            else set(w, x, FLOOR + barY, z + d, Blocks.NETHERRACK);
        }
        set(w, x, FLOOR + barY, z, Blocks.CRYING_OBSIDIAN);
    }

    // 6. Парящие платформы над пустотой (длинная дорожка)
    private static void platforms(ServerWorld w, Random r) {
        for (int i = 0; i < 18; i++) {
            int cx = i == 0 ? 0 : (i % 3 - 1) * 5, cz = i * 10;
            int rad = i == 0 ? 6 : 4 + r.nextInt(3);
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad; dz++)
                    if (dx * dx + dz * dz <= rad * rad)
                        set(w, cx + dx, GROUND, cz + dz, r.nextInt(7) == 0 ? ModBlocks.VOID_BLOCK : Blocks.OBSIDIAN);
            set(w, cx, GROUND, cz, Blocks.CRYING_OBSIDIAN);
            if (i % 4 == 3) {
                fill(w, cx, FLOOR, cz, cx, FLOOR + 4, cz, ModBlocks.GLITCH_PILLAR);
                set(w, cx, FLOOR + 5, cz, ModBlocks.GLITCH_LAMP);
            }
        }
    }

    // 7. Пиксельная пустыня: монолиты из цветного бетона
    private static void pixelDesert(ServerWorld w, Random r) {
        for (int i = 0; i < 70; i++) {
            int x = r.nextInt(181) - 90, z = r.nextInt(181) - 90;
            if (Math.abs(x) < 5 && Math.abs(z) < 5) continue;
            if (r.nextBoolean()) fill(w, x, FLOOR, z, x + 2, FLOOR + 2, z + 2, color(r));
            else fill(w, x, FLOOR, z, x, FLOOR + 3 + r.nextInt(11), z, color(r));
        }
        for (int i = 0; i < 70; i++) {
            int x = r.nextInt(181) - 90, z = r.nextInt(181) - 90;
            fill(w, x, GROUND, z, x + 2, GROUND, z + 2, color(r));
        }
    }

    // 8. Бесконечная библиотека: зал 81x81 с рядами полок
    private static void library(ServerWorld w, Random r) {
        fill(w, -40, GROUND, -40, 40, GROUND, 40, Blocks.DARK_OAK_PLANKS);
        fill(w, -40, FLOOR, -40, 40, FLOOR + 14, 40, Blocks.DARK_OAK_PLANKS);
        fill(w, -39, FLOOR, -39, 39, FLOOR + 13, 39, Blocks.AIR);
        for (int z : new int[]{-30, -24, -18, -12, 12, 18, 24, 30}) {
            for (int x = -36; x <= 36; x++) {
                if (Math.abs(x) <= 1 || Math.abs(x) % 12 == 0) continue; // проходы
                for (int dy = 0; dy < 6; dy++)
                    set(w, x, FLOOR + dy, z, r.nextInt(40) == 0 ? ModBlocks.ERROR_BLOCK : Blocks.BOOKSHELF);
            }
        }
        for (int x = -36; x <= 36; x += 8)
            for (int z = -36; z <= 36; z += 8)
                set(w, x, FLOOR + 14, z, r.nextInt(5) == 0 ? ModBlocks.GLITCH_LAMP : Blocks.SEA_LANTERN);
    }

    // 9. Чёрный сад: мёртвые деревья с плачущим обсидианом и глитч-блоками
    private static void blackGarden(ServerWorld w, Random r) {
        for (int i = 0; i < 90; i++) {
            int x = r.nextInt(161) - 80, z = r.nextInt(161) - 80;
            if (Math.abs(x) < 5 && Math.abs(z) < 5) continue;
            int h = 5 + r.nextInt(6);
            fill(w, x, FLOOR, z, x, FLOOR + h - 1, z, Blocks.DARK_OAK_LOG);
            set(w, x + 1, FLOOR + h - 3, z, Blocks.DARK_OAK_LOG);
            set(w, x - 1, FLOOR + h - 2, z, Blocks.DARK_OAK_LOG);
            set(w, x, FLOOR + h - 4, z + 1, Blocks.DARK_OAK_LOG);
            set(w, x, FLOOR + h, z, Blocks.CRYING_OBSIDIAN);
            if (r.nextInt(3) == 0) set(w, x + 1, FLOOR + h - 3, z + 1, ModBlocks.GLITCH_BLOCK);
        }
    }

    // 10. Бесконечный коридор длиной 250 блоков
    private static void corridor(ServerWorld w) {
        fill(w, -3, GROUND, -4, 3, GROUND, 250, Blocks.STONE_BRICKS);
        fill(w, -3, FLOOR, -4, 3, FLOOR + 5, 250, Blocks.STONE_BRICKS);
        fill(w, -2, FLOOR, -3, 2, FLOOR + 4, 249, Blocks.AIR);
        for (int z = 6; z < 248; z += 12) set(w, 0, FLOOR + 5, z, Blocks.GLOWSTONE);
        for (int z = 20; z < 245; z += 17) {
            set(w, 2, FLOOR + 1, z, Blocks.CRACKED_STONE_BRICKS);
            set(w, -2, FLOOR + 2, z + 3, ModBlocks.ERROR_BLOCK);
        }
    }

    // 11. Ядро: круглая арена радиуса 50, колонны и огромный крест
    private static void core(ServerWorld w) {
        for (int dx = -50; dx <= 50; dx++)
            for (int dz = -50; dz <= 50; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 <= 2500) set(w, dx, GROUND, dz, d2 >= 2304 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
            }
        for (int i = 0; i < 12; i++) {
            double ang = i * Math.PI / 6;
            int x = (int) Math.round(Math.cos(ang) * 38), z = (int) Math.round(Math.sin(ang) * 38);
            fill(w, x, FLOOR, z, x, FLOOR + 13, z, i % 3 == 0 ? ModBlocks.GLITCH_PILLAR : Blocks.OBSIDIAN);
            set(w, x, FLOOR + 14, z, i % 2 == 0 ? Blocks.CRYING_OBSIDIAN : ModBlocks.GLITCH_LAMP);
        }
        bigCross(w, 0, 18, 20, 6, 6, true);
        fill(w, -1, FLOOR + 20, 18, 1, FLOOR + 20, 18, Blocks.REDSTONE_BLOCK);
    }

    // ------------------------------------------------------------------ население

    public static void populate(ServerWorld lw, int idx, ServerPlayerEntity p, long visitTicks) {
        Locations.Loc loc = Locations.get(idx);
        for (int i = 0; i < loc.minions(); i++) {
            BlockPos s = GlitchDirector.findSpotAround(lw, new BlockPos(0, FLOOR, 0), 10, loc.area());
            if (s == null) continue;
            GlitchMinionEntity m = GlitchMod.MINION.create(lw);
            if (m == null) continue;
            m.refreshPositionAndAngles(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, lw.random.nextFloat() * 360f, 0f);
            lw.spawnEntity(m);
        }
        if (loc.glitch() != null) {
            long delay = loc.glitch() == GlitchEntity.Mode.WATCH ? 40 : 100 + lw.random.nextInt(100);
            Dreams.scheduleGlitch(p, lw, loc.glitch(), delay, (int) visitTicks + 200);
        }
    }
}
