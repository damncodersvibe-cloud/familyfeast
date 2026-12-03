package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.DefaultMealCategories
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.NotificationPreference
import com.example.data.model.RecipeCatalog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.WorkspaceUiState

enum class AccountSettingsPage(val title: String) {
    MAIN("Account & Settings"),
    PERSONAL("Personal Information"),
    DIETARY("Food & Dietary Preferences"),
    COOKING("Cooking Preferences"),
    GOALS("Nutrition & Meal Goals"),
    NOTIFICATIONS("Notifications & Reminders"),
    APPEARANCE("Appearance & Accessibility"),
    HOUSEHOLD("Kitchen & Household"),
    SECURITY("Security & Privacy"),
    HELP("Help & Support"),
}

@Composable
internal fun SettingsSubPageScaffold(
    title: String,
    uiState: WorkspaceUiState,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_subpage_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Account Settings",
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 4.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_subpage_list"),
        ) {
            if (!uiState.errorMessage.isNullOrBlank() || !uiState.statusBanner.isNullOrBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                        StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
                    }
                }
            }
            content()
        }
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
internal fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueText: String? = null,
    onClick: () -> Unit,
    tag: String,
) {
    val extended = FamilyFeastThemeTokens.extended
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extended.secondarySurface,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!valueText.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonalInfoSettingsPage(
    uiState: WorkspaceUiState,
    onSave: (displayName: String, extendedPrefs: ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val profile = uiState.profile
    val ext = uiState.extendedPreferences
    var fullName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var phone by remember(ext.phoneNumber) { mutableStateOf(ext.phoneNumber) }
    var language by remember(ext.preferredLanguage) { mutableStateOf(ext.preferredLanguage) }
    var region by remember(ext.countryRegion) { mutableStateOf(ext.countryRegion) }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.PERSONAL.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Identity") {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 80) fullName = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_display_name_input"),
                )
                OutlinedTextField(
                    value = profile?.email.orEmpty(),
                    onValueChange = {},
                    enabled = false,
                    label = { Text("Email address") },
                    supportingText = { Text("Managed by your sign-in account") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 24) phone = it },
                    label = { Text("Phone number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = region,
                    onValueChange = { if (it.length <= 60) region = it },
                    label = { Text("Country or region (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            SettingsSectionCard(title = "Preferred Language") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.languageOptions.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang) },
                        )
                    }
                }
            }
        }
        item {
            PrimaryCoralButton(
                text = "Save Personal Info",
                icon = Icons.Rounded.Check,
                enabled = fullName.trim().isNotEmpty(),
                isLoading = uiState.isMutating,
                onClick = {
                    onSave(
                        fullName.trim(),
                        ext.copy(
                            phoneNumber = phone.trim(),
                            preferredLanguage = language,
                            countryRegion = region.trim(),
                        ),
                    )
                },
                tag = "save_personal_info_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DietaryPreferencesPage(
    uiState: WorkspaceUiState,
    onSave: (dietaryTags: List<String>, allergens: List<String>, extendedPrefs: ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val ext = uiState.extendedPreferences
    val profile = uiState.profile

    var style by remember(ext.dietaryStyle) { mutableStateOf(ext.dietaryStyle) }
    var customNote by remember(ext.customDietaryNote) { mutableStateOf(ext.customDietaryNote) }
    var spice by remember(ext.spiceLevel) { mutableStateOf(ext.spiceLevel) }
    val allergens = remember(profile?.allergens) { mutableStateListOf<String>().apply { addAll(profile?.allergens.orEmpty()) } }
    val avoid = remember(ext.avoidIngredients) { mutableStateListOf<String>().apply { addAll(ext.avoidIngredients) } }
    val cuisines = remember(ext.preferredCuisines) { mutableStateListOf<String>().apply { addAll(ext.preferredCuisines) } }
    val favorites = remember(ext.favoriteIngredients) { mutableStateListOf<String>().apply { addAll(ext.favoriteIngredients) } }
    val disliked = remember(ext.dislikedIngredients) { mutableStateListOf<String>().apply { addAll(ext.dislikedIngredients) } }
    var avoidDraft by remember { mutableStateOf("") }
    var favDraft by remember { mutableStateOf("") }
    var dislikeDraft by remember { mutableStateOf("") }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.DIETARY.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.warningContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = extended.onWarningContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Dietary and allergy settings help personalize Smart Kitchen recommendations, and do not guarantee food or allergen safety. Always inspect ingredients and labels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.onWarningContainer,
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = "Dietary Pattern") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.dietaryStyleOptions.forEach { opt ->
                        FilterChip(
                            selected = style == opt,
                            onClick = { style = opt },
                            label = { Text(opt) },
                            modifier = Modifier.testTag("diet_style_${opt.lowercase()}"),
                        )
                    }
                }
                if (style == "Other") {
                    OutlinedTextField(
                        value = customNote,
                        onValueChange = { if (it.length <= 60) customNote = it },
                        label = { Text("Specify dietary preference") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = "Food Allergies") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.commonAllergens.forEach { item ->
                        val selected = item in allergens
                        FilterChip(
                            selected = selected,
                            onClick = { if (selected) allergens.remove(item) else allergens.add(item) },
                            label = { Text(item) },
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "Preferred Cuisines & Spice Level") {
                Text("Preferred Cuisines", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecipeCatalog.cuisines.forEach { c ->
                        val sel = c in cuisines
                        FilterChip(
                            selected = sel,
                            onClick = { if (sel) cuisines.remove(c) else cuisines.add(c) },
                            label = { Text(c) },
                        )
                    }
                }
                Text("Spicy Food Preference", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.spiceLevels.forEach { sp ->
                        FilterChip(
                            selected = spice == sp,
                            onClick = { spice = sp },
                            label = { Text(sp) },
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "Ingredients to Avoid, Favourite & Disliked") {
                TagListEditor(
                    label = "Ingredients to avoid",
                    items = avoid,
                    draft = avoidDraft,
                    onDraftChange = { avoidDraft = it },
                    onAdd = {
                        val clean = avoidDraft.trim()
                        if (clean.isNotBlank() && clean !in avoid) avoid.add(clean)
                        avoidDraft = ""
                    },
                    onRemove = { avoid.remove(it) },
                )
                TagListEditor(
                    label = "Favourite ingredients",
                    items = favorites,
                    draft = favDraft,
                    onDraftChange = { favDraft = it },
                    onAdd = {
                        val clean = favDraft.trim()
                        if (clean.isNotBlank() && clean !in favorites) favorites.add(clean)
                        favDraft = ""
                    },
                    onRemove = { favorites.remove(it) },
                )
                TagListEditor(
                    label = "Disliked ingredients",
                    items = disliked,
                    draft = dislikeDraft,
                    onDraftChange = { dislikeDraft = it },
                    onAdd = {
                        val clean = dislikeDraft.trim()
                        if (clean.isNotBlank() && clean !in disliked) disliked.add(clean)
                        dislikeDraft = ""
                    },
                    onRemove = { disliked.remove(it) },
                )
            }
        }

        item {
            PrimaryCoralButton(
                text = "Save Dietary Preferences",
                icon = Icons.Rounded.Check,
                isLoading = uiState.isMutating,
                onClick = {
                    val tags = buildList {
                        if (style != "None" && style != "Other") add(style)
                        if (style == "Other" && customNote.isNotBlank()) add(customNote.trim())
                    }.distinct().take(15)
                    onSave(
                        tags,
                        allergens.toList().take(15),
                        ext.copy(
                            dietaryStyle = style,
                            customDietaryNote = customNote.trim(),
                            spiceLevel = spice,
                            avoidIngredients = avoid.toList(),
                            preferredCuisines = cuisines.toList(),
                            favoriteIngredients = favorites.toList(),
                            dislikedIngredients = disliked.toList(),
                        ),
                    )
                },
                tag = "save_dietary_preferences_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CookingPreferencesPage(
    uiState: WorkspaceUiState,
    onSave: (unitSystem: String, extendedPrefs: ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val profile = uiState.profile
    val ext = uiState.extendedPreferences

    var skill by remember(ext.cookingSkillLevel) { mutableStateOf(ext.cookingSkillLevel) }
    var maxMins by remember(ext.preferredCookMinutes) { mutableIntStateOf(ext.preferredCookMinutes) }
    var defaultServings by remember(ext.defaultServings) { mutableIntStateOf(ext.defaultServings) }
    var householdSize by remember(ext.householdSize) { mutableIntStateOf(ext.householdSize) }
    var unitSystem by remember(profile?.unitSystem) { mutableStateOf(profile?.unitSystem ?: "metric") }
    var tempUnit by remember(ext.temperatureUnit) { mutableStateOf(ext.temperatureUnit) }
    val equipment = remember(ext.kitchenEquipment) { mutableStateListOf<String>().apply { addAll(ext.kitchenEquipment) } }
    val mealTypes = remember(ext.preferredMealTypes) { mutableStateListOf<String>().apply { addAll(ext.preferredMealTypes) } }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.COOKING.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Skill & Time") {
                Text("Cooking Skill Level", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.skillLevels.forEach { lvl ->
                        FilterChip(selected = skill == lvl, onClick = { skill = lvl }, label = { Text(lvl) })
                    }
                }
                Text("Preferred Cooking Duration", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.cookDurationOptions.forEach { mins ->
                        FilterChip(
                            selected = maxMins == mins,
                            onClick = { maxMins = mins },
                            label = { Text(if (mins == 0) "Any" else "≤ ${mins}m") },
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "Servings, Units & Temperature") {
                StepperPreferenceRow(
                    label = "Default Serving Size",
                    valueText = "$defaultServings servings",
                    onDecrement = { if (defaultServings > 1) defaultServings-- },
                    onIncrement = { if (defaultServings < 20) defaultServings++ },
                )
                StepperPreferenceRow(
                    label = "Household Size",
                    valueText = "$householdSize people",
                    onDecrement = { if (householdSize > 1) householdSize-- },
                    onIncrement = { if (householdSize < 20) householdSize++ },
                )
                Text("Preferred Measurement System", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = unitSystem == "metric",
                        onClick = { unitSystem = "metric" },
                        label = { Text("Metric (g, ml)", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("unit_metric_chip"),
                    )
                    FilterChip(
                        selected = unitSystem == "imperial",
                        onClick = { unitSystem = "imperial" },
                        label = { Text("Imperial (oz, cups)", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("unit_imperial_chip"),
                    )
                }
                Text("Temperature Unit", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tempUnit == "C", onClick = { tempUnit = "C" }, label = { Text("Celsius (°C)") })
                    FilterChip(selected = tempUnit == "F", onClick = { tempUnit = "F" }, label = { Text("Fahrenheit (°F)") })
                }
            }
        }

        item {
            SettingsSectionCard(title = "Kitchen Equipment & Meal Types") {
                Text("Available Kitchen Equipment", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.equipmentOptions.forEach { eq ->
                        val sel = eq in equipment
                        FilterChip(
                            selected = sel,
                            onClick = { if (sel) equipment.remove(eq) else equipment.add(eq) },
                            label = { Text(eq) },
                        )
                    }
                }
                Text("Preferred Meal Types", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DefaultMealCategories.standard.forEach { cat ->
                        val sel = cat in mealTypes
                        FilterChip(
                            selected = sel,
                            onClick = {
                                if (sel && mealTypes.size > 1) mealTypes.remove(cat)
                                else if (!sel) mealTypes.add(cat)
                            },
                            label = { Text(cat) },
                        )
                    }
                }
            }
        }

        item {
            PrimaryCoralButton(
                text = "Save Cooking Preferences",
                icon = Icons.Rounded.Check,
                isLoading = uiState.isMutating,
                onClick = {
                    onSave(
                        unitSystem,
                        ext.copy(
                            cookingSkillLevel = skill,
                            preferredCookMinutes = maxMins,
                            defaultServings = defaultServings,
                            householdSize = householdSize,
                            temperatureUnit = tempUnit,
                            kitchenEquipment = equipment.toList(),
                            preferredMealTypes = mealTypes.toList(),
                        ),
                    )
                },
                tag = "save_cooking_preferences_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealGoalsSettingsPage(
    uiState: WorkspaceUiState,
    onSave: (ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val ext = uiState.extendedPreferences
    val goals = remember(ext.mealGoals) { mutableStateListOf<String>().apply { addAll(ext.mealGoals) } }
    var customGoal by remember(ext.customMealGoal) { mutableStateOf(ext.customMealGoal) }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.GOALS.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Optional Meal Goals") {
                Text(
                    text = "Select goals to guide Smart Kitchen recipe and waste-reduction suggestions. No medical or nutritional claims are generated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.mealGoalOptions.forEach { g ->
                        val sel = g in goals
                        FilterChip(
                            selected = sel,
                            onClick = { if (sel) goals.remove(g) else goals.add(g) },
                            label = { Text(g) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customGoal,
                    onValueChange = { if (it.length <= 80) customGoal = it },
                    label = { Text("Custom dietary goal (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            PrimaryCoralButton(
                text = "Save Meal Goals",
                icon = Icons.Rounded.Check,
                onClick = {
                    onSave(ext.copy(mealGoals = goals.toList(), customMealGoal = customGoal.trim()))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun NotificationSettingsPage(
    uiState: WorkspaceUiState,
    notificationPreference: NotificationPreference,
    onSaveNotificationPreference: (NotificationPreference) -> Unit,
    onSaveExtendedPreferences: (ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    val ext = uiState.extendedPreferences
    var hasOsPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasOsPermission = granted
    }

    var leadDays by remember(notificationPreference.expiryLeadDays) {
        mutableIntStateOf(notificationPreference.expiryLeadDays.coerceIn(1, 30))
    }
    var notifyExpiring by remember(notificationPreference.notifyExpiringSoon) { mutableStateOf(notificationPreference.notifyExpiringSoon) }
    var notifyExpired by remember(notificationPreference.notifyExpired) { mutableStateOf(notificationPreference.notifyExpired) }
    var notifyLowStock by remember(notificationPreference.notifyLowStock) { mutableStateOf(notificationPreference.notifyLowStock) }
    var notifyMealPlan by remember(notificationPreference.notifyMealPlanReminders) { mutableStateOf(notificationPreference.notifyMealPlanReminders) }
    var notifyShopping by remember(notificationPreference.notifyShoppingUpdates) { mutableStateOf(notificationPreference.notifyShoppingUpdates) }
    var notifyCooking by remember(ext.notifyCookingReminders) { mutableStateOf(ext.notifyCookingReminders) }
    var notifyRecs by remember(ext.notifyRecipeRecommendations) { mutableStateOf(ext.notifyRecipeRecommendations) }
    var notifyPromo by remember(ext.notifyPromotional) { mutableStateOf(ext.notifyPromotional) }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.NOTIFICATIONS.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        if (Build.VERSION.SDK_INT >= 33 && !hasOsPermission) {
            item {
                SettingsSectionCard(title = "System Permission") {
                    Text(
                        text = "Android notification permission is currently off. Enable it to receive timer and kitchen alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Allow Device Notifications")
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "Kitchen & Planning Alerts") {
                StepperPreferenceRow(
                    label = "Expiry Reminder Lead Time",
                    valueText = "$leadDays day(s)",
                    onDecrement = { if (leadDays > 1) leadDays-- },
                    onIncrement = { if (leadDays < 30) leadDays++ },
                )
                SettingsSwitchRow("Ingredient expiry reminders", notifyExpiring) { notifyExpiring = it }
                SettingsSwitchRow("Expired item notices", notifyExpired) { notifyExpired = it }
                SettingsSwitchRow("Low-stock alerts", notifyLowStock) { notifyLowStock = it }
                SettingsSwitchRow("Meal planning reminders", notifyMealPlan) { notifyMealPlan = it }
                SettingsSwitchRow("Grocery list reminders", notifyShopping) { notifyShopping = it }
                SettingsSwitchRow("Cooking timer & session reminders", notifyCooking) { notifyCooking = it }
                SettingsSwitchRow("Recipe recommendations", notifyRecs) { notifyRecs = it }
                SettingsSwitchRow("Promotional notifications", notifyPromo) { notifyPromo = it }
            }
        }

        item {
            PrimaryCoralButton(
                text = "Save Notification Preferences",
                icon = Icons.Rounded.Check,
                onClick = {
                    onSaveNotificationPreference(
                        notificationPreference.copy(
                            expiryLeadDays = leadDays,
                            notifyExpiringSoon = notifyExpiring,
                            notifyExpired = notifyExpired,
                            notifyLowStock = notifyLowStock,
                            notifyShoppingUpdates = notifyShopping,
                            notifyMealPlanReminders = notifyMealPlan,
                        ),
                    )
                    onSaveExtendedPreferences(
                        ext.copy(
                            notifyCookingReminders = notifyCooking,
                            notifyRecipeRecommendations = notifyRecs,
                            notifyPromotional = notifyPromo,
                        ),
                    )
                },
                tag = "save_account_notifications_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceAccessibilityPage(
    uiState: WorkspaceUiState,
    onSaveAppearance: (themeMode: String, extendedPrefs: ExtendedUserPreferences) -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val profile = uiState.profile
    val ext = uiState.extendedPreferences

    var themeMode by remember(profile?.themeMode) { mutableStateOf(profile?.themeMode ?: "system") }
    var textScale by remember(ext.textScaleMultiplier) { mutableStateOf(ext.textScaleMultiplier) }
    var reducedMotion by remember(ext.reducedMotion) { mutableStateOf(ext.reducedMotion) }
    var language by remember(ext.preferredLanguage) { mutableStateOf(ext.preferredLanguage) }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.APPEARANCE.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Theme") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = themeMode == "light",
                        onClick = {
                            themeMode = "light"
                            onSaveAppearance("light", ext.copy(textScaleMultiplier = textScale, reducedMotion = reducedMotion, preferredLanguage = language))
                        },
                        leadingIcon = { Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Light") },
                        modifier = Modifier.testTag("theme_light_chip"),
                    )
                    FilterChip(
                        selected = themeMode == "dark",
                        onClick = {
                            themeMode = "dark"
                            onSaveAppearance("dark", ext.copy(textScaleMultiplier = textScale, reducedMotion = reducedMotion, preferredLanguage = language))
                        },
                        leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Dark") },
                        modifier = Modifier.testTag("theme_dark_chip"),
                    )
                    FilterChip(
                        selected = themeMode == "system",
                        onClick = {
                            themeMode = "system"
                            onSaveAppearance("system", ext.copy(textScaleMultiplier = textScale, reducedMotion = reducedMotion, preferredLanguage = language))
                        },
                        leadingIcon = { Icon(Icons.Rounded.SettingsBrightness, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("System") },
                        modifier = Modifier.testTag("theme_system_chip"),
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = "Accessibility & Display") {
                Text("Text Size", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        0.9f to "Compact",
                        1.0f to "Default",
                        1.15f to "Large",
                        1.3f to "Extra Large",
                    ).forEach { (scale, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(textScale - scale) < 0.03f,
                            onClick = {
                                textScale = scale
                                onSaveAppearance(themeMode, ext.copy(textScaleMultiplier = scale, reducedMotion = reducedMotion, preferredLanguage = language))
                            },
                            label = { Text(label) },
                        )
                    }
                }
                SettingsSwitchRow(
                    label = "Reduce motion & animations",
                    checked = reducedMotion,
                ) { next ->
                    reducedMotion = next
                    onSaveAppearance(themeMode, ext.copy(textScaleMultiplier = textScale, reducedMotion = next, preferredLanguage = language))
                }
                Text("Language", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtendedUserPreferences.languageOptions.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = {
                                language = lang
                                onSaveAppearance(themeMode, ext.copy(textScaleMultiplier = textScale, reducedMotion = reducedMotion, preferredLanguage = lang))
                            },
                            label = { Text(lang) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HouseholdSettingsPage(
    uiState: WorkspaceUiState,
    isGuestMode: Boolean,
    onOpenWorkspaceSwitcher: () -> Unit,
    onOpenMembers: () -> Unit,
    onOpenPantry: () -> Unit,
    onOpenShopping: () -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    SettingsSubPageScaffold(
        title = AccountSettingsPage.HOUSEHOLD.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Active Kitchen Profile") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.activeFamily?.name ?: "No kitchen selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${uiState.activeMembers.size} member(s) • ${uiState.families.size} kitchen(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.activeFamily != null) {
                        RoleBadge(role = uiState.currentUserRole)
                    }
                }
                OutlinedButton(
                    onClick = onOpenWorkspaceSwitcher,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_switch_workspace_button"),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch Kitchen Workspace (${uiState.families.size})")
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    SettingsMenuRow(
                        icon = Icons.Rounded.Groups,
                        title = "Household Members & Invites",
                        subtitle = if (isGuestMode) "Local guest kitchen" else "Manage roles, invitations & membership",
                        valueText = "${uiState.activeMembers.size}",
                        onClick = onOpenMembers,
                        tag = "household_open_members",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SettingsMenuRow(
                        icon = Icons.Rounded.Inventory2,
                        title = "Pantry Settings & Stock",
                        subtitle = "Manage pantry items, storage & low-stock rules",
                        onClick = onOpenPantry,
                        tag = "household_open_pantry",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SettingsMenuRow(
                        icon = Icons.Rounded.ShoppingCart,
                        title = "Shared Shopping Lists",
                        subtitle = "Collaborative lists, assignments & budgets",
                        onClick = onOpenShopping,
                        tag = "household_open_shopping",
                    )
                }
            }
        }
    }
}

@Composable
internal fun SecurityPrivacySettingsPage(
    uiState: WorkspaceUiState,
    isGuestMode: Boolean,
    authProviderLabel: String,
    isEmailVerified: Boolean,
    isEmailPasswordAccount: Boolean,
    onSendPasswordReset: (() -> Unit)?,
    onResendVerification: (() -> Unit)?,
    onBuildExportData: () -> String,
    onDeleteAccount: (() -> Unit)?,
    onSignOutClick: () -> Unit,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    val extended = FamilyFeastThemeTokens.extended
    var showDeleteConfirm by remember { mutableStateOf(false) }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.SECURITY.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Account & Verification") {
                Text(
                    text = "Sign-in method: $authProviderLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!isGuestMode) {
                    KitchenStatusBadge(
                        text = if (isEmailVerified || !isEmailPasswordAccount) "Verified account" else "Email verification pending",
                        icon = if (isEmailVerified || !isEmailPasswordAccount) Icons.Rounded.VerifiedUser else Icons.Rounded.WarningAmber,
                        containerColor = if (isEmailVerified || !isEmailPasswordAccount) extended.successContainer else extended.warningContainer,
                        contentColor = if (isEmailVerified || !isEmailPasswordAccount) extended.onSuccessContainer else extended.onWarningContainer,
                    )
                }
                if (isEmailPasswordAccount && !isEmailVerified && onResendVerification != null) {
                    OutlinedButton(
                        onClick = onResendVerification,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Resend Verification Email")
                    }
                }
                if (isEmailPasswordAccount && onSendPasswordReset != null) {
                    OutlinedButton(
                        onClick = onSendPasswordReset,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send Password Reset Email")
                    }
                } else if (!isGuestMode) {
                    Text(
                        text = "Password recovery and two-factor authentication are managed through your $authProviderLabel account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = "Sessions & Personal Data") {
                Text(
                    text = "Active session: This Android device (${Build.MODEL}). Signing out clears local session state on this device only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        val exportJson = onBuildExportData()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Family Feast Personal Data Export")
                            putExtra(Intent.EXTRA_TEXT, exportJson)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export Personal Data"))
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Personal Kitchen Data")
                }
            }
        }

        item {
            SettingsSectionCard(title = "Account Actions") {
                OutlinedButton(
                    onClick = onSignOutClick,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Text(if (isGuestMode) "Exit Guest Mode" else "Log Out")
                }
                if (!isGuestMode && onDeleteAccount != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = {
                Text(
                    "This permanently deletes your authentication account. For security, Firebase may require a recent sign-in before completing deletion.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
internal fun HelpSupportSettingsPage(
    uiState: WorkspaceUiState,
    onBack: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    var expandedFaq by remember { mutableIntStateOf(-1) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }

    val faqs = remember {
        listOf(
            "How does Cook with what you have work?" to "Smart Kitchen compares available pantry stock with your family cookbook ingredients, highlights expiring items, and ranks matches using your dietary and time preferences.",
            "Does marking a meal or shopping trip auto-deduct my pantry?" to "No. Family Feast never changes pantry quantities silently. You explicitly confirm pantry sync after a shopping trip or post-cook prompt.",
            "How do family workspaces stay private?" to "Each kitchen workspace is isolated by membership and role (Owner, Editor, Viewer) enforced in Cloud Firestore security rules.",
            "Can I use the app offline or in Guest Mode?" to "Guest Mode stores recipes locally on your device. Signed-in accounts also cache active cook mode recovery snapshots locally.",
        )
    }

    SettingsSubPageScaffold(
        title = AccountSettingsPage.HELP.title,
        uiState = uiState,
        onBack = onBack,
        onClearMessages = onClearMessages,
        bottomPadding = bottomPadding,
    ) {
        item {
            SettingsSectionCard(title = "Frequently Asked Questions") {
                faqs.forEachIndexed { index, (q, a) ->
                    val open = expandedFaq == index
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedFaq = if (open) -1 else index }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = q,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                            )
                        }
                        AnimatedVisibility(visible = open) {
                            Text(
                                text = a,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        if (index < faqs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "Support & Feedback") {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:support@familyfeast.app")
                            putExtra(Intent.EXTRA_SUBJECT, "Family Feast Support / Issue Report (v${BuildConfig.VERSION_NAME})")
                            putExtra(Intent.EXTRA_TEXT, "App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\nDevice: ${Build.MODEL}\n\nDescribe the issue or feedback:\n")
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "Contact Support")) }
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Rounded.Feedback, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Report an Issue / Contact Support")
                }
                OutlinedButton(
                    onClick = { showPrivacySheet = true },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Privacy Policy")
                }
                OutlinedButton(
                    onClick = { showTermsSheet = true },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Text("Terms and Conditions")
                }
                Text(
                    text = "Application Version: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showPrivacySheet) {
        AlertDialog(
            onDismissRequest = { showPrivacySheet = false },
            title = { Text("Privacy Policy Summary") },
            text = {
                Text("Family Feast stores your profile, recipes, pantry inventory, meal plans, and shopping lists strictly scoped to your user account and private family workspaces. Personal preferences saved on device stay in local DataStore storage.")
            },
            confirmButton = { TextButton(onClick = { showPrivacySheet = false }) { Text("Close") } },
        )
    }

    if (showTermsSheet) {
        AlertDialog(
            onDismissRequest = { showTermsSheet = false },
            title = { Text("Terms & Food Safety Notice") },
            text = {
                Text("Family Feast provides kitchen organization, recipe scaling, and AI-assisted drafting. Expiry reminders and dietary filters are convenience aids only and do not guarantee allergen or food safety. Always inspect ingredients and food labels before cooking or serving.")
            },
            confirmButton = { TextButton(onClick = { showTermsSheet = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun StepperPreferenceRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
            }
            IconButton(onClick = onIncrement, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagListEditor(
    label: String,
    items: List<String>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 40) onDraftChange(it) },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onAdd,
                enabled = draft.trim().isNotEmpty(),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("Add")
            }
        }
        if (items.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    FilterChip(
                        selected = true,
                        onClick = { onRemove(item) },
                        label = { Text("$item ×") },
                    )
                }
            }
        }
    }
}
