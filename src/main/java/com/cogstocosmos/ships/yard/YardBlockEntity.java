package com.cogstocosmos.ships.yard;

import com.cogstocosmos.ships.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class YardBlockEntity extends BlockEntity implements com.cogstocosmos.ships.structure.FusedStructure {
    public static final int DURATION = 400;
    public static final int OUTPUT = BlueprintItem.PARTS + 1;
    final SimpleContainer items = new SimpleContainer(OUTPUT + 1);
    private YardStructure.Cell fault = YardStructure.READY;
    private int elapsed;
    private String job = "";
    private boolean assembling;
    private boolean needsCheck = true;
    private long lastSync;
    private final FormClock formClock = new FormClock();

    public YardBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.YARD_ENTITY.get(), pos, state);
        items.addListener(changed -> {
            setChanged();
            if (level != null && !level.isClientSide && job.isEmpty()) updateView();
        });
    }

    public Direction forward() {
        return getBlockState().getValue(YardBlock.FACING);
    }

    public BlockPos center() {
        return worldPosition.relative(forward(), 5);
    }

    public boolean busy() {
        return !job.isEmpty();
    }

    public boolean assembling() {
        return assembling;
    }

    public String model() {
        if (busy()) return job;
        for (var model : ModRegistries.SHIPS) {
            if (items.getItem(OUTPUT).is(model.item().get())) return model.id();
        }
        return "";
    }

    public float progress(float partial) {
        if (!busy()) return 1;
        float animation = assembling ? Mth.clamp(level.getGameTime() - lastSync + partial, 0, 10) : 0;
        return Math.min(1f, (elapsed + animation) / DURATION);
    }

    public boolean fused() {
        return getBlockState().getValue(YardBlock.FORMED);
    }

    /** Client: progress of the forming animation, 0..1; 0 while the yard is not fused. */
    public float formProgress(float partial) {
        return level == null ? 0 : formClock.progress(level, fused(), partial);
    }

    /** Fuses the yard into one structure as soon as all of its blocks are in place. */
    private void maintain(ServerLevel server) {
        if (fused() || !YardStructure.built(server, worldPosition, forward())) return;
        com.cogstocosmos.ships.structure.StructurePartBlockEntity.fuse(server, worldPosition,
                YardStructure.blocks(worldPosition, forward()));
        server.setBlockAndUpdate(worldPosition, getBlockState().setValue(YardBlock.FORMED, true));
        server.playSound(null, center(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, .8f, 1.3f);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center().getX() + .5, center().getY() + 3,
                center().getZ() + .5, 60, 3.5, 1.5, 3.5, .05);
    }

    @Override
    public void unfuse() {
        if (!(level instanceof ServerLevel server) || !fused()) return;
        server.setBlockAndUpdate(worldPosition, getBlockState().setValue(YardBlock.FORMED, false));
        restoreParts(getBlockState());
        needsCheck = true;
    }

    /** Turns the fused parts back into blocks; the state is the console's (it may already be gone from the world). */
    void restoreParts(BlockState console) {
        if (level instanceof ServerLevel server) {
            com.cogstocosmos.ships.structure.StructurePartBlockEntity.restore(server, worldPosition,
                    YardStructure.blocks(worldPosition, console.getValue(YardBlock.FACING)));
        }
    }

    private void updateView() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private void inspect() {
        fault = YardStructure.check(level, worldPosition, forward());
    }

    boolean action(boolean cancel) {
        if (cancel) {
            if (!busy()) return false;
            stop();
            return true;
        }
        if (busy() || !YardMenu.ready(items)) return false;
        inspect();
        if (fault.part() != YardStructure.Part.READY) return false;
        job = YardMenu.plan(items).model().id();
        elapsed = 0;
        assembling = true;
        updateView();
        level.playSound(null, center(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .65f, .75f);
        return true;
    }

    private void stop() {
        job = "";
        elapsed = 0;
        assembling = false;
        updateView();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, YardBlockEntity yard) {
        if (!(level instanceof ServerLevel server)) return;
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) yard.maintain(server);
        if (yard.busy()) yard.advance(server);
    }

    private void advance(ServerLevel server) {
        if (!YardMenu.ready(items) || !job.equals(YardMenu.plan(items).model().id())) {
            stop();
            return;
        }
        if (needsCheck || server.getGameTime() % 5 == 0 || elapsed == DURATION - 1) {
            inspect();
            needsCheck = false;
        }
        boolean running = fault.part() == YardStructure.Part.READY;
        if (running != assembling) {
            assembling = running;
            updateView();
        }
        if (!running) return;
        elapsed++;
        setChanged();
        if (elapsed == DURATION) {
            // One server tick commits the entire recipe. Until now the original stacks are still in the yard.
            BlueprintItem plan = YardMenu.plan(items);
            for (int i = 0; i < BlueprintItem.PARTS; i++) items.removeItem(i + 1, plan.required(i));
            items.setItem(OUTPUT, plan.model().item().get().getDefaultInstance());
            stop();
            server.playSound(null, center(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .8f, 1.25f);
            return;
        }
        if (elapsed % 10 == 0) updateView();
        if (elapsed % 3 == 0) {
            double t = elapsed / (double) DURATION;
            Direction direction = forward();
            double z = -4 + t * 8;
            double x = Math.sin(t * Math.PI * 12) * 1.65;
            Vec3 point = Vec3.atCenterOf(center()).add(direction.getStepX() * z + direction.getStepZ() * x,
                    2.9, direction.getStepZ() * z - direction.getStepX() * x);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 5, .14, .12, .14, .07);
            if (elapsed % 30 == 0) server.playSound(null, center(), SoundEvents.ANVIL_HIT, SoundSource.BLOCKS, .32f, 1.4f);
        }
    }

    public void open(ServerPlayer player) {
        inspect();
        ContainerData data = new ContainerData() {
            public int get(int i) {
                return switch (i) {
                    case 0 -> busy() ? elapsed + 1 : 0;
                    case 1 -> fault.part().ordinal();
                    case 2 -> fault.x();
                    case 3 -> fault.y();
                    case 4 -> fault.z();
                    default -> 0;
                };
            }
            public void set(int i, int value) {}
            public int getCount() { return 5; }
        };
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new YardMenu(id, inventory, this, worldPosition, data),
                Component.translatable("block.ctcships.shipyard")), buf -> buf.writeBlockPos(worldPosition));
    }

    void refreshMenu() {
        if (!busy() && level.getGameTime() % 10 == 0) inspect();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items.getItems(), registries);
        tag.putString("Job", job);
        tag.putInt("Elapsed", elapsed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("View")) {
            job = tag.getString("View");
            elapsed = tag.getInt("Elapsed");
            assembling = tag.getBoolean("Running");
            lastSync = tag.getLong("Time");
            return;
        }
        NonNullList<ItemStack> stacks = NonNullList.withSize(OUTPUT + 1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, stacks, registries);
        for (int i = 0; i <= OUTPUT; i++) items.setItem(i, stacks.get(i));
        needsCheck = true;
        job = tag.getString("Job");
        elapsed = Mth.clamp(tag.getInt("Elapsed"), 0, DURATION - 1);
        assembling = false;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("View", model());
        tag.putBoolean("Running", assembling);
        tag.putInt("Elapsed", busy() ? elapsed : DURATION);
        tag.putLong("Time", level.getGameTime());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
