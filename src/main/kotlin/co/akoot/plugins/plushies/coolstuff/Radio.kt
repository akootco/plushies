package co.akoot.plugins.plushies.coolstuff

import co.akoot.plugins.bluefox.api.dialog
import co.akoot.plugins.bluefox.extensions.*
import co.akoot.plugins.bluefox.util.Text.Companion.asString
import co.akoot.plugins.bluefox.util.text
import co.akoot.plugins.plushies.Plushies.Companion.key
import co.akoot.plugins.plushies.api.Collision
import co.akoot.plugins.plushies.api.Interactable
import co.akoot.plugins.plushies.api.Placement
import co.akoot.plugins.plushies.api.Sound
import co.akoot.plugins.plushies.util.Recipes.getMaterial
import co.akoot.plugins.plushies.util.builders.ItemBuilder
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.bukkit.Effect
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.joml.Vector3f

object Radio : Interactable {
    private val discsKey = key("discs")
    private val playingKey = key("playing")

    override val key = key("radio")

    override fun height() = 0.6f
    override fun width() = 0.6f
    override fun translation() = Vector3f(0f, 0.5f, 0f)
    override fun rotation() = 22.5f

    override val cancelPlacement = true
    override val removable = true
    override val placeable = Placement.FLOOR
    override val collision = Collision.HALF

    override fun item() = ItemBuilder.builder(Material.POISONOUS_POTATO)
        .itemName("Radio".text)
        .stackSize(1)
        .itemModel(key.toString())
        .unsetData(DataComponentTypes.CONSUMABLE)
        .unsetData(DataComponentTypes.FOOD)
        .pdc(key)
        .build()

    override val breakSound = Sound("block.wood.break")
    override val placeSound = Sound("block.wood.place")

    override fun remove(entity: Entity, damager: Entity?): Boolean {
        if (super.remove(entity, damager)) entity.stopRecord()
        return true
    }

    override fun interact(entity: Entity, player: Player) {
        val display = entity.vehicle as? ItemDisplay ?: return

        val disc = player.inventory.itemInMainHand
            .getData(DataComponentTypes.JUKEBOX_PLAYABLE)
            ?.jukeboxSong()

        if (disc == null || !player.isSneaking) {
            player.showDialog(mainMenu(display))
            return
        }

        display.setItemStack(display.itemStack.apply {
            editMeta {
                if (it.addToPDCList<String>(discsKey, disc.key.asString())) {
                    player.inventory.itemInMainHand.amount--
                    player.sendActionBar(
                        "Added ${disc.description.asString()}".text
                    )
                }
            }
        })
    }

    private fun mainMenu(radio: ItemDisplay): Dialog {
        return dialog {
            columns(3)
            closeWithEscape(true)
            title(radio.itemStack.effectiveName())

            val discs = radio.itemStack.getPDCList<String>(discsKey) ?: listOf("Unknown")
            val playing = radio.getPDC<String>(playingKey)

            select("disc", "Song".text, discs, playing)

            button(50, "⏮".text, "Restart".text) { p, _ ->
                playing?.let { play(radio, it) }
                p.showDialog(mainMenu(radio))
            }

            button(50, "⏯".text, "Play".text) { p, view ->
                val disc = view.getText("disc") ?: return@button
                play(radio, disc)
                p.showDialog(mainMenu(radio))
            }

            button(50, "⏭".text, "Next".text) { p, _ ->
                discs.randomOrNull()?.let { play(radio, it) }
                p.showDialog(mainMenu(radio))
            }

            button(50, "⏹".text, "Stop".text) { p, _ ->
                p.showDialog(mainMenu(radio))
                radio.stopRecord()
            }

            button(50, "⏏".text, "Eject".text) { p, view ->
                val disc = view.getText("disc") ?: return@button
                eject(radio, disc)
                p.showDialog(mainMenu(radio))
            }
        }
    }

    private fun play(radio: ItemDisplay, disc: String) {
        val song = NamespacedKey.fromString(disc)?.let {
            RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.JUKEBOX_SONG)
                .get(it)
        } ?: return

        radio.world.playEffect(radio.location, Effect.RECORD_PLAY, song, 32)
        radio.setPDC(playingKey, disc)
    }

    private fun eject(radio: ItemDisplay, disc: String) {
        if (disc == radio.getPDC<String>(playingKey)) {
            radio.stopRecord()
        }

        radio.setItemStack(radio.itemStack.apply {
            editMeta {
                val discs = it.getPDCList<String>(discsKey)

                if (discs?.size == 1) {
                    it.removePDC(discsKey)
                } else {
                    it.removeFromPDCList(discsKey, disc)
                }
            }
        })

        getMaterial(disc.substringAfter(":"))?.let { material ->
            radio.world.dropItem(
                radio.location.add(0.0, 0.7, 0.0),
                material
            )
        }
    }

    private fun Entity.stopRecord() {
        world.playEffect(location, Effect.RECORD_STOP, 1, 64)
    }
}