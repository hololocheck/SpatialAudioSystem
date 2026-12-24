package com.spatialaudiosystem.block;

import com.spatialaudiosystem.blockentity.ModBlockEntities;
import com.spatialaudiosystem.blockentity.PlaybackDeviceBlockEntity;
import com.spatialaudiosystem.item.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class PlaybackDeviceBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final MapCodec<PlaybackDeviceBlock> CODEC = simpleCodec(PlaybackDeviceBlock::new);

    public PlaybackDeviceBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * The sound handy's click is the handy's: a block is asked before the item, and {@link #useWithoutItem} consumes
     * every click, so without this {@code SoundHandyItem.useOn} was never reached (found 2026-12-24). It is asked here
     * and not left to {@code ItemStack.useOn}, which turns a player in adventure mode away before the item. A device
     * nobody owns yet still opens, because the first open is what settles its owner.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(ModItems.SOUND_HANDY.get())
                && level.getBlockEntity(pos) instanceof PlaybackDeviceBlockEntity device && device.getOwnerUUID() != null
                && stack.getItem().useOn(new UseOnContext(player, hand, hitResult)).consumesAction()) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof PlaybackDeviceBlockEntity blockEntity) {
                ((ServerPlayer) player).openMenu(blockEntity, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Output is the block entity's; the block is only the face the wire touches. */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /**
     * Weak power on every face, like a comparator's: dust, a lamp, a repeater or a piston
     * touching the device see it. Deliberately not strong power (getDirectSignal is left at
     * zero): a strong source has to update the neighbours of every block it powers as well
     * as its own, and the device only tells its own -- so dust behind a solid block would
     * have kept a stale level (review, 2026-09-03).
     */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PlaybackDeviceBlockEntity device
                ? device.getRedstoneOutput() : 0;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return true;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        boolean powered = level.hasNeighborSignal(pos);
        boolean wasPowered = state.getValue(POWERED);

        if (powered != wasPowered) {
            // POWERED always follows the wire, guard or no guard: the first version returned
            // before this write, so a lever pressed while a lamp rule was on was dropped and
            // then read as a fresh rising edge the moment the output fell (review, 2026-09-03).
            level.setBlock(pos, state.setValue(POWERED, powered), 3);
            // Only start playback on rising edge; don't stop on falling edge
            if (powered && !wasPowered) {
                BlockEntity entity = level.getBlockEntity(pos);
                if (entity instanceof PlaybackDeviceBlockEntity blockEntity) {
                    // The device's own output can be what powers the dust beside it. A lamp
                    // rule that lit that dust must not read as a press and restart the sound,
                    // so a rising edge while the device is outputting is not a start.
                    if (blockEntity.getRedstoneOutput() > 0) return;
                    blockEntity.startPlayback();
                }
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlaybackDeviceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.PLAYBACK_DEVICE.get(),
                PlaybackDeviceBlockEntity::tick);
    }

    /** The placer owns the device from the start (sound handy, 1.1.0); it is listed for them at once. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide() || !(placer instanceof Player player)) return;
        if (level.getBlockEntity(pos) instanceof PlaybackDeviceBlockEntity be && be.getOwnerUUID() == null) {
            be.setOwner(player.getUUID(), player.getName().getString());
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                com.spatialaudiosystem.handy.SoundDeviceLink.onPlaced(serverLevel, pos, be);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (state.getBlock() != newState.getBlock()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof PlaybackDeviceBlockEntity entity) {
                entity.drops();
                entity.stopPlayback();
            }
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                com.spatialaudiosystem.handy.SoundDeviceLink.onRemoved(serverLevel, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
