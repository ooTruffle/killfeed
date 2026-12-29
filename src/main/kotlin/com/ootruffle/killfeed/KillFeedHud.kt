package com.ootruffle.killfeed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import net.minecraft.client.Minecraft
import org.polyfrost.compose.composables.PolyBox
import org.polyfrost.compose.composables.PolyColumn
import org.polyfrost.compose.composables.PolyMcText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.background
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyInsets
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager

/**
 * OneConfig V1 Compose HUD (same base and patterns as Slumber Caps' SlumberHud).
 * One line per kill: "Killer ➜ Victim", names in their team color, with a FINAL tag on final kills.
 * The Pit's kill streaks show as "Player 160 kill streak", megastreaks as "Player OVERDRIVE".
 *
 * Text style (scale, color, shadow, font) and background come from OneConfig's own HUD options.
 */
class KillFeedHud : Hud("killfeed_hud.json", "Kill Feed", Category.INFO) {

    // ---- Feed ----

    @Slider(title = "Max Kills Shown", min = 1f, max = 15f, step = 1f, subcategory = FEED)
    var maxEntries = 5

    @Slider(title = "Seconds On Screen", description = "How long each kill stays in the feed.", min = 1f, max = 30f, step = 0.5f, subcategory = FEED)
    var durationSeconds = 6f

    @Switch(title = "Newest At Top", description = "Off: newest kill at the bottom, like chat.", subcategory = FEED)
    var newestOnTop = true

    // ---- Style ----

    // Symbols checked in game (gradlew runSelfTest, killfeed-symbols.png): ➜ and ✖ draw crisply in OneConfig's HUD font (| is plain ASCII);
    // ⚔, ☠, → and » come out faint or tiny.
    @Dropdown(title = "Separator", options = ["➜", "|", "killed"], subcategory = STYLE)
    var separator = 0

    @Dropdown(title = "Alignment", options = ["Left", "Right"], subcategory = STYLE)
    var feedAlign = 1

    @Switch(title = "Final Kill Tag", description = "Add a red FINAL after final kills.", subcategory = STYLE)
    var finalTag = true

    @Switch(title = "Highlight Your Kills", description = "Tint the line behind kills and deaths you were part of.", subcategory = STYLE)
    var highlightOwn = true

    @Color(title = "Highlight Color", alpha = true, subcategory = STYLE)
    var highlightColor = PolyColor(0x59FFAA00)

    @Slider(title = "Line Spacing", min = 0f, max = 10f, step = 0.5f, subcategory = STYLE)
    var lineSpacing = 2f

    /** In-game self-test only (src/dev): try other symbols without changing the saved settings. */
    @Transient
    var separatorOverride: String? = null

    @Transient
    var deathMarkerOverride: String? = null

    private data class Line(val text: String, val highlighted: Boolean)

    // Hud#clone is shallow, so each placed copy (including the editor preview) needs its own Compose state.
    private var linesState: MutableState<List<Line>> = mutableStateOf(emptyList())

    init {
        padLeft = 4f
        padRight = 4f
        padTop = 4f
        padBottom = 4f
        staticWidth = false
    }

    override val description: String = "Recent kills and final kills from Hypixel's kill messages."

    private fun compute(editing: Boolean): List<Line> {
        KillTracker.checkWorld()
        val now = System.currentTimeMillis()
        val ttl = (durationSeconds * 1000).toLong()
        var events: List<KillEvent> = KillTracker.events().filter { now - it.time <= ttl }

        if (!editing && !KillFeedConfig.INSTANCE.enabled) return emptyList()
        // The editor has no real kills to show, so it previews made-up ones.
        if (editing && events.isEmpty()) events = preview()

        val self = Minecraft.getMinecraft().thePlayer?.name
        val lines = events.take(maxEntries).map { Line(format(it), highlightOwn && it.involves(self)) }
        return if (newestOnTop) lines else lines.reversed()
    }

    private fun format(e: KillEvent): String = buildString {
        if (e.streak > 0) {
            append(e.killerColor).append(e.killer).append(" §6§l").append(e.streak).append("§r §6kill streak")
            return@buildString
        }
        if (e.megastreak != null) {
            append(e.killerColor).append(e.killer).append(" §d§l").append(e.megastreak)
            return@buildString
        }
        if (e.killer != null) {
            append(e.killerColor).append(e.killer).append("§7")
            append(
                separatorOverride?.let { " $it " } ?: when (separator) {
                    1 -> " | "
                    2 -> " killed "
                    else -> " ➜ "
                }
            )
        } else {
            append("§7").append(deathMarkerOverride ?: "✖").append(" ")
        }
        append(e.victimColor).append(e.victim)
        if (finalTag && e.finalKill) append(" §c§lFINAL")
    }

    private fun preview(): List<KillEvent> {
        val self = Minecraft.getMinecraft().thePlayer?.name ?: "You"
        return listOf(
            KillEvent(self, "RedPlayer", true).apply { killerColor = "§a"; victimColor = "§c" },
            KillEvent("BluePlayer", "YellowPlayer", false).apply { killerColor = "§9"; victimColor = "§e" },
            KillEvent(null, "AquaPlayer", false).apply { victimColor = "§b" },
        )
    }

    /** The lines this HUD would draw right now, for the in-game self-test (src/dev). */
    fun currentLines(): List<String> = compute(false).map { it.text }

    override fun update(): Boolean {
        val lines = compute(!isReal || HudManager.isEditing)
        if (lines != linesState.value) {
            linesState.value = lines
            contentChanged()
        }
        return true
    }

    override fun updateFrequency(): Long = 50_000_000L

    override fun setup() {
        super.setup()
        update()
    }

    override fun hasBackground(): Boolean = linesState.value.isNotEmpty()

    @Composable
    override fun Content() {
        val lines = linesState.value
        if (lines.isEmpty()) return

        val scale = textScale
        val color = PolyColor(textColor, textChroma, textChromaSpeed)
        val shadow = showShadow
        val lineHeight = McFontQueue.measureTextHeight(scale)
        val pad = 2f * scale

        // Every line is as wide as the widest one, so right alignment lines up.
        val widths = lines.map { McFontQueue.measureTextWidth(it.text, scale) }
        val width = (widths.maxOrNull() ?: 0f) + pad * 2

        PolyBox(modifier = hudBackground().padding(PolyInsets(padLeft, padTop, padRight, padBottom))) {
            PolyColumn(gap = lineSpacing * scale) {
                lines.forEachIndexed { i, line ->
                    val textW = widths[i]
                    val x = if (feedAlign == 1) width - textW - pad else pad
                    PolyBox(modifier = PolyModifier.size(width, lineHeight + pad)) {
                        if (line.highlighted) {
                            PolyBox(
                                modifier = PolyModifier.absoluteAt(x - pad, 0f)
                                    .size(textW + pad * 2, lineHeight + pad)
                                    .background(highlightColor, pad)
                            ) {}
                        }
                        PolyMcText(line.text, color = color, shadow = shadow, scale = scale,
                            modifier = PolyModifier.absoluteAt(x, pad / 2f))
                    }
                }
            }
        }
    }

    override fun minimumSize(): Pair<Float, Float> =
        (padLeft + padRight + 2f) to (padTop + padBottom + 2f)

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f
    override fun multipleInstancesAllowed(): Boolean = true
    override fun deletable(): Boolean = true

    override fun clone(): Hud = (super.clone() as KillFeedHud).also {
        it.linesState = mutableStateOf(linesState.value)
    }

    private companion object {
        const val FEED = "Feed"
        const val STYLE = "Style"
    }
}
