package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun FirebaseSetupScreen(
    onContinueOffline: () -> Unit = {},
) {
    val context = LocalContext.current
    val packageName = remember(context) { context.packageName }
    val configResourceAvailable = remember(context) {
        context.resources.getIdentifier(
            "firebase_database_url",
            "string",
            packageName,
        ) != 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "التطبيق يحتاج إلى إعداد",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (configResourceAvailable) {
                    "تم العثور على إعداد المشروع جزئيًا، لكن لا يمكن تشغيل Firebase حاليًا. راجع رقم الحزمة وقاعدة البيانات وإعادة بناء التطبيق."
                } else {
                    "لم يتم العثور على إعداد Firebase. أضِف ملف إعداد المشروع ثم أنشئ نسخة APK جديدة لتفعيل تسجيل الدخول والمزامنة."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SetupStep(
                        icon = Icons.Rounded.FolderOpen,
                        title = "أضف ملف الإعداد",
                        detail = "نزّل google-services.json من إعدادات مشروع Firebase وضعه داخل مجلد app/ بجانب app/build.gradle.kts.",
                    )
                    SetupStep(
                        icon = Icons.Rounded.Key,
                        title = "فعّل الخدمات المطلوبة",
                        detail = "استخدم رقم الحزمة com.aistudio.relaypulse.vqnmzk، وفعّل Google ضمن Firebase Authentication وأنشئ قاعدة Cloud Firestore.",
                    )
                    SetupStep(
                        icon = Icons.Rounded.Security,
                        title = "أعِد بناء التطبيق",
                        detail = "شغّل ./gradlew :app:assembleDebug وثبّت ملف app-debug.apk الناتج. لا تضع مفاتيح خاصة داخل التطبيق.",
                    )
                    SetupStep(
                        icon = Icons.Rounded.Security,
                        title = "تسجيل دخول Google",
                        detail = "لنسخة APK المنشورة، أضف بصمة SHA-1 لمفتاح التوقيع إلى إعدادات تطبيق Android في Firebase، ثم نزّل google-services.json المحدّث.",
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = onContinueOffline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("المتابعة بدون حساب وتصفح النسخة المحلية")
            }
        }
    }
}

@Composable
private fun SetupStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
