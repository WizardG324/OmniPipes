package com.wizardg.omnipipes.gametest;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.ModBlocks;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.block.custom.PipeBlock.Side;
import com.wizardg.omnipipes.block.entity.EnderLinkerBlockEntity;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.block.entity.PipeFilter;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity.RedstoneMode;
import com.wizardg.omnipipes.config.ServerConfig;
import com.wizardg.omnipipes.item.EnderCardItem;
import com.wizardg.omnipipes.item.ModDataComponents;
import com.wizardg.omnipipes.item.ModItems;
import com.wizardg.omnipipes.screen.PipeMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;


@GameTestHolder(OmniPipes.MODID)
@PrefixGameTestTemplate(false)
public class ModGameTests {
    public static void registerTests(RegisterGameTestsEvent event) {
        event.register(ModGameTests.class);
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(OmniPipes.MODID, name);
    }

    // A row of pipes along x at z=1, each with a barrel to its south at z=2 using the given mode.
    private static void pipeRow(GameTestHelper helper, Side... modes) {
        for (int x = 0; x < modes.length; x++) helper.setBlock(new BlockPos(x + 1, 1, 2), Blocks.BARREL);
        for (int x = 0; x < modes.length; x++) {
            BlockState s = ModBlocks.PIPE.get().defaultBlockState().setValue(PipeBlock.SIDES.get(Direction.SOUTH), modes[x]);
            if (x > 0) s = s.setValue(PipeBlock.SIDES.get(Direction.WEST), Side.PIPE);
            if (x < modes.length - 1) s = s.setValue(PipeBlock.SIDES.get(Direction.EAST), Side.PIPE);
            helper.setBlock(new BlockPos(x + 1, 1, 1), s);
        }
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 5));
    }

    private static int diamonds(GameTestHelper helper, int x) {
        return helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(x, 1, 2)).countItem(Items.DIAMOND);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void extractToInsert(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 5, "diamonds should reach the insert barrel"));
    }

    // Extracting on red skips the white insert barrel next to it and goes to the red one.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void channelsRoute(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).setExtractChannel(Direction.SOUTH, DyeColor.RED.getId());
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(3, 1, 1)).setInsertChannel(Direction.SOUTH, DyeColor.RED.getId());
        helper.onEachTick(() -> helper.assertTrue(diamonds(helper, 2) == 0, "white insert should not get red channel items"));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 3) == 5, "red insert should get the items"));
    }

    // A "both" side receives from an extract side like any insert side.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void bothReceives(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.BOTH);
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 5, "both side should receive"));
    }

    // An empty source makes the side sleep, filling it wakes the side early.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sleepAndWake(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        BarrelBlockEntity source = helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2));
        source.clearContent();
        helper.startSequence()
                .thenIdle(100) // tries at 0 and 80, the next at 180, or 120 when woken
                .thenExecute(() -> source.setItem(0, new ItemStack(Items.DIAMOND, 5)))
                .thenIdle(25)
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 2) == 5, "the woken side should transfer"))
                .thenSucceed();
    }

    // Like sleepAndWake, with the source above the pipe.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sourceAboveWakes(GameTestHelper helper) {
        pipeRow(helper, Side.NONE, Side.INSERT);
        BlockPos pipe = new BlockPos(1, 1, 1), above = new BlockPos(1, 2, 1);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).clearContent();
        helper.setBlock(above, Blocks.BARREL);
        helper.setBlock(pipe, helper.getBlockState(pipe).setValue(PipeBlock.SIDES.get(Direction.UP), Side.EXTRACT));
        BarrelBlockEntity source = helper.<BarrelBlockEntity>getBlockEntity(above);
        helper.startSequence()
                .thenIdle(100) // tries at 0 and 80, the next at 180, or 120 when woken
                .thenExecute(() -> source.setItem(0, new ItemStack(Items.DIAMOND, 5)))
                .thenIdle(25)
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 2) == 5, "the side under the source should wake"))
                .thenSucceed();
    }

    // A full target makes the extracting side sleep, emptying a slot of it wakes the network.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void targetWakesNetwork(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        BarrelBlockEntity target = helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(2, 1, 2));
        for (int slot = 0; slot < target.getContainerSize(); slot++) target.setItem(slot, new ItemStack(Items.STONE, 64));
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> target.removeItem(0, 64))
                .thenIdle(25)
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 2) == 5, "the woken network should transfer"))
                .thenSucceed();
    }

    // Network wakes from the busy first pipe don't reset the third pipe's sleep, since its source is empty.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emptySourceKeepsSleeping(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.EXTRACT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        PipeBlockEntity idle = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(3, 1, 1));
        helper.runAfterDelay(190, () -> {
            helper.assertTrue(diamonds(helper, 2) > 0, "the first pipe should be busy");
            helper.assertTrue(idle.sleepTicks(Direction.SOUTH) == ServerConfig.maxSleepTicks.get(), "the empty side should reach the longest sleep");
            helper.succeed();
        });
    }

    // Moving the second barrel to the red channel mid-run sends the rest to the third barrel.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void networkCacheUpdates(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 16));
        boolean[] switched = {false};
        helper.onEachTick(() -> {
            if (switched[0] || diamonds(helper, 2) == 0) return;
            switched[0] = true;
            helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).setInsertChannel(Direction.SOUTH, DyeColor.RED.getId());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(diamonds(helper, 2) < 16 && diamonds(helper, 3) == 16 - diamonds(helper, 2), "the rest should reach the third barrel");
            helper.assertTrue(diamonds(helper, 1) == 0, "the source should be empty");
        });
    }

    // Breaking the middle pipe splits the network, putting it back merges it again.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void networkSplitMerge(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.NONE, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 16));
        BlockPos middle = new BlockPos(2, 1, 1);
        int batch = ServerConfig.base.itemTransferRate().get();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 3) == batch, "the first batch should arrive"))
                .thenExecute(() -> helper.setBlock(middle, Blocks.AIR))
                .thenIdle(90)
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 3) == batch, "a split network should not reach the far barrel"))
                .thenExecute(() -> helper.setBlock(middle, ModBlocks.PIPE.get().defaultBlockState()
                        .setValue(PipeBlock.SIDES.get(Direction.WEST), Side.PIPE).setValue(PipeBlock.SIDES.get(Direction.EAST), Side.PIPE)))
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 3) == 16, "the merged network should deliver the rest"))
                .thenSucceed();
    }

    // A slot holding less than the transfer amount doesn't stop the rest of that item moving from later slots.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void smallSlotKeepsGoing(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        BarrelBlockEntity source = helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND, 1));
        source.setItem(1, new ItemStack(Items.DIAMOND, 64));
        int batch = ServerConfig.base.itemTransferRate().get();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(diamonds(helper, 2) == batch, "the first transfer should move a full batch");
            helper.succeed();
        });
    }

    // The network summary counts this row right, and every /omnipipes subcommand runs.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void diagnostics(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.runAfterDelay(2, () -> {
            PipeBlockEntity.NetworkInfo info = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).networkInfo();
            helper.assertTrue(info.pipes() == 3 && info.targets() == 2 && info.extractSides() == 1, "network summary should match the row: " + info);
            var server = helper.getLevel().getServer();
            var source = server.createCommandSourceStack().withLevel(helper.getLevel());
            BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
            try {
                var dispatcher = server.getCommands().getDispatcher();
                helper.assertTrue(dispatcher.execute("omnipipes stats", source) > 0, "stats should see loaded pipes");
                helper.assertTrue(dispatcher.execute("omnipipes networks", source) > 0, "networks should list this one");
                helper.assertTrue(dispatcher.execute("omnipipes network " + at.getX() + " " + at.getY() + " " + at.getZ(), source) == 1, "network should find the pipe");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new RuntimeException(e);
            }
            helper.succeed();
        });
    }

    // North has a plate (insert), up has a plain arm, the rest is just the 4px core.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void pipeShape(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.PIPE.get().defaultBlockState()
                .setValue(PipeBlock.SIDES.get(Direction.NORTH), Side.INSERT)
                .setValue(PipeBlock.SIDES.get(Direction.UP), Side.PIPE));
        var box = helper.getBlockState(pos).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
        helper.assertTrue(box.minZ == 0 && box.maxZ == 10 / 16.0, "north arm should reach the block edge");
        helper.assertTrue(box.minX == 2.5 / 16.0 && box.maxX == 13.5 / 16.0, "north plate should be 11px wide");
        helper.assertTrue(box.minY == 2.5 / 16.0 && box.maxY == 1, "up arm should reach the top, plate sets the bottom");
        helper.succeed();
    }

    // A base pipe links to another base pipe but not to a red one next to it.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sameTypeConnects(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.PIPE.get());
        helper.setBlock(pos.east(), ModBlocks.COLORED_PIPES.get(DyeColor.RED).get());
        helper.setBlock(pos.south(), ModBlocks.PIPE.get());
        BlockState state = helper.getBlockState(pos);
        helper.assertTrue(state.getValue(PipeBlock.SIDES.get(Direction.EAST)) == Side.NONE, "base pipe should not connect to red");
        helper.assertTrue(state.getValue(PipeBlock.SIDES.get(Direction.SOUTH)) == Side.PIPE, "base pipe should connect to base");
        helper.succeed();
    }

    // An extract side set to "Run on High Signal" waits until a redstone block powers the pipe.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void redstoneHighSignal(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        BlockPos pipe = new BlockPos(1, 1, 1);
        helper.<PipeBlockEntity>getBlockEntity(pipe).setRedstone(Direction.SOUTH, RedstoneMode.HIGH_SIGNAL);
        helper.startSequence()
                .thenExecuteFor(20, () -> helper.assertTrue(diamonds(helper, 1) == 5, "unpowered pipe should not extract"))
                .thenExecute(() -> helper.setBlock(pipe.above(), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) == 5, "powered pipe should extract"))
                .thenSucceed();
    }

    // The GUI buttons change the side's settings on the server, right click (back) wraps around.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void menuButtons(GameTestHelper helper) {
        pipeRow(helper, Side.INSERT);
        BlockPos pipe = new BlockPos(1, 1, 1);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(pipe);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PipeMenu menu = new PipeMenu(0, player.getInventory(), be, Direction.SOUTH);

        menu.clickMenuButton(player, PipeMenu.buttonId(PipeMenu.MODE, true));
        menu.clickMenuButton(player, PipeMenu.buttonId(PipeMenu.REDSTONE, false));
        menu.clickMenuButton(player, PipeMenu.buttonId(PipeMenu.EXTRACT_CHANNEL, false));
        helper.assertTrue(menu.mode() == Side.EXTRACT, "left click should step insert -> extract");
        helper.assertTrue(menu.redstone() == RedstoneMode.OFF, "right click should step disabled back to off");
        helper.assertTrue(menu.extractChannel() == DyeColor.BLACK, "right click should step white back to black");
        helper.succeed();
    }

    // Puts a tier upgrade on the first pipe's extract side, fills its barrel with 64 diamonds and
    // checks the first transfer moves exactly the expected amount.
    private static void firstTransferMoves(GameTestHelper helper, ItemStack tier, int expected) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades
                .setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE, tier);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) > 0, "nothing moved"))
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 2) == expected,
                        "first transfer moved " + diamonds(helper, 2) + ", expected " + expected))
                .thenSucceed();
    }

    // Tier 1 uses the upgrade_tier_1 config amount instead of the base one.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void tier1UpgradeRate(GameTestHelper helper) {
        firstTransferMoves(helper, new ItemStack(ModItems.TIER_UPGRADES.get(0).get()), ServerConfig.upgradeTiers.get(0).itemTransferRate().get());
    }

    // Creative upgrade moves everything at once.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void creativeUpgradeRate(GameTestHelper helper) {
        firstTransferMoves(helper, new ItemStack(ModItems.CREATIVE_UPGRADE.get()), 64);
    }

    // Shift right click install: takes one item, swaps tiers, and says why when it refuses.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void installUpgrade(GameTestHelper helper) {
        pipeRow(helper, Side.INSERT);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int first = Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE;
        ItemStack tier1 = new ItemStack(ModItems.TIER_UPGRADES.get(0).get(), 3);
        ItemStack tier2 = new ItemStack(ModItems.TIER_UPGRADES.get(1).get());
        ItemStack fluid = new ItemStack(ModItems.FLUID_UPGRADE.get(), 2);

        helper.assertTrue(be.installUpgrade(Direction.SOUTH, tier1, player) == null && tier1.getCount() == 2, "tier 1 should install and use one item");
        helper.assertTrue("message.omni_pipes.upgrade.same_tier".equals(be.installUpgrade(Direction.SOUTH, tier1, player)), "same tier should say it already exists");
        helper.assertTrue(be.installUpgrade(Direction.SOUTH, tier2, player) == null && be.upgrades.getItem(first).is(ModItems.TIER_UPGRADES.get(1).get()), "tier 2 should swap in");
        helper.assertTrue(player.getInventory().countItem(ModItems.TIER_UPGRADES.get(0).get()) == 1, "swapped tier 1 should go back to the player");
        helper.assertTrue(be.installUpgrade(Direction.SOUTH, fluid, player) == null && be.upgrades.getItem(first + 1).is(ModItems.FLUID_UPGRADE.get()), "fluid should go in the first type slot");
        helper.assertTrue("message.omni_pipes.upgrade.same_type".equals(be.installUpgrade(Direction.SOUTH, fluid, player)) && fluid.getCount() == 1, "a second fluid upgrade should be refused");
        helper.succeed();
    }

    private static int count(GameTestHelper helper, int x, net.minecraft.world.item.Item item) {
        return helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(x, 1, 2)).countItem(item);
    }

    // Extract whitelist with diamonds: the diamonds move, the dirt next to them stays.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void extractWhitelist(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(1, new ItemStack(Items.DIRT, 5));
        var filter = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).getFilter(Direction.SOUTH, false);
        filter.toggleWhitelist();
        filter.set(0, new ItemStack(Items.DIAMOND));
        helper.onEachTick(() -> helper.assertTrue(count(helper, 2, Items.DIRT) == 0, "dirt is not whitelisted"));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 5, "whitelisted diamonds should move"));
    }

    // Insert blacklist with diamonds on the first target: the diamonds skip it and go to the next one.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void insertBlacklist(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).getFilter(Direction.SOUTH, true)
                .set(0, new ItemStack(Items.DIAMOND));
        helper.onEachTick(() -> helper.assertTrue(diamonds(helper, 2) == 0, "blacklisted insert should get no diamonds"));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 3) == 5, "diamonds should reach the next insert"));
    }

    // Clicking a filter slot with an item copies it in (nothing is taken), right click removes it.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void filterSlotClicks(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PipeMenu menu = new PipeMenu(0, player.getInventory(), be, Direction.SOUTH);
        int firstFilterSlot = menu.slots.size() - PipeMenu.GRID_COLS * PipeMenu.MAX_ROWS;
        var filter = be.getFilter(Direction.SOUTH, false);

        menu.setCarried(new ItemStack(Items.DIAMOND, 3));
        menu.clicked(firstFilterSlot + 5, 0, ClickType.PICKUP, player);
        helper.assertTrue(filter.entries().size() == 1 && filter.entries().get(0).stack().is(Items.DIAMOND), "diamond should be added to the filter");
        helper.assertTrue(menu.getCarried().getCount() == 3, "the carried stack should not be used up");

        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(firstFilterSlot, 1, ClickType.PICKUP, player);
        helper.assertTrue(filter.entries().isEmpty(), "right click should remove the entry");
        helper.succeed();
    }

    // Whitelist with an amount on the given pipe's filter, 5 diamonds start in the first barrel.
    private static void stockSetup(GameTestHelper helper, boolean insert, int amount) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        var filter = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(insert ? 2 : 1, 1, 1)).getFilter(Direction.SOUTH, insert);
        filter.toggleWhitelist();
        filter.set(0, new ItemStack(Items.DIAMOND));
        filter.setAmount(0, amount);
    }

    // Insert amount 3: the target is filled up to 3 and then stays there.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void insertStock(GameTestHelper helper) {
        stockSetup(helper, true, 3);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) == 3, "target should be filled up to 3"))
                .thenExecuteFor(60, () -> helper.assertTrue(diamonds(helper, 2) == 3 && diamonds(helper, 1) == 2, "target should stay at 3"))
                .thenSucceed();
    }

    // Extract amount 2: each transfer moves 2 diamonds (the base rate would move all 5 at once).
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void extractBatch(GameTestHelper helper) {
        stockSetup(helper, false, 2);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) > 0, "nothing moved"))
                .thenExecute(() -> helper.assertTrue(diamonds(helper, 2) == 2, "first transfer should move 2, moved " + diamonds(helper, 2)))
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) == 5, "the rest should follow in later transfers"))
                .thenSucceed();
    }

    // Furthest: the far insert barrel gets the diamonds, the near one stays empty.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void distributionFurthest(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).setDistribution(Direction.SOUTH, PipeBlockEntity.Distribution.FURTHEST);
        helper.onEachTick(() -> helper.assertTrue(diamonds(helper, 2) == 0, "near insert should get nothing"));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 3) == 5, "far insert should get the diamonds"));
    }

    // Round-robin with 1 diamond per transfer: the first two transfers go to different barrels.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void distributionRoundRobin(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        be.setDistribution(Direction.SOUTH, PipeBlockEntity.Distribution.ROUND_ROBIN);
        var filter = be.getFilter(Direction.SOUTH, false);
        filter.toggleWhitelist();
        filter.set(0, new ItemStack(Items.DIAMOND));
        filter.setAmount(0, 1);
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 1 && diamonds(helper, 3) == 1, "each insert should get one diamond"));
    }

    // Split evenly: one transfer of 8 diamonds over 3 inserts lands as 3, 3 and 2.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void distributionEven(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 8));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).setDistribution(Direction.SOUTH, PipeBlockEntity.Distribution.EVEN);
        helper.succeedWhen(() -> {
            int a = diamonds(helper, 2), b = diamonds(helper, 3), c = diamonds(helper, 4);
            helper.assertTrue(a + b + c == 8, "all 8 should move in one transfer");
            helper.assertTrue(Math.min(a, Math.min(b, c)) == 2 && Math.max(a, Math.max(b, c)) == 3, "split should be 3, 3, 2, got " + a + ", " + b + ", " + c);
        });
    }

    // A rate bigger than the source's contents still splits what's there, not just the first target's share.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void distributionEvenHighTier(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 9));
        PipeBlockEntity be = helper.getBlockEntity(new BlockPos(1, 1, 1));
        be.setDistribution(Direction.SOUTH, PipeBlockEntity.Distribution.EVEN);
        be.upgrades.setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE, new ItemStack(ModItems.TIER_UPGRADES.get(3).get()));
        helper.succeedWhen(() -> {
            int a = diamonds(helper, 2), b = diamonds(helper, 3), c = diamonds(helper, 4);
            helper.assertTrue(a == 3 && b == 3 && c == 3, "split should be 3, 3, 3, got " + a + ", " + b + ", " + c);
        });
    }

    // Two linkers on one frequency, with a gap between them, carry diamonds from a plain pipe to a red one.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void enderLinkerBridges(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT);
        BlockPos source = new BlockPos(1, 1, 1), near = new BlockPos(2, 1, 1), far = new BlockPos(4, 1, 1), target = new BlockPos(5, 1, 1);
        helper.setBlock(source, helper.getBlockState(source).setValue(PipeBlock.SIDES.get(Direction.EAST), Side.PIPE));
        helper.setBlock(near, ModBlocks.ENDER_LINKER.get());
        helper.setBlock(far, ModBlocks.ENDER_LINKER.get());
        helper.setBlock(new BlockPos(5, 1, 2), Blocks.BARREL);
        helper.setBlock(target, ModBlocks.COLORED_PIPES.get(DyeColor.RED).get().defaultBlockState()
                .setValue(PipeBlock.SIDES.get(Direction.WEST), Side.PIPE).setValue(PipeBlock.SIDES.get(Direction.SOUTH), Side.INSERT));
        ItemStack card = new ItemStack(ModItems.ENDER_CARD.get());
        card.set(ModDataComponents.CARD_LINK, new EnderCardItem.CardLink(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), "test"));
        helper.<EnderLinkerBlockEntity>getBlockEntity(near).setCard(card.copy());
        helper.<EnderLinkerBlockEntity>getBlockEntity(far).setCard(card.copy());
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 5) == 5, "diamonds should cross the linked linkers"));
    }

    // A basic pressure upgrade splits 4 bar evenly, like PneumaticCraft's tubes: all three compressors settle at 4/3 bar.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void pressureEvensOut(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        var compressor = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("pneumaticcraft:air_compressor"));
        for (int x = 1; x <= 3; x++) helper.setBlock(new BlockPos(x, 1, 2), compressor);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades.setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE + 1,
                new ItemStack(ModItems.BASIC_PRESSURE_UPGRADE.get()));
        var level = helper.getLevel();
        var air = new java.util.ArrayList<me.desht.pneumaticcraft.api.tileentity.IAirHandlerMachine>();
        for (int x = 1; x <= 3; x++) air.add(level.getCapability(me.desht.pneumaticcraft.api.PNCCapabilities.AIR_HANDLER_MACHINE, helper.absolutePos(new BlockPos(x, 1, 2)), Direction.NORTH));
        air.getFirst().setPressure(4);
        helper.onEachTick(() -> helper.assertTrue(Math.abs(air.get(1).getPressure() - air.get(2).getPressure()) < 0.02f,
                "targets should fill evenly, got " + air.get(1).getPressure() + " and " + air.get(2).getPressure()));
        helper.succeedWhen(() -> air.forEach(a -> helper.assertTrue(Math.abs(a.getPressure() - 4 / 3f) < 0.05f,
                "all should settle at 1.33 bar, got " + a.getPressure())));
    }

    // An insert filter capped at 1.5 bar stops a reinforced upgrade there, even though 4 bar would even out at 2.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void pressureFilterCaps(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.NONE, Side.INSERT);
        var compressor = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("pneumaticcraft:air_compressor"));
        BlockPos from = new BlockPos(1, 1, 2), to = new BlockPos(3, 1, 2);
        helper.setBlock(from, compressor);
        helper.setBlock(to, compressor);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades.setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE + 1,
                new ItemStack(ModItems.REINFORCED_PRESSURE_UPGRADE.get()));
        PipeFilter filter = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(3, 1, 1)).getFilter(Direction.SOUTH, true);
        filter.set(0, PipeFilter.contentsOf(new ItemStack(ModItems.BASIC_PRESSURE_UPGRADE.get())));
        filter.toggleWhitelist();
        filter.setAmount(0, 15);
        var level = helper.getLevel();
        var source = level.getCapability(me.desht.pneumaticcraft.api.PNCCapabilities.AIR_HANDLER_MACHINE, helper.absolutePos(from), Direction.NORTH);
        var target = level.getCapability(me.desht.pneumaticcraft.api.PNCCapabilities.AIR_HANDLER_MACHINE, helper.absolutePos(to), Direction.NORTH);
        source.setPressure(4);
        helper.onEachTick(() -> helper.assertTrue(target.getPressure() <= 1.51f, "target went past the filter's 1.5 bar: " + target.getPressure()));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(Math.abs(target.getPressure() - 1.5f) < 0.05f, "target should sit at 1.5 bar, got " + target.getPressure());
            helper.succeed();
        });
    }

    // Speed stays between the tier's fastest and 200 ticks, a slower speed spaces transfers out,
    // and going back to the fastest follows the tier.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void speedSetting(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        be.changeSpeed(Direction.SOUTH, -1000);
        helper.assertTrue(be.getSpeed(Direction.SOUTH) == ServerConfig.base.transferRate().get(), "fastest without a tier should be the base rate");
        be.changeSpeed(Direction.SOUTH, 1000);
        helper.assertTrue(be.getSpeed(Direction.SOUTH) == PipeBlockEntity.SLOWEST_SPEED, "slowest should be 200 ticks");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) == 8, "first transfer should happen right away"))
                .thenExecuteFor(150, () -> helper.assertTrue(diamonds(helper, 2) == 8, "next transfer should wait 200 ticks"))
                .thenExecute(() -> {
                    be.changeSpeed(Direction.SOUTH, -1000);
                    be.upgrades.setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE, new ItemStack(ModItems.TIER_UPGRADES.get(3).get()));
                    helper.assertTrue(be.getSpeed(Direction.SOUTH) == ServerConfig.upgradeTiers.get(3).transferRate().get(), "fastest should follow the tier 4 upgrade");
                })
                .thenSucceed();
    }

    // A water bucket in a blacklist blocks water: the full cauldron skips the first insert and fills the second.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fluidFilter(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.CAULDRON);
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.CAULDRON);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades
                .setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE + 1, new ItemStack(ModItems.FLUID_UPGRADE.get()));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).getFilter(Direction.SOUTH, true)
                .set(0, PipeFilter.contentsOf(new ItemStack(Items.WATER_BUCKET)));
        helper.onEachTick(() -> helper.assertBlockPresent(Blocks.CAULDRON, new BlockPos(2, 1, 2)));
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.WATER_CAULDRON, new BlockPos(3, 1, 2)));
    }

    // A plain water bucket entry only filters the item, so the water still goes into the first cauldron.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void bucketItemFilter(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.CAULDRON);
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.CAULDRON);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades
                .setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE + 1, new ItemStack(ModItems.FLUID_UPGRADE.get()));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).getFilter(Direction.SOUTH, true)
                .set(0, new ItemStack(Items.WATER_BUCKET));
        helper.onEachTick(() -> helper.assertBlockPresent(Blocks.CAULDRON, new BlockPos(3, 1, 2)));
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.WATER_CAULDRON, new BlockPos(2, 1, 2)));
    }

    // Two "both" sides on different channels keep moving after their block entities are saved and loaded again,
    // like rejoining a world: first extracts on channel 1 into the second, the second extracts on 2 (nowhere).
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void reloadKeepsWorking(GameTestHelper helper) {
        pipeRow(helper, Side.BOTH, Side.BOTH);
        PipeBlockEntity first = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        PipeBlockEntity second = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1));
        first.setExtractChannel(Direction.SOUTH, 1);
        second.setInsertChannel(Direction.SOUTH, 1);
        second.setExtractChannel(Direction.SOUTH, 2);
        reload(helper, new BlockPos(1, 1, 1));
        reload(helper, new BlockPos(2, 1, 1));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 5, "diamonds should still reach the second barrel"));
    }

    private static void reload(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pos);
        var tag = level.getBlockEntity(abs).saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(abs);
        level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(abs, level.getBlockState(abs), tag, level.registryAccess()));
    }

    // A pipe set to the slowest speed keeps waiting after a reload instead of transferring again right away.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void timerSurvivesReload(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).changeSpeed(Direction.SOUTH, 1000);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) > 0, "first transfer should happen right away"))
                .thenExecute(() -> reload(helper, new BlockPos(1, 1, 1)))
                .thenExecuteFor(100, () -> helper.assertTrue(diamonds(helper, 2) == 8, "reload should not reset the wait"))
                .thenSucceed();
    }

    private static ItemStack tagFilter(String... tags) {
        ItemStack stack = new ItemStack(ModItems.TAG_FILTER.get());
        stack.set(ModDataComponents.TAGS, java.util.Arrays.stream(tags).map(ResourceLocation::parse).toList());
        return stack;
    }

    // Extract whitelist holding a Tag Filter for c:gems/diamond: the diamonds move, the emeralds stay.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void tagFilterItems(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        helper.<BarrelBlockEntity>getBlockEntity(new BlockPos(1, 1, 2)).setItem(1, new ItemStack(Items.EMERALD, 3));
        var filter = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).getFilter(Direction.SOUTH, false);
        filter.toggleWhitelist();
        filter.set(0, tagFilter("c:gems/diamond"));
        helper.onEachTick(() -> helper.assertTrue(count(helper, 2, Items.EMERALD) == 0, "emeralds are not in the tag"));
        helper.succeedWhen(() -> helper.assertTrue(diamonds(helper, 2) == 5, "diamonds should pass the tag filter"));
    }

    // A Tag Filter for the minecraft:water fluid tag in a blacklist blocks water, like a water bucket would.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void tagFilterFluids(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT, Side.INSERT);
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.CAULDRON);
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.CAULDRON);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1)).upgrades
                .setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE + 1, new ItemStack(ModItems.FLUID_UPGRADE.get()));
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1)).getFilter(Direction.SOUTH, true).set(0, tagFilter("minecraft:water"));
        helper.onEachTick(() -> helper.assertBlockPresent(Blocks.CAULDRON, new BlockPos(2, 1, 2)));
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.WATER_CAULDRON, new BlockPos(3, 1, 2)));
    }

    // Copying an extract connection onto an insert one brings the mode, settings and filter along.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void configuratorCopyPaste(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        PipeBlockEntity from = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 1, 1));
        PipeBlockEntity to = helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 1, 1));
        from.setExtractChannel(Direction.SOUTH, 5);
        from.setDistribution(Direction.SOUTH, PipeBlockEntity.Distribution.FURTHEST);
        from.changeSpeed(Direction.SOUTH, 20);
        from.getFilter(Direction.SOUTH, false).toggleWhitelist();
        from.getFilter(Direction.SOUTH, false).set(0, new ItemStack(Items.DIAMOND));
        to.pasteSettings(Direction.SOUTH, from.copySettings(Direction.SOUTH));
        var filter = to.getFilter(Direction.SOUTH, false);
        helper.assertTrue(to.getBlockState().getValue(PipeBlock.SIDES.get(Direction.SOUTH)) == Side.EXTRACT, "mode should be pasted");
        helper.assertTrue(to.getExtractChannel(Direction.SOUTH) == 5, "channel should be pasted");
        helper.assertTrue(to.getDistribution(Direction.SOUTH) == PipeBlockEntity.Distribution.FURTHEST, "distribution should be pasted");
        helper.assertTrue(to.getSpeed(Direction.SOUTH) == from.getSpeed(Direction.SOUTH), "speed should be pasted");
        helper.assertTrue(filter.isWhitelist() && filter.entries().size() == 1 && filter.entries().getFirst().stack().is(Items.DIAMOND),
                "filter should be pasted");
        helper.succeed();
    }

    // Switching off the side between two pipes splits them on both ends, switching it back on reconnects them.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void configuratorDisable(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT, Side.INSERT);
        BlockPos first = new BlockPos(1, 1, 1), second = new BlockPos(2, 1, 1);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(first);
        PipeBlock block = (PipeBlock) be.getBlockState().getBlock();
        block.toggleSide(helper.getLevel(), helper.absolutePos(first), Direction.EAST, be);
        helper.assertTrue(helper.getBlockState(first).getValue(PipeBlock.SIDES.get(Direction.EAST)) == Side.NONE, "disabled side should drop its arm");
        helper.assertTrue(helper.getBlockState(second).getValue(PipeBlock.SIDES.get(Direction.WEST)) == Side.NONE, "neighbor should disconnect too");
        helper.startSequence()
                .thenExecuteFor(60, () -> helper.assertTrue(diamonds(helper, 2) == 0, "split pipes should not transfer"))
                .thenExecute(() -> {
                    block.toggleSide(helper.getLevel(), helper.absolutePos(first), Direction.EAST, be);
                    // The extract connection keeps its mode through being switched off and on.
                    block.toggleSide(helper.getLevel(), helper.absolutePos(first), Direction.SOUTH, be);
                    block.toggleSide(helper.getLevel(), helper.absolutePos(first), Direction.SOUTH, be);
                    helper.assertTrue(helper.getBlockState(first).getValue(PipeBlock.SIDES.get(Direction.SOUTH)) == Side.EXTRACT,
                            "re-enabled connection should keep its mode");
                })
                .thenWaitUntil(() -> helper.assertTrue(diamonds(helper, 2) == 5, "re-enabled pipes should transfer again"))
                .thenSucceed();
    }

    // Dismantling removes the pipe and hands it back with its upgrade, the pipe joins the existing stack of pipes in the
    // main inventory before taking a free hotbar slot.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void configuratorDismantle(GameTestHelper helper) {
        pipeRow(helper, Side.EXTRACT);
        BlockPos pos = new BlockPos(1, 1, 1);
        PipeBlockEntity be = helper.<PipeBlockEntity>getBlockEntity(pos);
        be.upgrades.setItem(Direction.SOUTH.ordinal() * PipeBlockEntity.UPGRADES_PER_SIDE, new ItemStack(ModItems.TIER_UPGRADES.getFirst().get()));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(20, new ItemStack(ModBlocks.PIPE.get(), 5));
        PipeBlock.dismantle(player, helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), be);
        helper.assertBlockPresent(Blocks.AIR, pos);
        helper.assertTrue(player.getInventory().getItem(20).getCount() == 6, "pipe should join the existing stack");
        helper.assertTrue(player.getInventory().getItem(0).is(ModItems.TIER_UPGRADES.getFirst().get()), "upgrade should go to the first hotbar slot");

        // With a full inventory the pipe drops where it was.
        helper.setBlock(pos, ModBlocks.PIPE.get());
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        PipeBlock.dismantle(player, helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), helper.<PipeBlockEntity>getBlockEntity(pos));
        helper.assertItemEntityPresent(ModBlocks.PIPE.get().asItem(), pos, 1);
        helper.succeed();
    }

    // The part each side of the pipe model uses: stripes continue a straight run of plain pipe, everything else
    // without an arm gets the box joint, arms and connections use their own part.
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void modelParts(GameTestHelper helper) {
        BlockState lone = ModBlocks.PIPE.get().defaultBlockState();
        BlockState straight = lone.setValue(PipeBlock.SIDES.get(Direction.EAST), Side.PIPE).setValue(PipeBlock.SIDES.get(Direction.WEST), Side.PIPE);
        BlockState branch = straight.setValue(PipeBlock.SIDES.get(Direction.NORTH), Side.EXTRACT);
        helper.assertTrue(PipeBlock.modelPart(lone, Direction.UP).equals("core_box"), "a lone pipe shows the box");
        helper.assertTrue(PipeBlock.modelPart(straight, Direction.UP).equals("core_u"), "top of an east-west run runs along u");
        helper.assertTrue(PipeBlock.modelPart(straight, Direction.NORTH).equals("core_u"), "front of an east-west run runs along u");
        helper.assertTrue(PipeBlock.modelPart(straight.setValue(PipeBlock.SIDES.get(Direction.EAST), Side.NONE)
                .setValue(PipeBlock.SIDES.get(Direction.WEST), Side.NONE).setValue(PipeBlock.SIDES.get(Direction.UP), Side.PIPE)
                .setValue(PipeBlock.SIDES.get(Direction.DOWN), Side.PIPE), Direction.NORTH).equals("core_v"), "front of a vertical run runs along v");
        helper.assertTrue(PipeBlock.modelPart(branch, Direction.UP).equals("core_box"), "a connection breaks the straight run");
        helper.assertTrue(PipeBlock.modelPart(branch, Direction.NORTH).equals("arm_extract"), "connections use their mode's part");
        helper.assertTrue(PipeBlock.modelPart(branch, Direction.EAST).equals("arm"), "pipe sides use the arm");
        helper.succeed();
    }
}
