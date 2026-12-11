package com.wizardg.omnipipes.compat.pneumaticcraft;

import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.config.ServerConfig;
import com.wizardg.omnipipes.item.ModItems;
import com.wizardg.omnipipes.util.ModTags;
import com.wizardg.omnipipes.block.ModBlockEntities;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import it.unimi.dsi.fastutil.floats.FloatPredicate;
import me.desht.pneumaticcraft.api.PNCCapabilities;
import me.desht.pneumaticcraft.api.tileentity.IAirHandlerMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

// PneumaticCraft pressure, moved by the Pressure Upgrades. Only used when PneumaticCraft is loaded.
public final class PneumaticCompat {
    public static final int INTERVAL = 20; // pressure moves once a second, whatever the tier or speed

    private PneumaticCompat() {}

    public static boolean present(Level level, BlockPos pos, Direction side) {
        return level.getCapability(PNCCapabilities.AIR_HANDLER_MACHINE, pos, side) != null;
    }

    // Pipe connections facing a PneumaticCraft block count as connected to it, otherwise compressors and open tube
    // ends would vent their air through the pipe.
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PNCCapabilities.AIR_HANDLER_MACHINE, ModBlockEntities.PIPE_BLOCK_ENTITY.get(), (pipe, side) -> {
            if (side == null || !PipeBlock.isPort(pipe.getBlockState().getValue(PipeBlock.SIDES.get(side)))) return null;
            IAirHandlerMachine block = pipe.neighbor(PNCCapabilities.AIR_HANDLER_MACHINE, side);
            return block == null || block instanceof Seal ? null : new Seal(block);
        });
    }

    // Shares the neighboring block's own air, so whatever PneumaticCraft moves between the two lands back where it came from.
    private record Seal(IAirHandlerMachine block) implements IAirHandlerMachine {
        @Override public float getPressure() { return block.getPressure(); }
        @Override public int getAir() { return block.getAir(); }
        @Override public void addAir(int amount) { block.addAir(amount); }
        @Override public void addPendingAir(int amount) { block.addPendingAir(amount); }
        @Override public int getBaseVolume() { return block.getBaseVolume(); }
        @Override public int getVolume() { return block.getVolume(); }
        @Override public float maxPressure() { return block.maxPressure(); }
        @Override public float getDangerPressure() { return block.getDangerPressure(); }
        @Override public float getCriticalPressure() { return block.getCriticalPressure(); }
        @Override public void setBaseVolume(int volume) {}
        @Override public void setPressure(float pressure) {}
        @Override public void setVolumeUpgrades(int upgrades) {}
        @Override public void enableSafetyVenting(FloatPredicate predicate, Direction dir) {}
        @Override public void disableSafetyVenting() {}
        @Override public void tick(BlockEntity owner) {}
        @Override public void setSideLeaking(@Nullable Direction dir) {}
        @Override public @Nullable Direction getSideLeaking() { return null; }
        @Override public List<Connection> getConnectedAirHandlers(BlockEntity owner) { return List.of(); }
        @Override public void setConnectableFaces(Collection<Direction> sides) {}
        @Override public Tag serializeNBT() { return new CompoundTag(); }
        @Override public void deserializeNBT(CompoundTag tag) {}
        @Override public void printManometerMessage(Player player, List<Component> lines) { block.printManometerMessage(player, lines); }
    }

    // Bar a side can raise each target by per transfer, 0 without a pressure upgrade. Creative has no limit.
    public static double bar(PipeBlockEntity pipe, Direction dir) {
        if (pipe.isCreative(dir)) return Double.MAX_VALUE;
        double best = 0;
        int first = dir.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE;
        for (int i = 1; i < PipeBlockEntity.UPGRADES_PER_SIDE; i++) best = Math.max(best, bar(pipe.upgrades.getItem(first + i)));
        return best;
    }

    // Items added to the pressure tag by packs count as the basic upgrade.
    public static double bar(ItemStack stack) {
        if (stack.is(ModItems.REINFORCED_PRESSURE_UPGRADE.get())) return ServerConfig.reinforcedPressure.get();
        if (stack.is(ModItems.ADVANCED_PRESSURE_UPGRADE.get())) return ServerConfig.advancedPressure.get();
        return stack.is(ModTags.Items.PRESSURE_UPGRADE_COMPAT) ? ServerConfig.basicPressure.get() : 0;
    }

    private record Fill(IAirHandlerMachine handler, int air, int volume, double max) {
        double at(double pressure) {
            return Math.clamp(pressure * volume, air, max);
        }
    }

    // Like PneumaticCraft's tubes: the source and every target even out to one shared pressure, so all targets end equal.
    // Air only flows downhill, and each target stops at the side's bar per transfer, its insert filter or its danger pressure.
    public static void movePressure(PipeBlockEntity pipe, Direction dir, List<PipeBlockEntity.Target> targets, double bar) {
        IAirHandlerMachine from = pipe.neighbor(PNCCapabilities.AIR_HANDLER_MACHINE, dir);
        if (from == null) return;
        BlockPos src = pipe.getBlockPos().relative(dir);
        List<Fill> fills = new ArrayList<>();
        double total = from.getAir(), low = from.getPressure();
        for (PipeBlockEntity.Target t : targets) {
            if (t.pos().equals(src) || !t.filter().allowsPressure()) continue;
            IAirHandlerMachine to = t.pipe().neighbor(PNCCapabilities.AIR_HANDLER_MACHINE, t.dir());
            if (to == null || to == from || fills.stream().anyMatch(f -> f.handler() == to)) continue;
            int cap = t.filter().pressureAmount();
            float limit = cap > 0 ? Math.min(cap / 10f, to.getDangerPressure()) : to.getDangerPressure();
            int air = to.getAir(), volume = to.getVolume();
            fills.add(new Fill(to, air, volume, Math.max(air, Math.min(air + bar * volume, (double) limit * volume))));
            total += air;
            low = Math.min(low, to.getPressure());
        }
        // Binary search for the shared pressure that uses up exactly the pooled air.
        double high = from.getPressure();
        for (int i = 0; i < 40 && low < high; i++) {
            double mid = (low + high) / 2, used = mid * from.getVolume();
            for (Fill f : fills) used += f.at(mid);
            if (used > total) high = mid;
            else low = mid;
        }
        int sent = 0;
        for (Fill f : fills) {
            int air = (int) (f.at(low) - f.air());
            if (air <= 0) continue;
            f.handler().addAir(air);
            sent += air;
        }
        from.addAir(-sent);
    }
}
