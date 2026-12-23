package com.josyrus.openpos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.josyrus.openpos.R
import com.josyrus.openpos.ui.theme.PosSurface

/** Diálogo con el estilo de la app: el contenido se desliza si no cabe. [confirm] null = solo cerrar; [cancel] false = solo confirmar. */
@Composable
fun PosDialog(title: String, onDismiss: () -> Unit, confirm: String? = null, enabled: Boolean = true, kind: Kind = Kind.Primary,
              onConfirm: () -> Unit = {}, cancel: Boolean = true, content: @Composable () -> Unit) =
    AlertDialog(onDismissRequest = onDismiss, containerColor = PosSurface, title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } },
        confirmButton = { HideNavigationBar(); if (confirm != null) PosButton(confirm, kind, enabled = enabled, onClick = onConfirm) },
        dismissButton = { if (cancel) TextButton(onClick = onDismiss) { Text(stringResource(if (confirm == null) R.string.sell_close else R.string.common_cancel)) } })

/** ¿Seguro? Para lo que no se puede deshacer. */
@Composable
fun ConfirmDialog(text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    PosDialog(confirm, onDismiss, confirm, kind = Kind.Danger, onConfirm = onConfirm) { Text(text) }
