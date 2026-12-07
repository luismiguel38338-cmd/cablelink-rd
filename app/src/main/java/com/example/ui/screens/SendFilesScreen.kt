package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.ConnectionUiState
import com.example.model.FileCategory
import com.example.model.TransferCandidate
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Pantalla 5 · ENVIAR ARCHIVOS
 * Categorías (Fotos, Videos, Música, Documentos, Carpetas), selector moderno sin permisos invasivos,
 * selección múltiple, tamaño total y botón PASAR AHORA.
 */
@Composable
fun SendFilesScreen(
    connectionState: ConnectionUiState,
    activeCategory: FileCategory,
    candidates: List<TransferCandidate>,
    searchQuery: String,
    onCategorySelected: (FileCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPickedUris: (List<Uri>, FileCategory) -> Unit,
    onPickedFolderTree: (Uri?) -> Unit,
    onToggleCandidate: (String) -> Unit,
    onToggleSelectAllInCategory: (FileCategory) -> Unit,
    onOpenGamesAndApps: () -> Unit,
    onStartTransfer: () -> Unit,
    onBack: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    var showSearch by remember { mutableStateOf(false) }
    var showNoCableDialog by remember { mutableStateOf(false) }

    // Selectores modernos de Android (Photo Picker + SAF) sin requerir permisos amplios
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 100)
    ) { uris ->
        onPickedUris(uris, FileCategory.FOTOS)
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        onPickedUris(uris, FileCategory.VIDEOS)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        onPickedUris(uris, FileCategory.MUSICA)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        onPickedUris(uris, FileCategory.DOCUMENTOS)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        onPickedFolderTree(treeUri)
    }

    fun launchPickerFor(category: FileCategory) {
        when (category) {
            FileCategory.FOTOS -> photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            FileCategory.VIDEOS -> videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
            FileCategory.MUSICA -> audioPickerLauncher.launch(arrayOf("audio/*"))
            FileCategory.DOCUMENTOS -> documentPickerLauncher.launch(arrayOf("*/*"))
            FileCategory.CARPETAS -> folderPickerLauncher.launch(null)
        }
    }

    val filteredByCategory = remember(candidates, activeCategory, searchQuery) {
        candidates.filter { item ->
            item.category == activeCategory &&
                (searchQuery.isBlank() || item.name.contains(searchQuery, ignoreCase = true))
        }
    }

    val selectedCandidates = remember(candidates) { candidates.filter { it.selected } }
    val selectedTotalBytes = remember(selectedCandidates) { selectedCandidates.sumOf { it.sizeBytes } }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "ENVIAR ARCHIVOS",
                    onBack = onBack,
                    onOpenSettings = onOpenSettings,
                    actions = {
                        IconButton(
                            onClick = { showSearch = !showSearch },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Buscar archivos",
                                tint = TextPrimary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    color = NavySurface,
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedCandidates.size} elementos",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = formatBytes(selectedTotalBytes),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = CyanAccent
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        GradientPrimaryButton(
                            text = "PASAR AHORA",
                            enabled = selectedCandidates.isNotEmpty(),
                            onClick = {
                                if (connectionState.isDataChannelReady) {
                                    onStartTransfer()
                                } else {
                                    showNoCableDialog = true
                                }
                            },
                            height = 48.dp,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .width(180.dp)
                                .testTag("send_files_pass_now_button")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                if (showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Buscar por nombre...", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = NavyBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }

                // Fila de 5 categorías principales del PDF
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(FileCategory.entries) { category ->
                        val isActive = category == activeCategory
                        CategorySquareChip(
                            label = category.label,
                            icon = categoryIcon(category),
                            selected = isActive,
                            onClick = { onCategorySelected(category) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Encabezado de categoría + acciones de selección rápida y salto a Juegos/Apps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${activeCategory.label} · ${filteredByCategory.size} elementos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (filteredByCategory.isNotEmpty()) {
                            TextButton(onClick = { onToggleSelectAllInCategory(activeCategory) }) {
                                Text("Todo", color = CyanAccent)
                            }
                        }
                        TextButton(onClick = onOpenGamesAndApps) {
                            Text("Juegos y Apps", color = ElectricBlue)
                        }
                    }
                }

                // Botón siempre accesible para añadir elementos del sistema
                OutlinedButton(
                    onClick = { launchPickerFor(activeCategory) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_media_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = CyanAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = pickerButtonLabel(activeCategory),
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredByCategory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(activeCategory),
                                contentDescription = null,
                                tint = NavyBorder,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Aún no hay ${activeCategory.label.lowercase()} seleccionados",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Toca el botón superior para elegir elementos con el selector oficial de Android. Todo llegará a la carpeta CableLink del otro teléfono.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (activeCategory == FileCategory.FOTOS || activeCategory == FileCategory.VIDEOS) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredByCategory, key = { it.id }) { item ->
                            MediaGridTile(
                                item = item,
                                onToggle = { onToggleCandidate(item.id) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredByCategory, key = { it.id }) { item ->
                            FileListRow(
                                item = item,
                                onToggle = { onToggleCandidate(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoCableDialog) {
        AlertDialog(
            onDismissRequest = { showNoCableDialog = false },
            containerColor = NavySurface,
            title = {
                Text("Cable USB no conectado", color = TextPrimary)
            },
            text = {
                Text(
                    "Para enviar tus archivos a velocidad real por cable, conecta ambos teléfonos con un cable USB-C / OTG y confirma el enlace en la pantalla Inicio o Conectado.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showNoCableDialog = false }) {
                    Text("Entendido", color = CyanAccent)
                }
            }
        )
    }
}

@Composable
private fun CategorySquareChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgBrush = if (selected) {
        Brush.verticalGradient(listOf(ElectricBlue, Color(0xFF1549B8)))
    } else {
        Brush.verticalGradient(listOf(NavySurface, NavySurface))
    }

    Surface(
        modifier = Modifier
            .width(78.dp)
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (selected) CyanAccent else NavyBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) TextPrimary else CyanAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MediaGridTile(
    item: TransferCandidate,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .aspectRatio(0.82f)
            .clip(RoundedCornerShape(14.dp))
            .background(NavySurfaceElevated)
            .clickable(onClick = onToggle)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(Uri.parse(item.uriString))
                .size(320)
                .crossfade(true)
                .build(),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Etiqueta inferior de tamaño
        Surface(
            color = NavyDeep.copy(alpha = 0.78f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Indicador circular de selección múltiple
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (item.selected) ElectricBlue else NavyDeep.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            if (item.selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Seleccionado",
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun FileListRow(
    item: TransferCandidate,
    onToggle: () -> Unit
) {
    NavyCard(
        highlighted = item.selected,
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElectricBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = null,
                    tint = CyanAccent
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildString {
                    append(formatBytes(item.sizeBytes))
                    if (item.relativeSubPath.isNotEmpty()) {
                        append(" · ")
                        append(item.relativeSubPath)
                    }
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (item.selected) ElectricBlue else NavySurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Seleccionado",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.FOTOS -> Icons.Rounded.Image
    FileCategory.VIDEOS -> Icons.Rounded.VideoLibrary
    FileCategory.MUSICA -> Icons.Rounded.AudioFile
    FileCategory.DOCUMENTOS -> Icons.Rounded.Description
    FileCategory.CARPETAS -> Icons.Rounded.Folder
}

private fun pickerButtonLabel(category: FileCategory): String = when (category) {
    FileCategory.FOTOS -> "Elegir fotos de la galería"
    FileCategory.VIDEOS -> "Elegir videos de la galería"
    FileCategory.MUSICA -> "Elegir archivos de música"
    FileCategory.DOCUMENTOS -> "Elegir documentos o archivos"
    FileCategory.CARPETAS -> "Elegir carpeta completa"
}
