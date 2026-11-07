package mod.chloeprime.apotheosismodernragnarok.common.gunpack;

import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableMap;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.Apotheosis;
import mod.chloeprime.apotheosismodernragnarok.common.internal.EnhancedGunData;
import mod.chloeprime.gunsmithlib.api.util.GunInfo;
import mod.chloeprime.gunsmithlib.api.util.Gunsmith;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Supplier;

@SuppressWarnings("unused")
public class GunApothData {
    /**
     * 武器的附魔性能，
     * 默认值为⑨（铁质工具的附魔性能）
     */
    public int enchantment_value = ArmorMaterials.IRON.value().enchantmentValue();

    /**
     * 为 1 时这把武器会被强制判断为近战武器，无论子弹总射程多少。
     * 为 -1 时这把武器会被强制判断为枪械，适合射程特别短的奇葩枪械。
     * 为 0 时保持之前的行为，即根据子弹总射程自动判断
     */
    public int force_melee_weapon;

    /**
     * 为 true 且为近战武器时，这把武器会使用神化重武器（斧头）的词条
     */
    public boolean is_heavy_melee_weapon;

    /**
     * 强制指定该武器的神化装备类型。
     * 典型值参考：
     * "apotheosis_modern_ragnarok:bolt_action" 栓动大狙，享受最高的数值加成
     * "apotheosis_modern_ragnarok:shotgun"     霰弹枪，享受最低的（单弹片）数值加成
     * "apotheosis_modern_ragnarok:full_auto"   全自动武器，享受和半自动一样的，中等的数值加成
     * "apotheosis_modern_ragnarok:semi_auto"   半自动武器，享受和全自动一样的，中等的数值加成
     * "sword"                                  剑/轻型武器
     * "heavy_weapon"                           斧头/重型武器
     *
     * @since 3.3.0
     */
    private @Nullable String loot_category_override;

    /**
     * 该武器禁用的词条
     * @since 3.2.0
     */
    private ResourceLocation[] disabled_affixes;

    /**
     * 该武器禁用的附魔
     * @since 3.2.0
     */
    private ResourceLocation[] disabled_enchantments;

    // 配置项结束
    // 以下为逻辑实现部分，枪包作者不用看下去了

    public static Optional<GunApothData> of(ItemStack gun) {
        return Gunsmith.getGunInfo(gun).flatMap(GunApothData::of);
    }

    public static Optional<GunApothData> of(GunInfo gun) {
        return ((EnhancedGunData) gun.index().getGunData()).amr$getApothData();
    }

    public Optional<ResourceLocation> getLootCategoryOverride1211() {
        return Optional.ofNullable(lootCategoryOverrideId.get());
    }

    public Set<ResourceLocation> getDisabledAffixes() {
        return disabledAffixSet.get();
    }

    public Set<ResourceLocation> getDisabledEnchantments() {
        return disabledEnchantmentSet.get();
    }

    private final Supplier<ResourceLocation> lootCategoryOverrideId = Suppliers.memoize(this::getLootCategoryOverride1211Impl);
    private static final Supplier<Map<String, ResourceLocation>> LOOT_CATEGORY_REMAP_1211 = Suppliers.memoize(() -> ImmutableMap.<String, ResourceLocation>builder()
            .put("crossbow", Apoth.LootCategories.BOW.getKey())
            .put("pickaxe", Apoth.LootCategories.BREAKER.getKey())
            .put("shovel", Apoth.LootCategories.BREAKER.getKey())
            .put("heavy_weapon", Apoth.LootCategories.MELEE_WEAPON.getKey())
            .put("sword", Apoth.LootCategories.MELEE_WEAPON.getKey())
            .build());

    private @Nullable ResourceLocation getLootCategoryOverride1211Impl() {
        if (loot_category_override == null) {
            return null;
        }
        var hardcoded = LOOT_CATEGORY_REMAP_1211.get().get(loot_category_override);
        if (hardcoded != null) {
            return hardcoded;
        }
        return loot_category_override.contains(":")
                ? ResourceLocation.tryParse(loot_category_override)
                : ResourceLocation.fromNamespaceAndPath(Apotheosis.MODID, loot_category_override);
    }

    private transient final Supplier<Set<ResourceLocation>> disabledAffixSet = Suppliers.memoize(
            () -> disabled_affixes != null ? Set.of(disabled_affixes) : Collections.emptySet());

    private transient final Supplier<Set<ResourceLocation>> disabledEnchantmentSet = Suppliers.memoize(
            () -> disabled_enchantments != null ? Set.of(disabled_enchantments) : Collections.emptySet());
}
