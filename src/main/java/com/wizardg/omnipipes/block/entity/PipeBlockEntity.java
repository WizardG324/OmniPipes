package com.wizardg.omnipipes.block.entity;

import com.wizardg.omnipipes.block.ModBlockEntities;
import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.custom.EnderLinkerBlock;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.command.PipesCommand;
import com.wizardg.omnipipes.compat.ars.ArsCompat;
import com.wizardg.omnipipes.compat.mekanism.MekanismCompat;
import com.wizardg.omnipipes.compat.pneumaticcraft.PneumaticCompat;
import com.wizardg.omnipipes.config.ServerConfig;
import com.wizardg.omnipipes.item.ModItems;
import com.wizardg.omnipipes.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidStackLinkedSet;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.wizardg.omnipipes.block.custom.PipeBlock.SIDES;

public class PipeBlockEntity extends BlockEntity {
    private final long[] nextExtract = new long[6]; // game time per side
    // Sides switched off with the configurator (they never connect), holding what the side was so it can come back.
    private final PipeBlock.Side[] disabledFrom = new PipeBlock.Side[6];
    private final int[] sleep = new int[6];
    private final long[] lastExtract = new long[6];
    private final boolean[] blocked = new boolean[6]; // last failed with something to move, so the targets were full
    private int @Nullable [] loadedWait; // ticks each side still had to wait when saved, applied on the first tick
    private final RedstoneMode[] redstone = new RedstoneMode[6];
    private final Distribution[] distribution = new Distribution[6];
    private final int[] roundRobin = new int[6]; // next start target per side, not saved
    private final int[] speed = new int[6]; // ticks between transfers, 0 = as fast as the tier allows
    public static final int SLOWEST_SPEED = 200;
    private final int[] insertChannel = new int[6]; // dye color ids, 0 = white
    private final int[] extractChannel = new int[6];
    private final boolean[] canThisSideRun = new boolean[6]; // strict check if a side can run, only checks for sides that extract
    private @Nullable BlockState canRunState; // state canThisSideRun was worked out for
    private int activeSides = -1;
    private long lastTickTime = -1; // prevent tick acceleration, since it's just lag waiting to happen
    private final PipeFilter[] insertFilters = new PipeFilter[6];
    private final PipeFilter[] extractFilters = new PipeFilter[6];

    // Per side: slot 0 is the tier upgrade, 1-3 are type upgrades. Down uses 0-3, up 4-7, and so on.
    public static final int UPGRADES_PER_SIDE = 4;
    public final SimpleContainer upgrades = new SimpleContainer(6 * UPGRADES_PER_SIDE) {
        @Override
        public void setChanged() {
            super.setChanged();
            PipeBlockEntity.this.setChanged();
        }
    };

    public record Rates(int ticks, int items, int fluid, int energy, int chemical, int source) {}
    private static final Rates CREATIVE = new Rates(1, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

    /** Continue enums after the last one, to not mess up pre-existing worlds */
    public enum RedstoneMode {
        DISABLED, LOW_SIGNAL, HIGH_SIGNAL, OFF;

        public boolean allows(int signal) {
            return switch (this) {
                case DISABLED -> true;
                case LOW_SIGNAL -> signal <= 7;
                case HIGH_SIGNAL -> signal >= 8;
                case OFF -> false;
            };
        }
    }

    // Order an extracting side hands items to its insert sides in.
    public enum Distribution {
        CLOSEST, FURTHEST, ROUND_ROBIN, RANDOM, EVEN // saved by ordinal, add new modes at the end
    }

    // Connected pipes. A change marks it invalid, then the next pipe to look walks the network into a fresh one.
    private static final class Network {
        boolean valid = true;
        final Set<PipeBlockEntity> members = Collections.newSetFromMap(new IdentityHashMap<>());
        long wokenAt = -1;

        // A target made room, so only sides blocked by full targets wake. Empty sources keep sleeping.
        void wake(long time) {
            if (wokenAt == time) return;
            wokenAt = time;
            for (PipeBlockEntity pipe : members) pipe.wake(true);
        }
    }

    private @Nullable Network network;
    private final Map<BlockCapability<?, @Nullable Direction>, BlockCapabilityCache<?, @Nullable Direction>[]> capabilityCaches = new HashMap<>();
    // Per side, what the block there had no room for. Cleared when it changes, or every REFUSED_TICKS for blocks that don't say.
    record Refused(Set<ItemStack> items, Set<FluidStack> fluids) {}
    private final Refused[] refused = new Refused[6];
    private final long[] refusedSince = new long[6];
    private static final int REFUSED_TICKS = 20;
    private @Nullable Network cachedFor;
    private List<Target> cachedTargets = List.of();

    private List<Target> targets() {
        if (network == null || !network.valid || cachedFor != network) {
            cachedTargets = findTargets();
            cachedFor = network;
            targetsByChannel.clear();
        }
        return cachedTargets;
    }

    private final Map<Integer, List<Target>> targetsByChannel = new HashMap<>();

    private List<Target> targets(int channel) {
        List<Target> all = targets();
        return targetsByChannel.computeIfAbsent(channel, c -> all.stream().filter(t -> t.channel == c).toList());
    }

    void invalidateNetwork() {
        if (network != null) network.valid = false;
    }

    // Connections may have changed, so neighboring networks could merge or split.
    private void invalidateAround() {
        invalidateNetwork();
        if (level == null) return;
        for (Direction dir : Direction.values()) {
            BlockPos n = worldPosition.relative(dir);
            if (level.isLoaded(n) && level.getBlockEntity(n) instanceof PipeBlockEntity pipe) pipe.invalidateNetwork();
        }
    }

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PIPE_BLOCK_ENTITY.get(), pos, state);
        Arrays.fill(redstone, RedstoneMode.DISABLED);
        Arrays.fill(distribution, Distribution.CLOSEST);
        for (int i = 0; i < 6; i++) {
            insertFilters[i] = new PipeFilter(this::setChanged);
            extractFilters[i] = new PipeFilter(this::setChanged);
        }
    }

    public PipeFilter getFilter(Direction dir, boolean insert) {
        return (insert ? insertFilters : extractFilters)[dir.ordinal()];
    }

    public RedstoneMode getRedstone(Direction dir) {
        return redstone[dir.ordinal()];
    }

    public void setRedstone(Direction dir, RedstoneMode mode) {
        redstone[dir.ordinal()] = mode;
        setChanged();
        if (level != null) updateCanRun(getBlockState());
    }

    public void cycleRedstone(Direction dir, int step) {
        setRedstone(dir, RedstoneMode.values()[Math.floorMod(getRedstone(dir).ordinal() + step, RedstoneMode.values().length)]);
    }

    public Distribution getDistribution(Direction dir) {
        return distribution[dir.ordinal()];
    }

    public void setDistribution(Direction dir, Distribution mode) {
        distribution[dir.ordinal()] = mode;
        setChanged();
    }

    public void cycleDistribution(Direction dir, int step) {
        setDistribution(dir, Distribution.values()[Math.floorMod(getDistribution(dir).ordinal() + step, Distribution.values().length)]);
    }

    // Targets come in network order (closest first), this reorders them for the side's distribution mode.
    private List<Target> distribute(Direction dir, List<Target> targets) {
        if (targets.size() < 2) return targets;
        return switch (getDistribution(dir)) {
            case CLOSEST -> targets;
            case FURTHEST -> targets.reversed();
            // Even rotates too, so the bigger shares of an uneven split take turns.
            case ROUND_ROBIN, EVEN -> {
                int start = roundRobin[dir.ordinal()]++ % targets.size();
                List<Target> rotated = new ArrayList<>(targets.subList(start, targets.size()));
                rotated.addAll(targets.subList(0, start));
                yield rotated;
            }
            case RANDOM -> {
                List<Target> shuffled = new ArrayList<>(targets);
                Util.shuffle(shuffled, level.getRandom());
                yield shuffled;
            }
        };
    }

    // Fastest the side's tier allows, in ticks between transfers.
    public int fastestSpeed(Direction dir) {
        return rates(dir).ticks;
    }

    // Ticks between transfers actually used, the setting clamped between the tier's fastest and SLOWEST_SPEED.
    public int getSpeed(Direction dir) {
        int fastest = fastestSpeed(dir);
        int set = speed[dir.ordinal()];
        return set == 0 ? fastest : Math.max(fastest, Math.min(set, SLOWEST_SPEED));
    }

    // Changes the speed by ticks (negative = faster). Reaching the tier's fastest stores 0, so better tiers speed it up.
    public void changeSpeed(Direction dir, int ticks) {
        int fastest = fastestSpeed(dir);
        int next = Math.clamp(getSpeed(dir) + ticks, fastest, Math.max(fastest, SLOWEST_SPEED));
        speed[dir.ordinal()] = next == fastest ? 0 : next;
        setChanged();
    }

    public boolean isDisabled(Direction dir) {
        return disabledFrom[dir.ordinal()] != null;
    }

    public void disable(Direction dir, PipeBlock.Side was) {
        disabledFrom[dir.ordinal()] = was;
        setChanged();
    }

    // Returns what the side was before it got disabled.
    public @Nullable PipeBlock.Side enable(Direction dir) {
        PipeBlock.Side was = disabledFrom[dir.ordinal()];
        disabledFrom[dir.ordinal()] = null;
        setChanged();
        return was;
    }

    // A connection's settings and both its filters, for the configurator to copy onto another connection.
    public CompoundTag copySettings(Direction dir) {
        int i = dir.ordinal();
        CompoundTag tag = new CompoundTag();
        tag.putString("mode", getBlockState().getValue(SIDES.get(dir)).getSerializedName());
        tag.putInt("redstone", redstone[i].ordinal());
        tag.putInt("distribution", distribution[i].ordinal());
        tag.putInt("speed", speed[i]);
        tag.putInt("insert_channel", insertChannel[i]);
        tag.putInt("extract_channel", extractChannel[i]);
        tag.put("insert_filter", insertFilters[i].save(level.registryAccess()));
        tag.put("extract_filter", extractFilters[i].save(level.registryAccess()));
        return tag;
    }

    // Only onto block connections, the mode is changed too.
    public void pasteSettings(Direction dir, CompoundTag settings) {
        int i = dir.ordinal();
        redstone[i] = RedstoneMode.values()[Math.clamp(settings.getInt("redstone"), 0, RedstoneMode.values().length - 1)];
        distribution[i] = Distribution.values()[Math.clamp(settings.getInt("distribution"), 0, Distribution.values().length - 1)];
        speed[i] = Math.clamp(settings.getInt("speed"), 0, SLOWEST_SPEED);
        insertChannel[i] = Math.clamp(settings.getInt("insert_channel"), 0, 15);
        extractChannel[i] = Math.clamp(settings.getInt("extract_channel"), 0, 15);
        invalidateNetwork();
        insertFilters[i].load(settings.getCompound("insert_filter"), level.registryAccess());
        extractFilters[i].load(settings.getCompound("extract_filter"), level.registryAccess());
        setChanged();
        String mode = settings.getString("mode");
        for (PipeBlock.Side side : PipeBlock.Side.values())
            if (PipeBlock.isPort(side) && side.getSerializedName().equals(mode))
                level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SIDES.get(dir), side));
        updateCanRun(getBlockState());
    }

    public int getInsertChannel(Direction dir) {
        return insertChannel[dir.ordinal()];
    }

    public int getExtractChannel(Direction dir) {
        return extractChannel[dir.ordinal()];
    }

    public void setInsertChannel(Direction dir, int channel) {
        insertChannel[dir.ordinal()] = channel;
        setChanged();
        invalidateNetwork();
    }

    public void setExtractChannel(Direction dir, int channel) {
        extractChannel[dir.ordinal()] = channel;
        setChanged();
        invalidateNetwork();
    }

    // Called when the mode, redstone setting or incoming signal changes. Not saved, onLoad works it out again.
    public void updateCanRun(BlockState state) {
        int signal = level.getBestNeighborSignal(worldPosition);
        int active = 0;
        for (Direction dir : Direction.values()) {
            boolean allows = getRedstone(dir).allows(signal);
            canThisSideRun[dir.ordinal()] = state.getValue(SIDES.get(dir)).extracts() && allows;
            if (allows) active |= 1 << dir.ordinal();
        }
        canRunState = state;
        if (active != activeSides) invalidateNetwork(); // redstone decides which insert sides are targets
        activeSides = active;
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        invalidateAround();
        if (level != null) level.invalidateCapabilities(worldPosition); // which sides offer a capability follows the side modes
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        invalidateNetwork();
        if (network != null) network.members.remove(this);
        PipesCommand.LOADED.remove(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        invalidateAround();
        if (!level.isClientSide()) {
            PipesCommand.LOADED.add(this);
            updateCanRun(getBlockState());
        }
    }

    public boolean getCanThisSideRun(Direction dir) {
        return canThisSideRun[dir.ordinal()];
    }

    private ItemStack upgrade(Direction dir, int slot) {
        return upgrades.getItem(dir.ordinal() * UPGRADES_PER_SIDE + slot);
    }

    // Puts one upgrade from the stack into a side's slots. A different tier swaps with the installed one (the old one
    // goes back to the player), the same tier or a type that is already installed is refused.
    // Returns null on success, otherwise the translation key of the reason.
    public @Nullable String installUpgrade(Direction dir, ItemStack stack, Player player) {
        int first = dir.ordinal() * UPGRADES_PER_SIDE;
        int slot = -1;
        if (stack.is(ModTags.Items.TIER_UPGRADES)) {
            ItemStack tier = upgrades.getItem(first);
            if (ItemStack.isSameItem(tier, stack)) return "message.omni_pipes.upgrade.same_tier";
            slot = first;
        } else if (stack.is(ModTags.Items.TYPE_UPGRADES)) {
            if (hasTypeUpgrade(upgrades, first, stack, -1)) return "message.omni_pipes.upgrade.same_type";
            for (int i = UPGRADES_PER_SIDE - 1; i >= 1; i--)
                if (upgrades.getItem(first + i).isEmpty()) slot = first + i; // ends on the first free slot
            if (slot < 0) return "message.omni_pipes.upgrade.type_full";
        }
        ItemStack old = upgrades.getItem(slot);
        upgrades.setItem(slot, stack.copyWithCount(1));
        stack.consume(1, player);
        if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
        return null;
    }

    // True if one of the side's type slots (starting at first) already holds this upgrade or one of the same type,
    // skipping ignoreSlot.
    public static boolean hasTypeUpgrade(Container container, int first, ItemStack stack, int ignoreSlot) {
        for (int i = first + 1; i < first + UPGRADES_PER_SIDE; i++) {
            ItemStack held = container.getItem(i);
            if (i == ignoreSlot || held.isEmpty()) continue;
            if (ItemStack.isSameItem(held, stack)) return true;
            for (TagKey<Item> type : ModTags.Items.UPGRADE_COMPAT) if (held.is(type) && stack.is(type)) return true;
        }
        return false;
    }

    public boolean isCreative(Direction dir) {
        return upgrade(dir, 0).is(ModItems.CREATIVE_UPGRADE.get());
    }

    public Rates rates(Direction dir) {
        if (isCreative(dir)) return CREATIVE;
        ServerConfig.Rates c = ServerConfig.base;
        var chemical = ServerConfig.chemicalBase;
        var source = ServerConfig.sourceBase;
        for (int t = 0; t < ModItems.TIER_UPGRADES.size(); t++) {
            if (!upgrade(dir, 0).is(ModItems.TIER_UPGRADES.get(t).get())) continue;
            c = ServerConfig.upgradeTiers.get(t);
            chemical = ServerConfig.chemicalTiers.get(t);
            source = ServerConfig.sourceTiers.get(t);
        }
        return new Rates(c.transferRate().get(),
                c.itemTransferRate().get(), c.fluidTransferRate().get(), c.energyTransferRate().get(), chemical.get(), source.get());
    }

    // Items always move, every other type needs its type upgrade (or creative).
    public boolean movesType(Direction dir, TagKey<Item> type) {
        if (isCreative(dir)) return true;
        for (int i = 1; i < UPGRADES_PER_SIDE; i++) if (upgrade(dir, i).is(type)) return true;
        return false;
    }

    private boolean isActive(Direction dir) {
        return getRedstone(dir).allows(level.getBestNeighborSignal(worldPosition));
    }

    // Live values for the side's GUI: 0 = mode, 1 = redstone, 2 = insert channel, 3 = extract channel, 4 = distribution,
    // 5 = speed in ticks, 6 = fastest speed the tier allows.
    public ContainerData sideData(Direction dir) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> getBlockState().getValue(SIDES.get(dir)).ordinal();
                    case 1 -> getRedstone(dir).ordinal();
                    case 2 -> getInsertChannel(dir);
                    case 3 -> getExtractChannel(dir);
                    case 4 -> getDistribution(dir).ordinal();
                    case 5 -> getSpeed(dir);
                    default -> fastestSpeed(dir);
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 7;
            }
        };
    }

    // Each extracting side runs on its own timer, since upgrades give sides different rates.
    public static void serverTick(Level level, BlockPos pos, BlockState state, PipeBlockEntity be) {
        long start = System.nanoTime();
        tick(level, pos, state, be);
        PipesCommand.nanos += System.nanoTime() - start;
    }

    private static void tick(Level level, BlockPos pos, BlockState state, PipeBlockEntity be) {
        long time = level.getGameTime();
        if (time == be.lastTickTime) return;
        be.lastTickTime = time;
        if (be.loadedWait != null) {
            for (int i = 0; i < Math.min(be.loadedWait.length, 6); i++) {
                be.nextExtract[i] = time + be.loadedWait[i];
                if (be.loadedWait[i] > be.getSpeed(Direction.values()[i])) {
                    be.sleep[i] = be.loadedWait[i];
                    be.blocked[i] = true; // the reason wasn't saved, so either kind of wake may end it
                }
            }
            be.loadedWait = null;
        }
        if (state != be.canRunState) be.updateCanRun(state); // a side's mode changed
        for (Direction dir : Direction.values()) {
            int i = dir.ordinal();
            if (!be.getCanThisSideRun(dir)) continue;
            int channel = be.getExtractChannel(dir);
            // Heat skips the timer, it moves every tick.
            if (OmniPipes.MEKANISM_LOADED && be.movesType(dir, ModTags.Items.HEAT_UPGRADE_COMPAT))
                MekanismCompat.moveHeat(be, dir, be.targets(channel));
            // Pressure has its own fixed timer, once a second (spread over the second by position).
            if (OmniPipes.PNEUMATICCRAFT_LOADED && Math.floorMod(time + pos.asLong(), PneumaticCompat.INTERVAL) == 0) {
                double bar = PneumaticCompat.bar(be, dir);
                if (bar > 0) PneumaticCompat.movePressure(be, dir, be.targets(channel), bar);
            }
            if (time < be.nextExtract[i]) continue;
            BlockPos src = pos.relative(dir);
            List<Target> dests = be.distribute(dir, be.targets(channel));
            Rates rates = be.rates(dir);
            PipeFilter extractFilter = be.getFilter(dir, false);
            Map<PipeFilter.Entry, Integer> batches = new HashMap<>(); // per transfer, shared by every target
            int moved = push(be, dir, Capabilities.ItemHandler.BLOCK, dests, rates.items,
                    (a, b, n, t) -> moveItems(level, src, a, b, extractFilter, t.filter, t.pipe.refused(t.dir).items(), n, batches));
            if (be.movesType(dir, ModTags.Items.FLUID_UPGRADE_COMPAT))
                moved += push(be, dir, Capabilities.FluidHandler.BLOCK, dests, rates.fluid,
                        (a, b, n, t) -> moveFluids(a, b, extractFilter, t.filter, t.pipe.refused(t.dir).fluids(), n, batches));
            if (be.movesType(dir, ModTags.Items.ENERGY_UPGRADE_COMPAT))
                moved += push(be, dir, Capabilities.EnergyStorage.BLOCK, dests, rates.energy, (a, b, n, t) -> moveEnergy(a, b, extractFilter, t.filter, n, batches));
            if (OmniPipes.MEKANISM_LOADED && be.movesType(dir, ModTags.Items.CHEMICAL_UPGRADE_COMPAT))
                moved += MekanismCompat.pushChemicals(be, dir, dests, rates.chemical, extractFilter, batches);
            if (OmniPipes.ARS_NOUVEAU_LOADED && be.movesType(dir, ModTags.Items.SOURCE_UPGRADE_COMPAT))
                moved += ArsCompat.pushSource(be, dir, dests, rates.source, extractFilter, batches);
            be.lastExtract[i] = time;
            PipesCommand.tries++;
            if (moved > 0) PipesCommand.moves++;
            be.nextExtract[i] = time + be.backoff(i, moved > 0, be.getSpeed(dir));
            be.blocked[i] = be.sleep[i] > 0 && be.hasWork(dir, extractFilter);
        }
    }

    // Each failure doubles the wait (up to maxSleepTicks), a success goes straight back to normal speed.
    private long backoff(int i, boolean moved, int speed) {
        if (moved || !ServerConfig.enablePipeOptimizations.get()) sleep[i] = 0;
        else sleep[i] = Math.min(ServerConfig.maxSleepTicks.get(), Math.max(sleep[i], speed) * 2);
        return Math.max(speed, sleep[i]);
    }

    public int sleepTicks(Direction dir) {
        return sleep[dir.ordinal()];
    }

    // Whether the source holds anything movable, so a failure was down to full targets.
    private boolean hasWork(Direction dir, PipeFilter filter) {
        IItemHandler items = neighbor(Capabilities.ItemHandler.BLOCK, dir);
        if (items != null)
            for (int i = 0; i < items.getSlots(); i++)
                if (!items.getStackInSlot(i).isEmpty() && filter.allows(items.getStackInSlot(i))) return true;
        if (movesType(dir, ModTags.Items.FLUID_UPGRADE_COMPAT)) {
            IFluidHandler fluids = neighbor(Capabilities.FluidHandler.BLOCK, dir);
            if (fluids != null)
                for (FluidStack fluid : fluidsIn(fluids))
                    if (filter.allows(fluid)) return true;
        }
        if (movesType(dir, ModTags.Items.ENERGY_UPGRADE_COMPAT)) {
            IEnergyStorage energy = neighbor(Capabilities.EnergyStorage.BLOCK, dir);
            if (energy != null && energy.getEnergyStored() > 0 && filter.allowsEnergy()) return true;
        }
        if (OmniPipes.ARS_NOUVEAU_LOADED && movesType(dir, ModTags.Items.SOURCE_UPGRADE_COMPAT) && ArsCompat.hasSource(this, dir, filter)) return true;
        return OmniPipes.MEKANISM_LOADED && movesType(dir, ModTags.Items.CHEMICAL_UPGRADE_COMPAT) && MekanismCompat.hasChemical(this, dir, filter);
    }

    public void wake() {
        wake(false);
    }

    private void wake(boolean onlyBlocked) {
        if (isRemoved()) return;
        for (Direction dir : Direction.values()) {
            int i = dir.ordinal();
            if (sleep[i] == 0 || onlyBlocked && !blocked[i]) continue;
            sleep[i] = 0;
            nextExtract[i] = Math.min(nextExtract[i], lastExtract[i] + getSpeed(dir));
        }
    }

    Refused refused(Direction dir) {
        int i = dir.ordinal();
        if (refused[i] == null) refused[i] = new Refused(ItemStackLinkedSet.createTypeAndComponentsSet(), FluidStackLinkedSet.createTypeAndComponentsSet());
        long now = level.getGameTime();
        if (!ServerConfig.enablePipeOptimizations.get() || now - refusedSince[i] >= REFUSED_TICKS) {
            refused[i].items().clear();
            refused[i].fluids().clear();
            refusedSince[i] = now;
        }
        return refused[i];
    }

    public void forgetRefused(@Nullable Direction dir) {
        for (Direction d : Direction.values()) {
            Refused r = refused[d.ordinal()];
            if ((dir == null || d == dir) && r != null) {
                r.items().clear();
                r.fluids().clear();
            }
        }
    }

    public void wakeNetwork() {
        if (network != null && level != null) network.wake(level.getGameTime());
        else wake();
    }

    public interface Mover<H> {
        int move(H from, @Nullable H to, int amount, Target target);
    }

    public static <H> int push(PipeBlockEntity pipe, Direction dir, BlockCapability<H, @Nullable Direction> cap,
                                List<Target> targets, int amount, Mover<H> mover) {
        H from = pipe.neighbor(cap, dir);
        if (from == null) return 0;
        BlockPos src = pipe.worldPosition.relative(dir);
        int left = amount;
        if (pipe.getDistribution(dir) == Distribution.EVEN) {
            // Equal shares of what the source holds, up to the rate (8 over 3 = 3, 3, 2). A share a target refuses is
            // split among the ones after it, and the greedy pass below gives what's still left to anyone with room.
            List<Target> open = targets.stream().filter(t -> !t.pos.equals(src)).toList();
            int pool = (int) Math.min(left, available(from, pipe.getFilter(dir, false)));
            for (int k = 0; k < open.size() && pool > 0; k++) {
                Target t = open.get(k);
                int done = mover.move(from, t.pipe.neighbor(cap, t.dir), Math.ceilDiv(pool, open.size() - k), t);
                pool -= done;
                left -= done;
            }
            if (left == amount) return 0;
        }
        for (Target t : targets) {
            if (left <= 0) break;
            if (!t.pos.equals(src)) left -= mover.move(from, t.pipe.neighbor(cap, t.dir), left, t);
        }
        return amount - left;
    }

    // Cached per side and type, NeoForge clears it when that block changes.
    @SuppressWarnings("unchecked")
    public <H> @Nullable H neighbor(BlockCapability<H, @Nullable Direction> cap, Direction dir) {
        if (isRemoved() || !(level instanceof ServerLevel server)) return null;
        var caches = (BlockCapabilityCache<H, @Nullable Direction>[]) capabilityCaches.computeIfAbsent(cap, c -> new BlockCapabilityCache[6]);
        var cache = caches[dir.ordinal()];
        if (cache == null) {
            cache = BlockCapabilityCache.create(cap, server, worldPosition.relative(dir), dir.getOpposite(), () -> !isRemoved(), () -> {});
            caches[dir.ordinal()] = cache;
        }
        return cache.getCapability();
    }

    // Moves up to amount items or fluids that pass this side's extract filter and the target's insert filter, one slot or
    // tank at a time so filter amounts apply: an extract entry moves at most that many per transfer (tracked in
    // batches across all targets), an insert entry fills the target only up to that many.
    private static int moveItems(Level level, BlockPos src, IItemHandler from, @Nullable IItemHandler to, PipeFilter extract,
                                 PipeFilter insert, Set<ItemStack> refused, int amount, Map<PipeFilter.Entry, Integer> batches) {
        if (to == null) return 0;
        int moved = 0;
        Map<PipeFilter.Entry, Integer> stocked = new HashMap<>();
        ItemStack skipped = ItemStack.EMPTY; // cheap check before hashing
        for (int slot = 0; slot < from.getSlots() && moved < amount; slot++) {
            ItemStack stack = from.getStackInSlot(slot);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, skipped)) continue;
            if (refused.contains(stack)) {
                skipped = stack.copyWithCount(1);
                continue;
            }
            if (!extract.allows(stack) || !insert.allows(stack)) continue;
            int limit = amount - moved;
            int batch = extract.amount(stack);
            PipeFilter.Entry batchEntry = batch > 0 ? extract.match(stack) : null;
            if (batchEntry != null) limit = Math.min(limit, batch - batches.getOrDefault(batchEntry, 0));
            int stock = insert.amount(stack);
            PipeFilter.Entry stockEntry = stock > 0 ? insert.match(stack) : null;
            if (stockEntry != null) limit = Math.min(limit, stock - stocked.computeIfAbsent(stockEntry, e -> countItems(to, e, insert)));
            if (limit <= 0) continue;
            // Simulate first so only what the target takes leaves the source. Taking less than offered means it's out of room.
            ItemStack offered = from.extractItem(slot, limit, true);
            if (offered.isEmpty()) continue;
            int fits = offered.getCount() - ItemHandlerHelper.insertItemStacked(to, offered, true).getCount();
            if (fits < offered.getCount()) refused.add(offered.copyWithCount(1));
            if (fits <= 0) continue;
            ItemStack taken = from.extractItem(slot, fits, false);
            ItemStack left = ItemHandlerHelper.insertItemStacked(to, taken, false);
            int done = taken.getCount() - left.getCount();
            // Put back what the target refused after all, dropped if the source won't take it (like an output slot).
            if (!left.isEmpty()) left = from.insertItem(slot, left, false);
            if (!left.isEmpty()) Block.popResource(level, src, left);
            if (batchEntry != null) batches.merge(batchEntry, done, Integer::sum);
            if (stockEntry != null) stocked.merge(stockEntry, done, Integer::sum);
            moved += done;
        }
        return moved;
    }

    private static int moveFluids(IFluidHandler from, @Nullable IFluidHandler to, PipeFilter extract, PipeFilter insert,
                                  Set<FluidStack> refused, int amount, Map<PipeFilter.Entry, Integer> batches) {
        if (to == null) return 0;
        int moved = 0;
        Map<PipeFilter.Entry, Integer> stocked = new HashMap<>();
        for (FluidStack fluid : fluidsIn(from)) {
            if (moved >= amount) break;
            if (refused.contains(fluid) || !extract.allows(fluid) || !insert.allows(fluid)) continue;
            int limit = amount - moved;
            int batch = extract.amount(fluid);
            PipeFilter.Entry batchEntry = batch > 0 ? extract.match(fluid) : null;
            if (batchEntry != null) limit = Math.min(limit, batch - batches.getOrDefault(batchEntry, 0));
            int stock = insert.amount(fluid);
            PipeFilter.Entry stockEntry = stock > 0 ? insert.match(fluid) : null;
            if (stockEntry != null) limit = Math.min(limit, stock - stocked.computeIfAbsent(stockEntry, e -> countFluids(to, e, insert)));
            if (limit <= 0) continue;
            FluidStack offered = from.drain(fluid.copyWithAmount(limit), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int fits = to.fill(offered, IFluidHandler.FluidAction.SIMULATE);
            if (fits < offered.getAmount()) refused.add(offered.copyWithAmount(1));
            if (fits <= 0) continue;
            FluidStack drained = from.drain(fluid.copyWithAmount(fits), IFluidHandler.FluidAction.EXECUTE);
            int done = to.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            if (done < drained.getAmount()) // put back what the target refused after all
                from.fill(drained.copyWithAmount(drained.getAmount() - done), IFluidHandler.FluidAction.EXECUTE);
            if (batchEntry != null) batches.merge(batchEntry, done, Integer::sum);
            if (stockEntry != null) stocked.merge(stockEntry, done, Integer::sum);
            moved += done;
        }
        return moved;
    }

    // What the source can give, so a rate bigger than its contents still splits evenly. Other handlers count as unlimited.
    private static long available(Object from, PipeFilter filter) {
        long total = 0;
        if (from instanceof IItemHandler items) {
            for (int i = 0; i < items.getSlots(); i++)
                if (!items.getStackInSlot(i).isEmpty() && filter.allows(items.getStackInSlot(i))) total += items.getStackInSlot(i).getCount();
        } else if (from instanceof IFluidHandler fluids) {
            for (FluidStack fluid : fluidsIn(fluids))
                if (filter.allows(fluid)) total += fluid.getAmount();
        } else if (from instanceof IEnergyStorage energy) {
            total = energy.getEnergyStored();
        } else {
            total = Long.MAX_VALUE;
        }
        return total;
    }

    // What a handler offers. Some, like Create's Hose Pulley, only show their fluid once drained, so an empty one gets a simulated drain.
    private static List<FluidStack> fluidsIn(IFluidHandler handler) {
        List<FluidStack> held = new ArrayList<>();
        for (int i = 0; i < handler.getTanks(); i++)
            if (!handler.getFluidInTank(i).isEmpty()) held.add(handler.getFluidInTank(i));
        if (held.isEmpty()) {
            FluidStack probe = handler.drain(FluidType.BUCKET_VOLUME, IFluidHandler.FluidAction.SIMULATE);
            if (!probe.isEmpty()) held.add(probe);
        }
        return held;
    }

    // An energy entry caps each transfer on extract and fills the target only up to its amount on insert.
    private static int moveEnergy(IEnergyStorage from, @Nullable IEnergyStorage to, PipeFilter extract, PipeFilter insert, int amount,
                                  Map<PipeFilter.Entry, Integer> batches) {
        if (to == null || !from.canExtract() || !to.canReceive() || !extract.allowsEnergy() || !insert.allowsEnergy()) return 0;
        PipeFilter.Entry batchEntry = extract.energyAmount() > 0 ? extract.matchEnergy() : null;
        if (batchEntry != null) amount = Math.min(amount, extract.energyAmount() - batches.getOrDefault(batchEntry, 0));
        if (insert.energyAmount() > 0) amount = Math.min(amount, insert.energyAmount() - to.getEnergyStored());
        if (amount <= 0) return 0;
        int fits = to.receiveEnergy(from.extractEnergy(amount, true), true);
        if (fits <= 0) return 0;
        int taken = from.extractEnergy(fits, false);
        int done = to.receiveEnergy(taken, false);
        if (done < taken) from.receiveEnergy(taken - done, false); // put back what the target refused after all
        if (batchEntry != null) batches.merge(batchEntry, done, Integer::sum);
        return done;
    }

    // How much the handler holds of everything that matches this filter entry.
    private static int countItems(IItemHandler handler, PipeFilter.Entry entry, PipeFilter filter) {
        int total = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack held = handler.getStackInSlot(i);
            if (!held.isEmpty() && filter.match(held) == entry) total += held.getCount();
        }
        return total;
    }

    private static int countFluids(IFluidHandler handler, PipeFilter.Entry entry, PipeFilter filter) {
        int total = 0;
        for (int i = 0; i < handler.getTanks(); i++) {
            FluidStack held = handler.getFluidInTank(i);
            if (!held.isEmpty() && filter.match(held) == entry) total += held.getAmount();
        }
        return total;
    }

    public Object networkId() {
        if (network == null || !network.valid) targets();
        return network;
    }

    public record NetworkInfo(Object id, String dimension, BlockPos at, int pipes, int targets, int extractSides, int sleeping, int blocked) {}

    public NetworkInfo networkInfo() {
        Object id = networkId();
        int targets = 0, extracting = 0, sleeping = 0, blockedSides = 0;
        for (PipeBlockEntity pipe : network.members) {
            for (Direction dir : Direction.values()) {
                PipeBlock.Side side = pipe.getBlockState().getValue(SIDES.get(dir));
                if (side.inserts()) targets++;
                if (!side.extracts()) continue;
                extracting++;
                if (pipe.sleep[dir.ordinal()] > 0) sleeping++;
                if (pipe.sleep[dir.ordinal()] > 0 && pipe.blocked[dir.ordinal()]) blockedSides++;
            }
        }
        return new NetworkInfo(id, level.dimension().location().toString(), worldPosition, network.members.size(), targets, extracting, sleeping, blockedSides);
    }

    public record Target(PipeBlockEntity pipe, Direction dir, BlockPos pos, int channel, PipeFilter filter) {}

    private record Node(Level level, BlockPos pos) {}

    // Every insert side in the network, closest first. Ender Linkers can take it into other areas and dimensions.
    private List<Target> findTargets() {
        boolean fresh = network == null || !network.valid;
        if (fresh) {
            network = new Network();
            PipesCommand.rebuilds++;
        }
        List<Target> out = new ArrayList<>();
        Set<GlobalPos> seen = new HashSet<>(List.of(GlobalPos.of(level.dimension(), worldPosition)));
        ArrayDeque<Node> queue = new ArrayDeque<>(List.of(new Node(level, worldPosition)));
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            Level level = node.level;
            BlockPos p = node.pos;
            BlockState s = level.getBlockState(p);
            // A linker continues into the pipes around it and around every linker it reaches.
            if (s.getBlock() instanceof EnderLinkerBlock && level.getBlockEntity(p) instanceof EnderLinkerBlockEntity linker) {
                for (EnderLinkerBlockEntity other : linker.linked()) {
                    Level otherLevel = other.getLevel();
                    for (Direction dir : Direction.values()) {
                        BlockPos n = other.getBlockPos().relative(dir);
                        if (otherLevel.isLoaded(n) && otherLevel.getBlockState(n).getBlock() instanceof PipeBlock
                                && otherLevel.getBlockState(n).getValue(SIDES.get(dir.getOpposite())) == PipeBlock.Side.PIPE
                                && seen.add(GlobalPos.of(otherLevel.dimension(), n)))
                            queue.add(new Node(otherLevel, n));
                    }
                }
                continue;
            }
            if (!(s.getBlock() instanceof PipeBlock) || !(level.getBlockEntity(p) instanceof PipeBlockEntity be)) continue;
            if (fresh) {
                be.network = network;
                network.members.add(be);
            }
            for (Direction dir : Direction.values()) {
                PipeBlock.Side side = s.getValue(SIDES.get(dir));
                BlockPos n = p.relative(dir);
                if (side == PipeBlock.Side.PIPE) {
                    if (level.isLoaded(n) && seen.add(GlobalPos.of(level.dimension(), n))) queue.add(new Node(level, n));
                } else if (side.inserts() && be.isActive(dir)) {
                    out.add(new Target(be, dir, n, be.getInsertChannel(dir), be.getFilter(dir, true)));
                }
            }
        }
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        output.putIntArray("redstone", Arrays.stream(redstone).mapToInt(Enum::ordinal).toArray());
        output.putIntArray("distribution", Arrays.stream(distribution).mapToInt(Enum::ordinal).toArray());
        output.putIntArray("speed", speed);
        output.putIntArray("disabled_from", Arrays.stream(disabledFrom).mapToInt(side -> side == null ? -1 : side.ordinal()).toArray());
        // Saved as ticks left, since game time keeps running while the chunk is unloaded. Without a level there's
        // no clock to compare against, so no wait.
        if (level != null) {
            long now = level.getGameTime();
            output.putIntArray("extract_wait", Arrays.stream(nextExtract).mapToInt(t -> (int) Math.clamp(t - now, 0, Integer.MAX_VALUE)).toArray());
        }
        output.putIntArray("insert_channel", insertChannel);
        output.putIntArray("extract_channel", extractChannel);
        ContainerHelper.saveAllItems(output, upgrades.getItems(), registries);
        for (Direction dir : Direction.values()) {
            output.put("insert_filter_" + dir.getName(), insertFilters[dir.ordinal()].save(registries));
            output.put("extract_filter_" + dir.getName(), extractFilters[dir.ordinal()].save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        int[] modes = input.getIntArray("redstone");
        for (int i = 0; i < Math.min(modes.length, 6); i++) redstone[i] = RedstoneMode.values()[Math.clamp(modes[i], 0, RedstoneMode.values().length - 1)];
        int[] s = input.getIntArray("speed");
        System.arraycopy(s, 0, speed, 0, Math.min(s.length, 6));
        loadedWait = input.contains("extract_wait") ? input.getIntArray("extract_wait") : null;
        int[] d = input.getIntArray("disabled_from");
        for (int i = 0; i < Math.min(d.length, 6); i++)
            disabledFrom[i] = d[i] >= 0 && d[i] < PipeBlock.Side.values().length ? PipeBlock.Side.values()[d[i]] : null;
        int[] dist = input.getIntArray("distribution");
        for (int i = 0; i < Math.min(dist.length, 6); i++) distribution[i] = Distribution.values()[Math.clamp(dist[i], 0, Distribution.values().length - 1)];
        int[] in = input.getIntArray("insert_channel");
        System.arraycopy(in, 0, insertChannel, 0, Math.min(in.length, 6));
        int[] out = input.getIntArray("extract_channel");
        System.arraycopy(out, 0, extractChannel, 0, Math.min(out.length, 6));
        ContainerHelper.loadAllItems(input, upgrades.getItems(), registries);
        for (Direction dir : Direction.values()) {
            insertFilters[dir.ordinal()].load(input.getCompound("insert_filter_" + dir.getName()), registries);
            extractFilters[dir.ordinal()].load(input.getCompound("extract_filter_" + dir.getName()), registries);
        }
    }
}
