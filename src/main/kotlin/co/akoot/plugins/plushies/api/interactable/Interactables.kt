package co.akoot.plugins.plushies.api.interactable

import co.akoot.plugins.bluefox.extensions.hasPDC
import co.akoot.plugins.plushies.Plushies.Companion.key
import io.papermc.paper.datacomponent.DataComponentTypes
import org.bukkit.NamespacedKey
import org.bukkit.block.Block
import org.bukkit.entity.Entity
import org.bukkit.inventory.ItemStack
import org.bukkit.util.BoundingBox

object Interactables {
    private val values = mutableMapOf<NamespacedKey, Interactable>()
    val items = mutableMapOf<NamespacedKey, ItemStack>()
    val variants = mutableMapOf<NamespacedKey, List<ItemStack>>()

    fun register(interactable: Interactable) {
        values[interactable.key] = interactable
        val item = interactable.item() ?: return
        val variantIds = interactable.variants()

        if (variantIds.isEmpty()) {
            items[interactable.key] = item
            return
        }

        val variantItems = variantIds.map { variant ->
            val variantKey = key("${variant}_${interactable.key.key}")

            item.clone().apply {
                setData(DataComponentTypes.ITEM_MODEL, variantKey)
            }
        }

        items[interactable.key] = variantItems.first().clone()
        variants[interactable.key] = variantItems
    }

    fun find(item: ItemStack): Interactable? =
        values.values.firstOrNull { item.hasPDC(it.key) }

    fun find(entity: Entity): Interactable? =
        values.values.firstOrNull { entity.hasPDC(it.key) }

    fun Entity.getInteractable(): Interactable? = find(this)

    fun Block.getInteractable(): Interactable? =
        world.getNearbyEntities(BoundingBox.of(this))
            .firstNotNullOfOrNull { it.getInteractable() }

    fun Block.getInteractable(key: NamespacedKey): Entity? =
        world.getNearbyEntities(BoundingBox.of(this))
            .firstOrNull { it.hasPDC(key) }

    fun Block.hasInteractable(): Boolean = getInteractable() != null

    fun items(): Collection<ItemStack> = items.values
}