package com.espreitador;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * O Espreitador.
 *
 * WATCH  : parado, longe, so observando o jogador.
 * STALK  : se o jogador nao notou ele, vem devagar atras.
 * CHASE  : jogador olhou pra ele -> corre atras (20 de dano ao encostar).
 * AMBUSH : jogador entrou numa casa -> abre a porta e se esconde ao lado dela.
 *          Se a porta for fechada, depois de 10s ele quebra e corre atras.
 * De dia ele some.
 */
public class EspreitadorEntity extends Monster {

    public enum Mode { WATCH, STALK, CHASE, AMBUSH }

    private enum AmbushStage { APPROACH, WAIT }

    private record DoorInfo(BlockPos pos, Direction out) {}

    // ===================== AJUSTES (mexa aqui) =====================
    /** Distancia maxima em que o jogador "repara" nele. */
    public static final double NOTICE_RANGE = 90.0D;
    /** Quao centralizado ele precisa estar na mira (0.97 = ~14 graus). */
    public static final double NOTICE_DOT = 0.97D;
    /** Quanto tempo observando (sem ser notado) antes de comecar a seguir devagar. */
    public static final int WATCH_BEFORE_STALK_TICKS = 20 * 15;
    /** Multiplicadores da velocidade base (0.30). */
    public static final double CHASE_SPEED = 1.25D;
    public static final double STALK_SPEED = 0.45D;
    /** Tempo com a porta fechada ate ele quebrar (20 ticks = 1 segundo). */
    public static final int DOOR_BREAK_TICKS = 20 * 10;
    /** Dano ao encostar. */
    public static final double TOUCH_DAMAGE = 20.0D;
    public static final int ATTACK_COOLDOWN = 40;
    public static final int DOOR_SCAN_RADIUS = 14;
    // ================================================================

    private Mode mode = Mode.WATCH;
    private AmbushStage stage = AmbushStage.APPROACH;
    private UUID targetId;
    private int watchTicks;
    private int attackCooldown;
    private int noPlayerTicks;
    private int closedTicks;
    private int ambushTicks;
    private boolean indoorsCached;
    private BlockPos doorPos;
    private BlockPos outsideSpot;
    private BlockPos hideSpot;
    private Direction outDir;

    public EspreitadorEntity(EntityType<? extends EspreitadorEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, TOUCH_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 96.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    public void setTargetPlayer(UUID id) {
        this.targetId = id;
    }

    // ------------------------------------------------------------
    // CEREBRO
    // ------------------------------------------------------------
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (attackCooldown > 0) attackCooldown--;

        // de dia ele some
        if (level().dimension() == Level.OVERWORLD && !NightSpawner.isNight(level())) {
            vanish();
            return;
        }

        Player target = resolveTarget();
        if (target == null) {
            getNavigation().stop();
            if (++noPlayerTicks > 20 * 30) vanish();
            return;
        }
        noPlayerTicks = 0;

        switch (mode) {
            case WATCH -> tickWatch(target);
            case STALK -> tickStalk(target);
            case CHASE -> tickChase(target);
            case AMBUSH -> tickAmbush(target);
        }
    }

    private void tickWatch(Player target) {
        getNavigation().stop();
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        watchTicks++;
        if (isBeingLookedAt(target)) {
            startChase(target);
        } else if (watchTicks >= WATCH_BEFORE_STALK_TICKS) {
            mode = Mode.STALK;
        }
    }

    private void tickStalk(Player target) {
        if (isBeingLookedAt(target)) {
            startChase(target);
            return;
        }
        if (maybeAmbush(target)) return;
        moveToward(target, STALK_SPEED);
        tryTouchAttack(target);
    }

    private void tickChase(Player target) {
        if (maybeAmbush(target)) return;
        moveToward(target, CHASE_SPEED);
        tryTouchAttack(target);
    }

    private void tickAmbush(Player target) {
        ambushTicks++;

        BlockState st = level().getBlockState(doorPos);
        boolean doorOk = st.is(BlockTags.WOODEN_DOORS) && st.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
        if (!doorOk) { // porta sumiu
            startChase(target);
            return;
        }

        if (distanceTo(target) < 2.5F) { // jogador saiu / esta colado nele
            startChase(target);
            return;
        }

        if (tickCount % 10 == 0) indoorsCached = isIndoors(level(), target);
        if (!indoorsCached) { // jogador saiu por outro lugar
            startChase(target);
            return;
        }

        boolean open = st.getValue(DoorBlock.OPEN);

        if (stage == AmbushStage.APPROACH) {
            moveToPos(outsideSpot, CHASE_SPEED);
            if (distanceToSqr(Vec3.atBottomCenterOf(outsideSpot)) < 2.5D) {
                if (!open && st.getBlock() instanceof DoorBlock door) {
                    door.setOpen(this, level(), st, doorPos, true);
                }
                stage = AmbushStage.WAIT;
                closedTicks = 0;
            } else if (ambushTicks > 20 * 20) { // nao conseguiu chegar na porta
                breakDoor();
                startChase(target);
            }
        } else {
            if (distanceToSqr(Vec3.atBottomCenterOf(hideSpot)) > 0.6D) {
                moveToPos(hideSpot, CHASE_SPEED * 0.6D);
            } else {
                getNavigation().stop();
            }
            getLookControl().setLookAt(doorPos.getX() + 0.5D, doorPos.getY() + 1.0D, doorPos.getZ() + 0.5D);

            if (!open) closedTicks++; else closedTicks = 0;
            if (closedTicks >= DOOR_BREAK_TICKS) {
                breakDoor();
                startChase(target);
            }
        }
    }

    // ------------------------------------------------------------
    // AUXILIARES
    // ------------------------------------------------------------
    private void startChase(Player target) {
        if (mode != Mode.CHASE && target instanceof ServerPlayer sp) {
            sp.playNotifySound(SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.0F, 0.5F);
            this.playSound(SoundEvents.ENDERMAN_SCREAM, 2.0F, 0.5F);
        }
        mode = Mode.CHASE;
    }

    private void moveToward(Player target, double speed) {
        if (tickCount % 5 == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(target, speed);
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private void moveToPos(BlockPos pos, double speed) {
        if (tickCount % 10 == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, speed);
        }
    }

    private void tryTouchAttack(Player p) {
        if (attackCooldown > 0) return;
        if (getBoundingBox().inflate(0.35D, 0.1D, 0.35D).intersects(p.getBoundingBox())) {
            swing(InteractionHand.MAIN_HAND);
            if (doHurtTarget(p)) {
                attackCooldown = ATTACK_COOLDOWN;
            }
        }
    }

    /** O jogador esta olhando diretamente pra ele (e tem linha de visao)? */
    private boolean isBeingLookedAt(Player p) {
        Vec3 center = getBoundingBox().getCenter();
        Vec3 to = center.subtract(p.getEyePosition());
        double dist = to.length();
        if (dist > NOTICE_RANGE) return false;
        if (dist < 0.5D) return true;
        double dot = p.getViewVector(1.0F).dot(to.normalize());
        return dot > NOTICE_DOT && p.hasLineOfSight(this);
    }

    private Player resolveTarget() {
        Player p = null;
        if (targetId != null) p = level().getPlayerByUUID(targetId);
        if (p == null || !p.isAlive() || p.isCreative() || p.isSpectator() || distanceToSqr(p) > 160.0D * 160.0D) {
            p = level().getNearestPlayer(getX(), getY(), getZ(), 128.0D, true);
            targetId = (p == null) ? null : p.getUUID();
        }
        return p;
    }

    private void vanish() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0D, getZ(), 25, 0.3D, 0.8D, 0.3D, 0.02D);
        }
        discard();
    }

    // ------------------------------------------------------------
    // CASA / PORTA
    // ------------------------------------------------------------
    /** Jogador esta "dentro de casa": teto solido por cima e paredes em pelo menos 3 lados. */
    public static boolean isIndoors(Level lvl, Player p) {
        BlockPos head = BlockPos.containing(p.getX(), p.getEyeY(), p.getZ());
        boolean roof = false;
        for (int i = 1; i <= 8; i++) {
            BlockPos q = head.above(i);
            BlockState s = lvl.getBlockState(q);
            if (!s.is(BlockTags.LEAVES) && !s.getCollisionShape(lvl, q).isEmpty()) {
                roof = true;
                break;
            }
        }
        if (!roof) return false;

        int walls = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (int d = 1; d <= 10; d++) {
                BlockPos q = head.relative(dir, d);
                if (!lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty()) {
                    walls++;
                    break;
                }
            }
        }
        return walls >= 3;
    }

    private boolean maybeAmbush(Player target) {
        if (tickCount % 20 != 0) return false;
        if (!isIndoors(level(), target)) return false;

        DoorInfo d = findDoor(target);
        if (d == null) return false;

        doorPos = d.pos();
        outDir = d.out();
        outsideSpot = doorPos.relative(outDir);
        hideSpot = pickHideSpot();
        stage = AmbushStage.APPROACH;
        ambushTicks = 0;
        closedTicks = 0;
        indoorsCached = true;
        mode = Mode.AMBUSH;
        return true;
    }

    /** Acha a porta de madeira mais proxima do jogador que liga a casa ao lado de fora. */
    private DoorInfo findDoor(Player p) {
        Level lvl = level();
        BlockPos c = p.blockPosition();
        int r = DOOR_SCAN_RADIUS;
        DoorInfo best = null;
        double bestD = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 3, r))) {
            BlockState st = lvl.getBlockState(pos);
            if (!st.is(BlockTags.WOODEN_DOORS)) continue;
            if (st.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;

            Direction f = st.getValue(DoorBlock.FACING);
            int la = lvl.getBrightness(LightLayer.SKY, pos.relative(f));
            int lb = lvl.getBrightness(LightLayer.SKY, pos.relative(f.getOpposite()));
            Direction out;
            if (la >= 12 && la > lb) out = f;
            else if (lb >= 12 && lb > la) out = f.getOpposite();
            else continue; // porta interna

            double d = pos.distSqr(c);
            if (d < bestD) {
                bestD = d;
                best = new DoorInfo(pos.immutable(), out);
            }
        }
        return best;
    }

    /** Lugar encostado na parede, ao lado da porta (fora da casa). */
    private BlockPos pickHideSpot() {
        Direction[] sides = { outDir.getClockWise(), outDir.getCounterClockWise() };
        for (Direction side : sides) {
            BlockPos c = outsideSpot.relative(side);
            if (isStandable(c)) return c;
        }
        return outsideSpot;
    }

    private boolean isStandable(BlockPos pos) {
        Level lvl = level();
        BlockPos below = pos.below();
        return lvl.getBlockState(pos).getCollisionShape(lvl, pos).isEmpty()
                && lvl.getBlockState(pos.above()).getCollisionShape(lvl, pos.above()).isEmpty()
                && lvl.getBlockState(below).isFaceSturdy(lvl, below, Direction.UP);
    }

    private void breakDoor() {
        if (doorPos == null) return;
        Level lvl = level();
        BlockState st = lvl.getBlockState(doorPos);
        if (st.is(BlockTags.WOODEN_DOORS)) {
            lvl.playSound(null, doorPos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 2.0F, 0.7F);
            lvl.destroyBlock(doorPos, true, this);
            BlockPos up = doorPos.above();
            if (lvl.getBlockState(up).is(BlockTags.WOODEN_DOORS)) {
                lvl.destroyBlock(up, false, this);
            }
        }
    }

    // ------------------------------------------------------------
    // MISC
    // ------------------------------------------------------------
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ZOMBIE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ZOMBIE_STEP, 0.15F, 1.0F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Mode", mode.ordinal());
        tag.putInt("WatchTicks", watchTicks);
        if (targetId != null) tag.putUUID("Target", targetId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        Mode[] all = Mode.values();
        mode = all[Math.max(0, Math.min(tag.getInt("Mode"), all.length - 1))];
        if (mode == Mode.AMBUSH) mode = Mode.CHASE;
        watchTicks = tag.getInt("WatchTicks");
        if (tag.hasUUID("Target")) targetId = tag.getUUID("Target");
    }
}
