package mod.chloeprime.apotheosismodernragnarok.mixin.tacz;

import com.tacz.guns.api.item.gun.AbstractGunItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Intrinsic;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = AbstractGunItem.class, remap = false, priority = 0)
public class MixinAbstractGunItemIntrinsics extends Item {
    @Intrinsic
    @Override
    public void onInventoryTick(ItemStack stack, Level level, Player player, int slotIndex, int selectedIndex) {
        super.onInventoryTick(stack, level, player, slotIndex, selectedIndex);
    }

    public MixinAbstractGunItemIntrinsics(Properties pProperties) {
        super(pProperties);
    }
}
