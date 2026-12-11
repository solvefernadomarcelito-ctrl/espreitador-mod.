package com.espreitador;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Coloca o bau com o bilhete perto do spawn do mundo. */
public final class NoteChest {

    public static final String NOTE = "Se tem 3 noites ate ele vim, gulosos";

    private NoteChest() {}

    public static void placeNearSpawn(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int r = 3; r <= 14; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = spawn.getX() + dx;
                    int z = spawn.getZ() + dz;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockPos below = pos.below();
                    BlockState bs = level.getBlockState(below);
                    if (bs.isFaceSturdy(level, below, Direction.UP)
                            && bs.getFluidState().isEmpty()
                            && level.getBlockState(pos).isAir()) {
                        place(level, pos);
                        return;
                    }
                }
            }
        }
        place(level, spawn); // plano B
    }

    private static void place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity chest) {
            chest.setItem(13, makeNote());
            chest.setChanged();
        }
    }

    private static ItemStack makeNote() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Bilhete");
        tag.putString("author", "???");
        ListTag pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(NOTE))));
        tag.put("pages", pages);
        tag.putBoolean("resolved", true);
        return book;
    }
}
