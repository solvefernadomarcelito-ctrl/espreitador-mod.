package com.espreitador;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class NightSpawner {

    // ===== AJUSTES =====
    /** Em qual noite ele comeca a aparecer (3 = terceira noite). */
    public static final int FIRST_NIGHT = 3;
    /** true = aparece toda noite a partir da terceira; false = so na terceira. */
    public static final boolean REPEAT_EVERY_NIGHT = true;
    public static final long NIGHT_START = 13000L;
    public static final long NIGHT_END = 23000L;

    private NightSpawner() {}

    public static boolean isNight(Level level) {
        long t = level.getDayTime() % 24000L;
        return t >= NIGHT_START && t < NIGHT_END;
    }

    public static void tick(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (!isNight(level)) return;
        long night = level.getDayTime() / 24000L + 1L;
        if (night < FIRST_NIGHT) return;
        if (!REPEAT_EVERY_NIGHT && night != FIRST_NIGHT) return;

        EspreitadorData data = EspreitadorData.get(level);
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
            if (data.getLastNight(p.getUUID()) >= night) continue;

            boolean alreadyAround = !level.getEntitiesOfClass(
                    EspreitadorEntity.class, p.getBoundingBox().inflate(160.0D)).isEmpty();
            if (alreadyAround || spawnNear(level, p)) {
                data.setLastNight(p.getUUID(), night);
            }
        }
    }

    /** Cria o Espreitador longe do jogador (32 a 48 blocos), fora do campo de visao dele. */
    public static boolean spawnNear(ServerLevel level, ServerPlayer player) {
        RandomSource rnd = level.random;
        Vec3 look = player.getViewVector(1.0F);
        Vec3 flatLook = new Vec3(look.x, 0, look.z).normalize();

        for (int i = 0; i < 80; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0D;
            double dist = 32.0D + rnd.nextDouble() * 16.0D;
            int x = Mth.floor(player.getX() + Math.cos(ang) * dist);
            int z = Mth.floor(player.getZ() + Math.sin(ang) * dist);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;

            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.isFaceSturdy(level, below, Direction.UP) || !belowState.getFluidState().isEmpty()) continue;
            if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
            if (level.getMaxLocalRawBrightness(pos) > 9) continue; // lugar escuro

            Vec3 to = new Vec3(x + 0.5D - player.getX(), 0, z + 0.5D - player.getZ()).normalize();
            if (flatLook.dot(to) > 0.5D) continue; // nao nasce na frente do jogador

            EspreitadorEntity e = ModEntities.ESPREITADOR.get().create(level);
            if (e == null) return false;
            e.moveTo(x + 0.5D, y, z + 0.5D, rnd.nextFloat() * 360.0F, 0.0F);
            e.setPersistenceRequired();
            e.setTargetPlayer(player.getUUID());
            level.addFreshEntity(e);
            return true;
        }
        return false;
    }
}
