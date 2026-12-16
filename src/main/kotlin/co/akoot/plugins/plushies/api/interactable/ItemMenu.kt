package co.akoot.plugins.plushies.api.interactable

import co.akoot.plugins.bluefox.util.text
import co.akoot.plugins.plushies.api.ChestMenu
import co.akoot.plugins.plushies.util.builders.ItemBuilder
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import kotlin.collections.orEmpty

class InteractableItemMenu() :
    ChestMenu(((Interactables.items().size + 8) / 9 + 1).coerceIn(2, 6) * 9) {
    override val title = Component.text("Interactables")
    override val items = Interactables.items().toList()

    override fun clickItem(player: Player, item: ItemStack) {
        val interactable = Interactables.find(item)

        if (interactable != null && interactable.variants().isNotEmpty()) {
            player.openInventory(InteractableVariantMenu(interactable.key).inventory)
        } else {
            super.clickItem(player, item)
        }
    }
}

class InteractableVariantMenu(key: NamespacedKey) :
    ChestMenu((Interactables.variants[key].orEmpty().size / 9 + 2).coerceIn(2, 6) * 9) {

    override val title = Component.text("${key.value().replace("_"," ")} variants")
    override val items = Interactables.variants[key].orEmpty()

    private val home = ItemBuilder.builder(ItemStack(Material.RED_BED))
        .itemName("Go Back".text).build()

    override fun getInventory(): Inventory {
        val inventory = super.getInventory()
        inventory.setItem(size - 5, home)
        return inventory
    }

    override fun clickItem(player: Player, item: ItemStack) {
        if (item == home) {
            player.openInventory(InteractableItemMenu().inventory)
        } else {
            super.clickItem(player, item)
        }
    }
}