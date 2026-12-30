package io.github.isensehostility.fletched;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The fletching table: a tail, a shaft and a tip make eight arrows, and a potion tips them if there is one. */
public class FletchingMenu extends AbstractContainerMenu {
	public static final int TAIL = 0;
	public static final int SHAFT = 1;
	public static final int TIP = 2;
	public static final int POTION = 3;
	public static final int RESULT = 4;
	private static final int INVENTORY = 5;
	private static final int HOTBAR = INVENTORY + 27;
	private static final int END = HOTBAR + 9;

	/** The same number of arrows a lingering potion tips in a crafting table. */
	static final int ARROWS_PER_CRAFT = 8;

	private final ContainerLevelAccess access;
	private final Player player;
	private final Container inputs = new SimpleContainer(4) {
		@Override
		public void setChanged() {
			super.setChanged();
			FletchingMenu.this.slotsChanged(this);
		}
	};
	private final ResultContainer result = new ResultContainer();
	private long lastSound;

	/** On the client. */
	public FletchingMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	FletchingMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		super(Fletched.menu, id);
		this.access = access;
		this.player = inventory.player;
		this.addSlot(new InputSlot(TAIL, 26, 26));
		this.addSlot(new InputSlot(SHAFT, 53, 26));
		this.addSlot(new InputSlot(TIP, 80, 26));
		this.addSlot(new InputSlot(POTION, 80, 53));
		this.addSlot(new ResultSlot(138, 26));
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				this.addSlot(new ModSlot(inventory, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18, ModSlot.Role.INVENTORY));
			}
		}
		for (int column = 0; column < 9; column++) {
			this.addSlot(new ModSlot(inventory, column, 8 + column * 18, 142, ModSlot.Role.HOTBAR));
		}
	}

	private static boolean fits(int slot, ItemStack stack) {
		return switch (slot) {
			case TAIL -> Part.find(Part.Tail.values(), stack) != null;
			case SHAFT -> Part.find(Part.Shaft.values(), stack) != null;
			case TIP -> Part.find(Part.Tip.values(), stack) != null;
			case POTION -> Compat.isPotionWithEffects(stack);
			default -> false;
		};
	}

	/** What the parts on the table make, or nothing if one is missing. */
	private ItemStack assemble() {
		Part.Tail tail = Part.find(Part.Tail.values(), this.inputs.getItem(TAIL));
		Part.Shaft shaft = Part.find(Part.Shaft.values(), this.inputs.getItem(SHAFT));
		Part.Tip tip = Part.find(Part.Tip.values(), this.inputs.getItem(TIP));
		if (tail == null || shaft == null || tip == null) {
			return ItemStack.EMPTY;
		}
		ArrowKind kind = new ArrowKind(tip, shaft, tail);
		ItemStack potion = this.inputs.getItem(POTION);
		if (potion.isEmpty()) {
			return new ItemStack(kind.item(), ARROWS_PER_CRAFT);
		}
		ItemStack arrows = new ItemStack(kind.isPlain() ? Items.TIPPED_ARROW : kind.item(), ARROWS_PER_CRAFT);
		Compat.copyPotion(potion, arrows);
		return arrows;
	}

	@Override
	public void slotsChanged(Container container) {
		super.slotsChanged(container);
		if (container == this.inputs) {
			this.result.setItem(0, this.assemble());
		}
	}

	private void useUpParts() {
		boolean potion = !this.inputs.getItem(POTION).isEmpty();
		for (int slot = TAIL; slot <= POTION; slot++) {
			this.inputs.removeItem(slot, 1);
		}
		this.access.execute((level, pos) -> {
			if (potion) {
				ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
				if (!this.player.getInventory().add(bottle)) {
					drop(this.player, bottle);
				}
			}
			// Shift-clicking makes a lot of arrows at once, but only one sound.
			if (level.getGameTime() != this.lastSound) {
				this.lastSound = level.getGameTime();
				level.playSound(null, pos, SoundEvents.VILLAGER_WORK_FLETCHER, SoundSource.BLOCKS, 1.0F, 1.0F);
			}
		});
	}

	private static void drop(Player player, ItemStack stack) {
		if (!player.level().isClientSide() && !stack.isEmpty()) {
			player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack.copy()));
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (index == RESULT) {
			Compat.onCrafted(stack, player, stack.getCount());
			if (!this.moveItemStackTo(stack, INVENTORY, END, true)) {
				return ItemStack.EMPTY;
			}
			slot.onQuickCraft(stack, before);
		} else if (index < INVENTORY) {
			if (!this.moveItemStackTo(stack, INVENTORY, END, false)) {
				return ItemStack.EMPTY;
			}
		} else if (!this.moveItemStackTo(stack, TAIL, RESULT, false)) {
			boolean moved = index < HOTBAR ? this.moveItemStackTo(stack, HOTBAR, END, false) : this.moveItemStackTo(stack, INVENTORY, HOTBAR, false);
			if (!moved) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.set(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == before.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		if (index == RESULT) {
			// Only part of the arrows may have fit.
			drop(player, stack);
			// The game keeps going for as long as it gets the same item, so stop when the potion has run out.
			if (!Compat.isSame(slot.getItem(), before)) {
				return ItemStack.EMPTY;
			}
		}
		return before;
	}

	/** Double-clicking a stack doesn't collect the arrows that aren't made yet. */
	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return slot.container != this.result && super.canTakeItemForPickAll(stack, slot);
	}

	@Override
	public boolean stillValid(Player player) {
		return this.access.evaluate((level, pos) -> Fletched.isTable(level.getBlockState(pos))
			&& player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0, true);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.access.execute((level, pos) -> this.clearContainer(player, this.inputs));
	}

	private final class InputSlot extends ModSlot {
		private final int part;

		private InputSlot(int part, int x, int y) {
			super(FletchingMenu.this.inputs, part, x, y, Role.INPUT);
			this.part = part;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return fits(this.part, stack);
		}
	}

	private final class ResultSlot extends ModSlot {
		private ResultSlot(int x, int y) {
			super(FletchingMenu.this.result, 0, x, y, Role.RESULT);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public void onTake(Player player, ItemStack stack) {
			if (!stack.isEmpty()) {
				Compat.onCrafted(stack, player, stack.getCount());
			}
			FletchingMenu.this.useUpParts();
			super.onTake(player, stack);
		}
	}
}
