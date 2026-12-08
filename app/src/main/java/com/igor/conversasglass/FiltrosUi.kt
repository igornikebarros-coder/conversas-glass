package com.igor.conversasglass

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CampoBusca(t: Tema, valor: String, dica: String, onChange: (String) -> Unit) {
    Glass(t, Modifier.fillMaxWidth(), 22.dp) {
        OutlinedTextField(
            value = valor, onValueChange = onChange, singleLine = true,
            placeholder = { Text(dica, color = cor(t.sub)) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = cor(t.sub)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = cor(t.texto), unfocusedTextColor = cor(t.texto),
                focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                cursorColor = cor(t.texto),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun OpcaoModo(t: Tema, titulo: String, sub: String, marcado: Boolean, onClick: () -> Unit) {
    Glass(t, Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { onClick() }) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titulo, color = cor(t.texto), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(sub, color = cor(t.sub), fontSize = 12.sp)
            }
            RadioButton(marcado, { onClick() })
        }
    }
}

@Composable
fun Secao(t: Tema, texto: String) {
    Text(texto, color = cor(t.sub), fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp))
}

@Composable
fun Aviso(t: Tema, texto: String, acao: String? = null, onAcao: () -> Unit = {}) {
    Glass(t, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(texto, color = cor(t.sub), fontSize = 14.sp)
            if (acao != null) {
                Spacer(Modifier.height(8.dp))
                Button(onAcao) { Text(acao) }
            }
        }
    }
}

@Composable
fun FotoContato(ctx: Context, c: Contato?, nome: String, tam: Dp) {
    val bmp: Bitmap = remember(c?.id, nome) {
        c?.let { Contatos.foto(ctx, it) }?.let { Store.redondo(it, nome, 120) }
            ?: Store.avatarRedondo(ctx, Conversa("", "", nome, null, "", 0, 0, null, false, false, null), 120)
    }
    Image(bmp.asImageBitmap(), null, Modifier.size(tam).clip(CircleShape))
}

@Composable
fun TelaApps(t: Tema, voltar: () -> Unit) {
    val ctx = LocalContext.current
    Store.revisao.collectAsState().value
    var busca by remember { mutableStateOf("") }
    val instalados by produceState<List<Pair<String, String>>>(emptyList()) {
        value = withContext(Dispatchers.IO) { Store.appsInstalados(ctx) }
    }
    val conversas by Store.conversas.collectAsState()
    val q = Contatos.normalizar(busca)
    val todos = (instalados + conversas.map { it.pkg to Store.appNome(ctx, it.pkg) }).distinctBy { it.first }
        .filter { q.isEmpty() || Contatos.normalizar(it.second).contains(q) || it.first.contains(q) }
    val msg = todos.filter { it.first in Store.mensagensConhecidos }.sortedBy { Store.mensagensConhecidos.indexOf(it.first) }
    val outros = todos.filter { it.first !in Store.mensagensConhecidos }.sortedBy { it.second.lowercase() }
    val modoTodos = Store.appsTodos.value

    CabecalhoFiltro(t, "Apps", "De quais apps mostrar as conversas", voltar)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            OpcaoModo(t, "Todos os apps", "Mostra conversas de qualquer app", modoTodos) { Store.setAppsTodos(ctx, true) }
            Spacer(Modifier.height(8.dp))
            OpcaoModo(t, "Somente os apps marcados", "Só os apps marcados abaixo são lidos", !modoTodos) {
                if (modoTodos) {
                    val ini = Store.appsIniciais(ctx)
                    Store.setAppsTodos(ctx, false)
                    ini.forEach { Store.setAppSel(ctx, it, true) }
                }
            }
            Spacer(Modifier.height(8.dp))
            CampoBusca(t, busca, "Buscar app", { busca = it })
        }
        if (msg.isNotEmpty()) {
            item { Secao(t, "APPS DE MENSAGENS") }
            items(msg, key = { "m" + it.first }) { (p, n) -> LinhaApp(t, p, n, !modoTodos) }
        }
        if (outros.isNotEmpty()) {
            item { Secao(t, "OUTROS APPS") }
            items(outros, key = { "o" + it.first }) { (p, n) -> LinhaApp(t, p, n, !modoTodos) }
        }
        if (todos.isEmpty()) item {
            Aviso(t, if (busca.isEmpty()) "Nenhum app encontrado." else "Nenhum app com \"$busca\".")
        }
    }
}

@Composable
private fun LinhaApp(t: Tema, pkg: String, nome: String, ativo: Boolean) {
    val ctx = LocalContext.current
    val marcado = Store.appSelecionado(ctx, pkg)
    fun alternar() { Store.setAppSel(ctx, pkg, !marcado) }
    Glass(t, Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { alternar() }, 22.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcone(ctx, pkg, 38.dp)
            Spacer(Modifier.width(12.dp))
            Text(nome, color = cor(t.texto), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Checkbox(marcado, { alternar() }, enabled = true)
        }
    }
}

@Composable
fun CabecalhoFiltro(t: Tema, titulo: String, sub: String?, voltar: () -> Unit) {
    Cabecalho(t, titulo, sub, voltar)
}

/** Item da lista de contatos: contato da agenda ou conversa já vista. */
data class ItemContato(val chave: String, val nome: String, val sub: String, val contato: Contato?, val filtro: FiltroContato)

@Composable
fun lembrarItensContato(): List<ItemContato> {
    val ctx = LocalContext.current
    val conversas by Store.conversas.collectAsState()
    val agenda by produceState<List<Contato>>(emptyList(), Contatos.temPermissao(ctx)) {
        value = withContext(Dispatchers.IO) { Contatos.listar(ctx) }
    }
    return remember(agenda, conversas) {
        val itens = agenda.map {
            ItemContato(it.chave, it.nome, it.tels.firstOrNull() ?: "", it, FiltroContato(it.chave, it.nome, it.tels, null))
        }.toMutableList()
        conversas.filter { c -> agenda.none { Contatos.casa(c, it) } }.forEach { c ->
            itens += ItemContato("v" + c.key, c.nome, Store.appNome(ctx, c.pkg), null,
                FiltroContato("v" + c.key, c.nome, listOfNotNull(c.tel), c.key))
        }
        itens
    }
}

@Composable
fun PedirContatos(t: Tema, onResultado: () -> Unit): () -> Unit {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResultado() }
    return { l.launch(Manifest.permission.READ_CONTACTS) }
}

@Composable
fun TelaContatos(t: Tema, voltar: () -> Unit) {
    val ctx = LocalContext.current
    Store.revisao.collectAsState().value
    var perm by remember { mutableStateOf(Contatos.temPermissao(ctx)) }
    val pedir = PedirContatos(t) { Contatos.invalidar(); perm = Contatos.temPermissao(ctx) }
    var busca by remember { mutableStateOf("") }
    val itens = lembrarItensContato()
    val sel = Store.contatosSel.value
    val q = Contatos.normalizar(busca)
    val lista = itens.filter { q.isEmpty() || Contatos.normalizar(it.nome).contains(q) || (q.any { d -> d.isDigit() } && it.sub.filter { d -> d.isDigit() }.contains(q)) }
    val soSel = Store.contatosSoSel.value

    CabecalhoFiltro(t, "Contatos", "Quais contatos ou conversas aparecem", voltar)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            OpcaoModo(t, "Todos os contatos", "Mostra todas as conversas", !soSel) { Store.setContatosSoSel(ctx, false) }
            Spacer(Modifier.height(8.dp))
            OpcaoModo(t, "Somente os selecionados", if (sel.isEmpty()) "Marque abaixo quem você quer ver" else "${sel.size} selecionado(s)", soSel) {
                Store.setContatosSoSel(ctx, true)
            }
            Spacer(Modifier.height(8.dp))
            if (!perm) {
                Aviso(t, "Permita o acesso aos contatos para escolher pessoas da sua agenda. As conversas que já chegaram aparecem abaixo.",
                    "Permitir contatos", pedir)
                Spacer(Modifier.height(8.dp))
            }
            CampoBusca(t, busca, "Buscar contato", { busca = it })
        }
        // selecionados que não estão na lista (ex.: contato apagado)
        val extras = sel.filter { s -> itens.none { it.chave == s.chave } }
        items(extras, key = { "x" + it.chave }) { f ->
            LinhaContato(t, ItemContato(f.chave, f.nome, f.tels.firstOrNull() ?: "", null, f), true, true)
        }
        items(lista, key = { it.chave }) { it -> LinhaContato(t, it, sel.any { s -> s.chave == it.chave }, true) }
        if (lista.isEmpty() && extras.isEmpty()) item {
            Aviso(t, when {
                busca.isNotEmpty() -> "Nenhum contato com \"$busca\"."
                !perm -> "Nenhum contato para mostrar. Toque em \"Permitir contatos\" acima, ou aguarde chegar uma mensagem."
                else -> "Sua agenda está vazia. As conversas aparecerão aqui quando chegarem mensagens."
            })
        }
    }
}

@Composable
fun LinhaContato(t: Tema, it: ItemContato, marcado: Boolean, caixa: Boolean, onClick: () -> Unit = {}) {
    val ctx = LocalContext.current
    fun acao() { if (caixa) Store.setContatoSel(ctx, it.filtro, !marcado) else onClick() }
    Glass(t, Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { acao() }, 22.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FotoContato(ctx, it.contato, it.nome, 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(it.nome, color = cor(t.texto), fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (it.sub.isNotBlank()) Text(it.sub, color = cor(t.sub), fontSize = 12.sp, maxLines = 1)
            }
            if (caixa) Checkbox(marcado, { acao() })
        }
    }
}
