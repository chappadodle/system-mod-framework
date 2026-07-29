package com.example.thesystem.mixin;

import com.example.thesystem.network.DamagePopupNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    @Redirect(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void thesystem$captureFinalDamage(CombatTracker tracker, DamageSource damageSource, float amount) {
        tracker.recordDamage(damageSource, amount);
        if (damageSource.getEntity() instanceof ServerPlayer attacker) {
            DamagePopupNetworking.sendDamagePopup(attacker, (LivingEntity) (Object) this, amount);
        }
    }
}
