package com.vybe.player

/** Tema pronto: um conjunto de cores. Depois de escolher, ainda da para mudar cada cor em Config. */
data class Theme(
    val name: String,
    val accent: Long,
    val onAccent: Long,
    val cmd: Long,
    val bg: Long,
    val surface: Long,
    val text: Long,
    val dim: Long,
)

val THEMES = listOf(
    Theme("Escuro", 0xFF1ED760, 0xFF000000, 0xFFB3B3B3, 0xFF0E0E0E, 0xFF181818, 0xFFFFFFFF, 0xFFB3B3B3),
    Theme("Neon", 0xFFFF2BD6, 0xFF000000, 0xFF00F0FF, 0xFF0A0014, 0xFF170A2B, 0xFFF5E9FF, 0xFFB79AD6),
    Theme("Claro", 0xFF00A044, 0xFFFFFFFF, 0xFF555555, 0xFFF5F5F5, 0xFFFFFFFF, 0xFF111111, 0xFF666666),
    Theme("Oceano", 0xFF29B6F6, 0xFF001B2E, 0xFF80DEEA, 0xFF06141F, 0xFF0D2233, 0xFFEAF6FF, 0xFF8FB3C9),
    Theme("Pôr do sol", 0xFFFF7A45, 0xFF1A0B00, 0xFFFFC38A, 0xFF1A0F14, 0xFF2A1720, 0xFFFFF1E8, 0xFFD9A99A),
)
