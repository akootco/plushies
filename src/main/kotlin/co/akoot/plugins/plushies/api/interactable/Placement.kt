package co.akoot.plugins.plushies.api.interactable

import io.papermc.paper.datacomponent.item.ResolvableProfile
import net.kyori.adventure.key.Key
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.BlockFace
import org.bukkit.block.Skull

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