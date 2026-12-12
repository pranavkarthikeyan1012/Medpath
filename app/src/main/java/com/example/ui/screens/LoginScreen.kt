package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.auth.OtpDispatchResult
import com.example.auth.RegistrationRequest
import com.example.data.HealthDataManager
import com.example.data.TamilNaduDirectory
import com.example.security.SecurityUtils
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.PatientAvatar
import com.example.ui.components.SukamWordmark
import com.example.ui.theme.*
import com.example.utils.PermissionStatusHelper
import com.example.utils.ProfilePhotoManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(0) } // 0 = Email Sign In, 1 = Phone OTP, 2 = Register
    var email by remember { mutableStateOf("arun.kumar@sukam.tn.gov.in") }
    var password by remember { mutableStateOf("password123") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    // Phone OTP auth state
    var phoneNumber by remember { mutableStateOf("9876543210") }
    var otpCode by remember { mutableStateOf("") }
    var otpDispatch by remember { mutableStateOf<OtpDispatchResult?>(null) }
    var cooldownSeconds by remember { mutableStateOf(0) }

    // Registration form state
    var regFullName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPhone by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var regPasswordVisible by remember { mutableStateOf(false) }
    var regDob by remember { mutableStateOf("") }
    var regGender by remember { mutableStateOf(TamilNaduDirectory.genders.first()) }
    var regDistrict by remember { mutableStateOf("Chennai") }
    var regState by remember { mutableStateOf("Tamil Nadu") }
    var regAddress by remember { mutableStateOf("") }
    var regBloodGroup by remember { mutableStateOf("Unknown") }
    var regEmergencyName by remember { mutableStateOf("") }
    var regEmergencyPhone by remember { mutableStateOf("") }
    var regEmergencyRelation by remember { mutableStateOf(TamilNaduDirectory.emergencyRelationships.first()) }
    var regPhotoUri by remember { mutableStateOf<String?>(null) }
    var regAcceptedTerms by remember { mutableStateOf(false) }

    var genderMenuExpanded by remember { mutableStateOf(false) }
    var districtMenuExpanded by remember { mutableStateOf(false) }
    var bloodMenuExpanded by remember { mutableStateOf(false) }
    var relationMenuExpanded by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    // Pre-login required access & consent state
    val storedConsent by HealthDataManager.preLoginAccessConsent.collectAsStateWithLifecycle()
    var accessConsentAccepted by remember(storedConsent) { mutableStateOf(storedConsent) }
    var permissionSnapshot by remember { mutableStateOf(PermissionStatusHelper.getSnapshot(context)) }
    var permissionsPromptedOnce by remember { mutableStateOf(false) }
    var showPreLoginAccessDialog by remember { mutableStateOf(false) }
    var pendingAuthAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val requiredRuntimePermissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val allCorePermissionsGranted = permissionSnapshot.anyLocationGranted &&
        permissionSnapshot.notificationsGranted &&
        permissionSnapshot.cameraGranted &&
        permissionSnapshot.microphoneGranted

    val batchPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionSnapshot = PermissionStatusHelper.getSnapshot(context)
        permissionsPromptedOnce = true
        if (permissionSnapshot.anyLocationGranted) {
            scope.launch {
                HealthDataManager.refreshLocationAndNearbyHospitals(context)
            }
        }
        val queued = pendingAuthAction
        if (queued != null && accessConsentAccepted &&
            (permissionSnapshot.anyLocationGranted || permissionsPromptedOnce)
        ) {
            showPreLoginAccessDialog = false
            pendingAuthAction = null
            HealthDataManager.setPreLoginAccessConsent(true)
            queued()
        }
    }

    fun gateWithRequiredAccess(onProceed: () -> Unit) {
        permissionSnapshot = PermissionStatusHelper.getSnapshot(context)
        val hasDeviceAccess = allCorePermissionsGranted ||
            (permissionsPromptedOnce && permissionSnapshot.anyLocationGranted)
        if (accessConsentAccepted && hasDeviceAccess) {
            HealthDataManager.setPreLoginAccessConsent(true)
            if (permissionSnapshot.anyLocationGranted) {
                scope.launch {
                    HealthDataManager.refreshLocationAndNearbyHospitals(context)
                }
            }
            onProceed()
        } else {
            pendingAuthAction = onProceed
            showPreLoginAccessDialog = true
        }
    }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri, "reg_preview")
            if (saved != null) regPhotoUri = saved
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captureUri = pendingCaptureUri
        if (success && captureUri != null) {
            val saved = ProfilePhotoManager.saveProfilePhotoFromUri(context, captureUri, "reg_preview")
            if (saved != null) regPhotoUri = saved
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionSnapshot = PermissionStatusHelper.getSnapshot(context)
        if (granted) {
            val uri = ProfilePhotoManager.createCameraCaptureUri(context, "reg")
            pendingCaptureUri = uri
            if (uri != null) cameraLauncher.launch(uri)
        } else {
            errorMessage = "Camera permission denied. You can select a photo via Photo Picker instead."
        }
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (showPreLoginAccessDialog) {
        AlertDialog(
            onDismissRequest = { showPreLoginAccessDialog = false },
            shape = ShapeDialog,
            modifier = Modifier.testTag("prelogin_access_dialog"),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MedPathPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Required App Access & Consent", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Before signing in to SUKAM, please grant device permissions and confirm clinical data handling consent:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary
                    )
                    PermissionChecklistRow("Location (Nearby Public & Private Hospitals)", permissionSnapshot.anyLocationGranted)
                    PermissionChecklistRow("Notifications (Medicine & Visit Reminders)", permissionSnapshot.notificationsGranted)
                    PermissionChecklistRow("Camera (Document & Prescription OCR)", permissionSnapshot.cameraGranted)
                    PermissionChecklistRow("Microphone (Voice Triage Input)", permissionSnapshot.microphoneGranted)

                    HorizontalDivider(color = MedPathBorder)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = accessConsentAccepted,
                            onCheckedChange = {
                                accessConsentAccepted = it
                                HealthDataManager.setPreLoginAccessConsent(it)
                            },
                            modifier = Modifier.testTag("dialog_access_consent_checkbox")
                        )
                        Text(
                            text = "I accept SUKAM data privacy & permission access terms before logging in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            if (!allCorePermissionsGranted) {
                                batchPermissionsLauncher.launch(requiredRuntimePermissions)
                            } else {
                                showPreLoginAccessDialog = false
                                HealthDataManager.setPreLoginAccessConsent(true)
                                val action = pendingAuthAction
                                pendingAuthAction = null
                                action?.invoke()
                            }
                        },
                        enabled = accessConsentAccepted,
                        shape = ShapeButton,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_grant_and_continue_button")
                    ) {
                        Text(
                            text = if (allCorePermissionsGranted) "Continue to Sign In" else "Grant Permissions & Continue",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (permissionsPromptedOnce && !permissionSnapshot.anyLocationGranted) {
                        OutlinedButton(
                            onClick = {
                                showPreLoginAccessDialog = false
                                HealthDataManager.setPreLoginAccessConsent(true)
                                val action = pendingAuthAction
                                pendingAuthAction = null
                                action?.invoke()
                            },
                            enabled = accessConsentAccepted,
                            shape = ShapeButton,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Continue with Manual District Fallback")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPreLoginAccessDialog = false
                    pendingAuthAction = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            initialIdentifier = email,
            onDismiss = { showForgotPasswordDialog = false },
            onPasswordResetSuccess = { msg ->
                showForgotPasswordDialog = false
                infoMessage = msg
                errorMessage = null
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            // Top Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { navController.navigate("landing") }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Welcome",
                            tint = MedPathPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    SukamWordmark(showTamil = true)
                }

                AccessibilityTopBarAction(
                    onOpenDialog = { showAccessibilityDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (selectedTab == 2) "Create SUKAM Patient Account" else "Sign In to SUKAM",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (selectedTab == 2)
                    "Register to receive a unique SUKAM Patient ID (SUK-TN-XXXXXX) and securely manage your health timeline."
                else
                    "Access your SUKAM personal medical records, medications, dietary guidance, and consent controls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Pre-login Required App Access & Consent Card
            Card(
                modifier = Modifier.fillMaxWidth().testTag("prelogin_access_card"),
                shape = ShapeCardLarge,
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, if (accessConsentAccepted && allCorePermissionsGranted) status_taken_border else MedPathPrimary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pre-Login Required Access & Consent",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextPrimary
                            )
                        }
                        Surface(
                            shape = ShapeTag,
                            color = if (accessConsentAccepted && allCorePermissionsGranted) status_taken_bg else MedPathWarningBg
                        ) {
                            Text(
                                text = if (accessConsentAccepted && allCorePermissionsGranted) "READY" else "ACTION NEEDED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (accessConsentAccepted && allCorePermissionsGranted) status_taken_green else MedPathWarningText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    PermissionChecklistRow("Location (Nearby Public & Private Hospitals)", permissionSnapshot.anyLocationGranted)
                    PermissionChecklistRow("Notifications (Medication & Visit Alerts)", permissionSnapshot.notificationsGranted)
                    PermissionChecklistRow("Camera & Audio (OCR Scan & Voice Triage)", permissionSnapshot.cameraGranted && permissionSnapshot.microphoneGranted)

                    Button(
                        onClick = { batchPermissionsLauncher.launch(requiredRuntimePermissions) },
                        shape = ShapeButton,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (allCorePermissionsGranted) MedPathMint else MedPathPrimary,
                            contentColor = if (allCorePermissionsGranted) MedPathPrimary else Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("grant_all_permissions_button")
                    ) {
                        Icon(
                            imageVector = if (allCorePermissionsGranted) Icons.Default.CheckCircle else Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (allCorePermissionsGranted) "All Device Permissions Granted" else "Grant Required Permissions",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = accessConsentAccepted,
                            onCheckedChange = { checked ->
                                accessConsentAccepted = checked
                                HealthDataManager.setPreLoginAccessConsent(checked)
                            },
                            modifier = Modifier.testTag("prelogin_access_consent_checkbox")
                        )
                        Text(
                            text = "I grant SUKAM access to required device permissions and consent to on-device clinical record management before signing in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Auth Mode Tabs: Email, Phone OTP, Register
            Surface(
                shape = ShapeCard,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MedPathBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            errorMessage = null
                        },
                        modifier = Modifier.testTag("tab_login_email"),
                        text = {
                            Text(
                                "Sign In",
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            errorMessage = null
                        },
                        modifier = Modifier.testTag("tab_login_phone"),
                        text = {
                            Text(
                                "Phone OTP",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            errorMessage = null
                        },
                        modifier = Modifier.testTag("tab_register"),
                        text = {
                            Text(
                                "Register",
                                fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (errorMessage != null) {
                Surface(
                    shape = ShapeCard,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (infoMessage != null) {
                Surface(
                    shape = ShapeCard,
                    color = MedPathMint,
                    border = BorderStroke(1.dp, status_taken_border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = infoMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MedPathTextPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            when (selectedTab) {
                0 -> {
                    // EMAIL & PASSWORD SIGN IN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Email Address", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                placeholder = { Text("citizen@example.com") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
                                shape = ShapeInput
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text("Password", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                placeholder = { Text("Enter password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                                shape = ShapeInput
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = rememberMe,
                                        onCheckedChange = { rememberMe = it }
                                    )
                                    Text("Remember me", style = MaterialTheme.typography.bodyMedium)
                                }
                                TextButton(onClick = { showForgotPasswordDialog = true }) {
                                    Text("Forgot Password?", fontWeight = FontWeight.SemiBold)
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    if (isSubmitting) return@Button
                                    gateWithRequiredAccess {
                                        isSubmitting = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = HealthDataManager.loginWithEmailResult(email, password, rememberMe)
                                            isSubmitting = false
                                            if (res.success) {
                                                navController.navigate("dashboard") {
                                                    popUpTo("landing") { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            } else {
                                                errorMessage = res.errorMessage ?: "Sign in failed."
                                            }
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("login_email_submit"),
                                shape = ShapeButton
                            ) {
                                Text(
                                    if (isSubmitting) "Signing In..." else "Sign In with Email",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // PHONE OTP SIGN IN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Indian Mobile Number (+91)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = ShapeInput,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MedPathBorder),
                                    modifier = Modifier.width(68.dp).height(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("+91", fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                                    }
                                }
                                OutlinedTextField(
                                    value = phoneNumber,
                                    onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() || ch == ' ' }.take(12) },
                                    placeholder = { Text("98765 43210") },
                                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.weight(1f).testTag("login_phone_input"),
                                    shape = ShapeInput
                                )
                            }

                            val activeDispatch = otpDispatch
                            if (activeDispatch == null || !activeDispatch.success) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        val res = HealthDataManager.requestPhoneOtp(phoneNumber)
                                        if (res != null && res.success) {
                                            otpDispatch = res
                                            cooldownSeconds = res.resendCooldownSeconds
                                            errorMessage = null
                                        } else {
                                            errorMessage = res?.statusMessage ?: "Unable to dispatch OTP."
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("request_otp_button"),
                                    shape = ShapeButton
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate OTP Verification Code", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    shape = ShapeCard,
                                    color = if (activeDispatch.isLiveCarrierConfigured) MedPathMint else MedPathWarningBg,
                                    border = BorderStroke(1.dp, if (activeDispatch.isLiveCarrierConfigured) status_taken_border else MedPathWarningBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (activeDispatch.isLiveCarrierConfigured) Icons.Default.MarkChatRead else Icons.Default.Info,
                                            contentDescription = null,
                                            tint = if (activeDispatch.isLiveCarrierConfigured) MedPathPrimary else MedPathWarningText
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = activeDispatch.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MedPathTextPrimary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                Text("Enter 6-Digit OTP", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { if (it.length <= 6) otpCode = it.filter { ch -> ch.isDigit() } },
                                    placeholder = { Text("6-digit code") },
                                    leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("login_otp_input"),
                                    shape = ShapeInput
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (cooldownSeconds > 0) "Resend available in ${cooldownSeconds}s" else "Ready to resend",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        enabled = cooldownSeconds == 0,
                                        onClick = {
                                            val res = HealthDataManager.requestPhoneOtp(phoneNumber)
                                            if (res != null && res.success) {
                                                otpDispatch = res
                                                cooldownSeconds = res.resendCooldownSeconds
                                                errorMessage = null
                                            } else {
                                                errorMessage = res?.statusMessage
                                            }
                                        }
                                    ) {
                                        Text("Resend OTP")
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        gateWithRequiredAccess {
                                            scope.launch {
                                                val res = HealthDataManager.verifyPhoneOtpResult(phoneNumber, otpCode, rememberMe)
                                                if (res.success) {
                                                    navController.navigate("dashboard") {
                                                        popUpTo("landing") { inclusive = true }
                                                        launchSingleTop = true
                                                    }
                                                } else {
                                                    errorMessage = res.errorMessage ?: "Invalid OTP."
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("verify_otp_button"),
                                    shape = ShapeButton
                                ) {
                                    Text("Verify OTP & Sign In", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // FULL REGISTRATION WITH SUKAM PATIENT ID GENERATION
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Optional Profile Photo Picker / Camera Capture
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PatientAvatar(
                                    name = regFullName.ifBlank { "SU" },
                                    photoUri = regPhotoUri,
                                    size = 58.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Profile Photo (Optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = ShapeButton,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Gallery", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    val uri = ProfilePhotoManager.createCameraCaptureUri(context, "reg")
                                                    pendingCaptureUri = uri
                                                    if (uri != null) cameraLauncher.launch(uri)
                                                } else {
                                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                }
                                            },
                                            shape = ShapeButton,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Camera", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = regFullName,
                                onValueChange = { regFullName = it },
                                label = { Text("Full Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("reg_name_input"),
                                shape = ShapeInput
                            )

                            OutlinedTextField(
                                value = regEmail,
                                onValueChange = { regEmail = it },
                                label = { Text("Email Address *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth().testTag("reg_email_input"),
                                shape = ShapeInput
                            )

                            OutlinedTextField(
                                value = regPhone,
                                onValueChange = { regPhone = it.filter { ch -> ch.isDigit() || ch == ' ' || ch == '+' }.take(14) },
                                label = { Text("Mobile Number (+91) *") },
                                placeholder = { Text("9876543210") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth().testTag("reg_phone_input"),
                                shape = ShapeInput
                            )

                            OutlinedTextField(
                                value = regPassword,
                                onValueChange = { regPassword = it },
                                label = { Text("Password *") },
                                singleLine = true,
                                visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                                        Icon(
                                            imageVector = if (regPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle password visibility"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("reg_password_input"),
                                shape = ShapeInput
                            )

                            if (regPassword.isNotEmpty()) {
                                val strength = SecurityUtils.validatePasswordStrength(regPassword)
                                Text(
                                    text = if (strength.isValid) "Password strength: ${strength.label}" else strength.guidance,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (strength.isValid) MedPathPrimary else MaterialTheme.colorScheme.error
                                )
                            }

                            OutlinedTextField(
                                value = regConfirmPassword,
                                onValueChange = { regConfirmPassword = it },
                                label = { Text("Confirm Password *") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("reg_confirm_password_input"),
                                shape = ShapeInput
                            )

                            // DOB + Live Age calculation
                            val liveAge = remember(regDob) { SecurityUtils.calculateAgeFromDob(regDob) }
                            OutlinedTextField(
                                value = regDob,
                                onValueChange = { regDob = it },
                                label = { Text("Date of Birth (DD/MM/YYYY) *") },
                                placeholder = { Text("15/08/1992") },
                                supportingText = {
                                    if (liveAge != null) {
                                        Text("Calculated age: $liveAge years", color = MedPathPrimary, fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("Format: DD/MM/YYYY")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("reg_dob_input"),
                                shape = ShapeInput
                            )

                            // Gender + Blood Group dropdowns
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExposedDropdownMenuBox(
                                    expanded = genderMenuExpanded,
                                    onExpandedChange = { genderMenuExpanded = it },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = regGender,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Gender *") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderMenuExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = ShapeInput
                                    )
                                    ExposedDropdownMenu(
                                        expanded = genderMenuExpanded,
                                        onDismissRequest = { genderMenuExpanded = false }
                                    ) {
                                        TamilNaduDirectory.genders.forEach { g ->
                                            DropdownMenuItem(
                                                text = { Text(g) },
                                                onClick = {
                                                    regGender = g
                                                    genderMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                ExposedDropdownMenuBox(
                                    expanded = bloodMenuExpanded,
                                    onExpandedChange = { bloodMenuExpanded = it },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = regBloodGroup,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Blood Group") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bloodMenuExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = ShapeInput
                                    )
                                    ExposedDropdownMenu(
                                        expanded = bloodMenuExpanded,
                                        onDismissRequest = { bloodMenuExpanded = false }
                                    ) {
                                        TamilNaduDirectory.bloodGroups.forEach { bg ->
                                            DropdownMenuItem(
                                                text = { Text(bg) },
                                                onClick = {
                                                    regBloodGroup = bg
                                                    bloodMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Tamil Nadu District dropdown
                            ExposedDropdownMenuBox(
                                expanded = districtMenuExpanded,
                                onExpandedChange = { districtMenuExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = regDistrict,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Tamil Nadu District *") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtMenuExpanded) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth().testTag("reg_district_dropdown"),
                                    shape = ShapeInput
                                )
                                ExposedDropdownMenu(
                                    expanded = districtMenuExpanded,
                                    onDismissRequest = { districtMenuExpanded = false }
                                ) {
                                    TamilNaduDirectory.districts.forEach { d ->
                                        DropdownMenuItem(
                                            text = { Text(d) },
                                            onClick = {
                                                regDistrict = d
                                                districtMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = regAddress,
                                onValueChange = { regAddress = it },
                                label = { Text("Residential Address (Optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = ShapeInput
                            )

                            HorizontalDivider(color = MedPathBorder)
                            Text("Emergency Contact (Recommended)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                            OutlinedTextField(
                                value = regEmergencyName,
                                onValueChange = { regEmergencyName = it },
                                label = { Text("Contact Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = ShapeInput
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = regEmergencyPhone,
                                    onValueChange = { regEmergencyPhone = it.take(14) },
                                    label = { Text("Contact Phone") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.weight(1.2f),
                                    shape = ShapeInput
                                )

                                ExposedDropdownMenuBox(
                                    expanded = relationMenuExpanded,
                                    onExpandedChange = { relationMenuExpanded = it },
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    OutlinedTextField(
                                        value = regEmergencyRelation,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Relation") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = relationMenuExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = ShapeInput
                                    )
                                    ExposedDropdownMenu(
                                        expanded = relationMenuExpanded,
                                        onDismissRequest = { relationMenuExpanded = false }
                                    ) {
                                        TamilNaduDirectory.emergencyRelationships.forEach { rel ->
                                            DropdownMenuItem(
                                                text = { Text(rel) },
                                                onClick = {
                                                    regEmergencyRelation = rel
                                                    relationMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Consent Checkbox
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = regAcceptedTerms,
                                    onCheckedChange = { regAcceptedTerms = it },
                                    modifier = Modifier.testTag("reg_terms_checkbox")
                                )
                                Text(
                                    text = "I consent to storing my health records locally in SUKAM under my unique SUK-TN Patient ID and consent-based sharing controls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MedPathTextSecondary
                                )
                            }

                            Button(
                                onClick = {
                                    if (isSubmitting) return@Button
                                    gateWithRequiredAccess {
                                        isSubmitting = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = HealthDataManager.registerUser(
                                                RegistrationRequest(
                                                    fullName = regFullName,
                                                    email = regEmail,
                                                    phone = regPhone,
                                                    password = regPassword,
                                                    confirmPassword = regConfirmPassword,
                                                    dob = regDob,
                                                    gender = regGender,
                                                    district = regDistrict,
                                                    state = regState,
                                                    address = regAddress,
                                                    bloodGroup = regBloodGroup,
                                                    emergencyContactName = regEmergencyName,
                                                    emergencyContactPhone = regEmergencyPhone,
                                                    emergencyContactRelation = regEmergencyRelation,
                                                    profilePhotoUri = regPhotoUri,
                                                    acceptedTerms = regAcceptedTerms
                                                )
                                            )
                                            isSubmitting = false
                                            if (res.success) {
                                                navController.navigate("dashboard") {
                                                    popUpTo("landing") { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            } else {
                                                errorMessage = res.errorMessage ?: "Registration failed."
                                            }
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("reg_submit_button"),
                                shape = ShapeButton
                            ) {
                                Text(
                                    text = if (isSubmitting) "Generating SUKAM ID..." else "Register & Generate SUKAM ID",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Fast Demonstration Access Card clearly marked DEMO DATA
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeCardLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = ShapeIconBox,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Sample Patient Demo Access", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Preview with Arun Kumar (SUK-TN-000001)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        DemoDataBadge()
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            gateWithRequiredAccess {
                                HealthDataManager.loginAsDemo()
                                navController.navigate("dashboard") {
                                    popUpTo("landing") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("login_demo_button"),
                        shape = ShapeButton
                    ) {
                        Text("Continue as Arun Kumar (Demo)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Your SUKAM health data is stored on-device with salted PBKDF2 credential verification and strict Patient ID consent boundaries.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    label: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (granted) status_taken_green else MedPathWarningText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MedPathTextPrimary
            )
        }
        Text(
            text = if (granted) "Granted" else "Pending",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (granted) status_taken_green else MedPathWarningText
        )
    }
}

@Composable
private fun ForgotPasswordDialog(
    initialIdentifier: String,
    onDismiss: () -> Unit,
    onPasswordResetSuccess: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var identifier by remember { mutableStateOf(initialIdentifier) }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var dispatchResult by remember { mutableStateOf<OtpDispatchResult?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ShapeDialog,
        title = { Text("Account Password Recovery", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your registered email or mobile number to verify recovery and set a new password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = identifier,
                    onValueChange = { identifier = it },
                    label = { Text("Registered Email or Phone") },
                    singleLine = true,
                    shape = ShapeInput,
                    modifier = Modifier.fillMaxWidth()
                )

                if (dispatchResult != null) {
                    Surface(
                        shape = ShapeCard,
                        color = MedPathWarningBg,
                        border = BorderStroke(1.dp, MedPathWarningBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = dispatchResult!!.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(6) },
                        label = { Text("Verification Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (dispatchResult == null) {
                Button(
                    onClick = {
                        val res = HealthDataManager.requestPasswordRecovery(identifier)
                        if (res != null && res.success) {
                            dispatchResult = res
                            errorText = null
                        } else {
                            errorText = res?.statusMessage ?: "Unable to initiate recovery."
                        }
                    },
                    shape = ShapeButton
                ) {
                    Text("Send Code", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            val res = HealthDataManager.completePasswordRecovery(identifier, code, newPassword)
                            if (res.success) {
                                onPasswordResetSuccess(res.infoMessage ?: "Password reset successful.")
                            } else {
                                errorText = res.errorMessage ?: "Reset failed."
                            }
                        }
                    },
                    shape = ShapeButton
                ) {
                    Text("Update Password", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
