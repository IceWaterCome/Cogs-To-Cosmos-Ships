package com.cogstocosmos.ships.yard;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Local Z runs from the controller into the hall. The floor is at local Y=0. */
public final class YardStructure {
    public enum Part { READY, DECK, FOOT, FRAME, LAMP, CLEAR, OCCUPIED, UNLOADED }
    public record Cell(int x, int y, int z, Part part) {}
    public static final Cell READY = new Cell(0, 0, 0, Part.READY);
    private static final List<Cell> CELLS = layout();

    static List<Cell> layout() {
        List<Cell> cells = new ArrayList<>();
        for (int z = -4; z <= 4; z++) {
            for (int x = -4; x <= 4; x++) {
                cells.add(new Cell(x, 0, z, Part.DECK));
            }
        }
        for (int z : new int[]{-3, 3}) {
            for (int x : new int[]{-4, 4}) {
                cells.add(new Cell(x, 1, z, Part.FOOT));
                for (int y = 2; y <= 4; y++) cells.add(new Cell(x, y, z, Part.FRAME));
            }
            for (int x = -4; x <= 4; x++) cells.add(new Cell(x, 5, z, x == 0 ? Part.LAMP : Part.FRAME));
        }
        for (int z = -2; z <= 2; z++) {
            cells.add(new Cell(-4, 5, z, Part.FRAME));
            cells.add(new Cell(4, 5, z, Part.FRAME));
        }
        for (int y = 1; y <= 4; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -4; z <= 4; z++) cells.add(new Cell(x, y, z, Part.CLEAR));
            }
        }
        return List.copyOf(cells);
    }

    public static BlockPos at(BlockPos console, Direction forward, Cell cell) {
        return console.relative(forward, 5 + cell.z()).relative(forward.getClockWise(), cell.x()).above(cell.y());
    }

    /** Where the yard's own blocks stand: everything but the space that has to stay clear. */
    public static List<BlockPos> blocks(BlockPos console, Direction forward) {
        List<BlockPos> positions = new ArrayList<>();
        for (Cell cell : CELLS) {
            if (cell.part() != Part.CLEAR) positions.add(at(console, forward, cell));
        }
        return positions;
    }

    /** All of the yard's own blocks are in place (as blocks or as fused parts), whatever stands in the hall. */
    public static boolean built(Level level, BlockPos console, Direction forward) {
        return check(level, console, forward, false).part() == Part.READY;
    }

    public static Cell check(Level level, BlockPos console, Direction forward) {
        return check(level, console, forward, true);
    }

    private static Cell check(Level level, BlockPos console, Direction forward, boolean hall) {
        for (Cell cell : CELLS) {
            if (!hall && cell.part() == Part.CLEAR) continue;
            BlockPos pos = at(console, forward, cell);
            if (!level.hasChunkAt(pos)) return new Cell(cell.x(), cell.y(), cell.z(), Part.UNLOADED);
            Block block = switch (cell.part()) {
                case DECK -> ModRegistries.DOCK_PLATING.get();
                case FRAME -> ModRegistries.YARD_FRAME.get();
                case FOOT -> Blocks.COPPER_BLOCK;
                case LAMP -> Blocks.GLOWSTONE;
                default -> Blocks.AIR;
            };
            var state = level.getBlockState(pos);
            // A fused yard: its blocks are structure parts of this console
            if (cell.part() != Part.CLEAR && state.is(ModRegistries.STRUCTURE_PART.get())) {
                if (com.cogstocosmos.ships.structure.StructurePartBlockEntity.isPartOf(level, pos, console)) continue;
                return cell;
            }
            if (cell.part() == Part.FOOT && (state.is(Blocks.WAXED_COPPER_BLOCK)
                    || state.is(Blocks.EXPOSED_COPPER) || state.is(Blocks.WEATHERED_COPPER)
                    || state.is(Blocks.OXIDIZED_COPPER) || state.is(Blocks.WAXED_EXPOSED_COPPER)
                    || state.is(Blocks.WAXED_WEATHERED_COPPER) || state.is(Blocks.WAXED_OXIDIZED_COPPER))) continue;
            if (cell.part() == Part.CLEAR ? !state.isAir() : !state.is(block)) return cell;
        }
        if (!hall) return READY;
        AABB area = new AABB(console.relative(forward, 5).above()).inflate(4, 0, 4).expandTowards(0, 3, 0);
        return level.getEntitiesOfClass(ShipEntity.class, area).isEmpty() ? READY : new Cell(0, 1, 0, Part.OCCUPIED);
    }

    private YardStructure() {}
}
