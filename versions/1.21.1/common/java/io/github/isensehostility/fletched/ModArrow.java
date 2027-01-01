package io.github.isensehostility.fletched;

import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Hides how this Minecraft version makes, saves and syncs an arrow. */
abstract class ModArrow extends AbstractArrow {
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ModArrow.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> POTION_COLOR = SynchedEntityData.defineId(ModArrow.class, EntityDataSerializers.INT);
	/** Saved next to the item: the Minecraft version that wrote it. */
	private static final String ITEM_VERSION = "ItemVersion";

	/** The game keeps this to itself. No value here, because the game's constructor sets the owner before this would run. */
	private boolean owned;

	protected ModArrow(EntityType<? extends ModArrow> type, Level level) {
		super(type, level);
	}

	protected ModArrow(EntityType<? extends ModArrow> type, LivingEntity shooter, Level level, ItemStack ammo, ItemStack weapon) {
		super(type, shooter, level, ammo.copyWithCount(1), weapon);
		this.syncAmmo();
	}

	protected ModArrow(EntityType<? extends ModArrow> type, double x, double y, double z, Level level, ItemStack ammo) {
		super(type, x, y, z, level, ammo.copyWithCount(1), null);
		this.syncAmmo();
	}

	protected abstract void save(ObjIntConsumer<String> data);

	/** Gets zeros for things that weren't saved. */
	protected abstract void load(ToIntFunction<String> data);

	public final ArrowKind kind() {
		return ArrowKind.byIndex(this.entityData.get(KIND));
	}

	/** {@link Compat#NO_POTION} if it isn't tipped. */
	protected final int potionColor() {
		return this.entityData.get(POTION_COLOR);
	}

	protected final ItemStack ammo() {
		return this.getPickupItemStackOrigin();
	}

	/** Whether someone shot it, even if they aren't around anymore. */
	protected final boolean hasOwner() {
		return this.owned;
	}

	@Override
	public void setOwner(Entity owner) {
		super.setOwner(owner);
		this.owned |= owner != null;
	}

	protected final boolean isStuck() {
		return this.inGround;
	}

	/** Players only get to see the kind and the color, not the item itself. */
	private void syncAmmo() {
		ArrowKind kind = ArrowKind.of(this.ammo().getItem());
		this.entityData.set(KIND, kind == null ? 0 : kind.index());
		this.entityData.set(POTION_COLOR, Compat.potionColor(this.ammo()));
	}

	@Override
	protected void setPickupItemStack(ItemStack stack) {
		super.setPickupItemStack(stack);
		this.syncAmmo();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(KIND, 0);
		data.define(POTION_COLOR, Compat.NO_POTION);
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt(ITEM_VERSION, Compat.dataVersion());
		this.save(tag::putInt);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		this.owned = tag.hasUUID("Owner");
		CompoundTag item = tag.getCompound("item");
		// 1.20.1 is the only one that wrote stacks with a "Count".
		int version = item.contains("Count") ? OldPotion.DATA_VERSION : tag.getInt(ITEM_VERSION);
		if (version != 0 && version < Compat.dataVersion()) {
			Compat.readOldStack(item, version, this.registryAccess()).ifPresent(this::setPickupItemStack);
		}
		this.load(tag::getInt);
	}
}
