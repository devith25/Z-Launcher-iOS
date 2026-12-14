package com.zlauncher.ios.model

import android.content.ComponentName
import android.os.UserHandle

data class AppInfo(
    val key: String,
    val packageName: String,
    val className: String,
    val label: String,
    val user: UserHandle,
    val category: AppCategory,
    val installTime: Long,
    val isSystem: Boolean,
) {
    val component: ComponentName get() = ComponentName(packageName, className)
}

enum class AppCategory(val title: String) {
    SOCIAL("Social"),
    PRODUCTIVITY("Produtividade e Finanças"),
    UTILITIES("Utilitários"),
    ENTERTAINMENT("Entretenimento"),
    CREATIVITY("Criatividade"),
    INFO("Informação e Leitura"),
    TRAVEL("Viagem"),
    SHOPPING("Compras e Comida"),
    HEALTH("Saúde e Fitness"),
    GAMES("Jogos"),
    OTHER("Outros"),
}

/** iOS 18 Home Screen icon appearance. */
enum class IconStyle(val title: String) { AUTO("Automático"), DARK("Escuro"), LIGHT("Claro"), TINTED("Colorido") }

enum class WidgetKind(val spanX: Int, val spanY: Int, val title: String, val description: String) {
    CLOCK_SMALL(2, 2, "Relógio", "Veja a hora atual em um relógio analógico."),
    CALENDAR_SMALL(2, 2, "Calendário", "Veja o dia de hoje rapidamente."),
    BATTERY_SMALL(2, 2, "Baterias", "Acompanhe o nível de carga da bateria."),
    CLOCK_MEDIUM(4, 2, "Relógio Mundial", "Veja a hora em cidades do mundo todo."),
    CALENDAR_MEDIUM(4, 2, "Calendário", "Veja o dia de hoje e o mês atual."),
}

sealed interface HomeItem {
    val id: String
    val spanX: Int get() = 1
    val spanY: Int get() = 1
}

data class AppItem(val appKey: String) : HomeItem {
    override val id: String get() = "app:$appKey"
}

data class FolderItem(override val id: String, val name: String, val apps: List<String>) : HomeItem

data class WidgetItem(override val id: String, val kind: WidgetKind) : HomeItem {
    override val spanX: Int get() = kind.spanX
    override val spanY: Int get() = kind.spanY
}

/** Empty slot shown where the dragged item would land. */
data class Placeholder(override val spanX: Int, override val spanY: Int) : HomeItem {
    override val id: String get() = ID

    companion object {
        const val ID = "__placeholder__"
    }
}

const val COLS = 4
const val ROWS = 6

data class Placed(val item: HomeItem, val col: Int, val row: Int)

class PackResult(val placed: List<Placed>, val overflow: List<HomeItem>)

/**
 * Lays items out row by row on a 4x6 grid, like the iPhone home screen.
 * Items that no longer fit (and everything after them) overflow to the next page.
 */
fun pack(items: List<HomeItem>, cols: Int = COLS, rows: Int = ROWS): PackResult {
    val occ = Array(rows) { BooleanArray(cols) }
    val placed = ArrayList<Placed>(items.size)
    val overflow = ArrayList<HomeItem>()
    var full = false
    for (item in items) {
        if (full) {
            overflow += item
            continue
        }
        val sx = item.spanX.coerceAtMost(cols)
        val sy = item.spanY.coerceAtMost(rows)
        var spotR = -1
        var spotC = -1
        search@ for (r in 0..rows - sy) {
            for (c in 0..cols - sx) {
                var ok = true
                check@ for (rr in r until r + sy) {
                    for (cc in c until c + sx) {
                        if (occ[rr][cc]) {
                            ok = false
                            break@check
                        }
                    }
                }
                if (ok) {
                    spotR = r
                    spotC = c
                    break@search
                }
            }
        }
        if (spotR < 0) {
            full = true
            overflow += item
            continue
        }
        for (rr in spotR until spotR + sy) for (cc in spotC until spotC + sx) occ[rr][cc] = true
        placed += Placed(item, spotC, spotR)
    }
    return PackResult(placed, overflow)
}
