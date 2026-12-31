package io.github.isensehostility.fletched.mixin;

import io.github.isensehostility.fletched.Compat;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before 26.1, items got to check their stacks after loading. Without that, this is the only place all of them pass through. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/PatchedDataComponentMap;)V", at = @At("TAIL"))
	private void fletched$fixOldPotion(CallbackInfo info) {
		Compat.fixOldPotion((ItemStack) (Object) this);
	}
}
