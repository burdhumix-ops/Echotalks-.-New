package co.znxdnd.echotalk.navigation.custom

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable

enum class NavSize(
    val barHeight: Dp,
    val iconSize: Dp,
    val showLabel: Boolean,
    val labelSize: TextUnit,
    val label: String
) {
    SMALL(56.dp, 20.dp, false, 10.sp, "Small"),
    MEDIUM(64.dp, 24.dp, true, 11.sp, "Medium"),
    LARGE(80.dp, 28.dp, true, 12.sp, "Large")
}

enum class NavBarStyle(val label: String) {
    DOCKED("Docked"),
    FLOATING("Floating"),
    OUTLINED("Outlined")
}

enum class NavLabelMode(val label: String) {
    AUTO("Auto"),
    ALWAYS("Always"),
    SELECTED_ONLY("Active"),
    HIDDEN("Hidden")
}

@Serializable
data class NavItemPref(
    val id: String,
    val visible: Boolean = true,
    val iconKey: String = "filled"
)

@Serializable
data class NavLayoutPref(
    val size: String = "MEDIUM",
    val items: List<NavItemPref> = emptyList(),
    val style: String = "DOCKED",
    val labelMode: String = "AUTO"
) {
    fun navSize(): NavSize = runCatching { NavSize.valueOf(size) }.getOrDefault(NavSize.MEDIUM)
    fun navBarStyle(): NavBarStyle = runCatching { NavBarStyle.valueOf(style) }.getOrDefault(NavBarStyle.DOCKED)
    fun navLabelMode(): NavLabelMode = runCatching { NavLabelMode.valueOf(labelMode) }.getOrDefault(NavLabelMode.AUTO)

    fun shouldShowLabel(selected: Boolean): Boolean = when (navLabelMode()) {
        NavLabelMode.AUTO -> navSize().showLabel
        NavLabelMode.ALWAYS -> true
        NavLabelMode.SELECTED_ONLY -> selected
        NavLabelMode.HIDDEN -> false
    }
}

object NavRules {
    const val SETTINGS_ID = "settings"
    const val MIN_VISIBLE = 3
    const val MIN_VISIBLE_MESSAGE = "Keep at least three items visible."

    fun normalize(
        saved: NavLayoutPref,
        availableIds: List<String>,
        defaults: List<String>
    ): NavLayoutPref {
        val known = availableIds.toSet()
        val kept = saved.items.filter { it.id in known }.distinctBy { it.id }
        val added = defaults.filter { id -> id in known && kept.none { it.id == id } }
            .map { NavItemPref(id = it) }
        val extras = availableIds.filter { id -> kept.none { it.id == id } && added.none { it.id == id } }
            .map { NavItemPref(id = it, visible = false) }
        var merged = (kept + added + extras).map {
            if (it.id == SETTINGS_ID) it.copy(visible = true) else it
        }
        // Guarantee at least MIN_VISIBLE items are visible when enough tabs exist.
        if (merged.size >= MIN_VISIBLE && merged.count { it.visible } < MIN_VISIBLE) {
            var needed = MIN_VISIBLE - merged.count { it.visible }
            merged = merged.map { item ->
                if (needed > 0 && !item.visible) {
                    needed--
                    item.copy(visible = true)
                } else item
            }
        }
        return NavLayoutPref(
            size = saved.navSize().name,
            items = merged,
            style = saved.navBarStyle().name,
            labelMode = saved.navLabelMode().name
        )
    }

    fun setStyle(layout: NavLayoutPref, style: NavBarStyle): NavLayoutPref =
        layout.copy(style = style.name)

    fun setLabelMode(layout: NavLayoutPref, labelMode: NavLabelMode): NavLayoutPref =
        layout.copy(labelMode = labelMode.name)

    fun setVisible(layout: NavLayoutPref, id: String, visible: Boolean): NavLayoutPref {
        if (id == SETTINGS_ID) return layout
        val visibleCount = layout.items.count { it.visible }
        if (!visible && visibleCount <= MIN_VISIBLE) return layout
        return layout.copy(
            items = layout.items.map { if (it.id == id) it.copy(visible = visible) else it }
        )
    }

    fun setIcon(layout: NavLayoutPref, id: String, iconKey: String): NavLayoutPref =
        layout.copy(items = layout.items.map { if (it.id == id) it.copy(iconKey = iconKey) else it })

    fun move(layout: NavLayoutPref, from: Int, to: Int): NavLayoutPref {
        if (from !in layout.items.indices || to !in layout.items.indices || from == to) return layout
        val list = layout.items.toMutableList()
        list.add(to, list.removeAt(from))
        return layout.copy(items = list)
    }

    fun restoreDefault(
        availableIds: List<String>,
        defaults: List<String>,
        hiddenByDefault: Set<String> = emptySet()
    ): NavLayoutPref = NavLayoutPref(
        size = NavSize.MEDIUM.name,
        items = defaults.filter { it in availableIds }.map { id ->
            NavItemPref(
                id = id,
                visible = id == SETTINGS_ID || id !in hiddenByDefault
            )
        } + availableIds.filter { it !in defaults }.map { id ->
            NavItemPref(id = id, visible = id == SETTINGS_ID || id !in hiddenByDefault)
        }
    )
}
