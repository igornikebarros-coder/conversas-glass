package com.igor.conversasglass

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Escolhe qual conversa o widget "Contato" mostra. */
class ConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        val wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        fun escolher(key: String) {
            Store.setWidgetAlvo(this, wid, key)
            Widgets.atualizarTodos(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
            finish()
        }
        fun escolherContato(c: Contato) {
            Store.setWidgetContato(this, wid, c)
            escolher(Store.PREFIXO_CONTATO + c.chave)
        }
        enableEdgeToEdge()
        setContent {
            val t = Temas.porId(Store.tema.collectAsState().value)
            val lista by Store.conversas.collectAsState()
            var perm by remember { mutableStateOf(Contatos.temPermissao(this)) }
            val pedir = PedirContatos(t) { Contatos.invalidar(); perm = Contatos.temPermissao(this) }
            var busca by remember { mutableStateOf("") }
            val itens = lembrarItensContato()
            val q = Contatos.normalizar(busca)
            val contatos = itens.filter { it.contato != null && (q.isEmpty() || Contatos.normalizar(it.nome).contains(q)) }
            val convs = lista.filter { q.isEmpty() || Contatos.normalizar(it.nome).contains(q) }
            MaterialTheme(colorScheme = if (t.claro) lightColorScheme() else darkColorScheme()) {
                FundoGlass(t) {
                    LazyColumn(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
                        item {
                            Text("Qual conversa mostrar?", color = cor(t.texto), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                        }
                        item {
                            Glass(t, Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { escolher(Store.RECENTE) }) {
                                Column(Modifier.padding(18.dp)) {
                                    Text("Mais recente", color = cor(t.texto), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Acompanha automaticamente a última conversa que chegou", color = cor(t.sub), fontSize = 13.sp)
                                }
                            }
                        }
                        item { CampoBusca(t, busca, "Buscar conversa ou contato", { busca = it }) }
                        if (convs.isNotEmpty()) {
                            item { Secao(t, "CONVERSAS") }
                            items(convs, key = { it.key }) { c -> Cartao(t, c, { escolher(c.key) }) }
                        }
                        item { Secao(t, "CONTATOS DA AGENDA") }
                        if (!perm) item {
                            Aviso(t, "Permita o acesso aos contatos para escolher alguém da agenda, mesmo antes de chegar mensagem.",
                                "Permitir contatos", pedir)
                        } else if (contatos.isEmpty()) item {
                            Aviso(t, if (busca.isEmpty()) "Nenhum contato na agenda." else "Nenhum contato com \"$busca\".")
                        }
                        items(contatos, key = { it.chave }) { it -> LinhaContato(t, it, false, false) { escolherContato(it.contato!!) } }
                        if (convs.isEmpty() && busca.isEmpty()) item {
                            Text("Nenhuma conversa salva ainda. Escolha \"Mais recente\" ou um contato da agenda.",
                                color = cor(t.sub), modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
