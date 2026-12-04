package io.github.horonet.terminal;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Network Terminal: shows the storages and machines of the network it stands in, all in one window with real
 * slots side by side. Sneak + right-click with an empty hand shows the network overview.
 */
public class TerminalBlock extends Block implements EntityBlock {
    public static final MapCodec<TerminalBlock> CODEC = simpleCodec(TerminalBlock::new);

    public TerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TerminalBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) { // network overview
                io.github.horonet.lan.RouterBlockEntity router = io.github.horonet.lan.NetIndex.covering(level, pos);
                if (router == null) {
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("horonet.net.no_network"), true);
                } else {
                    io.github.horonet.lan.NetView.toggle(sp, router);
                }
            } else {
                ManagerMenu.open(sp, pos);
            }
        }
        return InteractionResult.CONSUME;
    }
}
