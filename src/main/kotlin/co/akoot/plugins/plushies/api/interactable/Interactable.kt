package co.akoot.plugins.plushies.api.interactable

import co.akoot.plugins.bluefox.extensions.getPDC
import co.akoot.plugins.bluefox.extensions.isSurventure
import co.akoot.plugins.bluefox.extensions.setPDC
import co.akoot.plugins.bluefox.util.runLater
import co.akoot.plugins.bluefox.util.text
import co.akoot.plugins.plushies.Plushies.Companion.key
import co.akoot.plugins.plushies.api.interactable.Interactables.hasInteractable
import co.akoot.plugins.plushies.util.builders.ItemBuilder
import co.akoot.plugins.plushies.util.createHitbox
import co.akoot.plugins.plushies.util.spawnItemDisplay
import io.papermc.paper.datacomponent.DataComponentTypes
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Tag
import org.bukkit.block.BlockFace
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Transformation
import org.joml.AxisAngle4f
import org.joml.Vector3f
import java.util.*
import kotlin.math.roundToInt

fun Player.owns(entity: Entity): Boolean =
    entity.getPDC<UUID>(key("owner")) == uniqueId

data class Sound(
    val sound: String,
    val pitch: Float = 1f,
    val volume: Float = 1f,
)

interface Interactable {

    val key: NamespacedKey

    fun createItem(
        name: String,
        maxStack: Int = 16,
        material: Material = Material.POISONOUS_POTATO,
        configure: ItemBuilder.() -> Unit = {}
    ): ItemStack =
        ItemBuilder.builder(material)
            .itemName(name.text)
            .stackSize(maxStack)
            .itemModel(key.toString())
            .unsetData(DataComponentTypes.CONSUMABLE)
            .unsetData(DataComponentTypes.FOOD)
            .pdc(key)
            .apply(configure)
            .build()

    fun item(): ItemStack? = null

    fun variants(): List<String> = emptyList()

    val setOwner: Boolean
        get() = false

    val placeable: Placement
        get() = Placement.ALL

    val collision: Collision
        get() = Collision.NONE

    val cancelPlacement: Boolean
        get() = true

    val placeSound: Sound?
        get() = null

    val breakSound: Sound?
        get() = null

    fun scale(): Float = 1f

    fun width(): Float = 1f

    fun height(): Float = 1f

    fun translation(): Vector3f = Vector3f(0f)

    val useInteractionPoint: Boolean
        get() = false

    fun y(): Double = 0.0

    val removable: Boolean
        get() = true

    val pushable: Boolean
        get() = false

    fun rotation(): Float = 0f

    fun place(event: PlayerInteractEvent): Boolean = placeEntity(event) != null

    fun placeEntity(event: PlayerInteractEvent): Entity? {
        if (event.hand != EquipmentSlot.HAND) return null
        if (event.blockFace !in placeable.faces) return null

        val block = event.clickedBlock?.getRelative(event.blockFace) ?: return null
        val item = event.item ?: return null

        if (block.hasInteractable()) return null
        if (!Tag.REPLACEABLE.isTagged(block.type) && collision != Collision.NONE) return null

        event.setUseInteractedBlock(Event.Result.DENY)
        event.setUseItemInHand(Event.Result.DENY)

        val y = if (useInteractionPoint) { event.interactionPoint?.y?.minus(block.y) ?: y() } else { y() }
        val rotation = (event.player.yaw / rotation()).roundToInt() * rotation() + 180f

        val display = spawnItemDisplay(
            block.location.add(0.5, y, 0.5),
            item
        ) {
            setRotation(rotation, 0f)
            transformation = Transformation(
                translation(),
                AxisAngle4f(),
                Vector3f(scale()),
                AxisAngle4f()
            )
        }

        val hitbox = display.createHitbox(this).apply {
            setRotation(rotation, 0f)
            if (setOwner) setPDC(key("owner"), event.player.uniqueId)
        }

        placeSound?.let {
            display.world.playSound(
                display.location,
                it.sound,
                it.volume,
                it.pitch
            )
        }

        runLater { collision.place(hitbox.location) }
        event.player.swingMainHand()
        if (event.player.isSurventure) item.amount--
        return hitbox
    }

    fun remove(entity: Entity, damager: Entity? = null): Boolean = remove(entity, damager, true)

    fun remove(entity: Entity, damager: Entity? = null, removeBlock: Boolean): Boolean {
        if (setOwner && (damager !is Player || (!damager.isOp && !damager.owns(entity)))) return false

        val display = entity.vehicle
        val location = entity.location
        val world = entity.world

        breakSound?.let { world.playSound(location, it.sound, it.volume, it.pitch) }

        if (display is ItemDisplay) {
            world.dropItemNaturally(
                location.add(0.0, 0.8, 0.0),
                display.itemStack.clone().apply {
                    itemMeta.itemModel?.let {
                        unsetData(DataComponentTypes.CUSTOM_MODEL_DATA)
                    }
                }
            )
        }

        if (removeBlock) {
            entity.location.block.apply {
                type = Material.AIR
                if (height() > 1f) {
                    getRelative(BlockFace.UP).type = Material.AIR
                }
            }
        }

        display?.remove()
        entity.remove()
        return true
    }

    fun interact(player: Player) { }

    fun interact(
        entity: Entity,
        player: Player
    ) {}
}