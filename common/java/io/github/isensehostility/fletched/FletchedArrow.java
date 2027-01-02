package io.github.isensehostility.fletched;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** An arrow from the fletching table, in flight. What it does depends on the parts it's made of. */
public final class FletchedArrow extends ModArrow {
	private static final int MAX_BOUNCES = 6;
	private static final double BOUNCE_SPEED_KEPT = 0.8;
	private static final double MIN_BOUNCE_SPEED = 0.3;
	/** After five seconds, about 190 blocks, even a straight arrow comes down. Otherwise it could hang in the sky forever. */
	private static final int STRAIGHT_TICKS = 100;
	/** How far around the spot it hits a fetching arrow picks things up. */
	private static final double FETCH_REACH = 2.5;
	private static final double ARRIVED = 1.5;
	/** Ticks, set again on every tick of the way back. Enough to keep other players' hands off. */
	private static final int HOLD = 3;

	private int bounces;
	private int straightTicks;
	private int strikes;
	/** Whether it already went back to its owner once. From then on it's just an arrow lying around. */
	private boolean fetched;
	private int homeTicks;
	private int waitTicks;
	/** The items it's bringing back. Nobody can pick them up until it arrives. */
	private final Set<ItemEntity> held = new HashSet<>();
	/** Set while it hits something it will come back from, so that the game doesn't remove it. */
	private boolean surviveHit;
	private Vec3 bouncedTo;

	public FletchedArrow(EntityType<? extends FletchedArrow> type, Level level) {
		super(type, level);
	}

	/** Shot by someone. The weapon is null in versions where the game has no use for it. */
	public FletchedArrow(Level level, LivingEntity shooter, ItemStack ammo, ItemStack weapon) {
		super(Fletched.arrowEntity, shooter, level, ammo, weapon);
		this.launch();
	}

	/** Shot by a dispenser. */
	public FletchedArrow(Level level, double x, double y, double z, ItemStack ammo) {
		super(Fletched.arrowEntity, x, y, z, level, ammo);
		this.pickup = Pickup.ALLOWED;
		this.launch();
	}

	private void launch() {
		if (this.kind().shaft() == Part.Shaft.BLAZING) {
			Compat.setOnFire(this, 100);
		}
		if (this.kind().tail() == Part.Tail.STRAIGHT) {
			this.setNoGravity(true);
		}
	}

	@Override
	public void tick() {
		if (this.isNoPhysics()) {
			this.flyHome();
		} else if (this.isNoGravity() && ++this.straightTicks > STRAIGHT_TICKS) {
			this.setNoGravity(false);
		}
		if (this.fetched && this.isVehicle() && !this.level().isClientSide()) {
			this.ejectPassengers();
		}
		super.tick();
		if (this.bouncedTo != null) {
			// Older versions move an arrow on after a hit without looking where to, which could be through the next wall.
			this.setPos(this.bouncedTo.x, this.bouncedTo.y, this.bouncedTo.z);
			this.bouncedTo = null;
		}
		int color = this.potionColor();
		if (color != Compat.NO_POTION && this.level().isClientSide()) {
			for (int i = this.isStuck() ? this.tickCount % 5 == 0 ? 1 : 0 : 2; i > 0; i--) {
				Compat.potionParticle(this.level(), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), color);
			}
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (this.isNoPhysics()) {
			return;
		}
		Level level = this.level();
		BlockState state = level.getBlockState(hit.getBlockPos());
		ArrowKind kind = this.kind();
		if (kind.tip() == Part.Tip.BOUNCY && this.bounces < MAX_BOUNCES && this.getDeltaMovement().length() > MIN_BOUNCE_SPEED) {
			state.onProjectileHit(level, state, hit, this);
			this.bounce(hit);
		} else if (!this.fetched && !level.isClientSide() && this.useTip(level, hit)) {
			state.onProjectileHit(level, state, hit, this);
			this.discard();
		} else if (this.willFetch()) {
			state.onProjectileHit(level, state, hit, this);
			this.setDeltaMovement(Vec3.ZERO);
			this.fetch(hit.getLocation());
		} else {
			super.onHitBlock(hit);
			this.setNoGravity(false);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		// With Piercing, it only comes back from the last one it can go through.
		boolean fetch = this.willFetch() && ++this.strikes > this.getPierceLevel();
		this.surviveHit = fetch;
		super.onHitEntity(hit);
		this.surviveHit = false;
		if (fetch && this.isAlive()) {
			this.fetch(hit.getEntity().position());
		}
	}

	/** The game removes an arrow that hit someone, unless it can pierce. */
	@Override
	public byte getPierceLevel() {
		return this.surviveHit ? Byte.MAX_VALUE : super.getPierceLevel();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return !this.isNoPhysics() && !this.fetched && super.canHitEntity(entity);
	}

	@Override
	protected void doPostHurtEffects(LivingEntity target) {
		super.doPostHurtEffects(target);
		Compat.applyPotion(this.ammo(), target, this.getEffectSource());
	}

	@Override
	protected float getWaterInertia() {
		return this.kind().shaft() == Part.Shaft.DIVING ? 0.99F : super.getWaterInertia();
	}

	private void bounce(BlockHitResult hit) {
		Direction side = hit.getDirection();
		Vec3 speed = this.getDeltaMovement();
		speed = switch (side.getAxis()) {
			case X -> new Vec3(-speed.x, speed.y, speed.z);
			case Y -> new Vec3(speed.x, -speed.y, speed.z);
			case Z -> new Vec3(speed.x, speed.y, -speed.z);
		};
		this.setDeltaMovement(speed.scale(BOUNCE_SPEED_KEPT));
		// Point it the new way at once. The game would turn it slowly, which looks like it flies sideways.
		this.setYRot((float) Math.toDegrees(Math.atan2(speed.x, speed.z)));
		this.setXRot((float) Math.toDegrees(Math.atan2(speed.y, speed.horizontalDistance())));
		this.yRotO = this.getYRot();
		this.xRotO = this.getXRot();
		// Just off the wall, because an arrow that touches a block gets stuck in it.
		this.bouncedTo = hit.getLocation().add(side.getStepX() * 0.05, side.getStepY() * 0.05, side.getStepZ() * 0.05);
		this.setPos(this.bouncedTo.x, this.bouncedTo.y, this.bouncedTo.z);
		this.bounces++;
		this.playSound(SoundEvents.SLIME_JUMP_SMALL, 1.0F, 1.2F + this.bounces * 0.1F);
	}

	/** Whether the tip did something with the block it hit. That uses up the arrow. */
	private boolean useTip(Level level, BlockHitResult hit) {
		Part.Tip tip = this.kind().tip();
		if (tip != Part.Tip.TORCH && tip != Part.Tip.GROWING) {
			return false;
		}
		Entity owner = this.getOwner();
		if (owner == null ? this.hasOwner() : owner.level() != level) {
			// Whoever shot it left, so there's no telling anymore whether they may build here.
			return false;
		}
		return tip == Part.Tip.TORCH ? becomeTorch(level, hit, owner) : grow(level, hit, owner);
	}

	/** As if they used the item on a block by hand, so that spawn protection and claims get a say in it. */
	private static boolean useByHand(Level level, Player player, Item item, BlockHitResult hit, BlockPos changed) {
		ItemStack stack = new ItemStack(item);
		return level.mayInteract(player, changed) && Fletched.mayUse(player, stack, hit)
			&& stack.useOn(new AimedContext(level, player, stack, hit)).consumesAction();
	}

	/** Leaves a torch on the block it hit, if there's room for one. */
	private static boolean becomeTorch(Level level, BlockHitResult hit, Entity owner) {
		BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
		if (!level.getFluidState(pos).isEmpty()) {
			return false;
		}
		boolean placed;
		if (owner instanceof Player player) {
			placed = useByHand(level, player, Items.TORCH, hit, pos);
		} else {
			BlockState torch = switch (hit.getDirection()) {
				case UP -> Blocks.TORCH.defaultBlockState();
				case DOWN -> null;
				default -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, hit.getDirection());
			};
			placed = torch != null && level.getBlockState(pos).canBeReplaced() && torch.canSurvive(level, pos) && level.setBlockAndUpdate(pos, torch);
		}
		if (placed) {
			level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.0F);
		}
		return placed;
	}

	/** Does what bone meal does, to the plant it landed in or else to the block it hit. */
	private static boolean grow(Level level, BlockHitResult hit, Entity owner) {
		// Arrows fly through crops and saplings, and hit what those stand on.
		BlockPos front = hit.getBlockPos().relative(hit.getDirection());
		if (level.getBlockState(front).getBlock() instanceof BonemealableBlock
			&& growAt(level, new BlockHitResult(hit.getLocation(), hit.getDirection(), front, false), owner)) {
			return true;
		}
		return growAt(level, hit, owner);
	}

	private static boolean growAt(Level level, BlockHitResult hit, Entity owner) {
		BlockPos pos = hit.getBlockPos();
		if (owner instanceof Player player) {
			return useByHand(level, player, Items.BONE_MEAL, hit, pos);
		}
		ItemStack meal = new ItemStack(Items.BONE_MEAL);
		BlockPos front = pos.relative(hit.getDirection());
		BlockPos grown = BoneMealItem.growCrop(meal, level, pos) ? pos
			: level.getBlockState(pos).isFaceSturdy(level, pos, hit.getDirection()) && BoneMealItem.growWaterPlant(meal, level, front, hit.getDirection()) ? front
			: null;
		if (grown == null) {
			return false;
		}
		// The sound and the green sparkles.
		level.levelEvent(1505, grown, 15);
		return true;
	}

	private boolean willFetch() {
		return this.kind().tail() == Part.Tail.FETCHING && !this.fetched && this.canGoTo(this.getOwner());
	}

	private boolean canGoTo(Entity owner) {
		return owner instanceof Player player && player.isAlive() && !player.isSpectator() && player.level() == this.level();
	}

	/** Turns around, with everything that lies here on its back. Riding means the items are never anywhere but in the world. */
	private void fetch(Vec3 spot) {
		if (this.level().isClientSide()) {
			return;
		}
		double reach = FETCH_REACH * 2;
		for (Entity thing : this.level().getEntities(this, AABB.ofSize(spot, reach, reach, reach), FletchedArrow::isLoot)) {
			Compat.ride(thing, this);
		}
		this.holdItems();
		this.setNoGravity(false);
		this.setNoPhysics(true);
		this.playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.0F, 1.0F);
	}

	private static boolean isLoot(Entity entity) {
		return (entity instanceof ItemEntity || entity instanceof ExperienceOrb) && entity.isAlive() && !entity.isPassenger();
	}

	/** Everyone the arrow passes touches what it carries. Items that can't be picked up yet for another reason keep their own delay. */
	private void holdItems() {
		for (Entity thing : this.getPassengers()) {
			if (thing instanceof ItemEntity item && (this.held.contains(item) || !item.hasPickUpDelay())) {
				this.held.add(item);
				item.setPickUpDelay(HOLD);
			}
		}
	}

	private void releaseItems() {
		this.held.forEach(ItemEntity::setNoPickUpDelay);
		this.held.clear();
	}

	/** Runs on both sides, so that it looks smooth. */
	private void flyHome() {
		Entity owner = this.getOwner();
		if (!this.canGoTo(owner)) {
			this.land();
			return;
		}
		if (!this.level().isClientSide()) {
			this.holdItems();
		}
		Vec3 way = new Vec3(owner.getX(), owner.getY(0.6), owner.getZ()).subtract(this.position());
		double distance = way.length();
		this.setDeltaMovement(way.normalize().scale(Math.min(distance, 1.0 + this.homeTicks++ * 0.02)));
		// The player picks it up by touching it. If that didn't happen, they have no room for it.
		if (distance < ARRIVED && ++this.waitTicks > 5) {
			this.land();
		}
	}

	@Override
	public void playerTouch(Player player) {
		Entity owner = this.getOwner();
		if (this.isNoPhysics() && owner != null && owner != player) {
			// It only flies past them.
			return;
		}
		List<Entity> things = List.copyOf(this.getPassengers());
		super.playerTouch(player);
		if (this.isRemoved()) {
			this.releaseItems();
			// A player can reach an arrow from a bit further away than an item, so without this they could miss the rest.
			for (Entity thing : things) {
				thing.setPos(player.getX(), player.getY(), player.getZ());
			}
		}
	}

	private void land() {
		if (this.level().isClientSide()) {
			return;
		}
		this.releaseItems();
		if (this.pickup != Pickup.ALLOWED) {
			this.discard();
			return;
		}
		this.fetched = true;
		this.setDeltaMovement(Vec3.ZERO);
		this.setNoPhysics(false);
	}

	@Override
	protected void save(ObjIntConsumer<String> data) {
		data.accept("Bounces", this.bounces);
		data.accept("StraightTicks", this.straightTicks);
		data.accept("Strikes", this.strikes);
		// The way back isn't saved. An arrow that was on it when the world closed drops where it was.
		data.accept("Fetched", this.fetched || this.isNoPhysics() ? 1 : 0);
	}

	@Override
	protected void load(ToIntFunction<String> data) {
		this.bounces = data.applyAsInt("Bounces");
		this.straightTicks = data.applyAsInt("StraightTicks");
		this.strikes = data.applyAsInt("Strikes");
		this.fetched = data.applyAsInt("Fetched") != 0;
	}

	/** Opens up the game's constructor for using an item somewhere the player isn't looking. */
	private static final class AimedContext extends UseOnContext {
		private AimedContext(Level level, Player player, ItemStack stack, BlockHitResult hit) {
			super(level, player, InteractionHand.MAIN_HAND, stack, hit);
		}
	}
}
