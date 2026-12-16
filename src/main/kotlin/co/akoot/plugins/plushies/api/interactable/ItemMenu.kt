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

class InteractableItemMenu() : ChestMenu() {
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

class InteractableVariantMenu(key: NamespacedKey) : ChestMenu() {
    override val title = Component.text("Variants")
    override val items = Interactables.variants[key].orEmpty()

    private val home = ItemBuilder.builder(ItemStack(Material.RED_BED))
        .itemName("Home".text).build()

    override fun getInventory(): Inventory {
        val inventory = super.getInventory()
        inventory.setItem(49, home)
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