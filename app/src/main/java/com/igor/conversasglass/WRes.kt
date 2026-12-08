package com.igor.conversasglass

object WRes {
    fun bg(id: String) = when (id) {
        "claro" -> R.drawable.wg_bg_claro
        "preto" -> R.drawable.wg_bg_preto
        "grafite" -> R.drawable.wg_bg_grafite
        "azul" -> R.drawable.wg_bg_azul
        "aurora" -> R.drawable.wg_bg_aurora
        "verde" -> R.drawable.wg_bg_verde
        "ambar" -> R.drawable.wg_bg_ambar
        "pretoborda" -> R.drawable.wg_bg_pretoborda
        else -> R.drawable.wg_bg_preto
    }
    fun interno(id: String) = when (id) {
        "claro" -> R.drawable.wg_in_claro
        "preto" -> R.drawable.wg_in_preto
        "grafite" -> R.drawable.wg_in_grafite
        "azul" -> R.drawable.wg_in_azul
        "aurora" -> R.drawable.wg_in_aurora
        "verde" -> R.drawable.wg_in_verde
        "ambar" -> R.drawable.wg_in_ambar
        "pretoborda" -> R.drawable.wg_in_pretoborda
        else -> R.drawable.wg_in_preto
    }
    fun btn(id: String) = when (id) {
        "claro" -> R.drawable.wg_btn_claro
        "preto" -> R.drawable.wg_btn_preto
        "grafite" -> R.drawable.wg_btn_grafite
        "azul" -> R.drawable.wg_btn_azul
        "aurora" -> R.drawable.wg_btn_aurora
        "verde" -> R.drawable.wg_btn_verde
        "ambar" -> R.drawable.wg_btn_ambar
        "pretoborda" -> R.drawable.wg_btn_pretoborda
        else -> R.drawable.wg_btn_preto
    }
    fun badge(id: String) = when (id) {
        "claro" -> R.drawable.wg_badge_claro
        "preto" -> R.drawable.wg_badge_preto
        "grafite" -> R.drawable.wg_badge_grafite
        "azul" -> R.drawable.wg_badge_azul
        "aurora" -> R.drawable.wg_badge_aurora
        "verde" -> R.drawable.wg_badge_verde
        "ambar" -> R.drawable.wg_badge_ambar
        "pretoborda" -> R.drawable.wg_badge_pretoborda
        else -> R.drawable.wg_badge_preto
    }
}
