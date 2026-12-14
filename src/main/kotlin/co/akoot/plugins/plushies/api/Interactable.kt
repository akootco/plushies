package co.akoot.plugins.plushies.api

import co.akoot.plugins.bluefox.extensions.getPDC
import co.akoot.plugins.bluefox.extensions.hasPDC
import co.akoot.plugins.bluefox.extensions.isSurventure
import co.akoot.plugins.bluefox.extensions.setPDC
import co.akoot.plugins.bluefox.util.runLater
import co.akoot.plugins.bluefox.util.text
import co.akoot.plugins.plushies.Plushies.Companion.key
import co.akoot.plugins.plushies.api.Interactables.hasInteractable
import co.akoot.plugins.plushies.util.builders.ItemBuilder
import co.akoot.plugins.plushies.util.createHitbox
import co.akoot.plugins.plushies.util.spawnItemDisplay
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ResolvableProfile
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Tag
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.Skull
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.util.BoundingBox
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

enum class Placement(val faces: Set<BlockFace>) {
    NONE(emptySet()),

    FLOOR(setOf(BlockFace.UP)),
    CEILING(setOf(BlockFace.DOWN)),

    WALLS(setOf(
        BlockFace.NORTH,
        BlockFace.SOUTH,
        BlockFace.EAST,
        BlockFace.WEST
    )),

    ALL(FLOOR.faces + CEILING.faces + WALLS.faces)
}

enum class Collision {
    NONE, HALF, FULL, POLE;

    fun place(location: Location) {
        when (this) {
            NONE -> {}
            HALF -> location.halfBlock()
            FULL -> location.block.type = Material.BARRIER
            POLE -> location.block.type = Material.IRON_CHAIN
        }
    }
}

private fun Location.halfBlock() {
    val state = Bukkit.createBlockData(Material.PLAYER_HEAD)
        .createBlockState()
        .copy(this) as Skull

    state.profile = ResolvableProfile.resolvableProfile()
        .skinPatch(
            ResolvableProfile.SkinPatch.skinPatch()
                .body(Key.key("block/beetroots_stage0"))
                .build()
        )
        .build()

    state.update(true, false)
}

class InteractableItemMenu() : ChestMenu() {
    override val title = Component.text("Interactables")
    override val items = Interactables.items().toList()
}

object Interactables {
    private val values = mutableMapOf<NamespacedKey, Interactable>()
    val items = mutableMapOf<NamespacedKey, ItemStack>()

    fun register(interactable: Interactable) {
        values[interactable.key] = interactable
        val item = interactable.item() ?: return
        val variants = interactable.variants()

        if (variants.isEmpty()) {
            items[interactable.key] = item
            return
        }

        for (variant in variants) {
            val variantKey = key("${variant}_${interactable.key.key}")

            items[variantKey] = item.clone().apply {
                setData(
                    DataComponentTypes.ITEM_MODEL,
                    variantKey
                )
            }
        }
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
        get() = false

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
        get() = false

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