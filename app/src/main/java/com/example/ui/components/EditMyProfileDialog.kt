package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.YouthUser
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.WarmGold

@Composable
fun EditMyProfileDialog(
    user: YouthUser,
    onSave: (
        fullName: String,
        phone: String,
        currentPin: String,
        newPin: String,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTextColor = if (isDark) BrightGold else MidnightTeal

    var fullName by remember(user.id) { mutableStateOf(user.fullName) }
    var phone by remember(user.id) { mutableStateOf(user.phone) }
    var changePin by remember { mutableStateOf(false) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmNewPin by remember { mutableStateOf("") }
    var showPins by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun normalizePinInput(raw: String): String = raw.filter { it.isDigit() }.take(4)

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MidnightTeal,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = BrightGold,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "تعديل بيانات حسابي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "حدّث اسمك، رقم هاتفك، أو الرقم السري (PIN) الخاص بك",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { if (!saving) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (errorMsg != null) {
                    Surface(
                        color = NativityBurgundy.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NativityBurgundy.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = NativityBurgundy,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NativityBurgundy
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 80) fullName = it },
                    label = { Text("الاسم بالكامل") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = WarmGold
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 20) phone = it },
                    label = { Text("رقم الهاتف (واتساب)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = WarmGold
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_phone_input")
                )

                // Optional PIN change section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val next = !changePin
                                    changePin = next
                                    if (!next) {
                                        currentPin = ""
                                        newPin = ""
                                        confirmNewPin = ""
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("edit_profile_change_pin_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = accentTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "تغيير الرقم السري (PIN)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentTextColor
                                    )
                                    Text(
                                        text = "اتركه مغلقاً إذا كنت تريد تعديل الاسم أو الهاتف فقط",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Checkbox(
                                checked = changePin,
                                onCheckedChange = { next ->
                                    changePin = next
                                    if (!next) {
                                        currentPin = ""
                                        newPin = ""
                                        confirmNewPin = ""
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = MidnightTeal)
                            )
                        }

                        AnimatedVisibility(visible = changePin) {
                            val pinTransformation = if (showPins) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "الرقم السري يتكون من 4 أرقام فقط",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = { showPins = !showPins }) {
                                        Icon(
                                            imageVector = if (showPins) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPins) "إخفاء" else "إظهار",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (showPins) "إخفاء" else "إظهار",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = currentPin,
                                    onValueChange = { currentPin = normalizePinInput(it) },
                                    label = { Text("الرقم السري الحالي (4 أرقام)") },
                                    singleLine = true,
                                    visualTransformation = pinTransformation,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_profile_current_pin_input")
                                )

                                OutlinedTextField(
                                    value = newPin,
                                    onValueChange = { newPin = normalizePinInput(it) },
                                    label = { Text("الرقم السري الجديد (4 أرقام)") },
                                    singleLine = true,
                                    visualTransformation = pinTransformation,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_profile_new_pin_input")
                                )

                                OutlinedTextField(
                                    value = confirmNewPin,
                                    onValueChange = { confirmNewPin = normalizePinInput(it) },
                                    label = { Text("تأكيد الرقم السري الجديد") },
                                    singleLine = true,
                                    visualTransformation = pinTransformation,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_profile_confirm_pin_input")
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = ApprovedEmeraldBg.copy(alpha = if (isDark) 0.16f else 0.75f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = ApprovedEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تعديل بياناتك لا يؤثر على نقاطك أو مهامك السابقة ويُحفظ لحسابك فقط.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !saving,
                        onClick = {
                            errorMsg = null
                            val cleanName = fullName.trim()
                            val cleanPhone = phone.trim()
                            if (cleanName.length < 3) {
                                errorMsg = "الاسم بالكامل يجب أن يكون 3 أحرف على الأقل."
                                return@Button
                            }
                            if (cleanPhone.isNotEmpty()) {
                                val digitsCount = cleanPhone.count { it.isDigit() }
                                if (digitsCount < 7 || cleanPhone.length > 20) {
                                    errorMsg = "يرجى إدخال رقم هاتف صحيح أو ترك الحقل فارغاً."
                                    return@Button
                                }
                            }
                            val wantsPin = changePin ||
                                currentPin.isNotBlank() ||
                                newPin.isNotBlank() ||
                                confirmNewPin.isNotBlank()
                            if (wantsPin) {
                                if (currentPin.length != 4 || !currentPin.all { it.isDigit() }) {
                                    errorMsg = "يرجى إدخال الرقم السري الحالي (4 أرقام) لتأكيد التغيير."
                                    return@Button
                                }
                                if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
                                    errorMsg = "الرقم السري الجديد يجب أن يتكون من 4 أرقام فقط."
                                    return@Button
                                }
                                if (newPin != confirmNewPin) {
                                    errorMsg = "تأكيد الرقم السري الجديد غير مطابق."
                                    return@Button
                                }
                                if (newPin == currentPin) {
                                    errorMsg = "الرقم السري الجديد يجب أن يختلف عن الرقم السري الحالي."
                                    return@Button
                                }
                            }
                            saving = true
                            onSave(
                                cleanName,
                                cleanPhone,
                                if (wantsPin) currentPin else "",
                                if (wantsPin) newPin else ""
                            ) { ok, err ->
                                saving = false
                                if (ok) {
                                    onDismiss()
                                } else {
                                    errorMsg = err ?: "تعذر حفظ التعديلات"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_profile_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (saving) "جاري الحفظ..." else "حفظ التعديلات",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        enabled = !saving,
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = "إلغاء",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
