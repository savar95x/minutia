package dev.savar.minutia

import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.savar.kit.KitRowIcon
import kotlinx.coroutines.launch

private val CATEGORIES = listOf(
    "Sans" to "Sans Serif",
    "Serif" to "Serif",
    "Display" to "Display",
    "Mono" to "Monospace",
    "Handwriting" to "Handwriting",
)

/** Name shown for a widget font (Font page rows and the home list). */
fun fontLabel(f: FontSpec): String = when (f.source) {
    FontSource.SYSTEM -> FontManager.systemFamilies.firstOrNull { it.first == f.systemFamily }?.second ?: "System"
    FontSource.GOOGLE -> f.googleFamily.ifBlank { "Google Fonts" }
    FontSource.FILE -> "Font file"
}

/** Font page row: the current font, named in its own typeface. Opens the picker page. */
@Composable
fun WidgetFontRow(spec: FontSpec, fontVersion: Int, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val family = remember(spec, fontVersion) { runCatching { FontFamily(FontManager.typeface(ctx, spec.copy(weight = 400))) }.getOrNull() }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { KitRowIcon(Icons.Rounded.FontDownload) },
        headlineContent = {
            Text(fontLabel(spec), style = MaterialTheme.typography.titleLarge, fontFamily = family, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(
                when (spec.source) {
                    FontSource.SYSTEM -> "On this phone"
                    FontSource.GOOGLE -> "Google Fonts"
                    FontSource.FILE -> "From a file"
                },
            )
        },
        trailingContent = {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/**
 * The widget font picker page: search + categories, then (when not searching) Saved (starred), Recent (last 5),
 * Suggested, fonts on this phone, and every Google Font. Each row previews "12:45" in its font; tapping one
 * downloads it if needed and applies it right away (the pinned preview above shows the result).
 * [keep] = other families in use, never pruned from disk.
 */
@Composable
fun WidgetFontPicker(
    spec: FontSpec,
    keep: List<String>,
    onApply: (FontSpec) -> Unit,
    onFontLoaded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val current by rememberUpdatedState(spec)
    val apply by rememberUpdatedState(onApply)
    val loaded by rememberUpdatedState(onFontLoaded)
    val keepNow by rememberUpdatedState(keep)
    val families by produceState(FontManager.cachedFamilies(ctx)) {
        FontManager.loadCatalogue(ctx)
        value = FontManager.cachedFamilies(ctx)
    }
    val categoryOf = remember(families) { families.associate { it.name.lowercase() to it.category } }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(FontManager.savedFonts(ctx)) }
    var recents by remember { mutableStateOf(FontManager.recentFonts(ctx)) }
    var loading by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun applied(f: FontSpec) {
        apply(f)
        loaded()
        FontManager.pruneDownloads(ctx, keepNow + f.googleFamily)
    }

    fun pickGoogle(name: String) {
        if (loading != null) return
        loading = name
        error = null
        scope.launch {
            FontManager.downloadGoogleFont(ctx, name, current.weight)
                .onSuccess { fam ->
                    FontManager.addRecent(ctx, fam)
                    recents = FontManager.recentFonts(ctx)
                    applied(current.copy(source = FontSource.GOOGLE, googleFamily = fam))
                }
                .onFailure { error = "Couldn't download $name" }
            loading = null
        }
    }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            FontManager.importLocalFont(ctx, uri)
                .onSuccess { applied(current.copy(source = FontSource.FILE, localFontFile = it)) }
                .onFailure { error = it.message ?: "Not a font file" }
        }
    }

    fun toggleSave(name: String) {
        FontManager.toggleSaved(ctx, name)
        saved = FontManager.savedFonts(ctx)
    }

    val q = query.trim().lowercase().replace(" ", "")
    val browsing = q.isEmpty() && category == null
    val shown = remember(families, q, category) {
        families.filter { f ->
            (category == null || f.category == category) && (q.isEmpty() || f.name.lowercase().replace(" ", "").contains(q))
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(q, category) { listState.scrollToItem(0) }

    fun isCurrent(name: String) = spec.source == FontSource.GOOGLE && spec.googleFamily.equals(name, ignoreCase = true)
    fun isSaved(name: String) = saved.any { it.equals(name, ignoreCase = true) }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search ${if (families.isEmpty()) "" else "${families.size} "}Google Fonts") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") }) }
            items(CATEGORIES) { (label, value) ->
                FilterChip(
                    selected = category == value,
                    onClick = { category = if (category == value) null else value },
                    label = { Text(label) },
                )
            }
        }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.error, modifier = Modifier.padding(horizontal = 24.dp))
        }
        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            @Composable
            fun FontItem(name: String) = GoogleFontRow(
                name = name,
                caption = categoryOf[name.lowercase()].orEmpty(),
                selected = isCurrent(name),
                saved = isSaved(name),
                loading = loading.equals(name, ignoreCase = true),
                onClick = { pickGoogle(name) },
                onToggleSave = { toggleSave(name) },
            )

            if (browsing) {
                if (saved.isNotEmpty()) {
                    item(key = "h:saved") { Header("Saved") }
                    items(saved, key = { "s:$it" }) { FontItem(it) }
                }
                val recent = recents.filterNot { isSaved(it) }.take(5)
                if (recent.isNotEmpty()) {
                    item(key = "h:recent") { Header("Recent") }
                    items(recent, key = { "r:$it" }) { FontItem(it) }
                }
                item(key = "h:suggested") { Header("Suggested") }
                items(FontManager.googleSuggestions, key = { "g:$it" }) { FontItem(it) }

                item(key = "h:phone") { Header("On this phone") }
                items(FontManager.systemFamilies, key = { "p:${it.first}" }) { (fam, label) ->
                    val tf = remember(fam) { FontFamily(Typeface.create(fam, Typeface.NORMAL)) }
                    PickerRow(
                        name = label, caption = "", family = tf,
                        selected = spec.source == FontSource.SYSTEM && spec.systemFamily == fam,
                        onClick = { applied(current.copy(source = FontSource.SYSTEM, systemFamily = fam)) },
                    )
                }
                item(key = "p:file") {
                    ListItem(
                        modifier = Modifier.clickable { pickFile.launch(arrayOf("*/*")) },
                        leadingContent = { Icon(Icons.Rounded.UploadFile, null) },
                        headlineContent = { Text(if (spec.localFontFile.isEmpty()) "Font file" else "Change font file") },
                        supportingContent = { Text(".ttf or .otf") },
                        trailingContent = if (spec.source == FontSource.FILE) {
                            { Icon(Icons.Rounded.Check, "Selected", tint = scheme.primary) }
                        } else null,
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                item(key = "h:all") { Header("All fonts") }
            }
            when {
                families.isEmpty() -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                    }
                }
                shown.isEmpty() -> item(key = "none") {
                    Text("No font matches “${query.trim()}”", color = scheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                }
                else -> items(shown, key = { "a:${it.name}" }) { FontItem(it.name) }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun GoogleFontRow(
    name: String,
    caption: String,
    selected: Boolean,
    saved: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val ctx = LocalContext.current
    val tf by produceState<Typeface?>(null, name) { value = FontManager.previewTypeface(ctx, name) }
    val family = remember(tf) { tf?.let { FontFamily(it) } }
    PickerRow(name, caption, family, selected, onClick, loading) {
        IconButton(onClick = onToggleSave) {
            Icon(
                if (saved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (saved) "Remove from saved" else "Save",
                tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PickerRow(
    name: String,
    caption: String,
    family: FontFamily?,
    selected: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = family,
                color = if (selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (caption.isNotEmpty()) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            FontManager.PREVIEW_TEXT,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = family,
            color = if (selected) scheme.primary else scheme.onSurface,
        )
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            when {
                loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                selected -> Icon(Icons.Rounded.Check, "Selected", Modifier.size(22.dp), tint = scheme.primary)
            }
        }
        trailing()
    }
}
