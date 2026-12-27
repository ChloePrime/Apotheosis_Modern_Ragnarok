package mod.chloeprime.apotheosismodernragnarok.common.enchantment;

import dev.shadowsoffire.apotheosis.Apotheosis;
import mod.chloeprime.apotheosismodernragnarok.common.ModContent;
import mod.chloeprime.gunsmithlib.api.common.GunAttributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

import java.util.UUID;
import java.util.function.BiConsumer;

public class ReduceDrawPutAwayAndADSEnchantment extends AttributedGunEnchantmentBase {
    public static final UUID MODIFIER_ID = UUID.fromString("c9bad604-573f-4b1d-9cf4-75c2c1c574ea");

    public static AttributeModifier createModifier(double amount) {
        return new AttributeModifier(MODIFIER_ID, "Ergonomic Enchantment", amount, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    public ReduceDrawPutAwayAndADSEnchantment() {
        this(Rarity.COMMON, ModContent.Enchantments.THE_CATEGORY, EquipmentSlot.MAINHAND);
    }

    public ReduceDrawPutAwayAndADSEnchantment(Rarity rarity, EnchantmentCategory category, EquipmentSlot... applicableSlots) {
        super(rarity, category, applicableSlots);
    }

    @Override
    public int getMinCost(int level) {
        return 5 + (level - 1) * 10;
    }

    @Override
    public int getMaxCost(int level) {
        if (level >= getMaxLevel()) {
            return 50000;
        } else {
            return this.getMinCost(level) + 50;
        }
    }

    @Override
    public int getMaxLevel() {
        return Apotheosis.enableEnch ? 6 : 5;
    }

    public double getCoreFactor(int level) {
        return level / (30.0 + level);
    }

    @Override
    public void addAttributes(ItemStack stack, int level, BiConsumer<Attribute, AttributeModifier> addModifierMethod, EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND) {
            return;
        }
        var amount = getCoreFactor(level);
        var ergoModifier = createModifier(amount * 2);
        var adsModifier = createModifier(amount * 6 / 5);
        addModifierMethod.accept(GunAttributes.ERGONOMICS.get(), ergoModifier);
        addModifierMethod.accept(GunAttributes.ADS_SPEED.get(), adsModifier);
    }
}
