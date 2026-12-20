package com.example.happykindergartenprojek

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.happykindergartenprojek.ui.theme.HappyKindergartenProjekTheme
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.*

// --- Data Models matching DB Schema ---

@Serializable
data class Teacher(
    @SerialName("TeacherID") val id: Int? = null,
    @SerialName("TeacherName") val name: String,
    @SerialName("TeacherEmail") val email: String,
    @SerialName("TeacherPassword") val password: String
)

@Serializable
data class StudentInfo(
    @SerialName("ChildID") val id: Int? = null,
    @SerialName("ChildFullName") val fullName: String,
    @SerialName("ChildNickname") val nickname: String,
    @SerialName("ChildGender") val gender: String,
    @SerialName("ChildDateOfBirth") val dob: String,
    @SerialName("ChildAddress") val address: String,
    @SerialName("ChildReligion") val religion: String,
    @SerialName("ChildNationality") val nationality: String,
    @SerialName("ChildAllergies") val allergies: String,
    @SerialName("ChildChronicIllness") val chronicIllnesses: String,
    @SerialName("ChildClass") val className: String,
    @SerialName("TeacherID") val teacherId: Int? = null
)

@Serializable
data class ParentInfo(
    @SerialName("ParentID") val id: Int? = null,
    @SerialName("ParentName") val name: String,
    @SerialName("ParentPhoneNumber") val phoneNumber: String,
    @SerialName("ParentAddress") val address: String,
    @SerialName("ParentEmail") val email: String,
    @SerialName("ParentOccupation") val occupation: String = "",
    @SerialName("ParentOfficeNumber") val officeNumber: String = "",
    @SerialName("Relation") val relation: String,
    @SerialName("ChildID") val childId: Int? = null
)

// CR-03: one Report row per child - UNIQUE ("ChildID"), see migration 002
@Serializable
data class StudentReport(
    @SerialName("ReportID") val id: Int? = null,
    @SerialName("ReportLiteracy") val literacy: String = "",
    @SerialName("ReportNumerracy") val numeracy: String = "",
    @SerialName("ReportSocialSkills") val socialSkills: String = "",
    @SerialName("ReportPhysicalEducation") val physicalEducation: String = "",
    @SerialName("ChildID") val childId: Int? = null,
    // Helper field not in table
    @kotlinx.serialization.Transient
    val childName: String = ""
)

// CR-03: one Attendance row per child per date - UNIQUE ("ChildID", "AttendanceDate"), see migration 002
@Serializable
data class AttendanceRecord(
    @SerialName("AttendanceID") val id: Int? = null,
    @SerialName("AttendanceDate") val date: String = "",
    @SerialName("AttendanceStatus") val status: String = "",
    @SerialName("AttendanceRemarks") val remarks: String = "-",
    @SerialName("ChildID") val childId: Int? = null,
    // Helper field not in table
    @kotlinx.serialization.Transient
    val childName: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HappyKindergartenProjekTheme {
                KindergartenApp()
            }
        }
    }
}

@Composable
fun KindergartenApp() {
    var screen by remember { mutableStateOf("login") }
    var currentTeacher by remember { mutableStateOf<Teacher?>(null) }
    
    val parentList = remember { mutableStateListOf<ParentInfo>() }
    var updateParentIndex by remember { mutableIntStateOf(-1) }
    
    val studentList = remember { mutableStateListOf<StudentInfo>() }
    var updateStudentIndex by remember { mutableIntStateOf(-1) }
    
    val reportList = remember { mutableStateListOf<StudentReport>() }
    val attendanceMap = remember { mutableStateMapOf<String, SnapshotStateList<AttendanceRecord>>() }
    var selectedDate by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    
    val coroutineScope = rememberCoroutineScope()

    // Fetch data from Supabase when teacher logs in
    LaunchedEffect(currentTeacher) {
        val teacherId = currentTeacher?.id ?: return@LaunchedEffect
        try {
            // 1. Fetch Students (Child)
            val students = SupabaseProvider.client.postgrest["Child"]
                .select { filter { eq("TeacherID", teacherId) } }
                .decodeList<StudentInfo>()
            studentList.clear()
            studentList.addAll(students)

            // 2. Fetch Parents
            val studentIds = students.mapNotNull { it.id }
            if (studentIds.isNotEmpty()) {
                val parents = SupabaseProvider.client.postgrest["Parent"]
                    .select { filter { isIn("ChildID", studentIds) } }
                    .decodeList<ParentInfo>()
                parentList.clear()
                parentList.addAll(parents)
                
                // 3. Fetch Reports
                val reports = SupabaseProvider.client.postgrest["Report"]
                    .select { filter { isIn("ChildID", studentIds) } }
                    .decodeList<StudentReport>()
                
                reportList.clear()
                students.forEach { student ->
                    val existingReport = reports.find { it.childId == student.id }
                    if (existingReport != null) {
                        reportList.add(existingReport.copy(childName = student.fullName))
                    } else {
                        reportList.add(StudentReport(childId = student.id, childName = student.fullName))
                    }
                }
            }
        } catch (e: Exception) {
            println("SupabaseFetch: Error: ${e.message}")
        }
    }

    fun getAttendanceForDate(date: String): SnapshotStateList<AttendanceRecord> {
        val list = attendanceMap.getOrPut(date) {
            mutableStateListOf<AttendanceRecord>().apply {
                studentList.forEach { add(AttendanceRecord(childId = it.id, childName = it.fullName, date = date)) }
            }
        }
        return list
    }

    // CR-03: load attendance already saved in Supabase for the selected date,
    // so saved records are shown again after logout / restart
    LaunchedEffect(selectedDate, studentList.size) {
        val childIds = studentList.mapNotNull { it.id }
        if (childIds.isEmpty()) return@LaunchedEffect
        try {
            val saved = SupabaseProvider.client.postgrest["Attendance"]
                .select {
                    filter {
                        eq("AttendanceDate", selectedDate)
                        isIn("ChildID", childIds)
                    }
                }
                .decodeList<AttendanceRecord>()
            val list = getAttendanceForDate(selectedDate)
            saved.forEach { record ->
                val name = studentList.firstOrNull { it.id == record.childId }?.fullName ?: ""
                val index = list.indexOfFirst { it.childId == record.childId }
                if (index >= 0) list[index] = record.copy(childName = name)
                else list.add(record.copy(childName = name))
            }
        } catch (e: Exception) {
            println("SupabaseFetch: Attendance error: ${e.message}")
        }
    }

    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onConfirm = {
                showLogoutDialog = false
                currentTeacher = null
                screen = "login"
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    when (screen) {
        "login" -> LoginScreen(
            onLoginSuccess = { teacher ->
                currentTeacher = teacher
                screen = "main"
            },
            onGoToRegister = { screen = "registerTeacher" }
        )
        
        "registerTeacher" -> TeacherRegisterScreen(
            onBack = { screen = "login" },
            onRegisterSuccess = { teacher ->
                currentTeacher = teacher
                screen = "main"
            }
        )

        "main" -> MainMenuScreen(
            onLogout = { showLogoutDialog = true },
            onParentClick = { screen = "parentMenu" },
            onReportClick = { screen = "report" },
            onRegisterClick = { screen = "childMenu" },
            onAttendanceClick = { screen = "attendance" }
        )

        "parentMenu" -> ParentMenuScreen(
            onBack = { screen = "main" },
            onAddParent = {
                updateParentIndex = -1
                screen = "parentForm"
            },
            onViewParent = { screen = "viewParent" }
        )

        "parentForm" -> {
            var isSaving by remember { mutableStateOf(false) }
            var saveError by remember { mutableStateOf("") }
            ParentFormScreen(
                parent = if (updateParentIndex >= 0) parentList[updateParentIndex] else null,
                studentList = studentList,
                onBack = { screen = "parentMenu" },
                errorMsgFromParent = saveError,
                isSaving = isSaving,
                onSave = { parent ->
                    coroutineScope.launch {
                        isSaving = true
                        saveError = ""
                        try {
                            if (updateParentIndex >= 0) {
                                val id = parentList[updateParentIndex].id
                                if (id != null) {
                                    SupabaseProvider.client.postgrest["Parent"].update(parent) {
                                        filter { eq("ParentID", id) }
                                    }
                                    parentList[updateParentIndex] = parent
                                }
                            } else {
                                val inserted = SupabaseProvider.client.postgrest["Parent"].insert(parent) {
                                    select()
                                }.decodeSingle<ParentInfo>()
                                parentList.add(inserted)
                            }
                            screen = "viewParent"
                        } catch (e: Exception) {
                            saveError = "Save failed: ${e.message}"
                            println("SupabaseSave: Parent error: ${e.message}")
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }

        "viewParent" -> ViewParentScreen(
            parentList = parentList,
            studentList = studentList,
            onBack = { screen = "parentMenu" },
            onUpdate = { index ->
                updateParentIndex = index
                screen = "parentForm"
            },
            onDelete = { index ->
                coroutineScope.launch {
                    try {
                        val id = parentList[index].id
                        if (id != null) {
                            SupabaseProvider.client.postgrest["Parent"].delete {
                                filter { eq("ParentID", id) }
                            }
                            parentList.removeAt(index)
                        }
                    } catch (e: Exception) {
                        println("SupabaseDelete: Parent error: ${e.message}")
                    }
                }
            }
        )

        "childMenu" -> ChildMenuScreen(
            onBack = { screen = "main" },
            onAddStudent = {
                updateStudentIndex = -1
                screen = "childForm"
            },
            onViewStudents = { screen = "viewChild" }
        )

        "childForm" -> {
            var isSaving by remember { mutableStateOf(false) }
            var saveError by remember { mutableStateOf("") }
            ChildFormScreen(
                student = if (updateStudentIndex >= 0) studentList[updateStudentIndex] else null,
                teacherId = currentTeacher?.id ?: 0,
                onBack = { screen = "childMenu" },
                errorMsgFromParent = saveError,
                isSaving = isSaving,
                onSave = { student ->
                    coroutineScope.launch {
                        isSaving = true
                        saveError = ""
                        try {
                            if (updateStudentIndex >= 0) {
                                val id = studentList[updateStudentIndex].id
                                if (id != null) {
                                    SupabaseProvider.client.postgrest["Child"].update(student) {
                                        filter { eq("ChildID", id) }
                                    }
                                    studentList[updateStudentIndex] = student
                                    // Local Sync Reports name
                                    val reportIdx = reportList.indexOfFirst { it.childId == id }
                                    if (reportIdx >= 0) {
                                        reportList[reportIdx] = reportList[reportIdx].copy(childName = student.fullName)
                                    }
                                    // Local Sync Attendance name
                                    attendanceMap.forEach { (_, list) ->
                                        val attendanceIdx = list.indexOfFirst { it.childId == id }
                                        if (attendanceIdx >= 0) {
                                            list[attendanceIdx] = list[attendanceIdx].copy(childName = student.fullName)
                                        }
                                    }
                                }
                            } else {
                                val inserted = SupabaseProvider.client.postgrest["Child"].insert(student) {
                                    select()
                                }.decodeSingle<StudentInfo>()
                                studentList.add(inserted)
                                reportList.add(StudentReport(childId = inserted.id, childName = inserted.fullName))
                                // Add to cached attendance maps
                                attendanceMap.forEach { (date, list) ->
                                    list.add(AttendanceRecord(childId = inserted.id, childName = inserted.fullName, date = date))
                                }
                            }
                            screen = "viewChild"
                        } catch (e: Exception) {
                            saveError = "Save failed: ${e.message}"
                            println("SupabaseSave: Child error: ${e.message}")
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }

        "viewChild" -> ViewChildScreen(
            studentList = studentList,
            onBack = { screen = "childMenu" },
            onUpdate = { index ->
                updateStudentIndex = index
                screen = "childForm"
            },
            onDelete = { index ->
                val id = studentList[index].id
                coroutineScope.launch {
                    try {
                        if (id != null) {
                            // 1. Delete associated Parent records
                            SupabaseProvider.client.postgrest["Parent"].delete {
                                filter { eq("ChildID", id) }
                            }
                            // 2. Delete associated Report records
                            SupabaseProvider.client.postgrest["Report"].delete {
                                filter { eq("ChildID", id) }
                            }
                            // 3. Delete associated Attendance records
                            SupabaseProvider.client.postgrest["Attendance"].delete {
                                filter { eq("ChildID", id) }
                            }
                            // 4. Delete the Child record
                            SupabaseProvider.client.postgrest["Child"].delete {
                                filter { eq("ChildID", id) }
                            }
                            
                            // 5. Update Local State
                            studentList.removeIf { it.id == id }
                            parentList.removeAll { it.childId == id }
                            reportList.removeAll { it.childId == id }
                            attendanceMap.forEach { (_, list) ->
                                list.removeAll { it.childId == id }
                            }
                        }
                    } catch (e: Exception) {
                        println("SupabaseDelete: Child error: ${e.message}")
                    }
                }
            }
        )

        "report" -> ReportScreen(
            reportList = reportList,
            onBack = { screen = "main" },
            onEdit = { screen = "editReport" }
        )

        "editReport" -> {
            EditReportScreen(
                reportList = reportList,
                onCancel = { screen = "report" },
                onDone = {
                    coroutineScope.launch {
                        try {
                            // CR-03: upsert on ChildID (unique since migration 002) so saving
                            // again updates the same row, then keep the returned ReportID
                            for (index in reportList.indices) {
                                val report = reportList[index]
                                val saved = SupabaseProvider.client.postgrest["Report"]
                                    .upsert(report) {
                                        onConflict = "ChildID"
                                        select()
                                    }
                                    .decodeSingle<StudentReport>()
                                reportList[index] = saved.copy(childName = report.childName)
                            }
                            screen = "report"
                        } catch (e: Exception) {
                            println("Report Error: ${e.message}")
                        }
                    }
                }
            )
        }

        "attendance" -> AttendanceScreen(
            attendanceList = getAttendanceForDate(selectedDate),
            selectedDate = selectedDate,
            onDateChange = { selectedDate = it },
            onBack = { screen = "main" },
            onEdit = { screen = "editAttendance" }
        )

        "editAttendance" -> {
            val currentAttendanceList = getAttendanceForDate(selectedDate)
            EditAttendanceScreen(
                attendanceList = currentAttendanceList,
                selectedDate = selectedDate,
                onDateChange = { selectedDate = it },
                onCancel = { screen = "attendance" },
                onDone = {
                    coroutineScope.launch {
                        try {
                            // CR-03: upsert on (ChildID, AttendanceDate) (unique since migration 002)
                            // so saving again updates the same row, then keep the returned AttendanceID
                            for (index in currentAttendanceList.indices) {
                                val record = currentAttendanceList[index]
                                val saved = SupabaseProvider.client.postgrest["Attendance"]
                                    .upsert(record.copy(date = selectedDate)) {
                                        onConflict = "ChildID,AttendanceDate"
                                        select()
                                    }
                                    .decodeSingle<AttendanceRecord>()
                                currentAttendanceList[index] = saved.copy(childName = record.childName)
                            }
                            screen = "attendance"
                        } catch (e: Exception) {
                            println("Attendance Error: ${e.message}")
                        }
                    }
                }
            )
        }
    }
}

// --- Screens ---

@Composable
fun LoginScreen(onLoginSuccess: (Teacher) -> Unit, onGoToRegister: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.size(120.dp)
        )

        Text("Teacher Login", style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.height(20.dp))

        if (errorMsg.isNotEmpty()) {
            Text(errorMsg, color = Color.Red)
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                scope.launch {
                    try {
                        val teacher = SupabaseProvider.client.postgrest["Teacher"]
                            .select {
                                filter {
                                    eq("TeacherEmail", email)
                                    eq("TeacherPassword", password)
                                }
                            }.decodeSingleOrNull<Teacher>()
                        
                        if (teacher != null) {
                            onLoginSuccess(teacher)
                        } else {
                            errorMsg = "Invalid email or password"
                        }
                    } catch (e: Exception) {
                        errorMsg = "Login failed: ${e.message}"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign In")
        }

        TextButton(onClick = onGoToRegister) {
            Text("Don't have an account? Register")
        }
    }
}

@Composable
fun TeacherRegisterScreen(onBack: () -> Unit, onRegisterSuccess: (Teacher) -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(30.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Teacher Registration", style = MaterialTheme.typography.headlineMedium)
        
        Spacer(modifier = Modifier.height(20.dp))

        if (errorMsg.isNotEmpty()) {
            Text(errorMsg, color = Color.Red, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = name, 
            onValueChange = { name = it }, 
            label = { Text("Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = email, 
            onValueChange = { email = it }, 
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = password, 
            onValueChange = { password = it }, 
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                if (name.isBlank() || email.isBlank() || password.isBlank()) {
                    errorMsg = "Please fill in all fields"
                    return@Button
                }
                scope.launch {
                    try {
                        val teacher = Teacher(name = name, email = email, password = password)
                        val inserted = SupabaseProvider.client.postgrest["Teacher"]
                            .insert(teacher) { select() }
                            .decodeSingle<Teacher>()
                        onRegisterSuccess(inserted)
                    } catch (e: Exception) {
                        errorMsg = "Registration failed: ${e.message}"
                        println("TeacherRegisterError: ${e.message}")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Register")
        }
        
        TextButton(onClick = onBack) {
            Text("Back to Login")
        }
    }
}

@Composable
fun MainMenuScreen(onLogout: () -> Unit, onParentClick: () -> Unit, onReportClick: () -> Unit, onRegisterClick: () -> Unit, onAttendanceClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(25.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Logout",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.clickable { onLogout() }
            )

            Spacer(modifier = Modifier.weight(1f))

            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = "Logo",
                modifier = Modifier.size(75.dp)
            )
        }

        Spacer(modifier = Modifier.height(120.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                MenuButton(R.drawable.register, "Register", onClick = onRegisterClick)
                Spacer(modifier = Modifier.width(50.dp))
                MenuButton(R.drawable.parent, "Parent", onClick = onParentClick)
            }

            Spacer(modifier = Modifier.height(50.dp))

            Row {
                MenuButton(R.drawable.attendance, "Attendance", onClick = onAttendanceClick)
                Spacer(modifier = Modifier.width(50.dp))
                MenuButton(R.drawable.report, "Report", onClick = onReportClick)
            }
        }
    }
}

@Composable
fun MenuButton(image: Int, text: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Image(
            painter = painterResource(image),
            contentDescription = text,
            modifier = Modifier.size(100.dp)
        )
        Text(text)
    }
}

@Composable
fun Header(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "←",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.clickable { onBack() }
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(title, style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.weight(1f))

        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.size(70.dp)
        )
    }
}

@Composable
fun CustomChildHeader(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .background(Color.Black, shape = CircleShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "←",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(R.drawable.register),
                contentDescription = "Register Badge",
                modifier = Modifier.size(45.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Kindergarten Logo",
            modifier = Modifier.size(75.dp)
        )
    }
}

@Composable
fun ParentMenuScreen(onBack: () -> Unit, onAddParent: () -> Unit, onViewParent: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(25.dp)) {
        Header(title = "Parent/Guardian", onBack = onBack)
        Spacer(modifier = Modifier.height(170.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button(
                onClick = onAddParent,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB2FF59)),
                modifier = Modifier.size(width = 160.dp, height = 150.dp)
            ) {
                Text(text = "Add\nParent", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = onViewParent,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF40C4FF)),
                modifier = Modifier.size(width = 160.dp, height = 150.dp)
            ) {
                Text(text = "View All\nParent", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun ChildMenuScreen(onBack: () -> Unit, onAddStudent: () -> Unit, onViewStudents: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(25.dp)) {
        CustomChildHeader(title = "Child Registration", onBack = onBack)
        Spacer(modifier = Modifier.height(180.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button(
                onClick = onAddStudent,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB2FF59)),
                modifier = Modifier.size(width = 160.dp, height = 150.dp)
            ) {
                Text(text = "Add New\nStudent", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = onViewStudents,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF40C4FF)),
                modifier = Modifier.size(width = 160.dp, height = 150.dp)
            ) {
                Text(text = "View All\nStudents", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun ChildFormScreen(student: StudentInfo?, teacherId: Int, onBack: () -> Unit, errorMsgFromParent: String = "", isSaving: Boolean = false, onSave: (StudentInfo) -> Unit) {
    var fullName by remember { mutableStateOf(student?.fullName ?: "") }
    var nickname by remember { mutableStateOf(student?.nickname ?: "") }
    var gender by remember { mutableStateOf(student?.gender ?: "") }
    var dob by remember { mutableStateOf(student?.dob ?: "") }
    var address by remember { mutableStateOf(student?.address ?: "") }
    var religion by remember { mutableStateOf(student?.religion ?: "") }
    var nationality by remember { mutableStateOf(student?.nationality ?: "") }
    var allergies by remember { mutableStateOf(student?.allergies ?: "") }
    var chronicIllnesses by remember { mutableStateOf(student?.chronicIllnesses ?: "") }
    var className by remember { mutableStateOf(student?.className ?: "") }
    var errorMsg by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(25.dp)) {
        CustomChildHeader(title = "Child Registration", onBack = onBack)
        
        if (errorMsg.isNotEmpty() || errorMsgFromParent.isNotEmpty()) {
            Text(if (errorMsg.isNotEmpty()) errorMsg else errorMsgFromParent, color = Color.Red, modifier = Modifier.padding(vertical = 8.dp))
        }

        if (isSaving) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = "Personal information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                ParentTextField(fullName, { fullName = it }, "Full Name")
                ParentTextField(nickname, { nickname = it }, "Nickname")
                
                // Gender Selection Row
                Text(text = "Gender", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Button(
                        onClick = { gender = "Boy" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gender == "Boy") Color(0xFF40C4FF) else Color.LightGray
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Boy", color = if (gender == "Boy") Color.White else Color.Black)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = { gender = "Girl" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gender == "Girl") Color(0xFFFF80AB) else Color.LightGray
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Girl", color = if (gender == "Girl") Color.White else Color.Black)
                    }
                }

                // Date of Birth with Placeholder
                OutlinedTextField(
                    value = dob,
                    onValueChange = { dob = it },
                    label = { Text("Date of Birth") },
                    placeholder = { Text("YYYY-MM-DD") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    singleLine = true
                )

                ParentTextField(address, { address = it }, "Address")
                ParentTextField(religion, { religion = it }, "Religion")
                ParentTextField(nationality, { nationality = it }, "Nationality")
                Spacer(modifier = Modifier.height(20.dp))
                Text(text = "Health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                ParentTextField(allergies, { allergies = it }, "Allergies")
                ParentTextField(chronicIllnesses, { chronicIllnesses = it }, "Chronic Illnesses")
                Spacer(modifier = Modifier.height(20.dp))
                Text(text = "Class", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                ParentTextField(className, { className = it }, "Class")
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button(onClick = onBack, shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB0BEC5)), modifier = Modifier.width(140.dp)) {
                Text("Cancel", color = Color.Black)
            }
            Button(
                onClick = {
                    val dateRegex = """\d{4}-\d{2}-\d{2}""".toRegex()
                    if (fullName.isBlank() || nickname.isBlank() || gender.isBlank() || dob.isBlank() || className.isBlank()) {
                        errorMsg = "Please fill in all required fields"
                    } else if (!dateRegex.matches(dob)) {
                        errorMsg = "Date of Birth must be in YYYY-MM-DD format"
                    } else {
                        onSave(StudentInfo(
                            id = student?.id,
                            fullName = fullName,
                            nickname = nickname,
                            gender = gender,
                            dob = dob,
                            address = address,
                            religion = religion,
                            nationality = nationality,
                            allergies = allergies,
                            chronicIllnesses = chronicIllnesses,
                            className = className,
                            teacherId = teacherId
                        ))
                    }
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                modifier = Modifier.width(140.dp),
                enabled = !isSaving
            ) {
                Text(if (student == null) "Register" else "Update", color = Color.White)
            }
        }
    }
}

@Composable
fun ViewChildScreen(studentList: List<StudentInfo>, onBack: () -> Unit, onUpdate: (Int) -> Unit, onDelete: (Int) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    var deleteIndex by remember { mutableIntStateOf(-1) }
    if (showDialog) {
        DeleteConfirmationDialog(
            title = "Delete Student Record?",
            message = "This will permanently remove the child and all associated parent, report, and attendance records. This process cannot be undone.",
            onConfirm = { if (deleteIndex >= 0) onDelete(deleteIndex); showDialog = false }, 
            onDismiss = { showDialog = false }
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(15.dp)) {
        CustomChildHeader(title = "Child Registration", onBack = onBack)
        Text(text = "View All Students", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
        LazyColumn {
            itemsIndexed(studentList) { index, student ->
                StudentCard(student = student, onUpdate = { onUpdate(index) }, onDelete = { deleteIndex = index; showDialog = true })
            }
        }
    }
}

@Composable
fun StudentCard(student: StudentInfo, onUpdate: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Full Name: ${student.fullName}", fontWeight = FontWeight.Bold)
            Text("Nickname: ${student.nickname}")
            Text("Gender: ${student.gender} | Class: ${student.className}")
            Text("DOB: ${student.dob} | Nationality: ${student.nationality}")
            Text("Address: ${student.address}")
            Text("Religion: ${student.religion}")
            Text("Allergies: ${student.allergies}")
            Text("Chronic Illnesses: ${student.chronicIllnesses}")
            Spacer(modifier = Modifier.height(12.dp))
            Row {
                Button(onClick = onUpdate) { Text("Update") }
                Spacer(modifier = Modifier.width(12.dp))
                Button(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
fun ParentFormScreen(parent: ParentInfo?, studentList: List<StudentInfo>, onBack: () -> Unit, errorMsgFromParent: String = "", isSaving: Boolean = false, onSave: (ParentInfo) -> Unit) {
    var name by remember { mutableStateOf(parent?.name ?: "") }
    var phone by remember { mutableStateOf(parent?.phoneNumber ?: "") }
    var address by remember { mutableStateOf(parent?.address ?: "") }
    var email by remember { mutableStateOf(parent?.email ?: "") }
    var occupation by remember { mutableStateOf(parent?.occupation ?: "") }
    var officePhone by remember { mutableStateOf(parent?.officeNumber ?: "") }
    var relation by remember { mutableStateOf(parent?.relation ?: "") }
    var selectedStudentId by remember { mutableStateOf(parent?.childId) }
    var expanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val filteredStudents = studentList.filter {
        it.fullName.contains(searchQuery, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(25.dp)) {
        Header(title = "Parent/Guardian", onBack = onBack)
        
        if (errorMsg.isNotEmpty() || errorMsgFromParent.isNotEmpty()) {
            Text(if (errorMsg.isNotEmpty()) errorMsg else errorMsgFromParent, color = Color.Red, modifier = Modifier.padding(vertical = 8.dp))
        }

        if (isSaving) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }

        Text(text = if (parent == null) "Add Parent" else "Update Parent", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 16.dp))
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            item {
                // Searchable Dropdown Field
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    OutlinedTextField(
                        value = studentList.find { it.id == selectedStudentId }?.fullName ?: "Select Child",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Associated Child") },
                        modifier = Modifier.fillMaxWidth().clickable { expanded = true },
                        trailingIcon = {
                            IconButton(onClick = { expanded = true }) {
                                Icon(painter = painterResource(android.R.drawable.arrow_down_float), contentDescription = "Dropdown")
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    
                    DropdownMenu(
                        expanded = expanded, 
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth(0.85f).heightIn(max = 300.dp)
                    ) {
                        // Search bar inside dropdown
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search student...") },
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            singleLine = true
                        )
                        
                        if (filteredStudents.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No students found") },
                                onClick = { },
                                enabled = false
                            )
                        }
                        
                        filteredStudents.forEach { student ->
                            DropdownMenuItem(
                                text = { Text(student.fullName) }, 
                                onClick = {
                                    selectedStudentId = student.id
                                    searchQuery = ""
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                ParentTextField(name, { name = it }, "Parent name")
                ParentTextField(phone, { phone = it }, "Phone number", true)
                ParentTextField(address, { address = it }, "Address")
                ParentTextField(email, { email = it }, "Email")
                ParentTextField(occupation, { occupation = it }, "Occupation")
                ParentTextField(officePhone, { officePhone = it }, "Office number", true)
                ParentTextField(relation, { relation = it }, "Relation")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button(onClick = {
                if (selectedStudentId == null) {
                    errorMsg = "Please select an associated child"
                } else if (name.isBlank() || phone.isBlank() || relation.isBlank()) {
                    errorMsg = "Please fill in all required fields"
                } else {
                    onSave(ParentInfo(
                        id = parent?.id,
                        name = name,
                        phoneNumber = phone,
                        address = address,
                        email = email,
                        occupation = occupation,
                        officeNumber = officePhone,
                        relation = relation,
                        childId = selectedStudentId
                    ))
                }
            }, enabled = !isSaving) {
                Text(if (parent == null) "Register" else "Update") 
            }
            Button(onClick = onBack) { Text("Cancel") }
        }
    }
}

@Composable
fun DeleteConfirmationDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.padding(8.dp)
            ) {
                Text("Delete", color = Color(0xFFE57373), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.padding(8.dp)
            ) {
                Text("Cancel", color = Color.Gray)
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = message,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun LogoutConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF40C4FF)), shape = RoundedCornerShape(12.dp), modifier = Modifier.width(110.dp)) { Text("Logout", color = Color.Black, fontWeight = FontWeight.Bold) } },
        dismissButton = { Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray), shape = RoundedCornerShape(12.dp), modifier = Modifier.width(110.dp)) { Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold) } },
        text = { Text(text = "Are you sure you want to logout?", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) },
        containerColor = Color(0xFFE0E0E0),
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
fun ParentTextField(value: String, onValueChange: (String) -> Unit, label: String, number: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Phone) else KeyboardOptions.Default, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), singleLine = true)
}

@Composable
fun ViewParentScreen(parentList: List<ParentInfo>, studentList: List<StudentInfo>, onBack: () -> Unit, onUpdate: (Int) -> Unit, onDelete: (Int) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    var deleteIndex by remember { mutableIntStateOf(-1) }
    if (showDialog) {
        DeleteConfirmationDialog(
            title = "Delete Parent Record?",
            message = "This will permanently remove the parent/guardian information. This process cannot be undone.",
            onConfirm = { if (deleteIndex >= 0) onDelete(deleteIndex); showDialog = false }, 
            onDismiss = { showDialog = false }
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(15.dp)) {
        Header(title = "Parent/Guardian", onBack = onBack)
        Text(text = "View All Parent", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
        LazyColumn {
            itemsIndexed(parentList) { index, parent ->
                val childName = studentList.find { it.id == parent.childId }?.fullName ?: "Unknown"
                ParentCard(parent = parent, childName = childName, onUpdate = { onUpdate(index) }, onDelete = { deleteIndex = index; showDialog = true })
            }
        }
    }
}

@Composable
fun ParentCard(parent: ParentInfo, childName: String, onUpdate: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Child: $childName")
            Text("Parent Name: ${parent.name}")
            Text("Phone: ${parent.phoneNumber}")
            Text("Address: ${parent.address}")
            Text("Relation: ${parent.relation}")
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                Button(onClick = onUpdate) { Text("Update") }
                Spacer(modifier = Modifier.width(12.dp))
                Button(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
fun ReportScreen(reportList: List<StudentReport>, onBack: () -> Unit, onEdit: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Header(title = "Progress & Report", onBack = onBack)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = "", onValueChange = {}, label = { Text("Search student") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(modifier = Modifier.height(16.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { ReportTable(reportList = reportList, editable = false) }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onEdit, modifier = Modifier.align(Alignment.End)) { Text("Edit") }
    }
}

@Composable
fun EditReportScreen(reportList: MutableList<StudentReport>, onCancel: () -> Unit, onDone: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Header(title = "Progress & Report", onBack = onCancel)
        Text(text = "Edit Report", style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { ReportTable(reportList = reportList, editable = true) }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = onCancel, colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)) { Text("Cancel") }
            Spacer(modifier = Modifier.width(16.dp))
            Button(onClick = onDone) { Text("Done") }
        }
    }
}

@Composable
fun ReportTable(reportList: List<StudentReport>, editable: Boolean) {
    val headerBlue = Color(0xFF4FC3F7)
    Column(modifier = Modifier.fillMaxWidth().border(1.dp, Color.Black)) {
        Row(modifier = Modifier.fillMaxWidth().background(headerBlue)) {
            TableCell("ID", Modifier.weight(0.5f), isHeader = true)
            TableCell("Name", Modifier.weight(1.5f), isHeader = true)
            TableCell("Literacy", Modifier.weight(1f), isHeader = true)
            TableCell("Numeracy", Modifier.weight(1f), isHeader = true)
            TableCell("SS", Modifier.weight(1f), isHeader = true)
            TableCell("PE", Modifier.weight(1f), isHeader = true)
        }
        reportList.forEachIndexed { index, student ->
            Row(modifier = Modifier.fillMaxWidth()) {
                TableCell(student.childId?.toString() ?: "-", Modifier.weight(0.5f))
                TableCell(student.childName, Modifier.weight(1.5f))
                if (editable && reportList is MutableList<StudentReport>) {
                    GradeDropdownCell(student.literacy, Modifier.weight(1f)) { 
                        reportList[index] = student.copy(literacy = it) 
                    }
                    GradeDropdownCell(student.numeracy, Modifier.weight(1f)) { 
                        reportList[index] = student.copy(numeracy = it) 
                    }
                    GradeDropdownCell(student.socialSkills, Modifier.weight(1f)) { 
                        reportList[index] = student.copy(socialSkills = it) 
                    }
                    GradeDropdownCell(student.physicalEducation, Modifier.weight(1f)) { 
                        reportList[index] = student.copy(physicalEducation = it) 
                    }
                } else {
                    TableCell(student.literacy, Modifier.weight(1f))
                    TableCell(student.numeracy, Modifier.weight(1f))
                    TableCell(student.socialSkills, Modifier.weight(1f))
                    TableCell(student.physicalEducation, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun GradeDropdownCell(currentGrade: String, modifier: Modifier = Modifier, onGradeChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("A", "B", "C")
    
    Box(modifier = modifier
        .border(0.5.dp, Color.Black)
        .height(55.dp)
        .clickable { expanded = true },
        contentAlignment = Alignment.Center
    ) {
        Text(text = currentGrade.ifEmpty { "-" }, style = MaterialTheme.typography.bodySmall)
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onGradeChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun TableCell(text: String, modifier: Modifier = Modifier, isHeader: Boolean = false) {
    Text(text = text, modifier = modifier.border(0.5.dp, Color.Black).height(55.dp).padding(4.dp).wrapContentHeight(Alignment.CenterVertically), style = if (isHeader) MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}

@Composable
fun MarkField(value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    BasicTextField(value = value, onValueChange = onValueChange, modifier = modifier.border(0.5.dp, Color.Black).height(55.dp).padding(4.dp), textStyle = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center), decorationBox = { innerTextField -> Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { innerTextField() } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(attendanceList: List<AttendanceRecord>, selectedDate: String, onDateChange: (String) -> Unit, onBack: () -> Unit, onEdit: () -> Unit) {
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false }, 
            confirmButton = { 
                TextButton(onClick = { 
                    val date = datePickerState.selectedDateMillis?.let { 
                        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it)) 
                    } ?: selectedDate
                    onDateChange(date)
                    showDatePicker = false 
                }) { Text("OK") } 
            }, 
            dismissButton = { 
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } 
            }
        ) { DatePicker(state = datePickerState) }
    }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Header(title = "Attendance\n& Daily Record", onBack = onBack)
        Spacer(modifier = Modifier.height(30.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Date: ", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = selectedDate, onValueChange = { }, readOnly = true, modifier = Modifier.width(180.dp).height(50.dp).clickable { showDatePicker = true }, trailingIcon = { IconButton(onClick = { showDatePicker = true }) { Icon(painter = painterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Calendar") } }, singleLine = true, enabled = false, colors = OutlinedTextFieldDefaults.colors(disabledTextColor = MaterialTheme.colorScheme.onSurface, disabledBorderColor = MaterialTheme.colorScheme.outline))
        }
        Spacer(modifier = Modifier.height(20.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { AttendanceTable(attendanceList = attendanceList, editable = false) }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onEdit, modifier = Modifier.align(Alignment.End), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)), shape = RoundedCornerShape(20.dp)) { Text("Edit", color = Color.White, modifier = Modifier.padding(horizontal = 20.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAttendanceScreen(attendanceList: MutableList<AttendanceRecord>, selectedDate: String, onDateChange: (String) -> Unit, onCancel: () -> Unit, onDone: () -> Unit) {
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false }, 
            confirmButton = { 
                TextButton(onClick = { 
                    val date = datePickerState.selectedDateMillis?.let { 
                        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it)) 
                    } ?: selectedDate
                    onDateChange(date)
                    showDatePicker = false 
                }) { Text("OK") } 
            }, 
            dismissButton = { 
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } 
            }
        ) { DatePicker(state = datePickerState) }
    }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Header(title = "Attendance\n& Daily Record", onBack = onCancel)
        Spacer(modifier = Modifier.height(30.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Date: ", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = selectedDate, onValueChange = { }, readOnly = true, modifier = Modifier.width(180.dp).height(50.dp).clickable { showDatePicker = true }, trailingIcon = { IconButton(onClick = { showDatePicker = true }) { Icon(painter = painterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Calendar") } }, singleLine = true, enabled = false, colors = OutlinedTextFieldDefaults.colors(disabledTextColor = MaterialTheme.colorScheme.onSurface, disabledBorderColor = MaterialTheme.colorScheme.outline))
        }
        Text(text = "Edit Mode", color = Color.Red, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { AttendanceTable(attendanceList = attendanceList, editable = true) }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = onCancel, colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)) { Text("Cancel") }
            Spacer(modifier = Modifier.width(16.dp))
            Button(onClick = onDone, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))) { Text("Done") }
        }
    }
}

@Composable
fun AttendanceTable(attendanceList: List<AttendanceRecord>, editable: Boolean) {
    val headerBlue = Color(0xFF4FC3F7)
    Column(modifier = Modifier.fillMaxWidth().border(1.dp, Color.Black)) {
        Row(modifier = Modifier.fillMaxWidth().background(headerBlue)) {
            TableCell("ID", Modifier.weight(0.5f), isHeader = true)
            TableCell("Name", Modifier.weight(1.2f), isHeader = true)
            TableCell("Status", Modifier.weight(0.8f), isHeader = true)
            TableCell("Remarks", Modifier.weight(1.5f), isHeader = true)
        }
        attendanceList.forEachIndexed { index, record ->
            Row(modifier = Modifier.fillMaxWidth()) {
                TableCell(record.childId?.toString() ?: "-", Modifier.weight(0.5f))
                TableCell(record.childName, Modifier.weight(1.2f))
                if (editable && attendanceList is MutableList<AttendanceRecord>) {
                    StatusDropdownCell(record.status, Modifier.weight(0.8f)) { 
                        attendanceList[index] = record.copy(status = it) 
                    }
                    MarkField(record.remarks, Modifier.weight(1.5f)) { 
                        attendanceList[index] = record.copy(remarks = it) 
                    }
                } else {
                    TableCell(record.status, Modifier.weight(0.8f))
                    TableCell(record.remarks, Modifier.weight(1.5f))
                }
            }
        }
    }
}

@Composable
fun StatusDropdownCell(currentStatus: String, modifier: Modifier = Modifier, onStatusChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("present", "absent", "late")
    
    Box(modifier = modifier
        .border(0.5.dp, Color.Black)
        .height(55.dp)
        .clickable { expanded = true },
        contentAlignment = Alignment.Center
    ) {
        Text(text = currentStatus.ifEmpty { "Select" }, style = MaterialTheme.typography.bodySmall)
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onStatusChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
