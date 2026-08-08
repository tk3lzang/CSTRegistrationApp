package com.example.cstregistrationapp // 👈 Ensure this matches your package name

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Dynamic Back-Paper Data Model
data class BackModule(
    var code: String = "",
    var name: String = ""
)

// App Navigation States
enum class AppScreenState {
    LANDING_SCREEN,
    WIZARD_FORM,
    SUCCESS_SCREEN,
    ERROR_SCREEN
}

// Custom Institutional CST Color Palette
private val CSTNavyPrimary = Color(0xFF1E3A8A)
private val CSTNavyDark = Color(0xFF0F172A)
private val CSTBlueAccent = Color(0xFF2563EB)
private val CSTLightBackground = Color(0xFFF8FAFC)
private val CSTBorderColor = Color(0xFFCBD5E1)
private val CSTRoleAmber = Color(0xFFD97706)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = CSTNavyPrimary,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFDBEAFE),
                    onPrimaryContainer = CSTNavyDark,
                    secondary = CSTBlueAccent,
                    background = CSTLightBackground,
                    surface = Color.White,
                    surfaceVariant = Color(0xFFF1F5F9),
                    outline = CSTBorderColor
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CSTMainPortalApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CSTMainPortalApp() {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Navigation & App State
    var screenState by remember { mutableStateOf(AppScreenState.LANDING_SCREEN) }
    var currentStep by remember { mutableIntStateOf(1) }
    var errorMessage by remember { mutableStateOf("") }
    var submissionTimestamp by remember { mutableStateOf("") }

    // Services Bottom Sheet Menu State
    var showServicesMenuSheet by remember { mutableStateOf(false) }
    var activePolicyDialog by remember { mutableStateOf<String?>(null) }

    // Validation Trigger
    var showStep1ValidationErrors by remember { mutableStateOf(false) }

    // --- STEP 1 FIELDS: Personal & Parent Details ---
    var studentName by remember { mutableStateOf("") }
    var studentNumber by remember { mutableStateOf("") }
    var studentEmail by remember { mutableStateOf("") }
    var studentPhone by remember { mutableStateOf("") }
    var cidNumber by remember { mutableStateOf("") }
    var bloodGroup by remember { mutableStateOf("A+") }
    var parentName by remember { mutableStateOf("") }
    var parentPhone by remember { mutableStateOf("") }
    var parentEmail by remember { mutableStateOf("") }
    var parentAddress by remember { mutableStateOf("") }

    val isNameValid = studentName.isNotBlank()
    val isNumValid = studentNumber.isNotBlank()
    val isEmailValid = studentEmail.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(studentEmail.trim()).matches()
    val isPhoneValid = studentPhone.trim().length >= 8
    val isCidValid = cidNumber.trim().length == 11
    val isParentNameValid = parentName.isNotBlank()
    val isParentPhoneValid = parentPhone.trim().length >= 8
    val isAddressValid = parentAddress.isNotBlank()

    val isStep1AllValid = isNameValid && isNumValid && isEmailValid && isPhoneValid && isCidValid && isParentNameValid && isParentPhoneValid && isAddressValid

    // --- STEP 2 FIELDS: Academic & Duration Validation ---
    var selectedProgramme by remember { mutableStateOf("Civil Engineering") }
    var selectedYear by remember { mutableStateOf("1st Year") }
    var selectedSemester by remember { mutableStateOf("Autumn Semester") }
    var selectedCategory by remember { mutableStateOf("RGOB Scholarship") }
    var specificScholarshipName by remember { mutableStateOf("") }

    // Maximum years logic based on degree choice
    val maxAllowedYears = remember(selectedProgramme) {
        when {
            selectedProgramme.equals("Architecture", ignoreCase = true) -> 5
            selectedProgramme.startsWith("M.Tech", ignoreCase = true) -> 2
            else -> 4
        }
    }

    // Auto-correct year if programme changes to one with fewer years
    LaunchedEffect(selectedProgramme) {
        val currentYearNum = selectedYear.firstOrNull()?.toString()?.toIntOrNull() ?: 1
        if (currentYearNum > maxAllowedYears) {
            selectedYear = "1st Year"
            scope.launch {
                snackbarHostState.showSnackbar("Year reset to 1st Year: $selectedProgramme is a $maxAllowedYears-year programme.")
            }
        }
    }

    // --- STEP 3 FIELDS: Back Papers & Repeater Logic ---
    var hasBackPapers by remember { mutableStateOf(false) }
    var isExplicitRepeater by remember { mutableStateOf(false) }
    val backModulesList = remember { mutableStateListOf<BackModule>() }

    // Repeater Rule Trigger: >= 3 back papers OR manually checked
    val isSemesterRepeater = isExplicitRepeater || (hasBackPapers && backModulesList.size >= 3)

    // --- STEP 4 FIELDS: Payment & Upload ---
    var transactionId by remember { mutableStateOf("") }
    var amountPaidInput by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var bitmapPreview by remember { mutableStateOf<Bitmap?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        imageUri = uri
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                bitmapPreview = BitmapFactory.decodeStream(inputStream)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // --- FINANCIAL CALCULATOR LOGIC ---
    val isFullPayer = selectedCategory == "Self-Financed" || selectedCategory == "Other Scholarship"
    val isAutumn = selectedSemester == "Autumn Semester"

    val tuitionFee = if (isFullPayer) 48628 else 0
    val hostelMessFee = if (isFullPayer || isSemesterRepeater) 12500 else 0
    val cdfFee = if (isAutumn) 750 else 0
    val utilityFee = if (isAutumn) 500 else 0

    val repeatModuleCount = if (hasBackPapers) backModulesList.size else 0
    val backPaperFee = repeatModuleCount * 9726

    val netTotalPayable = tuitionFee + hostelMessFee + cdfFee + utilityFee + backPaperFee

    fun resetAllFields() {
        screenState = AppScreenState.LANDING_SCREEN
        currentStep = 1
        showStep1ValidationErrors = false
        studentName = ""; studentNumber = ""; studentEmail = ""; studentPhone = ""; cidNumber = ""
        parentName = ""; parentPhone = ""; parentEmail = ""; parentAddress = ""
        selectedCategory = "RGOB Scholarship"; specificScholarshipName = ""
        hasBackPapers = false; isExplicitRepeater = false; backModulesList.clear()
        transactionId = ""; amountPaidInput = ""; imageUri = null; bitmapPreview = null
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (screenState != AppScreenState.LANDING_SCREEN) {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("College of Science & Technology", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CSTNavyPrimary)
                            Text("Royal University of Bhutan", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { screenState = AppScreenState.LANDING_SCREEN }) {
                            Icon(Icons.Default.Home, contentDescription = "Return to Home", tint = CSTNavyPrimary)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showServicesMenuSheet = true }) {
                            Icon(Icons.Default.Menu, contentDescription = "College Services Menu", tint = CSTNavyPrimary)
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (screenState) {
                AppScreenState.LANDING_SCREEN -> {
                    CSTLandingWelcomeScreen(
                        onStartRegistration = {
                            screenState = AppScreenState.WIZARD_FORM
                            currentStep = 1
                        },
                        onOpenMenu = { showServicesMenuSheet = true }
                    )
                }

                AppScreenState.SUCCESS_SCREEN -> {
                    RegistrationSuccessScreen(
                        studentName = studentName,
                        studentNumber = studentNumber,
                        programme = selectedProgramme,
                        semester = "$selectedSemester ($selectedYear)",
                        category = if (selectedCategory == "Other Scholarship" && specificScholarshipName.isNotBlank()) "Other ($specificScholarshipName)" else selectedCategory,
                        journalId = if (transactionId.isBlank()) "N/A (Zero Fee)" else transactionId,
                        netAmountPaid = netTotalPayable,
                        isRepeater = isSemesterRepeater,
                        timestamp = submissionTimestamp,
                        onNewRegistration = { resetAllFields() }
                    )
                }

                AppScreenState.ERROR_SCREEN -> {
                    RegistrationErrorScreen(
                        errorMessage = errorMessage,
                        onFixDetails = {
                            screenState = AppScreenState.WIZARD_FORM
                            currentStep = 4
                        }
                    )
                }

                AppScreenState.WIZARD_FORM -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        StepProgressHeader(currentStep = currentStep)

                        Spacer(modifier = Modifier.height(16.dp))

                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = currentStep,
                                transitionSpec = {
                                    if (targetState > initialState) {
                                        slideInHorizontally(animationSpec = tween(300)) { w -> w } + fadeIn() togetherWith
                                                slideOutHorizontally(animationSpec = tween(300)) { w -> -w } + fadeOut()
                                    } else {
                                        slideInHorizontally(animationSpec = tween(300)) { w -> -w } + fadeIn() togetherWith
                                                slideOutHorizontally(animationSpec = tween(300)) { w -> w } + fadeOut()
                                    }
                                },
                                label = "StepAnimation"
                            ) { step ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    when (step) {
                                        1 -> Step1ProfileSection(
                                            showValidationErrors = showStep1ValidationErrors,
                                            studentName = studentName, onStudentNameChange = { studentName = it }, isNameValid = isNameValid,
                                            studentNumber = studentNumber, onStudentNumberChange = { studentNumber = it }, isNumValid = isNumValid,
                                            studentEmail = studentEmail, onStudentEmailChange = { studentEmail = it }, isEmailValid = isEmailValid,
                                            studentPhone = studentPhone, onStudentPhoneChange = { studentPhone = it }, isPhoneValid = isPhoneValid,
                                            cidNumber = cidNumber, onCidNumberChange = { cidNumber = it }, isCidValid = isCidValid,
                                            bloodGroup = bloodGroup, onBloodGroupChange = { bloodGroup = it },
                                            parentName = parentName, onParentNameChange = { parentName = it }, isParentNameValid = isParentNameValid,
                                            parentPhone = parentPhone, onParentPhoneChange = { parentPhone = it }, isParentPhoneValid = isParentPhoneValid,
                                            parentEmail = parentEmail, onParentEmailChange = { parentEmail = it },
                                            parentAddress = parentAddress, onParentAddressChange = { parentAddress = it }, isAddressValid = isAddressValid
                                        )
                                        2 -> Step2AcademicCategorySection(
                                            selectedProgramme = selectedProgramme, onProgrammeSelect = { selectedProgramme = it },
                                            selectedYear = selectedYear, onYearSelect = { selectedYear = it },
                                            maxAllowedYears = maxAllowedYears,
                                            selectedSemester = selectedSemester, onSemesterSelect = { selectedSemester = it },
                                            selectedCategory = selectedCategory, onCategorySelect = { selectedCategory = it },
                                            scholarshipName = specificScholarshipName, onScholarshipNameChange = { specificScholarshipName = it }
                                        )
                                        3 -> Step3ModuleRepeatsAndFeeSection(
                                            hasBackPapers = hasBackPapers, onHasBackPapersChange = {
                                                hasBackPapers = it
                                                if (it && backModulesList.isEmpty()) backModulesList.add(BackModule())
                                            },
                                            isExplicitRepeater = isExplicitRepeater,
                                            onExplicitRepeaterChange = { isExplicitRepeater = it },
                                            isSemesterRepeater = isSemesterRepeater,
                                            backModulesList = backModulesList,
                                            selectedCategory = selectedCategory,
                                            tuitionFee = tuitionFee, hostelMessFee = hostelMessFee,
                                            cdfFee = cdfFee, utilityFee = utilityFee,
                                            backPaperFee = backPaperFee, netPayable = netTotalPayable
                                        )
                                        4 -> Step4PaymentAndProofSection(
                                            netPayable = netTotalPayable,
                                            transactionId = transactionId, onTransactionIdChange = { transactionId = it },
                                            amountPaidInput = amountPaidInput, onAmountPaidInputChange = { amountPaidInput = it },
                                            bitmapPreview = bitmapPreview,
                                            onUploadClick = { photoPickerLauncher.launch("image/*") }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStep > 1) {
                                OutlinedButton(
                                    onClick = { currentStep-- },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Back")
                                }
                            }

                            if (currentStep < 4) {
                                Button(
                                    onClick = {
                                        when (currentStep) {
                                            1 -> {
                                                if (isStep1AllValid) {
                                                    showStep1ValidationErrors = false
                                                    currentStep++
                                                } else {
                                                    showStep1ValidationErrors = true
                                                    scope.launch { snackbarHostState.showSnackbar("Please fill in all highlighted fields.") }
                                                }
                                            }
                                            2 -> {
                                                if (selectedCategory == "Other Scholarship" && specificScholarshipName.isBlank()) {
                                                    scope.launch { snackbarHostState.showSnackbar("Please specify your Scholarship Provider Name.") }
                                                } else {
                                                    currentStep++
                                                }
                                            }
                                            3 -> {
                                                if (hasBackPapers && (backModulesList.isEmpty() || backModulesList.any { it.code.isBlank() || it.name.isBlank() })) {
                                                    scope.launch { snackbarHostState.showSnackbar("Please fill in Code and Name for all back paper modules.") }
                                                } else {
                                                    currentStep++
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = CSTNavyPrimary)
                                ) {
                                    Text("Next")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (netTotalPayable == 0) {
                                            submissionTimestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                            screenState = AppScreenState.SUCCESS_SCREEN
                                        } else {
                                            val paidVal = amountPaidInput.toIntOrNull() ?: -1

                                            if (transactionId.isBlank() || amountPaidInput.isBlank() || imageUri == null) {
                                                scope.launch { snackbarHostState.showSnackbar("Please enter Transaction ID, Amount, and upload Payment Proof.") }
                                            } else if (paidVal != netTotalPayable) {
                                                errorMessage = "Payment Verification Mismatch!\n\n" +
                                                        "• Required Total Fee: Nu. $netTotalPayable\n" +
                                                        "• Your Entered Payment: Nu. ${if (paidVal == -1) "Invalid Amount" else paidVal}\n\n" +
                                                        "The entered amount does not match the official fee breakdown calculated for your category and repeater status."
                                                screenState = AppScreenState.ERROR_SCREEN
                                            } else {
                                                submissionTimestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                                screenState = AppScreenState.SUCCESS_SCREEN
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = CSTNavyPrimary)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Submit Registration")
                                }
                            }
                        }
                    }
                }
            }

            // ====================================================
            // COLLEGE SERVICES MENU SHEET (MODAL BOTTOM SHEET)
            // ====================================================
            if (showServicesMenuSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showServicesMenuSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("CST College Services Hub", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = CSTNavyPrimary)
                        Text("Select a service or policy guide below:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        ServiceMenuItem(
                            icon = Icons.Default.Info,
                            title = "Fee & Repeater Policy Guidelines",
                            subtitle = "View rules for RGOB, Self-Financed & Semester Repeaters",
                            onClick = {
                                showServicesMenuSheet = false
                                activePolicyDialog = "POLICY"
                            }
                        )

                        ServiceMenuItem(
                            icon = Icons.Default.DateRange,
                            title = "Academic Calendar & Deadlines",
                            subtitle = "Registration dates, late fee dates & term start",
                            onClick = {
                                showServicesMenuSheet = false
                                activePolicyDialog = "DEADLINES"
                            }
                        )

                        ServiceMenuItem(
                            icon = Icons.Default.QuestionAnswer,
                            title = "Registration FAQs",
                            subtitle = "Common questions on 3+ module fails, hostel & proof",
                            onClick = {
                                showServicesMenuSheet = false
                                activePolicyDialog = "FAQ"
                            }
                        )

                        ServiceMenuItem(
                            icon = Icons.Default.Call,
                            title = "Helpdesk & Registry Contact",
                            subtitle = "Contact Academic Affairs, Accounts or IT",
                            onClick = {
                                showServicesMenuSheet = false
                                activePolicyDialog = "CONTACTS"
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // ====================================================
            // POLICY & INFO POPUP DIALOGS
            // ====================================================
            activePolicyDialog?.let { dialogType ->
                AlertDialog(
                    onDismissRequest = { activePolicyDialog = null },
                    confirmButton = {
                        TextButton(onClick = { activePolicyDialog = null }) {
                            Text("Close", fontWeight = FontWeight.Bold, color = CSTNavyPrimary)
                        }
                    },
                    title = {
                        Text(
                            when (dialogType) {
                                "POLICY" -> "Official Academic Fee Policy"
                                "DEADLINES" -> "Registration Deadlines"
                                "FAQ" -> "Frequently Asked Questions"
                                else -> "Registry Contacts"
                            },
                            fontWeight = FontWeight.Bold, color = CSTNavyPrimary, fontSize = 16.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (dialogType) {
                                "POLICY" -> {
                                    Text("• RGOB Scholars: Tuition & Boarding covered normally.", fontSize = 12.sp)
                                    Text("• Repeater Policy: Students failing 3 or more modules are classified as Semester Repeaters. Repeaters MUST pay Hostel/Mess fee (Nu. 12,500) plus back paper fees (Nu. 9,726 / module) regardless of RGOB scholarship.", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("• Self-Financed: Base fee is Nu. 62,378.00 per semester.", fontSize = 12.sp)
                                }
                                "DEADLINES" -> {
                                    Text("• Regular Registration: 01 Aug - 15 Aug", fontSize = 12.sp)
                                    Text("• Late Registration (Nu. 500 Fine): 16 Aug - 20 Aug", fontSize = 12.sp)
                                    Text("• Semester Classes Begin: 21 Aug", fontSize = 12.sp)
                                }
                                "FAQ" -> {
                                    Text("Q: What happens if I fail 3 modules?\nA: You are categorized as a semester repeater and must pay back module fees and hostel/mess charges upon return.", fontSize = 12.sp)
                                    Text("Q: Why is 5th year disabled for my course?\nA: Only B. Architecture is a 5-year programme. All engineering courses are 4 years.", fontSize = 12.sp)
                                }
                                else -> {
                                    Text("• Registry Office: registry.cst@rub.edu.bt | +975-05-123456", fontSize = 12.sp)
                                    Text("• Finance Section: finance.cst@rub.edu.bt", fontSize = 12.sp)
                                    Text("• IT Helpdesk: support.cst@rub.edu.bt", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

// ====================================================
// 1. WELCOME & LANDING SCREEN
// ====================================================
@Composable
fun CSTLandingWelcomeScreen(
    onStartRegistration: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.cst_logo),
            contentDescription = "CST Official Seal",
            modifier = Modifier.size(210.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "College of Science & Technology",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = CSTNavyPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Royal University of Bhutan",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "“In pursuit of preparing for tomorrow’s Technologist”",
            fontSize = 12.sp,
            fontStyle = FontStyle.Italic,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            color = CSTBlueAccent,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Official Student Semester Registration", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CSTNavyPrimary)
                HorizontalDivider()

                FeatureItem(icon = Icons.Default.Person, text = "Student & Parent Profile Verification")
                FeatureItem(icon = Icons.Default.DateRange, text = "Academic Term & Degree Selection")
                FeatureItem(icon = Icons.Default.Info, text = "Itemized Fee Breakdown & Calculator")
                FeatureItem(icon = Icons.Default.Check, text = "Instant Receipt & Payment Verification")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onStartRegistration,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CSTNavyPrimary)
        ) {
            Text("Begin Semester Registration", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.ArrowForward, contentDescription = null)
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onOpenMenu,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Menu, contentDescription = null, tint = CSTNavyPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Explore College Services & Policies", color = CSTNavyPrimary, fontSize = 13.sp)
        }
    }
}

@Composable
fun ServiceMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(CSTNavyPrimary.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = CSTNavyPrimary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CSTNavyDark)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
        }
    }
}

@Composable
fun FeatureItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = CSTBlueAccent, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 13.sp, color = CSTNavyDark)
    }
}

// ====================================================
// STEP 1: PERSONAL & PARENT PROFILE
// ====================================================
@Composable
fun Step1ProfileSection(
    showValidationErrors: Boolean,
    studentName: String, onStudentNameChange: (String) -> Unit, isNameValid: Boolean,
    studentNumber: String, onStudentNumberChange: (String) -> Unit, isNumValid: Boolean,
    studentEmail: String, onStudentEmailChange: (String) -> Unit, isEmailValid: Boolean,
    studentPhone: String, onStudentPhoneChange: (String) -> Unit, isPhoneValid: Boolean,
    cidNumber: String, onCidNumberChange: (String) -> Unit, isCidValid: Boolean,
    bloodGroup: String, onBloodGroupChange: (String) -> Unit,
    parentName: String, onParentNameChange: (String) -> Unit, isParentNameValid: Boolean,
    parentPhone: String, onParentPhoneChange: (String) -> Unit, isParentPhoneValid: Boolean,
    parentEmail: String, onParentEmailChange: (String) -> Unit,
    parentAddress: String, onParentAddressChange: (String) -> Unit, isAddressValid: Boolean
) {
    var expandedBloodDropdown by remember { mutableStateOf(false) }
    val bloodGroupsList = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Step 1: Student & Parent Profile", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CSTNavyPrimary)

            OutlinedTextField(
                value = studentName, onValueChange = onStudentNameChange,
                label = { Text("Full Student Name *") },
                isError = showValidationErrors && !isNameValid,
                supportingText = { if (showValidationErrors && !isNameValid) Text("Full Name is required", color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = studentNumber, onValueChange = onStudentNumberChange,
                    label = { Text("Student Number *") },
                    isError = showValidationErrors && !isNumValid,
                    supportingText = { if (showValidationErrors && !isNumValid) Text("Required", color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.weight(1f), singleLine = true
                )

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = bloodGroup, onValueChange = {}, readOnly = true,
                        label = { Text("Blood Group") },
                        trailingIcon = { IconButton(onClick = { expandedBloodDropdown = true }) { Icon(Icons.Default.ArrowDropDown, contentDescription = null) } },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    DropdownMenu(expanded = expandedBloodDropdown, onDismissRequest = { expandedBloodDropdown = false }) {
                        bloodGroupsList.forEach { bg ->
                            DropdownMenuItem(text = { Text(bg) }, onClick = { onBloodGroupChange(bg); expandedBloodDropdown = false })
                        }
                    }
                }
            }

            OutlinedTextField(
                value = studentEmail, onValueChange = onStudentEmailChange,
                label = { Text("Email (Personal or RUB) *") },
                placeholder = { Text("student.cst@rub.edu.bt") },
                isError = (showValidationErrors && !isEmailValid) || (studentEmail.isNotEmpty() && !isEmailValid),
                supportingText = { if ((showValidationErrors || studentEmail.isNotEmpty()) && !isEmailValid) Text("Enter a valid email", color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = studentPhone, onValueChange = onStudentPhoneChange,
                    label = { Text("Phone No. *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = (showValidationErrors && !isPhoneValid) || (studentPhone.isNotEmpty() && !isPhoneValid),
                    supportingText = { if ((showValidationErrors || studentPhone.isNotEmpty()) && !isPhoneValid) Text("Min 8 digits", color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.weight(1f), singleLine = true
                )

                OutlinedTextField(
                    value = cidNumber, onValueChange = onCidNumberChange,
                    label = { Text("CID (11 Digits) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = (showValidationErrors && !isCidValid) || (cidNumber.isNotEmpty() && !isCidValid),
                    supportingText = { if ((showValidationErrors || cidNumber.isNotEmpty()) && !isCidValid) Text("11 digits required", color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.weight(1f), singleLine = true
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            Text("Parent / Guardian Information", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CSTNavyDark)

            OutlinedTextField(
                value = parentName, onValueChange = onParentNameChange,
                label = { Text("Parent / Guardian Name *") },
                isError = showValidationErrors && !isParentNameValid,
                supportingText = { if (showValidationErrors && !isParentNameValid) Text("Parent name is required", color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = parentPhone, onValueChange = onParentPhoneChange,
                    label = { Text("Parent Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = (showValidationErrors && !isParentPhoneValid) || (parentPhone.isNotEmpty() && !isParentPhoneValid),
                    supportingText = { if ((showValidationErrors || parentPhone.isNotEmpty()) && !isParentPhoneValid) Text("Min 8 digits", color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.weight(1f), singleLine = true
                )

                OutlinedTextField(
                    value = parentEmail, onValueChange = onParentEmailChange,
                    label = { Text("Parent Email") },
                    placeholder = { Text("Optional") },
                    modifier = Modifier.weight(1f), singleLine = true
                )
            }

            OutlinedTextField(
                value = parentAddress, onValueChange = onParentAddressChange,
                label = { Text("Permanent Address *") },
                isError = showValidationErrors && !isAddressValid,
                supportingText = { if (showValidationErrors && !isAddressValid) Text("Permanent Address is required", color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.fillMaxWidth(), maxLines = 2
            )
        }
    }
}

// ====================================================
// STEP 2: PROGRAMME & DURATION VALIDATION
// ====================================================
@Composable
fun Step2AcademicCategorySection(
    selectedProgramme: String, onProgrammeSelect: (String) -> Unit,
    selectedYear: String, onYearSelect: (String) -> Unit,
    maxAllowedYears: Int,
    selectedSemester: String, onSemesterSelect: (String) -> Unit,
    selectedCategory: String, onCategorySelect: (String) -> Unit,
    scholarshipName: String, onScholarshipNameChange: (String) -> Unit
) {
    var expandedProgDropdown by remember { mutableStateOf(false) }

    val programmesList = listOf(
        "Civil Engineering",
        "Electrical Engineering",
        "Electronics and Communication Engineering",
        "Mechanical Engineering",
        "Information Technology",
        "Software Engineering",
        "Instrumentation and Control Engineering",
        "Water Resources Engineering",
        "Engineering Geology",
        "Architecture",
        "M.Tech Renewable Energy",
        "M.Tech Construction Management"
    )

    val yearOptions = listOf("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year")

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Step 2: Programme & Enrollment Category", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CSTNavyPrimary)

            Text("Select Degree Programme *", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedProgramme, onValueChange = {}, readOnly = true,
                    label = { Text("Programme") },
                    trailingIcon = { IconButton(onClick = { expandedProgDropdown = true }) { Icon(Icons.Default.ArrowDropDown, contentDescription = null) } },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(expanded = expandedProgDropdown, onDismissRequest = { expandedProgDropdown = false }, modifier = Modifier.fillMaxWidth(0.85f)) {
                    programmesList.forEach { prog ->
                        DropdownMenuItem(text = { Text(prog, fontSize = 13.sp) }, onClick = { onProgrammeSelect(prog); expandedProgDropdown = false })
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = CSTNavyPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Course Duration: $selectedProgramme is a $maxAllowedYears-year programme.",
                        fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CSTNavyDark
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Select Year *", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    yearOptions.forEachIndexed { index, yr ->
                        val yearNum = index + 1
                        val isEnabled = yearNum <= maxAllowedYears

                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = { if (isEnabled) onYearSelect(yr) },
                            enabled = isEnabled,
                            label = {
                                Text(
                                    text = if (isEnabled) yr else "$yr (N/A)",
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Select Semester *", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    listOf("Autumn Semester", "Spring Semester").forEach { sem ->
                        FilterChip(selected = selectedSemester == sem, onClick = { onSemesterSelect(sem) }, label = { Text(sem, fontSize = 11.sp) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            HorizontalDivider()

            Text("Enrollment Category *", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            listOf("RGOB Scholarship", "Self-Financed", "Other Scholarship").forEach { cat ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCategorySelect(cat) }
                        .padding(vertical = 2.dp)
                ) {
                    RadioButton(selected = selectedCategory == cat, onClick = { onCategorySelect(cat) }, colors = RadioButtonDefaults.colors(selectedColor = CSTNavyPrimary))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(cat, fontSize = 13.sp, fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal)
                }
            }

            AnimatedVisibility(visible = selectedCategory == "Other Scholarship") {
                OutlinedTextField(
                    value = scholarshipName, onValueChange = onScholarshipNameChange,
                    label = { Text("Specify Scholarship Provider Name *") },
                    placeholder = { Text("e.g. DAHE / External Grant") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        }
    }
}

// ====================================================
// STEP 3: REPEATER STATUS, BACK PAPERS & FEE BREAKDOWN
// ====================================================
@Composable
fun Step3ModuleRepeatsAndFeeSection(
    hasBackPapers: Boolean, onHasBackPapersChange: (Boolean) -> Unit,
    isExplicitRepeater: Boolean, onExplicitRepeaterChange: (Boolean) -> Unit,
    isSemesterRepeater: Boolean,
    backModulesList: androidx.compose.runtime.snapshots.SnapshotStateList<BackModule>,
    selectedCategory: String,
    tuitionFee: Int, hostelMessFee: Int, cdfFee: Int, utilityFee: Int,
    backPaperFee: Int, netPayable: Int
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Step 3: Back Papers & Semester Repeater Check", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CSTNavyPrimary)

            Text("Do you have any Back Papers / Module Repeats?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(selected = !hasBackPapers, onClick = { onHasBackPapersChange(false) }, label = { Text("No Back Papers") })
                FilterChip(selected = hasBackPapers, onClick = { onHasBackPapersChange(true) }, label = { Text("Has Back Papers") })
            }

            AnimatedVisibility(visible = hasBackPapers) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter Back Paper Module Details:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)

                    backModulesList.forEachIndexed { index, module ->
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Module #${index + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    if (backModulesList.size > 1) {
                                        IconButton(onClick = { backModulesList.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = module.code, onValueChange = { backModulesList[index] = module.copy(code = it) },
                                        label = { Text("Code") }, placeholder = { Text("e.g. CSE101") },
                                        modifier = Modifier.weight(1f), singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = module.name, onValueChange = { backModulesList[index] = module.copy(name = it) },
                                        label = { Text("Module Name") },
                                        modifier = Modifier.weight(1.5f), singleLine = true
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(onClick = { backModulesList.add(BackModule()) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Another Back Module")
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(8.dp)
            ) {
                Checkbox(
                    checked = isExplicitRepeater,
                    onCheckedChange = onExplicitRepeaterChange
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text("I am repeating this semester (Failed 3+ modules)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CSTNavyDark)
                    Text("Check this if repeating full semester due to academic progression rules.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (isSemesterRepeater) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CSTRoleAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CSTRoleAmber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Semester Repeater Status Active", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CSTRoleAmber)
                            Text(
                                text = "Under RUB policy, students repeating a semester due to failing 3+ modules must pay Hostel & Mess Fee (Nu. 12,500), CDF & Utility fees, plus back module fees upon return, regardless of RGOB Scholarship status.",
                                fontSize = 11.sp, color = CSTNavyDark, lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Text("Itemized Fee Structure Breakdown:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, CSTBorderColor, RoundedCornerShape(8.dp))
                    .background(Color.White)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CSTNavyPrimary)
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Fee Head Description", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Amount (Nu.)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                FeeTableRow(description = "Tuition Fees", amount = tuitionFee)
                HorizontalDivider(color = CSTBorderColor)
                FeeTableRow(description = if (isSemesterRepeater && selectedCategory == "RGOB Scholarship") "Hostel & Mess Fee (Repeater Charge)" else "Hostel & Mess Fee", amount = hostelMessFee)
                HorizontalDivider(color = CSTBorderColor)
                FeeTableRow(description = "CDF (College Development Fund)", amount = cdfFee)
                HorizontalDivider(color = CSTBorderColor)
                FeeTableRow(description = "Utility Charges", amount = utilityFee)
                HorizontalDivider(color = CSTBorderColor)
                FeeTableRow(description = "Back Paper Fees (${backModulesList.size} modules)", amount = backPaperFee)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CSTNavyPrimary.copy(alpha = 0.08f))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Amount Payable:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = CSTNavyPrimary)
                    Text("Nu. ${String.format("%,d.00", netPayable)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CSTNavyPrimary)
                }
            }
        }
    }
}

@Composable
fun FeeTableRow(description: String, amount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(description, fontSize = 12.sp, color = CSTNavyDark)
        Text(
            text = if (amount > 0) "Nu. ${String.format("%,d.00", amount)}" else "- ",
            fontSize = 12.sp,
            fontWeight = if (amount > 0) FontWeight.SemiBold else FontWeight.Normal,
            color = if (amount > 0) CSTNavyDark else Color.Gray
        )
    }
}

// ====================================================
// STEP 4: PAYMENT VERIFICATION & PROOF
// ====================================================
@Composable
fun Step4PaymentAndProofSection(
    netPayable: Int,
    transactionId: String, onTransactionIdChange: (String) -> Unit,
    amountPaidInput: String, onAmountPaidInputChange: (String) -> Unit,
    bitmapPreview: Bitmap?,
    onUploadClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Step 4: Payment Verification & Proof", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CSTNavyPrimary)

            if (netPayable == 0) {
                Surface(
                    color = Color(0xFFF0FDF4),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your calculated total fee is Nu. 0. You can proceed directly to submit your registration.",
                        color = Color(0xFF166534), modifier = Modifier.padding(12.dp), fontSize = 12.sp
                    )
                }
            } else {
                Text("Total Payable Amount: Nu. ${String.format("%,d.00", netPayable)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CSTNavyPrimary)

                OutlinedTextField(
                    value = transactionId, onValueChange = onTransactionIdChange,
                    label = { Text("mBOB / ePAY Journal Transaction ID *") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )

                OutlinedTextField(
                    value = amountPaidInput, onValueChange = onAmountPaidInputChange,
                    label = { Text("Amount Paid as per Receipt (Nu.) *") },
                    placeholder = { Text("e.g. $netPayable") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )

                Text("Attach Digital Payment Proof Screenshot *", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

                OutlinedButton(onClick = onUploadClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (bitmapPreview != null) "Change Photo Screenshot" else "Select Screenshot from Phone Gallery")
                }

                bitmapPreview?.let { bmp ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Text("Attached Screenshot Preview:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Image(
                            bitmap = bmp.asImageBitmap(), contentDescription = "Payment Screenshot",
                            modifier = Modifier
                                .height(150.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, CSTBorderColor, RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
    }
}

// ====================================================
// SUCCESS CONFIRMATION SCREEN
// ====================================================
@Composable
fun RegistrationSuccessScreen(
    studentName: String, studentNumber: String, programme: String,
    semester: String, category: String, journalId: String,
    netAmountPaid: Int, isRepeater: Boolean, timestamp: String, onNewRegistration: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(Color(0xFFDCFCE7), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = "Success", tint = Color(0xFF15803D), modifier = Modifier.size(42.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Registration Submitted!", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CSTNavyPrimary, textAlign = TextAlign.Center)
        Text("Your registration has been verified and recorded by CST Academic Affairs.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Official Registration Receipt", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CSTNavyPrimary)
                HorizontalDivider()

                SummaryRow(label = "Student Name:", value = studentName)
                SummaryRow(label = "Student Number:", value = studentNumber)
                SummaryRow(label = "Programme:", value = programme)
                SummaryRow(label = "Term / Year:", value = semester)
                SummaryRow(label = "Category:", value = category)
                if (isRepeater) SummaryRow(label = "Academic Status:", value = "Semester Repeater (3+ Fails)")
                SummaryRow(label = "Journal / Ref No.:", value = journalId)
                SummaryRow(label = "Submitted At:", value = timestamp)

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Net Paid:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Nu. ${String.format("%,d.00", netAmountPaid)}", fontWeight = FontWeight.Bold, color = Color(0xFF15803D), fontSize = 15.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = onNewRegistration, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CSTNavyPrimary)) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Done / Start New Registration")
        }
    }
}

// ====================================================
// ERROR / REJECTION SCREEN
// ====================================================
@Composable
fun RegistrationErrorScreen(errorMessage: String, onFixDetails: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Warning, contentDescription = "Error", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Registration Rejected", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)

        Spacer(modifier = Modifier.height(16.dp))

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = errorMessage, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer, lineHeight = 18.sp)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = onFixDetails, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Return & Correct Details")
        }
    }
}

@Composable
fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
    }
}

// ====================================================
// STEP PROGRESS HEADER
// ====================================================
@Composable
fun StepProgressHeader(currentStep: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("1. Profile", "2. Course", "3. Fee Breakdown", "4. Payment").forEachIndexed { index, title ->
                val stepNum = index + 1
                Text(
                    text = title, fontSize = 11.sp,
                    fontWeight = if (currentStep == stepNum) FontWeight.Bold else FontWeight.Normal,
                    color = if (currentStep >= stepNum) CSTNavyPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(progress = { currentStep / 4f }, modifier = Modifier.fillMaxWidth(), color = CSTNavyPrimary, trackColor = CSTBorderColor)
    }
}