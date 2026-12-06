package com.jarvis.assistant.ui

/** Ações que dependem da tela principal do Android (permissões, seletor de pastas e arquivos). */
class Hooks(
    val permissions: () -> Unit,
    val startListening: () -> Unit,
    val pickVault: () -> Unit,
    val exportMemory: () -> Unit,
    val importMemory: () -> Unit,
)
