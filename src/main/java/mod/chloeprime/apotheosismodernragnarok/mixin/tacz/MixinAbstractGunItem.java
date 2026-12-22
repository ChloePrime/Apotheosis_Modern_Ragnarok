package mod.chloeprime.apotheosismodernragnarok.mixin.tacz;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import mod.chloeprime.apotheosismodernragnarok.common.ModContent;
import mod.chloeprime.apotheosismodernragnarok.common.affix.content.BackgroundReloadAffix;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractGunItem.class, remap = false)
public abstract class MixinAbstractGunItem extends Item implements IGun {
    @Inject(method = "dropAllAmmo", at = @At("HEAD"), cancellable = true)
    private void dontDropAmmoForProjectionMagicGuns(Player player, ItemStack gunItem, CallbackInfo ci) {
        if (gunItem.getEnchantmentLevel(ModContent.Enchantments.PROJECTION_MAGIC.get()) > 0) {
            setCurrentAmmoCount(gunItem, 0);
            ci.cancel();
        }
    }

    @Dynamic
    @Inject(method = "onInventoryTick", at = @At("HEAD"))
    public void onInventoryTickBegin(ItemStack stack, Level level, Player player, int slotIndex, int selectedIndex, CallbackInfo ci) {
        int salt = Mth.murmurHash3Mixer(slotIndex * 97 + player.getId());
        BackgroundReloadAffix.onInventoryTick(stack, level, player, salt);
    }

    public MixinAbstractGunItem(Properties pProperties) {
        super(pProperties);
    }
}
