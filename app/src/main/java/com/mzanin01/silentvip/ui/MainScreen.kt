package com.mzanin01.silentvip.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzanin01.silentvip.data.VipPreferences
import com.mzanin01.silentvip.util.BatteryGuide
import com.mzanin01.silentvip.util.PermissionHelper

private const val PRIVACY_POLICY_URL = "https://mzanin01.github.io/SilentVip-Pricacy/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vipPreferences: VipPreferences,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    isBatteryUnrestricted: Boolean
) {
    val context = LocalContext.current
    val isFilteringEnabled by vipPreferences.isFilteringEnabled.collectAsStateWithLifecycle()
    val vipContacts by vipPreferences.vipContacts.collectAsStateWithLifecycle()
    val lastSeenContact by vipPreferences.lastSeenContact.collectAsStateWithLifecycle()

    val batteryGuide = remember { PermissionHelper.getBatteryGuideForCurrentDevice() }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    val allCorePermissionsGranted = isNotificationAccessGranted && isDndAccessGranted

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "SilentVIP",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    TextButton(onClick = { showAboutDialog = true }) {
                        Text(text = "Confidentialité / À propos")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!allCorePermissionsGranted) {
            PermissionOnboardingContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                isNotificationAccessGranted = isNotificationAccessGranted,
                isDndAccessGranted = isDndAccessGranted,
                onOpenNotificationSettings = {
                    PermissionHelper.openNotificationListenerSettings(context)
                },
                onOpenDndSettings = {
                    PermissionHelper.openDndAccessSettings(context)
                }
            )
        } else {
            DashboardContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                isFilteringEnabled = isFilteringEnabled,
                vipContacts = vipContacts,
                lastSeenContact = lastSeenContact,
                isBatteryUnrestricted = isBatteryUnrestricted,
                batteryGuide = batteryGuide,
                onToggleFiltering = { enabled ->
                    vipPreferences.setFilteringEnabled(enabled)
                },
                onAddVip = { name ->
                    vipPreferences.addVipContact(name)
                },
                onRemoveVip = { name ->
                    vipPreferences.removeVipContact(name)
                },
                onOpenBatterySettings = {
                    PermissionHelper.openAppDetailsSettings(context)
                },
                onOpenAutostart = {
                    PermissionHelper.openXiaomiAutostartSettings(context)
                }
            )
        }
    }

    if (showAboutDialog) {
        PrivacyAboutDialog(
            onDismiss = { showAboutDialog = false },
            onOpenPrivacyPolicy = {
                PermissionHelper.openExternalUrl(context, PRIVACY_POLICY_URL)
            }
        )
    }
}

@Composable
private fun PermissionOnboardingContent(
    modifier: Modifier = Modifier,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenDndSettings: () -> Unit
) {
    val completedSteps = listOf(isNotificationAccessGranted, isDndAccessGranted).count { it }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Configuration rapide ($completedSteps/2)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Deux autorisations suffisent pour laisser votre téléphone en silencieux et ne faire sonner que vos contacts VIP sur Instagram.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Divulgation bien visible (Prominent Disclosure) conforme Google Play
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "🛡️ 100 % local et hors-ligne",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Les notifications sont analysées uniquement sur votre téléphone pour reconnaître l'appelant.\n" +
                                "• Aucune donnée n'est collectée, envoyée ou partagée (aucun accès Internet déclaré).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            PermissionStepCard(
                stepNumber = "1",
                title = "Accès aux notifications",
                explanation = "Permet de détecter un appel Instagram entrant et de vérifier s'il fait partie de vos VIP.",
                isGranted = isNotificationAccessGranted,
                isCurrentStep = !isNotificationAccessGranted,
                actionLabel = "Autoriser l'accès aux notifications",
                onActionClick = onOpenNotificationSettings
            )
        }

        item {
            PermissionStepCard(
                stepNumber = "2",
                title = "Contrôle du mode silencieux",
                explanation = "Permet de monter la sonnerie au maximum lors d'un appel VIP, puis de remettre le silencieux.",
                isGranted = isDndAccessGranted,
                isCurrentStep = isNotificationAccessGranted && !isDndAccessGranted,
                actionLabel = "Autoriser « Ne pas déranger »",
                onActionClick = onOpenDndSettings
            )
        }
    }
}

@Composable
private fun PermissionStepCard(
    stepNumber: String,
    title: String,
    explanation: String,
    isGranted: Boolean,
    isCurrentStep: Boolean,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$stepNumber. $title",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGranted) "✅ Fait" else "À activer",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGranted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isGranted) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (isCurrentStep) {
                    Button(
                        onClick = onActionClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = actionLabel)
                    }
                } else {
                    OutlinedButton(
                        onClick = onActionClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardContent(
    modifier: Modifier = Modifier,
    isFilteringEnabled: Boolean,
    vipContacts: List<String>,
    lastSeenContact: String?,
    isBatteryUnrestricted: Boolean,
    batteryGuide: BatteryGuide,
    onToggleFiltering: (Boolean) -> Unit,
    onAddVip: (String) -> Boolean,
    onRemoveVip: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutostart: () -> Unit
) {
    var manualInput by rememberSaveable { mutableStateOf("") }
    var inputFeedback by rememberSaveable { mutableStateOf<String?>(null) }

    val submitManualContact = {
        val trimmed = manualInput.trim()
        when {
            trimmed.isEmpty() -> inputFeedback = "Saisissez un nom ou pseudo."
            onAddVip(trimmed) -> {
                manualInput = ""
                inputFeedback = null
            }
            else -> inputFeedback = "Ce contact est déjà dans la liste VIP."
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Interrupteur global On/Off
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isFilteringEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFilteringEnabled) "🔔 Filtrage VIP actif" else "⏸️ Filtrage en pause",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isFilteringEnabled) {
                                "Seuls vos contacts VIP feront sonner le téléphone au volume max."
                            } else {
                                "Filtrage en pause. Vos autorisations restent enregistrées."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = isFilteringEnabled,
                        onCheckedChange = onToggleFiltering
                    )
                }
            }
        }

        // 2. Réglage batterie simplifié (affiché uniquement si nécessaire, adapté à la marque)
        if (!isBatteryUnrestricted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "🔋 Dernier réglage recommandé (veille)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = batteryGuide.instruction,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onOpenBatterySettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "Ouvrir le réglage batterie")
                        }
                        if (batteryGuide.showAutostartShortcut) {
                            TextButton(
                                onClick = onOpenAutostart,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(text = "Activer le démarrage automatique")
                            }
                        }
                    }
                }
            }
        }

        // 3. Auto-capture du dernier contact Instagram vu
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "⚡ Dernier contact Instagram détecté",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (lastSeenContact != null) {
                        val alreadyVip = vipContacts.any {
                            it.equals(lastSeenContact, ignoreCase = true)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lastSeenContact,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            if (alreadyVip) {
                                Text(
                                    text = "✅ Déjà VIP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                FilledTonalButton(onClick = { onAddVip(lastSeenContact) }) {
                                    Text(text = "+ VIP")
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Dès qu'un message ou un appel Instagram arrive, le nom exact (emojis inclus) s'affichera ici pour un ajout en un clic.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4. Ajout manuel d'un contact VIP
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Ajouter un contact VIP",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = {
                            manualInput = it
                            if (inputFeedback != null) inputFeedback = null
                        },
                        placeholder = { Text("Nom exact de la notification") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitManualContact() }),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = submitManualContact) {
                        Text(text = "Ajouter")
                    }
                }
                if (inputFeedback != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = inputFeedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 5. Liste blanche VIP
        item {
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Liste blanche VIP (${vipContacts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (vipContacts.isEmpty()) {
            item {
                Text(
                    text = "Votre liste VIP est vide. Ajoutez un contact manuellement ou via le bouton « + VIP » après réception d'une notification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(items = vipContacts, key = { it.lowercase() }) { contact ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = contact,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRemoveVip(contact) }) {
                            Text(
                                text = "Supprimer",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyAboutDialog(
    onDismiss: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Confidentialité & À propos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SilentVIP fonctionne 100 % hors-ligne et ne déclare aucune permission INTERNET. Vos contacts VIP et l'analyse des notifications restent strictement sur votre téléphone.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Application indépendante : SilentVIP n'est ni affiliée, ni approuvée, ni sponsorisée par Instagram ou Meta Platforms, Inc.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenPrivacyPolicy) {
                Text(text = "Politique de confidentialité")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Fermer")
            }
        }
    )
}