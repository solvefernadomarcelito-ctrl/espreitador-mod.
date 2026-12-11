package com.espreitador;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Espreitador.MODID)
public class ModEvents {

    /** Quando o servidor/mundo carrega: coloca o bau com o bilhete (uma unica vez por mundo). */
    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        EspreitadorData data = EspreitadorData.get(overworld);
        if (!data.chestPlaced) {
            NoteChest.placeNearSpawn(overworld);
            data.chestPlaced = true;
            data.setDirty();
        }
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % 40L != 0L) return;
        NightSpawner.tick(level);
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("espreitador")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    boolean ok = NightSpawner.spawnNear(p.serverLevel(), p);
                    ctx.getSource().sendSuccess(() -> Component.literal(ok
                            ? "Espreitador invocado (ele some de dia: use /time set 14000)."
                            : "Nao achei um lugar bom pra ele."), true);
                    return ok ? 1 : 0;
                }))
                .then(Commands.literal("bau").executes(ctx -> {
                    NoteChest.placeNearSpawn(ctx.getSource().getServer().overworld());
                    ctx.getSource().sendSuccess(() -> Component.literal("Bau colocado perto do spawn."), true);
                    return 1;
                })));
    }
}
