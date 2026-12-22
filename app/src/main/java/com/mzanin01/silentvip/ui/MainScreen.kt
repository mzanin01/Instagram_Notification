package com.mzanin01.silentvip.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import com.mzanin01.silentvip.util.PhoneMatcher

private const val PRIVACY_POLICY_URL = "https://mzanin01.github.io/SilentVip-Pricacy/"

private const val DEST_HOME = 0
private const val DEST_INSTAGRAM = 1
private const val DEST_PHONE = 2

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

    // Instagram state
    val isFilteringEnabled by vipPreferences.isFilteringEnabled.collectAsStateWithLifecycle()
    val isBlacklistEnabled by vipPreferences.isBlacklistEnabled.collectAsStateWithLifecycle()
    val vipContacts by vipPreferences.vipContacts.collectAsStateWithLifecycle()
    val blacklistedContacts by vipPreferences.blacklistedContacts.collectAsStateWithLifecycle()
    val recentContacts by vipPreferences.recentContacts.collectAsStateWithLifecycle()

    // Phone state
    val isPhoneVipEnabled by vipPreferences.isPhoneVipEnabled.collectAsStateWithLifecycle()
    val isPhoneBlacklistEnabled by vipPreferences.isPhoneBlacklistEnabled.collectAsStateWithLifecycle()
    val phoneVipContacts by vipPreferences.phoneVipContacts.collectAsStateWithLifecycle()
    val phoneBlacklistedContacts by vipPreferences.phoneBlacklistedContacts.collectAsStateWithLifecycle()
    val phoneBlockedPrefixes by vipPreferences.phoneBlockedPrefixes.collectAsStateWithLifecycle()
    val recentPhoneCallers by vipPreferences.recentPhoneCallers.collectAsStateWithLifecycle()

    val hasCompletedTutorial by vipPreferences.hasCompletedTutorial.collectAsStateWithLifecycle()
    val batteryGuide = remember { PermissionHelper.getBatteryGuideForCurrentDevice() }

    var currentDestination by rememberSaveable { mutableIntStateOf(DEST_HOME) }
    var showTutorialManual by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var batteryCardDismissed by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = currentDestination != DEST_HOME && !showTutorialManual) {
        currentDestination = DEST_HOME
    }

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
                navigationIcon = {
                    if (currentDestination != DEST_HOME) {
                        IconButton(onClick = { currentDestination = DEST_HOME }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.action_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                },
                title = {
                    when (currentDestination) {
                        DEST_INSTAGRAM -> {
                            Text(
                                text = stringResource(R.string.home_instagram_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        DEST_PHONE -> {
                            Text(
                                text = stringResource(R.string.home_phone_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        else -> {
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
                        }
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
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding()

        when (currentDestination) {
            DEST_HOME -> {
                HomeMenuContent(
                    modifier = contentModifier,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isDndAccessGranted = isDndAccessGranted,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    batteryCardDismissed = batteryCardDismissed,
                    onDismissBatteryCard = { batteryCardDismissed = true },
                    batteryGuide = batteryGuide,
                    instagramActive = isFilteringEnabled || isBlacklistEnabled,
                    instagramVipCount = vipContacts.size,
                    instagramBlockedCount = blacklistedContacts.size,
                    phoneActive = isPhoneVipEnabled || isPhoneBlacklistEnabled,
                    phoneVipCount = phoneVipContacts.size,
                    phoneBlockedCount = phoneBlacklistedContacts.size,
                    phonePrefixCount = phoneBlockedPrefixes.size,
                    onOpenInstagram = { currentDestination = DEST_INSTAGRAM },
                    onOpenPhone = { currentDestination = DEST_PHONE },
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

            DEST_INSTAGRAM -> {
                InstagramChannelContent(
                    modifier = contentModifier,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isDndAccessGranted = isDndAccessGranted,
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
                    }
                )
            }

            DEST_PHONE -> {
                PhoneChannelContent(
                    modifier = contentModifier,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isDndAccessGranted = isDndAccessGranted,
                    isPhoneVipEnabled = isPhoneVipEnabled,
                    isPhoneBlacklistEnabled = isPhoneBlacklistEnabled,
                    phoneVipContacts = phoneVipContacts,
                    phoneBlacklistedContacts = phoneBlacklistedContacts,
                    phoneBlockedPrefixes = phoneBlockedPrefixes,
                    recentPhoneCallers = recentPhoneCallers,
                    onTogglePhoneVip = { vipPreferences.setPhoneVipEnabled(it) },
                    onTogglePhoneBlacklist = { vipPreferences.setPhoneBlacklistEnabled(it) },
                    onAddPhoneVip = { vipPreferences.addPhoneVipContact(it) },
                    onRemovePhoneVip = { vipPreferences.removePhoneVipContact(it) },
                    onAddPhoneBlacklist = { vipPreferences.addPhoneBlacklistedContact(it) },
                    onRemovePhoneBlacklist = { vipPreferences.removePhoneBlacklistedContact(it) },
                    onAddBlockedPrefix = { vipPreferences.addPhoneBlockedPrefix(it) },
                    onRemoveBlockedPrefix = { vipPreferences.removePhoneBlockedPrefix(it) },
                    onClearRecentPhoneCallers = { vipPreferences.clearRecentPhoneCallers() },
                    onOpenNotificationSettings = {
                        PermissionHelper.openNotificationListenerSettings(context)
                    },
                    onOpenDndSettings = {
                        PermissionHelper.openDndAccessSettings(context)
                    }
                )
            }
        }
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

// --- Home Menu Screen ---

@Composable
private fun HomeMenuContent(
    modifier: Modifier = Modifier,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    isBatteryUnrestricted: Boolean,
    batteryCardDismissed: Boolean,
    onDismissBatteryCard: () -> Unit,
    batteryGuide: BatteryGuide,
    instagramActive: Boolean,
    instagramVipCount: Int,
    instagramBlockedCount: Int,
    phoneActive: Boolean,
    phoneVipCount: Int,
    phoneBlockedCount: Int,
    phonePrefixCount: Int,
    onOpenInstagram: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutostart: () -> Unit
) {
    val allCorePermissionsGranted = isNotificationAccessGranted && isDndAccessGranted

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
            Text(
                text = stringResource(R.string.home_section_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, top = 4.dp)
            )
        }

        item {
            ChannelMenuCard(
                iconRes = R.drawable.ic_phone,
                title = stringResource(R.string.home_phone_title),
                subtitle = stringResource(R.string.home_phone_subtitle),
                summary = stringResource(
                    R.string.home_summary_phone,
                    phoneVipCount,
                    phoneBlockedCount,
                    phonePrefixCount
                ),
                isActive = phoneActive,
                onClick = onOpenPhone
            )
        }

        item {
            ChannelMenuCard(
                iconRes = R.drawable.ic_chat_social,
                title = stringResource(R.string.home_instagram_title),
                subtitle = stringResource(R.string.home_instagram_subtitle),
                summary = stringResource(
                    R.string.home_summary_instagram,
                    instagramVipCount,
                    instagramBlockedCount
                ),
                isActive = instagramActive,
                onClick = onOpenInstagram
            )
        }
    }
}

@Composable
private fun ChannelMenuCard(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    summary: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = if (isActive) {
                                stringResource(R.string.home_status_active)
                            } else {
                                stringResource(R.string.home_status_paused)
                            },
                            containerColor = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// --- Instagram Channel Screen ---

@Composable
private fun InstagramChannelContent(
    modifier: Modifier = Modifier,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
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
    onOpenDndSettings: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_VIP) }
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
                    selectedTab = newTab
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

        item {
            DetectedContactsCard(
                sectionTitle = stringResource(R.string.detected_section_title),
                emptyMessage = stringResource(R.string.detected_empty),
                recentItems = recentContacts,
                isInVip = { candidate -> vipContacts.any { ContactMatcher.matches(candidate, it) } },
                isInBlacklist = { candidate -> blacklistedContacts.any { ContactMatcher.matches(candidate, it) } },
                onAddVip = onAddVip,
                onAddBlacklist = onAddBlacklist,
                onClearRecent = onClearRecent
            )
        }

        item {
            ManualAddField(
                value = manualInput,
                onValueChange = {
                    manualInput = it
                    if (inputErrorType != 0) inputErrorType = 0
                },
                placeholder = if (isVipTab) {
                    stringResource(R.string.vip_input_placeholder)
                } else {
                    stringResource(R.string.blacklist_input_placeholder)
                },
                inputErrorType = inputErrorType,
                onSubmit = submitContact,
                onPickContact = null
            )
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
                key = { "ig_${selectedTab}_${it.lowercase()}" }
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

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

// --- Phone Calls Channel Screen ---

@Composable
private fun PhoneChannelContent(
    modifier: Modifier = Modifier,
    isNotificationAccessGranted: Boolean,
    isDndAccessGranted: Boolean,
    isPhoneVipEnabled: Boolean,
    isPhoneBlacklistEnabled: Boolean,
    phoneVipContacts: List<String>,
    phoneBlacklistedContacts: List<String>,
    phoneBlockedPrefixes: List<String>,
    recentPhoneCallers: List<String>,
    onTogglePhoneVip: (Boolean) -> Unit,
    onTogglePhoneBlacklist: (Boolean) -> Unit,
    onAddPhoneVip: (String) -> Boolean,
    onRemovePhoneVip: (String) -> Unit,
    onAddPhoneBlacklist: (String) -> Boolean,
    onRemovePhoneBlacklist: (String) -> Unit,
    onAddBlockedPrefix: (String) -> VipPreferences.AddPrefixResult,
    onRemoveBlockedPrefix: (String) -> Unit,
    onClearRecentPhoneCallers: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenDndSettings: () -> Unit
) {
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_VIP) }
    var manualInput by rememberSaveable { mutableStateOf("") }
    var inputErrorType by rememberSaveable { mutableIntStateOf(0) }

    val isVipTab = selectedTab == TAB_VIP
    val activeContacts = if (isVipTab) phoneVipContacts else phoneBlacklistedContacts
    val allCorePermissionsGranted = isNotificationAccessGranted && isDndAccessGranted

    // System Contact Picker (requires zero permissions in AndroidManifest)
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            val picked = queryPickedPhoneContact(context, uri) ?: return@rememberLauncherForActivityResult
            val added = if (isVipTab) onAddPhoneVip(picked) else onAddPhoneBlacklist(picked)
            inputErrorType = when {
                added -> 0
                isVipTab -> 2
                else -> 3
            }
        }
    }

    val launchContactPicker = {
        val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        runCatching { contactPickerLauncher.launch(intent) }
        Unit
    }

    val submitContact = {
        val trimmed = ContactMatcher.cleanForDisplay(manualInput)
        when {
            trimmed.isEmpty() -> inputErrorType = 1
            isVipTab -> {
                if (onAddPhoneVip(trimmed)) {
                    manualInput = ""
                    inputErrorType = 0
                } else {
                    inputErrorType = 2
                }
            }
            else -> {
                if (onAddPhoneBlacklist(trimmed)) {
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
                vipCount = phoneVipContacts.size,
                blacklistCount = phoneBlacklistedContacts.size + phoneBlockedPrefixes.size,
                onSelectTab = { newTab ->
                    selectedTab = newTab
                    inputErrorType = 0
                }
            )
        }

        item {
            if (isVipTab) {
                ModeSwitchCard(
                    iconRes = R.drawable.ic_bell_ring,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    title = stringResource(R.string.phone_vip_switch_title),
                    description = if (isPhoneVipEnabled) {
                        stringResource(R.string.phone_vip_switch_on_desc)
                    } else {
                        stringResource(R.string.phone_vip_switch_off_desc)
                    },
                    checked = isPhoneVipEnabled,
                    onCheckedChange = onTogglePhoneVip
                )
            } else {
                ModeSwitchCard(
                    iconRes = R.drawable.ic_bell_off,
                    accentColor = MaterialTheme.colorScheme.error,
                    title = stringResource(R.string.phone_blacklist_switch_title),
                    description = if (isPhoneBlacklistEnabled) {
                        stringResource(R.string.phone_blacklist_switch_on_desc)
                    } else {
                        stringResource(R.string.phone_blacklist_switch_off_desc)
                    },
                    checked = isPhoneBlacklistEnabled,
                    onCheckedChange = onTogglePhoneBlacklist
                )
            }
        }

        // Dedicated 0X / 0X XX Prefix Blocker Card on Blacklist tab
        if (!isVipTab) {
            item {
                PhonePrefixBlockerCard(
                    blockedPrefixes = phoneBlockedPrefixes,
                    onAddPrefix = onAddBlockedPrefix,
                    onRemovePrefix = onRemoveBlockedPrefix
                )
            }
        }

        item {
            DetectedContactsCard(
                sectionTitle = stringResource(R.string.detected_phone_section_title),
                emptyMessage = stringResource(R.string.detected_phone_empty),
                recentItems = recentPhoneCallers,
                isInVip = { candidate ->
                    PhoneMatcher.matchesAnyPhoneEntry(listOf(candidate), phoneVipContacts)
                },
                isInBlacklist = { candidate ->
                    PhoneMatcher.matchesAnyPhoneEntry(listOf(candidate), phoneBlacklistedContacts) ||
                        PhoneMatcher.matchesAnyPrefix(listOf(candidate), phoneBlockedPrefixes)
                },
                onAddVip = onAddPhoneVip,
                onAddBlacklist = onAddPhoneBlacklist,
                onClearRecent = onClearRecentPhoneCallers
            )
        }

        item {
            ManualAddField(
                value = manualInput,
                onValueChange = {
                    manualInput = it
                    if (inputErrorType != 0) inputErrorType = 0
                },
                placeholder = if (isVipTab) {
                    stringResource(R.string.phone_vip_input_placeholder)
                } else {
                    stringResource(R.string.phone_blacklist_input_placeholder)
                },
                inputErrorType = inputErrorType,
                onSubmit = submitContact,
                onPickContact = launchContactPicker
            )
        }

        item {
            Text(
                text = if (isVipTab) {
                    stringResource(R.string.vip_section_header, phoneVipContacts.size)
                } else {
                    stringResource(R.string.phone_blacklist_section_header, phoneBlacklistedContacts.size)
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }

        if (activeContacts.isEmpty()) {
            item {
                EmptyListCard(
                    iconRes = if (isVipTab) R.drawable.ic_phone else R.drawable.ic_bell_off,
                    title = if (isVipTab) {
                        stringResource(R.string.vip_empty_title)
                    } else {
                        stringResource(R.string.blacklist_empty_title)
                    },
                    description = if (isVipTab) {
                        stringResource(R.string.phone_vip_empty_desc)
                    } else {
                        stringResource(R.string.phone_blacklist_empty_desc)
                    }
                )
            }
        } else {
            items(
                items = activeContacts,
                key = { "ph_${selectedTab}_${it.lowercase()}" }
            ) { contact ->
                ContactRowCard(
                    contact = contact,
                    isBlacklist = !isVipTab,
                    onRemove = {
                        if (isVipTab) onRemovePhoneVip(contact) else onRemovePhoneBlacklist(contact)
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhonePrefixBlockerCard(
    blockedPrefixes: List<String>,
    onAddPrefix: (String) -> VipPreferences.AddPrefixResult,
    onRemovePrefix: (String) -> Unit
) {
    var prefixInput by rememberSaveable { mutableStateOf("") }
    var prefixErrorType by rememberSaveable { mutableIntStateOf(0) } // 0=none, 1=invalid, 2=duplicate

    val submitPrefix = {
        when (onAddPrefix(prefixInput)) {
            VipPreferences.AddPrefixResult.ADDED -> {
                prefixInput = ""
                prefixErrorType = 0
            }
            VipPreferences.AddPrefixResult.INVALID -> prefixErrorType = 1
            VipPreferences.AddPrefixResult.DUPLICATE -> prefixErrorType = 2
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.prefix_card_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.prefix_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = prefixInput,
                    onValueChange = {
                        prefixInput = it
                        if (prefixErrorType != 0) prefixErrorType = 0
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.prefix_input_placeholder),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(11.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitPrefix() }),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = submitPrefix,
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    Text(text = stringResource(R.string.action_add))
                }
            }

            if (prefixErrorType != 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (prefixErrorType == 1) {
                        stringResource(R.string.error_invalid_prefix)
                    } else {
                        stringResource(R.string.error_duplicate_prefix)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (blockedPrefixes.isEmpty()) {
                Text(
                    text = stringResource(R.string.prefix_empty_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    blockedPrefixes.forEach { prefix ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onRemovePrefix(prefix) }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$prefix…",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_remove),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun queryPickedPhoneContact(context: Context, contactUri: Uri): String? {
    return runCatching {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.let { ContactMatcher.cleanForDisplay(it) } else null
            val number = if (numIdx >= 0) cursor.getString(numIdx)?.let { ContactMatcher.cleanForDisplay(it) } else null

            when {
                !name.isNullOrEmpty() && !number.isNullOrEmpty() && !name.equals(number, ignoreCase = true) ->
                    "$name · $number"
                !name.isNullOrEmpty() -> name
                !number.isNullOrEmpty() -> number
                else -> null
            }
        }
    }.getOrNull()
}

// --- Shared Components ---

@Composable
private fun ManualAddField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    inputErrorType: Int,
    onSubmit: () -> Unit,
    onPickContact: (() -> Unit)?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                modifier = Modifier.weight(1f)
            )

            if (onPickContact != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPickContact)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_contacts),
                            contentDescription = stringResource(R.string.phone_pick_contact),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSubmit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp)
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
    sectionTitle: String,
    emptyMessage: String,
    recentItems: List<String>,
    isInVip: (String) -> Boolean,
    isInBlacklist: (String) -> Boolean,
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
                    text = sectionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (recentItems.isNotEmpty()) {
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

            if (recentItems.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentItems.forEachIndexed { index, contact ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        val inVip = isInVip(contact)
                        val inBlacklist = !inVip && isInBlacklist(contact)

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
        val stripped = contact.trimStart('@', '+')
        stripped.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#"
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
