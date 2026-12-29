package com.tosak.sombra;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

public class PeitoralItem extends ArmorItem {
    private static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        public int getDurabilityForType(ArmorItem.Type t) { return 2000; }
        public int getDefenseForType(ArmorItem.Type t) { return 20; }
        public int getEnchantmentValue() { return 15; }
        public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        public Ingredient getRepairIngredient() { return Ingredient.of(Items.OBSIDIAN); }
        public String getName() { return "sombra:sombra"; }
        public float getToughness() { return 4F; }
        public float getKnockbackResistance() { return 0F; }
    };

    public PeitoralItem() { super(MATERIAL, ArmorItem.Type.CHESTPLATE, new Item.Properties().fireResistant()); }

    // o desenho vanilla fica invisível; a armadura 3D é desenhada por ArmaduraLayer
    @Override
    public String getArmorTexture(ItemStack s, Entity e, EquipmentSlot slot, String type) {
        return "sombra:textures/armor/vazio.png";
    }
}
