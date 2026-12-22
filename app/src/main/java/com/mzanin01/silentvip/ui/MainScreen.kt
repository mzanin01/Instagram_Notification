package com.mzanin01.silentvip.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzanin01.silentvip.R
import com.mzanin01.silentvip.data.VipPreferences
import com.mzanin01.silentvip.util.BatteryGuide
import com.mzanin01.silentvip.util.ContactMatcher
import com.mzanin01.silentvip.util.LocaleHelper
import com.mzanin01.silentvip.util.PermissionHelper

private const val PRIVACY_POLICY_URL = "https://mzanin01.github.io/SilentVip-Pricacy/"
private const val TAB_VIP = 0
private const val TAB_BLACKLIST = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vipPreferences: VipPreferences,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    isBatteryUnrestricted: Boolean,
    onSelectLanguage: (String) -> Unit
) {
    val context = LocalContext.current

    val isFilteringEnabled by vipPreferences.isFilteringEnabled.collectAsStateWithLifecycle()
    val isBlacklistEnabled by vipPreferences.isBlacklistEnabled.collectAsStateWithLifecycle()
    val vipContacts by vipPreferences.vipContacts.collectAsStateWithLifecycle()
    val blacklistedContacts by vipPreferences.blacklistedContacts.collectAsStateWithLifecycle()
    val recentContacts by vipPreferences.recentContacts.collectAsStateWithLifecycle()
    val hasCompletedTutorial by vipPreferences.hasCompletedTutorial.collectAsStateWithLifecycle()

    val batteryGuide = remember { PermissionHelper.getBatteryGuideForCurrentDevice() }

    var showTutorialManual by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var batteryCardDismissed by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_VIP) }

    if (!hasCompletedTutorial || showTutorialManual) {
        TutorialScreen(
            isNotificationAccessGranted = isNotificationAccessGranted,
            isDndAccessGranted = isDndAccessGranted,
            onOpenNotificationSettings = {
                PermissionHelper.openNotificationListenerSettings(context)
            },
            onOpenDndSettings = {
                PermissionHelper.openDndAccessSettings(context)
            },
            onFinish = {
                vipPreferences.setTutorialCompleted(true)
                showTutorialManual = false
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF161B24),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bell_ring),
                                    contentDescription = null,
                                    tint = Color(0xFFE09F3E),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showLanguageDialog = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_language),
                            contentDescription = stringResource(R.string.action_language),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { showTutorialManual = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_help),
                            contentDescription = stringResource(R.string.action_tutorial),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { showAboutDialog = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info),
                            contentDescription = stringResource(R.string.action_about),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        DashboardBody(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            isNotificationAccessGranted = isNotificationAccessGranted,
            isDndAccessGranted = isDndAccessGranted,
            isBatteryUnrestricted = isBatteryUnrestricted,
            batteryCardDismissed = batteryCardDismissed,
            onDismissBatteryCard = { batteryCardDismissed = true },
            batteryGuide = batteryGuide,
            isFilteringEnabled = isFilteringEnabled,
            isBlacklistEnabled = isBlacklistEnabled,
            vipContacts = vipContacts,
            blacklistedContacts = blacklistedContacts,
            recentContacts = recentContacts,
            onToggleFiltering = { vipPreferences.setFilteringEnabled(it) },
            onToggleBlacklist = { vipPreferences.setBlacklistEnabled(it) },
            onAddVip = { vipPreferences.addVipContact(it) },
            onRemoveVip = { vipPreferences.removeVipContact(it) },
            onAddBlacklist = { vipPreferences.addBlacklistedContact(it) },
            onRemoveBlacklist = { vipPreferences.removeBlacklistedContact(it) },
            onClearRecent = { vipPreferences.clearRecentContacts() },
            onOpenNotificationSettings = {
                PermissionHelper.openNotificationListenerSettings(context)
            },
            onOpenDndSettings = {
                PermissionHelper.openDndAccessSettings(context)
            },
            onOpenBatterySettings = {
                PermissionHelper.openAppDetailsSettings(context)
            },
            onOpenAutostart = {
                PermissionHelper.openXiaomiAutostartSettings(context)
            }
        )
    }

    if (showLanguageDialog) {
        val currentLang = remember(showLanguageDialog) { LocaleHelper.getSavedLanguage(context) }
        LanguagePickerDialog(
            currentLanguage = currentLang,
            onSelectLanguage = { langCode ->
                showLanguageDialog = false
                onSelectLanguage(langCode)
            },
            onDismiss = { showLanguageDialog = false }
        )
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
private fun DashboardBody(
    modifier: Modifier = Modifier,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    isBatteryUnrestricted: Boolean,
    batteryCardDismissed: Boolean,
    onDismissBatteryCard: () -> Unit,
    batteryGuide: BatteryGuide,
    isFilteringEnabled: Boolean,
    isBlacklistEnabled: Boolean,
    vipContacts: List<String>,
    blacklistedContacts: List<String>,
    recentContacts: List<String>,
    onToggleFiltering: (Boolean) -> Unit,
    onToggleBlacklist: (Boolean) -> Unit,
    onAddVip: (String) -> Boolean,
    onRemoveVip: (String) -> Unit,
    onAddBlacklist: (String) -> Boolean,
    onRemoveBlacklist: (String) -> Unit,
    onClearRecent: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutostart: () -> Unit
) {
    var manualInput by rememberSaveable { mutableStateOf("") }
    var inputErrorType by rememberSaveable { mutableIntStateOf(0) }

    val isVipTab = selectedTab == TAB_VIP
    val activeContacts = if (isVipTab) vipContacts else blacklistedContacts
    val allCorePermissionsGranted = isNotificationAccessGranted && isDndAccessGranted

    val submitContact = {
        val trimmed = ContactMatcher.cleanForDisplay(manualInput)
        when {
            trimmed.isEmpty() -> inputErrorType = 1
            isVipTab -> {
                if (onAddVip(trimmed)) {
                    manualInput = ""
                    inputErrorType = 0
                } else {
                    inputErrorType = 2
                }
            }
            else -> {
                if (onAddBlacklist(trimmed)) {
                    manualInput = ""
                    inputErrorType = 0
                } else {
                    inputErrorType = 3
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!allCorePermissionsGranted) {
            item {
                MissingPermissionsSection(
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isDndAccessGranted = isDndAccessGranted,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenDndSettings = onOpenDndSettings
                )
            }
        }

        item {
            SegmentedModeTabs(
                selectedTab = selectedTab,
                vipCount = vipContacts.size,
                blacklistCount = blacklistedContacts.size,
                onSelectTab = { newTab ->
                    onSelectTab(newTab)
                    inputErrorType = 0
                }
            )
        }

        item {
            if (isVipTab) {
                ModeSwitchCard(
                    iconRes = R.drawable.ic_bell_ring,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    title = stringResource(R.string.vip_switch_title),
                    description = if (isFilteringEnabled) {
                        stringResource(R.string.vip_switch_on_desc)
                    } else {
                        stringResource(R.string.vip_switch_off_desc)
                    },
                    checked = isFilteringEnabled,
                    onCheckedChange = onToggleFiltering
                )
            } else {
                ModeSwitchCard(
                    iconRes = R.drawable.ic_bell_off,
                    accentColor = MaterialTheme.colorScheme.error,
                    title = stringResource(R.string.blacklist_switch_title),
                    description = if (isBlacklistEnabled) {
                        stringResource(R.string.blacklist_switch_on_desc)
                    } else {
                        stringResource(R.string.blacklist_switch_off_desc)
                    },
                    checked = isBlacklistEnabled,
                    onCheckedChange = onToggleBlacklist
                )
            }
        }

        if (allCorePermissionsGranted && !isBatteryUnrestricted && !batteryCardDismissed) {
            item {
                BatteryReliabilityCard(
                    batteryGuide = batteryGuide,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenAutostart = onOpenAutostart,
                    onDismiss = onDismissBatteryCard
                )
            }
        }

        item {
            DetectedContactsCard(
                recentContacts = recentContacts,
                vipContacts = vipContacts,
                blacklistedContacts = blacklistedContacts,
                onAddVip = onAddVip,
                onAddBlacklist = onAddBlacklist,
                onClearRecent = onClearRecent
            )
        }

        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = {
                            manualInput = it
                            if (inputErrorType != 0) inputErrorType = 0
                        },
                        placeholder = {
                            Text(
                                text = if (isVipTab) {
                                    stringResource(R.string.vip_input_placeholder)
                                } else {
                                    stringResource(R.string.blacklist_input_placeholder)
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitContact() }),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = submitContact,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 15.dp)
                    ) {
                        Text(text = stringResource(R.string.action_add))
                    }
                }

                if (inputErrorType != 0) {
                    val errorMsg = when (inputErrorType) {
                        1 -> stringResource(R.string.error_empty_input)
                        2 -> stringResource(R.string.error_already_vip)
                        else -> stringResource(R.string.error_already_blacklisted)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        item {
            Text(
                text = if (isVipTab) {
                    stringResource(R.string.vip_section_header, vipContacts.size)
                } else {
                    stringResource(R.string.blacklist_section_header, blacklistedContacts.size)
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }

        if (activeContacts.isEmpty()) {
            item {
                EmptyListCard(
                    iconRes = if (isVipTab) R.drawable.ic_bell_ring else R.drawable.ic_bell_off,
                    title = if (isVipTab) {
                        stringResource(R.string.vip_empty_title)
                    } else {
                        stringResource(R.string.blacklist_empty_title)
                    },
                    description = if (isVipTab) {
                        stringResource(R.string.vip_empty_desc)
                    } else {
                        stringResource(R.string.blacklist_empty_desc)
                    }
                )
            }
        } else {
            items(
                items = activeContacts,
                key = { "${selectedTab}_${it.lowercase()}" }
            ) { contact ->
                ContactRowCard(
                    contact = contact,
                    isBlacklist = !isVipTab,
                    onRemove = {
                        if (isVipTab) onRemoveVip(contact) else onRemoveBlacklist(contact)
                    }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MissingPermissionsSection(
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenDndSettings: () -> Unit
) {
    val grantedCount = listOf(isNotificationAccessGranted, isDndAccessGranted).count { it }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.permissions_missing_title, grantedCount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.permissions_missing_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(10.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shield),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.disclosure_offline_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PermissionActionCard(
                title = stringResource(R.string.perm_notif_title),
                description = stringResource(R.string.perm_notif_desc),
                buttonLabel = stringResource(R.string.perm_notif_button),
                isGranted = isNotificationAccessGranted,
                isHighlighted = !isNotificationAccessGranted,
                onClick = onOpenNotificationSettings
            )

            PermissionActionCard(
                title = stringResource(R.string.perm_dnd_title),
                description = stringResource(R.string.perm_dnd_desc),
                buttonLabel = stringResource(R.string.perm_dnd_button),
                isGranted = isDndAccessGranted,
                isHighlighted = isNotificationAccessGranted && !isDndAccessGranted,
                onClick = onOpenDndSettings
            )
        }
    }
}

@Composable
private fun SegmentedModeTabs(
    selectedTab: Int,
    vipCount: Int,
    blacklistCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTabItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == TAB_VIP,
                iconRes = R.drawable.ic_bell_ring,
                label = stringResource(R.string.tab_vip),
                count = vipCount,
                onClick = { onSelectTab(TAB_VIP) }
            )
            SegmentTabItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == TAB_BLACKLIST,
                iconRes = R.drawable.ic_bell_off,
                label = stringResource(R.string.tab_blacklist),
                count = blacklistCount,
                onClick = { onSelectTab(TAB_BLACKLIST) }
            )
        }
    }
}

@Composable
private fun SegmentTabItem(
    modifier: Modifier = Modifier,
    selected: Boolean,
    @DrawableRes iconRes: Int,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModeSwitchCard(
    @DrawableRes iconRes: Int,
    accentColor: Color,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (checked) {
                            accentColor.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (checked) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun BatteryReliabilityCard(
    batteryGuide: BatteryGuide,
    onOpenBatterySettings: () -> Unit,
    onOpenAutostart: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_battery),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.battery_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.battery_dismiss),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(batteryGuide.instructionResId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.battery_open_button),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (batteryGuide.showAutostartShortcut) {
                    TextButton(
                        onClick = onOpenAutostart,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.battery_autostart_button),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedContactsCard(
    recentContacts: List<String>,
    vipContacts: List<String>,
    blacklistedContacts: List<String>,
    onAddVip: (String) -> Boolean,
    onAddBlacklist: (String) -> Boolean,
    onClearRecent: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.detected_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (recentContacts.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.detected_clear),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClearRecent)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (recentContacts.isEmpty()) {
                Text(
                    text = stringResource(R.string.detected_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentContacts.forEachIndexed { index, contact ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        val inVip = vipContacts.any { ContactMatcher.matches(contact, it) }
                        val inBlacklist = blacklistedContacts.any { ContactMatcher.matches(contact, it) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = contact,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))

                            when {
                                inVip -> {
                                    StatusPill(
                                        text = stringResource(R.string.badge_in_vip),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                inBlacklist -> {
                                    StatusPill(
                                        text = stringResource(R.string.badge_in_blacklist),
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                else -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SmallActionChip(
                                            label = stringResource(R.string.action_add_vip),
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            onClick = { onAddVip(contact) }
                                        )
                                        SmallActionChip(
                                            label = stringResource(R.string.action_add_blacklist),
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            onClick = { onAddBlacklist(contact) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ContactRowCard(
    contact: String,
    isBlacklist: Boolean,
    onRemove: () -> Unit
) {
    val initial = remember(contact) {
        contact.trimStart('@').firstOrNull()?.uppercase() ?: "•"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isBlacklist) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    )
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isBlacklist) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = contact,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.action_remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyListCard(
    @DrawableRes iconRes: Int,
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        VipPreferences.LANGUAGE_SYSTEM to stringResource(R.string.language_system),
        VipPreferences.LANGUAGE_FR to stringResource(R.string.language_french),
        VipPreferences.LANGUAGE_EN to stringResource(R.string.language_english),
        VipPreferences.LANGUAGE_ES to stringResource(R.string.language_spanish)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.language_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (code, label) ->
                    val selected = currentLanguage == code
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectLanguage(code) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun PrivacyAboutDialog(
    onDismiss: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.about_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.about_body_offline),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.about_body_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenPrivacyPolicy) {
                Text(text = stringResource(R.string.about_privacy_policy))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        }
    )
}
