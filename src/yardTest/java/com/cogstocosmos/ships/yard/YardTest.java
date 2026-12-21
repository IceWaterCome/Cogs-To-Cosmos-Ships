package com.cogstocosmos.ships.yard;

import com.cogstocosmos.ships.registry.ModRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

@GameTestHolder("ctcships")
@PrefixGameTestTemplate(false)
public class YardTest {
    @GameTest(template = "shipyard", timeoutTicks = 620)
    public static void construction(GameTestHelper h) {
        // GameTest places the Ponder schematic one block above the test origin.
        var pos = new BlockPos(5, 2, 0);
        YardBlockEntity y = h.getBlockEntity(pos);
        var inv = y.items;
        var regs = h.getLevel().registryAccess();
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var data = new net.minecraft.world.inventory.SimpleContainerData(5);
        var menu = new YardMenu(1, player.getInventory(), y, h.absolutePos(pos), data);
        var first = ModRegistries.BLUEPRINTS.get(0).get();
        player.getInventory().setItem(9, first.getDefaultInstance());
        h.assertTrue(!y.action(false), "started without blueprint");
        h.assertTrue(!menu.getSlot(1).mayPlace(first.part(0).getDefaultInstance()), "accepted part before blueprint");
        menu.quickMoveStack(player, 8);
        h.assertTrue(inv.getItem(0).is(first), "shift click blueprint failed");
        for (int i = 0; i < 6; i++) {
            player.getInventory().setItem(9, new ItemStack(first.part(i), first.required(i)));
            menu.quickMoveStack(player, 8);
            h.assertTrue(inv.getItem(i + 1).is(first.part(i)), "shift click part failed");
        }
        h.assertTrue(!menu.getSlot(7).mayPlace(Items.DIAMOND.getDefaultInstance()), "output accepts input");
        for (var type : ModRegistries.SHIPS) {
            h.assertTrue(h.getLevel().getRecipeManager().byKey(com.cogstocosmos.ships.CtcShips.id(type.id())).isEmpty(), "workbench bypass");
        }
        h.setBlock(5, 3, 5, Blocks.STONE);
        h.assertTrue(!y.action(false), "obstruction not detected");
        h.setBlock(5, 3, 5, Blocks.AIR);
        inv.clearContent();
        for (var holder : ModRegistries.BLUEPRINTS) {
            var plan = holder.get();
            inv.setItem(0, plan.getDefaultInstance());
            for (int i = 0; i < 6; i++) {
                inv.setItem(i + 1, ItemStack.EMPTY);
                h.assertTrue(!y.action(false), "accepted missing part "+i);
                inv.setItem(i + 1, new ItemStack(plan.part(i), plan.required(i)));
            }
            inv.setItem(6, new ItemStack(Items.DIRT, 2));
            h.assertTrue(!y.action(false), "accepted wrong part");
            inv.setItem(6, new ItemStack(plan.part(5), plan.required(5)));
            var fault = YardStructure.check(h.getLevel(), h.absolutePos(pos), y.forward());
            h.assertTrue(y.action(false), "did not start "+fault);
            h.assertTrue(!y.action(false), "duplicate start");
            h.assertTrue(y.action(true) && YardMenu.ready(inv), "cancel lost materials");
            inv.clearContent();
        }
        var bp = ModRegistries.BLUEPRINTS.get(1).get();
        inv.setItem(0, bp.getDefaultInstance());
        for (int i = 0; i < 6; i++)inv.setItem(i + 1, new ItemStack(bp.part(i), bp.required(i) + 1));
        inv.setItem(7, Items.DIAMOND.getDefaultInstance());
        h.assertTrue(!y.action(false), "overwrote output");
        inv.setItem(7, ItemStack.EMPTY);
        h.assertTrue(y.action(false), "valid job failed");
        h.assertTrue(!menu.getSlot(0).mayPickup(player), "unlocked blueprint during construction");
        h.assertTrue(menu.quickMoveStack(player, 1).isEmpty(), "removed part during construction");
        h.runAtTickTime(40, () -> h.setBlock(5, 7, 2, Blocks.AIR));
        h.runAtTickTime(70, () -> {
            h.assertTrue(y.busy() && !y.assembling() && YardMenu.ready(inv), "pause failed");
            var snapshot = y.saveWithoutMetadata(regs);
            var copy = new YardBlockEntity(y.getBlockPos(), y.getBlockState());
            copy.loadWithComponents(snapshot, regs);
            h.assertTrue(copy.busy() && YardMenu.ready(copy.items), "lost job on save/load");
            h.assertTrue(snapshot.getInt("Elapsed")>0 && snapshot.getInt("Elapsed")<50, "bad progress");
            y.loadWithComponents(snapshot, regs);
            h.setBlock(5, 7, 2, Blocks.SEA_LANTERN);
        });
        h.runAtTickTime(405, () -> h.assertTrue(inv.getItem(7).isEmpty(), "no pause"));
        h.runAtTickTime(460, () -> {
            h.assertTrue(!y.busy() && inv.getItem(7).is(bp.model().item().get()), "failed to finish");
            h.assertTrue(inv.getItem(0).is(bp), "blueprint consumed");
            for (int i = 1; i < 7; i++)h.assertTrue(inv.getItem(i).getCount() == 1, "bad count");
            h.assertTrue(!y.getUpdateTag(regs).contains("Items"), "client tag leaked inventory");
            menu.quickMoveStack(player, 7);
            h.assertTrue(inv.getItem(7).isEmpty() && player.getInventory().contains(bp.model().item().get().getDefaultInstance()), "output collection failed");
            inv.clearContent();
            for (var holder : ModRegistries.BLUEPRINTS) {
                var plan = holder.get();
                inv.setItem(0, plan.getDefaultInstance());
                for (int i = 0; i < BlueprintItem.PARTS; i++) {
                    inv.setItem(i + 1, new ItemStack(plan.part(i), plan.required(i)));
                }
                h.assertTrue(y.action(false), "second job rejected");
                for (int i = 0; i < YardBlockEntity.DURATION; i++) {
                    YardBlockEntity.serverTick(h.getLevel(), y.getBlockPos(), y.getBlockState(), y);
                }
                h.assertTrue(inv.getItem(7).is(plan.model().item().get()), "wrong model");
                for (int i = 1; i < 7; i++) h.assertTrue(inv.getItem(i).isEmpty(), "unconsumed part");
                inv.clearContent();
            }
            h.succeed();
        });
    }
}
