package com.sodo.filemanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sodo.filemanager.data.Screen
import com.sodo.filemanager.ui.FileManagerViewModel
import com.sodo.filemanager.ui.theme.SeedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: FileManagerViewModel) {
    val prefs by vm.prefs.collectAsState()
    var rootDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات") },
                navigationIcon = {
                    IconButton(onClick = { vm.navigate(Screen.BROWSER) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "المظهر",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = prefs.darkTheme == null,
                    onClick = { vm.setDarkTheme(null) },
                    label = { Text("تلقائي") },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = prefs.darkTheme == false,
                    onClick = { vm.setDarkTheme(false) },
                    label = { Text("فاتح") },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = prefs.darkTheme == true,
                    onClick = { vm.setDarkTheme(true) },
                    label = { Text("داكن") },
                    modifier = Modifier.weight(1f),
                )
            }

            FilterChip(
                selected = prefs.seedColor == 0L,
                onClick = { vm.setSeedColor(0L) },
                label = { Text("Material You (ديناميكي)") },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "يتوفر على أندرويد 12+ ويأخذ ألوان خلفية النظام",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                Text("لون التمييز", style = MaterialTheme.typography.titleSmall)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SeedColors.forEach { (_, seed) ->
                    ColorDot(
                        seed = seed,
                        selected = prefs.seedColor == seed,
                        onClick = { vm.setSeedColor(seed) },
                    )
                }
            }

            HorizontalDivider()

            SwitchRow(
                title = "إظهار الملفات المخفية",
                subtitle = "الملفات والمجلدات التي تبدأ بنقطة",
                checked = prefs.showHidden,
                onCheckedChange = vm::setShowHidden,
            )
            SwitchRow(
                title = "عرض شبكي",
                subtitle = "شبكة أيقونات بدل قائمة التفاصيل",
                checked = prefs.grid,
                onCheckedChange = vm::setGrid,
            )

            HorizontalDivider()

            SwitchRow(
                title = "وضع الروت (اختياري)",
                subtitle = when {
                    vm.rootGranted -> "ممنوح — يمكن تصفح ملفات النظام المحمية"
                    prefs.rootEnabled -> "بانتظار منح الصلاحية من مدير Superuser"
                    else -> "لمنح الوصول إلى /data و /system وجميع الملفات"
                },
                checked = prefs.rootEnabled,
                onCheckedChange = { checked ->
                    if (checked) rootDialog = true else vm.setRootEnabled(false)
                },
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("سلة المحذوفات", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "استرجع العناصر المحذوفة أو أفرغ السلة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { vm.navigate(Screen.TRASH) }) {
                    Text("فتح")
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Sodo File Manager — الإصدار 1.1.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (rootDialog) {
        AlertDialog(
            onDismissRequest = { rootDialog = false },
            title = { Text("تفعيل وضع الروت") },
            text = {
                Text(
                    "سيطلب التطبيق صلاحية Superuser من مدير الروت (مثل Magisk). " +
                        "تُستخدم فقط لتصفح وتعديل ملفات النظام المحمية، ويمكنك تعطيلها في أي وقت."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    rootDialog = false
                    vm.setRootEnabled(true)
                }) {
                    Text("متابعة")
                }
            },
            dismissButton = {
                TextButton(onClick = { rootDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ColorDot(seed: Long, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(seed))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "محدد",
                tint = Color.White,
            )
        }
    }
}
