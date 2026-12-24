package com.spatialaudiosystem.item;

import com.spatialaudiosystem.block.ModBlocks;
import com.spatialaudiosystem.blockentity.PlaybackDeviceBlockEntity;
import com.spatialaudiosystem.handy.SoundDeviceRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SAS-HANDY-006: a right-click with the sound handy on a playback device reaches the handy.
 *
 * <p>Found 2026-12-24 by reading the code against the wiki: a block's own click runs before {@code Item.useOn}, and the
 * device's {@code useWithoutItem} always consumes it, so the handy never saw a click on a device - neither the choice its
 * tooltip promises nor, in range mode, a corner on the device's own block. Nothing in the suite asked, because
 * {@code useOn} was right by itself.
 *
 * <p>So the clicks here go through {@link ServerPlayerGameMode#useItemOn}, vanilla's own order of block and item, on the
 * real block, block entity and items, with a mocked server level and player. The client's half
 * ({@code MultiPlayerGameMode.performUseItemOn}, the same order) cannot be built in this JVM; the last test asks the
 * answer it reads.
 */
class SoundHandyDeviceClickTest {

    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final BlockPos AT = new BlockPos(5, 64, 0);
    /** Another device of Alice's, the handy's target before each click, so a choice is a change. */
    private static final BlockPos BEFORE = new BlockPos(40, 64, 0);

    private ServerLevel level;
    private ServerPlayer alice;
    private ItemStack handy;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // Deep stubs: vanilla's advancement triggers walk server -> registries on every consumed click.
        MinecraftServer server = mock(MinecraftServer.class, RETURNS_DEEP_STUBS);
        DimensionDataStorage storage = mock(DimensionDataStorage.class);
        when(storage.computeIfAbsent(any(SavedData.Factory.class), anyString()))
                .thenReturn(SoundDeviceRegistry.load(new CompoundTag(), null));
        ServerLevel overworld = mock(ServerLevel.class);
        when(overworld.getDataStorage()).thenReturn(storage);
        when(server.overworld()).thenReturn(overworld);
        level = mock(ServerLevel.class);
        when(level.getServer()).thenReturn(server);
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        when(level.enabledFeatures()).thenReturn(FeatureFlags.DEFAULT_FLAGS);
        when(level.isLoaded(any(BlockPos.class))).thenReturn(true);
        when(server.getLevel(Level.OVERWORLD)).thenReturn(level);
        // A mock runs no field initializer, and NeoForge's CommonHooks.onPlaceItemIntoWorld reads this one directly.
        level.capturedBlockSnapshots = new ArrayList<>();

        alice = mock(ServerPlayer.class);
        Field serverField = ServerPlayer.class.getDeclaredField("server");
        serverField.setAccessible(true);
        serverField.set(alice, server);
        when(alice.getUUID()).thenReturn(ALICE);
        when(alice.level()).thenReturn(level);
        when(alice.serverLevel()).thenReturn(level);
        when(alice.getAbilities()).thenReturn(new Abilities());
        when(alice.getCooldowns()).thenReturn(new ItemCooldowns());
        when(alice.position()).thenReturn(Vec3.ZERO);
        PlayerList online = mock(PlayerList.class);
        when(online.getPlayer(ALICE)).thenReturn(alice);
        when(server.getPlayerList()).thenReturn(online);

        SoundDeviceRegistry.get(server).register(ALICE, GlobalPos.of(Level.OVERWORLD, BEFORE), null);
        handy = handyTargeting(BEFORE);
    }

    private static ItemStack handyTargeting(BlockPos pos) {
        ItemStack stack = new ItemStack(ModItems.SOUND_HANDY.get());
        stack.set(ModDataComponents.HANDY_SELECTED_DEVICE, GlobalPos.of(Level.OVERWORLD, pos));
        return stack;
    }

    private PlaybackDeviceBlockEntity device(UUID owner) {
        BlockState state = ModBlocks.PLAYBACK_DEVICE.get().defaultBlockState();
        PlaybackDeviceBlockEntity device = new PlaybackDeviceBlockEntity(AT, state);
        device.setLevel(level);
        when(level.getBlockState(AT)).thenReturn(state);
        when(level.getBlockEntity(AT)).thenReturn(device);
        if (owner != null) {
            device.setOwner(owner, "owner");
        }
        return device;
    }

    private static void hold(Player player, ItemStack main, ItemStack off) {
        when(player.getMainHandItem()).thenReturn(main);
        when(player.getOffhandItem()).thenReturn(off);
        when(player.getItemInHand(InteractionHand.MAIN_HAND)).thenReturn(main);
        when(player.getItemInHand(InteractionHand.OFF_HAND)).thenReturn(off);
    }

    private static BlockHitResult hit() {
        return new BlockHitResult(Vec3.atCenterOf(AT), Direction.UP, AT, false);
    }

    /** Alice's right-click on the block at {@link #AT} with her main hand, in vanilla's order. */
    private InteractionResult click() {
        return new ServerPlayerGameMode(alice)
                .useItemOn(alice, level, alice.getMainHandItem(), InteractionHand.MAIN_HAND, hit());
    }

    private static BlockPos target(ItemStack stack) {
        GlobalPos target = stack.get(ModDataComponents.HANDY_SELECTED_DEVICE);
        return target == null ? null : target.pos();
    }

    private void assertNoMenuOpened() {
        verify(alice, never()).openMenu(any(MenuProvider.class), any(BlockPos.class));
    }

    @Test
    @DisplayName("SAS-HANDY-006: a right-click with the handy on one's own device chooses it, and the device's menu stays shut")
    void ownDeviceIsChosen() {
        device(ALICE);
        ItemStack other = handyTargeting(BEFORE);
        hold(alice, handy, other);

        InteractionResult result = click();

        assertThat(target(handy)).as("the handy's target").isEqualTo(AT);
        assertThat(target(other)).as("a second handy in the other hand").isEqualTo(BEFORE);
        assertThat(result.consumesAction()).as("consumed, or use() would open the handy's screen too").isTrue();
        assertNoMenuOpened();
    }

    @Test
    @DisplayName("SAS-HANDY-006: a player in adventure mode chooses the device too")
    void adventureModeChoosesTheDevice() {
        // GameType.ADVENTURE: ItemStack.useOn passes before the item is asked, and the handy's screen would open.
        alice.getAbilities().mayBuild = false;
        device(ALICE);
        hold(alice, handy, ItemStack.EMPTY);

        InteractionResult result = click();

        assertThat(target(handy)).isEqualTo(AT);
        assertThat(result.consumesAction()).isTrue();
        assertNoMenuOpened();
    }

    @Test
    @DisplayName("SAS-HANDY-006: in range mode the device's own block is a corner like any other block")
    void rangeModeSetsACornerOnTheDevice() {
        ItemStack board = new ItemStack(ModItems.RANGE_BOARD.get());
        device(ALICE).getInventory().setStackInSlot(PlaybackDeviceBlockEntity.RANGE_SLOT, board);
        SoundDeviceRegistry.get(alice.server).register(ALICE, GlobalPos.of(Level.OVERWORLD, AT), null);
        handy = handyTargeting(AT);
        handy.set(ModDataComponents.HANDY_RANGE_MODE, true);
        hold(alice, handy, ItemStack.EMPTY);

        click();

        assertThat(board.get(ModDataComponents.RANGE_POS1)).as("the first corner").isEqualTo(AT);
        assertNoMenuOpened();
    }

    @Test
    @DisplayName("SAS-HANDY-006: Shift + right-click on a device drops the target, as anywhere else")
    void shiftClickDropsTheTarget() {
        device(ALICE);
        hold(alice, handy, ItemStack.EMPTY);
        when(alice.isShiftKeyDown()).thenReturn(true);
        when(alice.isSecondaryUseActive()).thenReturn(true);

        click();

        assertThat(target(handy)).isNull();
        assertNoMenuOpened();
    }

    @Test
    @DisplayName("SAS-HANDY-006: someone else's device is not chosen, and the click does not open it either")
    void anotherPlayersDeviceIsRefused() {
        device(BOB);
        hold(alice, handy, ItemStack.EMPTY);

        InteractionResult result = click();

        assertThat(target(handy)).as("the target stays").isEqualTo(BEFORE);
        assertThat(result.consumesAction()).isTrue();
        assertNoMenuOpened();
    }

    @Test
    @DisplayName("SAS-HANDY-006: a device nobody owns yet opens for the handy too - the first open settles its owner")
    void anUnownedDeviceStillOpens() {
        PlaybackDeviceBlockEntity device = device(null);
        hold(alice, handy, ItemStack.EMPTY);

        click();

        verify(alice).openMenu(device, AT);
        assertThat(target(handy)).isEqualTo(BEFORE);
    }

    @Test
    @DisplayName("SAS-HANDY-006: a bare hand, another item, and a main hand without the handy open the device as before")
    void otherHandsOpenTheDevice() {
        for (ItemStack[] hands : new ItemStack[][] {
                {ItemStack.EMPTY, ItemStack.EMPTY},
                {new ItemStack(ModItems.RANGE_BOARD.get()), ItemStack.EMPTY},   // its useOn would take the click
                {ItemStack.EMPTY, handy}}) {
            PlaybackDeviceBlockEntity device = device(ALICE);
            hold(alice, hands[0], hands[1]);

            click();

            verify(alice).openMenu(device, AT);   // a device of its own per case, so one open each
            assertThat(target(handy)).as("the handy's target").isEqualTo(BEFORE);
        }
    }

    @Test
    @DisplayName("SAS-HANDY-006: the client reads the same answer - the click is consumed, the target is the server's")
    void theClientConsumesTheClickWithTheHandy() {
        PlaybackDeviceBlockEntity device = device(ALICE);
        Level client = mock(Level.class);
        when(client.isClientSide()).thenReturn(true);
        when(client.getBlockEntity(AT)).thenReturn(device);
        Player player = mock(Player.class);
        when(player.getUUID()).thenReturn(ALICE);
        when(player.level()).thenReturn(client);
        when(player.getAbilities()).thenReturn(new Abilities());
        hold(player, handy, ItemStack.EMPTY);

        ItemInteractionResult block = device.getBlockState()
                .useItemOn(handy, client, player, InteractionHand.MAIN_HAND, hit());

        assertThat(block).as("consumed, or the client goes on to use() and opens the handy's screen")
                .isEqualTo(ItemInteractionResult.SUCCESS);
        assertThat(target(handy)).as("the server is the authority for the target").isEqualTo(BEFORE);
    }
}
