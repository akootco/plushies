package co.akoot.plugins.plushies.coolstuff

import co.akoot.plugins.bluefox.api.FoxConfig
import co.akoot.plugins.bluefox.extensions.getMeta
import co.akoot.plugins.bluefox.extensions.setMeta
import co.akoot.plugins.bluefox.util.parse
import co.akoot.plugins.bluefox.util.runLater
import co.akoot.plugins.plushies.Plushies
import co.akoot.plugins.plushies.Plushies.Companion.key
import co.akoot.plugins.plushies.api.*
import co.akoot.plugins.plushies.api.interactable.Collision
import co.akoot.plugins.plushies.api.interactable.Interactables.find
import co.akoot.plugins.plushies.api.interactable.Interactables.getInteractable
import co.akoot.plugins.plushies.api.interactable.Interactable
import co.akoot.plugins.plushies.api.interactable.Interactables
import co.akoot.plugins.plushies.api.interactable.Placement
import co.akoot.plugins.plushies.api.interactable.Sound
import co.akoot.plugins.plushies.util.ItemCreator.createItem
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.CustomModelData
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.block.BlockFace
import org.bukkit.block.data.type.Light
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Vector
import org.joml.Vector3f

open class ConfigFurniture(val id: String) : Interactable {

    private val path = "$id.furniture"
    override val key = key(id)
    override val removable = true
    override val pushable = true
    override val placeable: Placement = config.getEnum<Placement>("$path.placement") ?: Placement.ALL

    override fun item(): ItemStack? = createItem(config, id, key) { Material.POISONOUS_POTATO }?.clone()

    override fun rotation() = if (isConnected) 90f else config.getDouble("$path.rotation")?.toFloat() ?: super.rotation()

    override val placeSound = sound("$path.sound.place") ?: super.placeSound
    override val breakSound = sound("$path.sound.break") ?: super.breakSound

    override val collision = config.getEnum<Collision>("$path.collision") ?: Collision.NONE
    private val width = if (collision == Collision.FULL) 0.99f else config.getDouble("$path.width")?.toFloat() ?: super.width()
    private val height = if (collision == Collision.FULL) 0.99f else config.getDouble("$path.height")?.toFloat() ?: super.height()

    private val isLight = config.getKeys(path).contains("light")
    private val lightPosition = config.getInt("$path.light.placement") ?: 0
    private val lightLevel = config.getInt("$path.light.level") ?: 15

    override fun translation() = Vector3f(0f,0.5f,0f)
    override fun width() = width
    override fun height() = height

    private val isContainer = config.getKeys(path).contains("container")
    private val rows = config.getInt("$path.container.rows") ?: 1

    private val inventoryType =
        config.getEnum<InventoryType>("$path.container.type")
            ?.takeIf { it.isCreatable }
            ?: InventoryType.CHEST

    private val title = (config.getString("$path.container.title") ?: config.getString("$id.itemName") ?: id).parse()

    private val isSeat = config.getBoolean("$path.seat") ?: false
    private val isConnected = config.getBoolean("$path.connected") ?: false

    override fun variants(): List<String> {
        val variants = config.getStringList("$id.variants")

        val types = mutableListOf<String>()

        if ("wood" in variants) {
            types += Tag.PLANKS.values.map {
                it.name.removeSuffix("_PLANKS").lowercase()
            }.sorted()
        }

        if ("stone" in variants) {
            types += Tag.BASE_STONE_OVERWORLD.values.map {
                it.name.lowercase()
            }.sorted()
        }

        return types
    }

    private fun storageOf(entity: Entity): FurnitureStorage =
        entity.getMeta<FurnitureStorage>("furniture.storage")
            ?: FurnitureStorage(entity, path, title, rows, inventoryType).also {
                entity.setMeta("furniture.storage", it)
                it.loadContents()
            }

    override fun placeEntity(event: PlayerInteractEvent): Entity? {
        val hitbox = super.placeEntity(event) ?: return null
        if (isConnected) hitbox.updateNeighbors()
        return hitbox
    }

    override fun interact(entity: Entity, player: Player) {
        when {
            isContainer && (!isSeat || player.isSneaking) -> {
                player.openMenu(storageOf(entity))
            }

            isSeat && entity.passengers.isEmpty() && !player.isSneaking -> {
                entity.addPassenger(player)
                player.setRotation(entity.yaw, 1f)
            }

            isLight -> {
                val block = entity.location.block.getRelative(BlockFace.UP, lightPosition)
                when (block.type) {
                    Material.LIGHT -> block.type = Material.AIR
                    else -> {
                        block.type = Material.LIGHT
                        (block.blockData as Light).apply {
                            level = lightLevel
                            block.blockData = this
                        }
                    }
                }

                block.world.playSound(block.location, org.bukkit.Sound.BLOCK_LEVER_CLICK, 1f, 2f)
            }
        }
    }

    override fun remove(entity: Entity, damager: Entity?): Boolean {
        if (isContainer) storageOf(entity).remove()
        if (isConnected) runLater { entity.updateNeighbors() }
        return super.remove(entity, damager)
    }

    companion object {
        internal val config: FoxConfig =
            Plushies.instance.registerConfig("furniture")

        fun loadFurniture() {
            for (id in config.getKeys()) {
                Interactables.register(ConfigFurniture(id))
            }
        }
    }
}

private class FurnitureStorage(
    override val entity: Entity,
    private val path: String,
    title: Component,
    rows: Int,
    inventoryType: InventoryType
) : Storage(title, "storage", StorageConfig(inventoryType, rows)) {

    override val openSound get() = sound("$path.container.sound.open")
    override val closeSound get() = sound("$path.container.sound.close")
}

private fun sound(path: String): Sound? = with(ConfigFurniture.config) {
    Sound(
        getString("$path.sound") ?: return null,
        getDouble("$path.pitch")?.toFloat() ?: 1f,
        getDouble("$path.volume")?.toFloat() ?: 1f
    )
}

// EZ SKID
private val Entity.right: Vector
    get() = Vector(-location.direction.z, 0.0, location.direction.x).normalize()

private fun Entity.updateNeighbors() {
    val key = find(this)?.key ?: return

    vehicle?.updateModel()
    location.clone().add(right).block.getInteractable(key)?.vehicle?.updateModel()
    location.clone().subtract(right).block.getInteractable(key)?.vehicle?.updateModel()
}

private fun Entity.updateModel() {
    if (this !is ItemDisplay) return

    val key = find(itemStack)?.key ?: return
    val hasRight = location.clone().add(right).block.getInteractable(key)?.yaw == yaw
    val hasLeft = location.clone().subtract(right).block.getInteractable(key)?.yaw == yaw

    val model = when {
        hasLeft && hasRight -> "middle"
        hasLeft -> "left"
        hasRight -> "right"
        else -> null
    }

    setItemStack(itemStack.apply {
        if (model == null) {
            resetData(DataComponentTypes.CUSTOM_MODEL_DATA)
        } else {
            setData(
                DataComponentTypes.CUSTOM_MODEL_DATA,
                CustomModelData.customModelData().addString(model)
            )
        }
    })
}