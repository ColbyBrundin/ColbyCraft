package com.colbycraft.mixin;

import com.colbycraft.villagers.DiamondTradePrices;
import com.colbycraft.villagers.VillagerTrades;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
public abstract class VillagerTradesMixin {
	@Unique
	private int colbycraft$offersBefore;

	@Inject(method = "updateTrades", at = @At("HEAD"))
	private void colbycraft$countBefore(ServerLevel level, CallbackInfo ci) {
		this.colbycraft$offersBefore = ((Villager) (Object) this).getOffers().size();
	}

	/** Trades vanilla just unlocked: librarians lose their enchanted books, and diamond gear doubles in price. */
	@Inject(method = "updateTrades", at = @At("RETURN"))
	private void colbycraft$adjustNewTrades(ServerLevel level, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		VillagerTrades.dropVanillaBooks(self, self.getOffers(), this.colbycraft$offersBefore);
		DiamondTradePrices.doubleNew(self.getOffers(), Math.min(this.colbycraft$offersBefore, self.getOffers().size()));
	}

	/** Opening a librarian's menu tops its trades up to its level. */
	@Inject(method = "mobInteract", at = @At("HEAD"))
	private void colbycraft$reconcileLibrarian(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		Villager self = (Villager) (Object) this;
		if (self.level() instanceof ServerLevel level && VillagerTrades.isLibrarian(self) && !self.isBaby()) {
			VillagerTrades.reconcile(level, self);
		}
	}
}
