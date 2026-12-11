package com.wizardg.omnipipes.block.entity;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.ModBlockEntities;
import com.wizardg.omnipipes.block.custom.EnderLinkerBlock;
import com.wizardg.omnipipes.config.ServerConfig;
import com.wizardg.omnipipes.item.EnderCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Holds an Ender Card. Pipes of any color touching it, or touching a loaded linker on the same frequency, form one network.
@EventBusSubscriber(modid = OmniPipes.MODID)
public class EnderLinkerBlockEntity extends BlockEntity {
    // Loaded linkers by frequency, server side only.
    private static final Map<UUID, Set<EnderLinkerBlockEntity>> LOADED = new HashMap<>();

    private ItemStack card = ItemStack.EMPTY;
    private boolean registered;

    public EnderLinkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENDER_LINKER.get(), pos, state);
    }

    // Shutdown may not remove every linker, so a world opened next can't reach the old one's.
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LOADED.clear();
    }

    public ItemStack card() {
        return card;
    }

    public void setCard(ItemStack stack) {
        unregister();
        card = stack;
        setChanged();
        if (level != null) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(EnderLinkerBlock.LINKED, !card.isEmpty()));
        register();
    }

    public @Nullable UUID frequency() {
        EnderCardItem.CardLink link = EnderCardItem.link(card);
        return link == null ? null : link.frequency();
    }

    // This linker and every loaded one it reaches, within the config's range.
    public List<EnderLinkerBlockEntity> linked() {
        UUID frequency = frequency();
        Set<EnderLinkerBlockEntity> all = frequency == null ? null : LOADED.get(frequency);
        if (all == null) return List.of(this);
        return all.stream().filter(other -> other == this || !other.isRemoved() && inRange(other)).toList();
    }

    private boolean inRange(EnderLinkerBlockEntity other) {
        if (other.level != level) return ServerConfig.crossDimensionLinks.get();
        int max = ServerConfig.maxLinkDistance.get();
        return max == 0 || worldPosition.distSqr(other.worldPosition) <= (double) max * max;
    }

    private void register() {
        UUID frequency = frequency();
        if (registered || level == null || level.isClientSide()) return;
        if (frequency == null) {
            relink(null);
            return;
        }
        LOADED.computeIfAbsent(frequency, f -> Collections.newSetFromMap(new IdentityHashMap<>())).add(this);
        registered = true;
        relink(frequency);
    }

    private void unregister() {
        UUID frequency = frequency();
        if (!registered || frequency == null) return;
        registered = false;
        Set<EnderLinkerBlockEntity> all = LOADED.get(frequency);
        if (all != null) {
            all.remove(this);
            if (all.isEmpty()) LOADED.remove(frequency);
        }
        relink(frequency);
    }

    // The networks on both ends change, so pipes next to this linker and every linker on the frequency rebuild theirs.
    private void relink(@Nullable UUID frequency) {
        touchPipes();
        if (frequency != null)
            for (EnderLinkerBlockEntity other : LOADED.getOrDefault(frequency, Set.of())) other.touchPipes();
    }

    void touchPipes() {
        if (level == null) return;
        for (Direction dir : Direction.values()) {
            BlockPos n = worldPosition.relative(dir);
            if (level.isLoaded(n) && level.getBlockEntity(n) instanceof PipeBlockEntity pipe) {
                pipe.invalidateNetwork();
                pipe.wake();
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    @Override
    public void setRemoved() {
        unregister();
        super.setRemoved();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !card.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), card);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!card.isEmpty()) output.store("card", ItemStack.CODEC, card);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        card = input.read("card", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
