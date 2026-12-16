package co.akoot.plugins.plushies.coolstuff

import co.akoot.plugins.bluefox.api.dialog
import co.akoot.plugins.bluefox.extensions.getMeta
import co.akoot.plugins.bluefox.extensions.setMeta
import co.akoot.plugins.bluefox.util.parse
import co.akoot.plugins.bluefox.util.text
import co.akoot.plugins.plushies.Plushies.Companion.key
import co.akoot.plugins.plushies.api.Storage
import co.akoot.plugins.plushies.api.interactable.Collision
import co.akoot.plugins.plushies.api.interactable.Interactable
import co.akoot.plugins.plushies.api.interactable.Placement
import co.akoot.plugins.plushies.api.interactable.Sound
import co.akoot.plugins.plushies.api.openMenu
import co.akoot.plugins.plushies.util.spawnTextDisplay
import io.papermc.paper.dialog.Dialog
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.Tag
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.TextDisplay
import org.bukkit.util.Transformation
import org.joml.AxisAngle4f
import org.joml.Vector3f

object Mailbox : Interactable {

    override val key = key("mailbox")
    override fun item() = createItem("Mailbox")

    override fun height() = 1.5f
    override fun width() = 0.5f
    override fun translation() = Vector3f(0f, 0.5f, 0f)
    override fun rotation() = 45f
 
    override val placeSound = Sound("block.wood.place")
    override val breakSound = Sound("block.wood.break")
    override val cancelPlacement = true
    override val removable = true
    override val placeable = Placement.FLOOR
    override val collision = Collision.POLE

    override fun variants(): List<String> {
        return Tag.PLANKS.values.map { it.name.removeSuffix("_PLANKS").lowercase() } +
                Tag.BASE_STONE_OVERWORLD.values.map { it.name.lowercase() }
    }

    override fun interact(entity: Entity, player: Player) {
        when {
            player.isSneaking -> player.showDialog(mainMenu(entity))
            else -> player.openMenu(MailboxGUI.get(entity))
        }
    }

    override fun remove(entity: Entity, damager: Entity?): Boolean {
        val textDisplay = entity.passengers.firstOrNull { it is TextDisplay }
        return super.remove(entity, damager).also {
            if (it) textDisplay?.remove()
        }
    }

    private fun mainMenu(sign: Entity): Dialog {
        return dialog {
            title(Component.empty())
            closeWithEscape(true)
            textInput(150,"text", "Nametag".text)
            button(50, "Confirm".text) { _, view ->
                val text = view.getText("text") ?: return@button
                val textDisplay = sign.passengers.filterIsInstance<TextDisplay>().firstOrNull()
                    ?: spawnTextDisplay(sign.location.add(0.0, 1.0, 0.0), text.parse(NamedTextColor.BLACK, 1.0)) {
                        lineWidth = 128
                        backgroundColor = Color.fromARGB(0)
                        alignment = TextDisplay.TextAlignment.CENTER
                        transformation = Transformation(
                            Vector3f(-0.2f, -0.3f, 0f),
                            AxisAngle4f((-Math.PI / 2).toFloat(), 0f, 1f, 0f),
                            Vector3f(0.2f),
                            AxisAngle4f()
                        )
                    }.also { sign.addPassenger(it) }

                textDisplay.text(text.parse(NamedTextColor.BLACK, 1.0))
            }
        }
    }
}

private class MailboxGUI(override val entity: Entity) : Storage(
    Component.text("Mailbox"), KEY, StorageConfig(rows = 2)
) {

    override val openSound = Sound("block.iron_trapdoor.open", 2f)
    override val closeSound = Sound("block.iron_trapdoor.close", 2f)

    companion object {
        private const val KEY = "mailbox.inv"

        fun get(entity: Entity): MailboxGUI {
            return entity.getMeta<MailboxGUI>(KEY)
                ?: MailboxGUI(entity).also {
                    entity.setMeta(KEY, it)
                    it.loadContents()
                }
        }
    }
}