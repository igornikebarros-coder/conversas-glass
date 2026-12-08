package com.igor.conversasglass

/** Variações Liquid Glass. Cores em ARGB hex. */
data class Tema(
    val id: String, val nome: String,
    val bgA: Long, val bgB: Long,          // gradiente do vidro (widget e cartões)
    val fundo: List<Long>,                  // fundo do app
    val blobs: List<Long>,                  // manchas desfocadas atrás do vidro
    val texto: Long, val sub: Long,
    val interno: Long, val botao: Long, val badge: Long, val badgeTexto: Long,
    val borda: Long, val brilho: Long, val claro: Boolean,
)

object Temas {
    val todos = listOf(
        Tema("claro", "Vidro claro", 0xD9FFFFFF, 0xA6EEF2F8, listOf(0xFFDCE6F5, 0xFFF5E9F0), listOf(0xFF8FB8FF, 0xFFFFB3C7, 0xFFB5F0E0),
            0xFF15181F, 0xFF5B6372, 0x80FFFFFF, 0x99FFFFFF, 0xFF15181F, 0xFFFFFFFF, 0xFFFFFFFF, 0x66FFFFFF, true),
        Tema("preto", "Preto degradê", 0xEB050505, 0xD12E2E34, listOf(0xFF000000, 0xFF1C1C22), listOf(0xFF3A3A48, 0xFF262630, 0xFF4A4A55),
            0xFFFFFFFF, 0xB3FFFFFF, 0x1FFFFFFF, 0x26FFFFFF, 0xE6FFFFFF, 0xFF000000, 0x40FFFFFF, 0x24FFFFFF, false),
        Tema("grafite", "Grafite", 0xEB3D3A35, 0xD92A2825, listOf(0xFF2A2622, 0xFF4A3B30), listOf(0xFFC9794A, 0xFF6F7D8C, 0xFFE0A76B),
            0xFFFFFFFF, 0xB3FFFFFF, 0x1AFFFFFF, 0x24FFFFFF, 0x33FFFFFF, 0xFFFFFFFF, 0x33FFFFFF, 0x1FFFFFFF, false),
        Tema("azul", "Azul oceano", 0xE00B3D91, 0xB81E88E5, listOf(0xFF061A40, 0xFF0B3D91), listOf(0xFF1E88E5, 0xFF00BCD4, 0xFF3949AB),
            0xFFFFFFFF, 0xBFFFFFFF, 0x24FFFFFF, 0x2EFFFFFF, 0xFFFFFFFF, 0xFF0B3D91, 0x4DFFFFFF, 0x2EFFFFFF, false),
        Tema("aurora", "Aurora roxo e rosa", 0xE05B21B6, 0xB8DB2777, listOf(0xFF1E0B3A, 0xFF4A1060), listOf(0xFF8B5CF6, 0xFFEC4899, 0xFF6366F1),
            0xFFFFFFFF, 0xBFFFFFFF, 0x24FFFFFF, 0x2EFFFFFF, 0xFFFFFFFF, 0xFF7E22CE, 0x4DFFFFFF, 0x2EFFFFFF, false),
        Tema("verde", "Esmeralda", 0xE0064E3B, 0xB810B981, listOf(0xFF02201A, 0xFF064E3B), listOf(0xFF10B981, 0xFF34D399, 0xFF0EA5E9),
            0xFFFFFFFF, 0xBFFFFFFF, 0x24FFFFFF, 0x2EFFFFFF, 0xFFFFFFFF, 0xFF065F46, 0x4DFFFFFF, 0x2EFFFFFF, false),
        Tema("ambar", "Âmbar", 0xEB1C1917, 0xC7B45309, listOf(0xFF140D08, 0xFF3D2410), listOf(0xFFF59E0B, 0xFFB45309, 0xFFEF4444),
            0xFFFFFFFF, 0xBFFFFFFF, 0x1FFFFFFF, 0x29FFFFFF, 0xFFFBBF24, 0xFF1C1917, 0x40FFFFFF, 0x24FFFFFF, false),
        Tema("pretoborda", "Preto borda", 0xFF000000, 0xFF0A0A0A, listOf(0xFF000000, 0xFF000000), listOf(0xFF000000, 0xFF000000, 0xFF000000),
            0xFFFFFFFF, 0xFFB8B8B8, 0x0DFFFFFF, 0x1AFFFFFF, 0xFFFFFFFF, 0xFF000000, 0x80D9D9D9, 0x0AFFFFFF, false),
    )
    fun porId(id: String?) = todos.firstOrNull { it.id == id } ?: todos[1]
}
