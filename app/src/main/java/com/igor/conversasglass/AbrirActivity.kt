package com.igor.conversasglass

import android.app.Activity
import android.os.Bundle

/** Trampolim invisível: abre a conversa ou o discador a partir dos widgets. */
class AbrirActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        val key = intent.getStringExtra("key")
        val acao = intent.getStringExtra("acao") ?: intent.action
        val wid = intent.getIntExtra("wid", -1)
        runCatching {
            if (key != null) {
                if (acao == "ligar") Store.ligar(this, key, wid) else Store.abrirWidget(this, key, wid)
            }
        }
        finish()
    }
}
