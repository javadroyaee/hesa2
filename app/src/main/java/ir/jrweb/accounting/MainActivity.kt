package ir.jrweb.accounting

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat

// JRweb Brand Palette
val NavyPurpleDark = Color(0xFF1E1B4B)
val NavyPurpleMain = Color(0xFF312E81)
val NavyPurpleLight = Color(0xFFEEF2FF)
val PastelOrangeMain = Color(0xFFF97316)
val PastelOrangeSoft = Color(0xFFFFEDD5)
val SurfaceWhite = Color(0xFFFFFFFF)
val BackgroundGray = Color(0xFFF8FAFC)
val IncomeGreen = Color(0xFF059669)
val IncomeGreenSoft = Color(0xFFD1FAE5)
val ExpenseRed = Color(0xFFDC2626)
val ExpenseRedSoft = Color(0xFFFEE2E2)
val DebtAmber = Color(0xFFD97706)
val DebtAmberSoft = Color(0xFFFEF3C7)

enum class ReportFilter(val label: String) {
    DAY("سررسید روز"),
    WEEK("هفته"),
    MONTH("ماه"),
    CUSTOM("ورود تاریخ")
}

enum class MainSection(val label: String) {
    SARRESID("دفتر روزانه (سررسید)"),
    DEBT_BOOK("حساب دفتری (نسیه)")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = NavyPurpleMain,
                        secondary = PastelOrangeMain,
                        background = BackgroundGray,
                        surface = SurfaceWhite
                    )
                ) {
                    AccountingAppScreen()
                }
            }
        }
    }
}

fun formatMoney(amount: Long): String {
    val formatter = DecimalFormat("#,###")
    return formatter.format(amount)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingAppScreen() {
    val context = LocalContext.current
    val todayDate = remember { JalaliCalendarUtil.today() }

    var entries by remember { mutableStateOf(LedgerRepository.loadEntries(context)) }
    var selectedDate by remember { mutableStateOf(todayDate) }
    var activeSection by remember { mutableStateOf(MainSection.SARRESID) }
    var activeFilter by remember { mutableStateOf(ReportFilter.DAY) }

    var customStartStr by remember { mutableStateOf(todayDate.format()) }
    var customEndStr by remember { mutableStateOf(todayDate.format()) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

    var editingEntry by remember { mutableStateOf<LedgerEntry?>(null) }
    var settlingEntry by remember { mutableStateOf<LedgerEntry?>(null) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var titleInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var profitInput by remember { mutableStateOf("") }
    var incomeMethod by remember { mutableStateOf("پوز") }
    var expenseMethod by remember { mutableStateOf("کارت") }
    var customerNameInput by remember { mutableStateOf("") }
    var customerPhoneInput by remember { mutableStateOf("") }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(LedgerRepository.exportToJsonString(entries).toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "فایل پشتیبان ذخیره شد", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ذخیره فایل", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(LedgerRepository.exportToCsvString(entries).toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "فایل اکسل (CSV) ذخیره شد", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ایجاد خروجی اکسل", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val content = context.contentResolver.openInputStream(it)?.bufferedReader(Charsets.UTF_8)?.readText()
                val imported = content?.let { txt -> LedgerRepository.importFromJsonString(txt) }
                if (imported != null) {
                    val existingIds = entries.map { e -> e.id }.toSet()
                    val newItems = imported.filter { e -> e.id !in existingIds }
                    val updatedList = entries + newItems
                    entries = updatedList
                    LedgerRepository.saveEntries(context, updatedList)
                    Toast.makeText(context, " رکورد بازیابی شد", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "فایل معتبر نیست", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در خواندن فایل", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val filteredEntries = remember(entries, selectedDate, activeFilter, customStartStr, customEndStr) {
        when (activeFilter) {
            ReportFilter.DAY -> {
                val target = selectedDate.format()
                entries.filter { it.date == target }
            }
            ReportFilter.WEEK -> {
                val (start, end) = JalaliCalendarUtil.getWeekRange(selectedDate)
                val sInt = start.toComparableInt()
                val eInt = end.toComparableInt()
                entries.filter {
                    val dInt = JalaliDate.parse(it.date)?.toComparableInt() ?: 0
                    dInt in sInt..eInt
                }
            }
            ReportFilter.MONTH -> {
                val prefix = String.format("%04d/%02d/", selectedDate.year, selectedDate.month)
                entries.filter { it.date.startsWith(prefix) }
            }
            ReportFilter.CUSTOM -> {
                val sInt = JalaliDate.parse(customStartStr)?.toComparableInt() ?: 0
                val eInt = JalaliDate.parse(customEndStr)?.toComparableInt() ?: 99999999
                entries.filter {
                    val dInt = JalaliDate.parse(it.date)?.toComparableInt() ?: 0
                    dInt in sInt..eInt
                }
            }
        }.sortedByDescending { it.createdAt }
    }

    val unsettledDebts = remember(entries) {
        entries.filter { it.type == EntryType.INCOME && !it.isSettled }.sortedByDescending { it.createdAt }
    }
    val totalDebtAmount = unsettledDebts.sumOf { it.amount }

    val totalIncome = filteredEntries.filter { it.type == EntryType.INCOME && it.isSettled }.sumOf { it.amount }
    val totalPendingCredit = filteredEntries.filter { it.type == EntryType.INCOME && !it.isSettled }.sumOf { it.amount }
    val totalProfit = filteredEntries.filter { it.type == EntryType.INCOME }.sumOf { it.profit }
    val totalExpense = filteredEntries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amount }
    val netBalance = totalIncome - totalExpense

    var dragOffset by remember { mutableFloatStateOf(0f) }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(NavyPurpleDark, NavyPurpleMain)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "سررسید حسابداری JRweb",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "برای ورق زدن روزها، صفحه را به چپ یا راست بکشید",
                            color = PastelOrangeSoft,
                            fontSize = 11.sp
                        )
                    }

                    FilledTonalButton(
                        onClick = { showBackupDialog = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PastelOrangeMain,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.ImportExport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ورودی / خروجی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MainSection.entries.forEach { sec ->
                        val active = activeSection == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) PastelOrangeMain else Color.Transparent)
                                .clickable { activeSection = sec }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = sec.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (sec == MainSection.DEBT_BOOK && unsettledDebts.isNotEmpty()) {
                                    Spacer(Modifier.width(5.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(NavyPurpleDark)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeSection == MainSection.SARRESID) {
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceWhite)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                selectedDate = JalaliCalendarUtil.addDays(selectedDate, -1)
                                activeFilter = ReportFilter.DAY
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "برگه قبل", tint = NavyPurpleMain)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { showDatePickerDialog = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, tint = PastelOrangeMain, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "   ",
                                    color = NavyPurpleDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            if (selectedDate == todayDate) {
                                Text("برگه امروز", color = IncomeGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("برای انتخاب تاریخ لمس کنید", color = Color.Gray, fontSize = 10.sp)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedDate != todayDate) {
                                TextButton(
                                    onClick = {
                                        selectedDate = todayDate
                                        activeFilter = ReportFilter.DAY
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("امروز", color = PastelOrangeMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            IconButton(
                                onClick = {
                                    selectedDate = JalaliCalendarUtil.addDays(selectedDate, 1)
                                    activeFilter = ReportFilter.DAY
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "برگه بعد", tint = NavyPurpleMain)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val quickDays = remember(selectedDate) {
                        (-3..3).map { offset -> JalaliCalendarUtil.addDays(selectedDate, offset) }
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(quickDays) { d ->
                            val isCurrent = d == selectedDate
                            val hasRecords = entries.any { it.date == d.format() }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) PastelOrangeMain else Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        selectedDate = d
                                        activeFilter = ReportFilter.DAY
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = JalaliCalendarUtil.getDayOfWeekName(d).take(4),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = d.shortFormat(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    if (hasRecords) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (isCurrent) Color.White else PastelOrangeMain)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (activeSection == MainSection.DEBT_BOOK) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DebtAmberSoft),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("جمع کل حساب‌های دفتری (طلب از مشتریان)", fontSize = 12.sp, color = NavyPurpleDark, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(" تومان", fontSize = 18.sp, color = DebtAmber, fontWeight = FontWeight.Bold)
                            }
                            Text(" مورد", fontWeight = FontWeight.Bold, color = NavyPurpleMain)
                        }
                    }
                }

                if (unsettledDebts.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("هیچ حساب نسیه تسویه‌نشده‌ای وجود ندارد.", color = Color.Gray, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    items(unsettledDebts, key = { it.id }) { debt ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = debt.customerName.ifBlank { "مشتری بدون نام" },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = NavyPurpleDark
                                        )
                                        if (debt.customerPhone.isNotBlank()) {
                                            Text(text = "شماره تماس: ", fontSize = 12.sp, color = NavyPurpleMain)
                                        }
                                        Text(text = "بابت:  • تاریخ: ", fontSize = 12.sp, color = Color.Gray)
                                    }
                                    Text(
                                        text = " ت",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = DebtAmber
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { settlingEntry = debt },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تسویه شد (دریافت وجه)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { editingEntry = debt },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "ویرایش", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .pointerInput(selectedDate) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffset > 90f) {
                                    selectedDate = JalaliCalendarUtil.addDays(selectedDate, 1)
                                    activeFilter = ReportFilter.DAY
                                } else if (dragOffset < -90f) {
                                    selectedDate = JalaliCalendarUtil.addDays(selectedDate, -1)
                                    activeFilter = ReportFilter.DAY
                                }
                                dragOffset = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragOffset += dragAmount
                            }
                        )
                    }
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportFilter.entries.forEach { filter ->
                            val isSelected = activeFilter == filter
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) NavyPurpleMain else SurfaceWhite)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) NavyPurpleMain else Color(0xFFE2E8F0),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { activeFilter = filter }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (isSelected) Color.White else NavyPurpleDark,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    if (activeFilter == ReportFilter.CUSTOM) {
                        Spacer(Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customStartStr,
                                    onValueChange = { customStartStr = it },
                                    label = { Text("از تاریخ (1405/09/01)", fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, textAlign = TextAlign.Center)
                                )
                                OutlinedTextField(
                                    value = customEndStr,
                                    onValueChange = { customEndStr = it },
                                    label = { Text("تا تاریخ", fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, textAlign = TextAlign.Center)
                                )
                            }
                        }
                    }
                }

                item {
                    AnimatedContent(targetState = selectedDate, label = "SarresidPageAnim") { _ ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryMetricCard(
                                    title = "کل واریزی نقدی/کارت",
                                    amount = totalIncome,
                                    accentColor = IncomeGreen,
                                    bgColor = SurfaceWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryMetricCard(
                                    title = "کل سود",
                                    amount = totalProfit,
                                    accentColor = PastelOrangeMain,
                                    bgColor = SurfaceWhite,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryMetricCard(
                                    title = "کل پرداختی‌ها",
                                    amount = totalExpense,
                                    accentColor = ExpenseRed,
                                    bgColor = SurfaceWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryMetricCard(
                                    title = "مانده صندوق",
                                    amount = netBalance,
                                    accentColor = NavyPurpleMain,
                                    bgColor = NavyPurpleLight,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (totalPendingCredit > 0) {
                                SummaryMetricCard(
                                    title = "فروش نسیه این بازه (در انتظار تسویه)",
                                    amount = totalPendingCredit,
                                    accentColor = DebtAmber,
                                    bgColor = DebtAmberSoft,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BackgroundGray)
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selectedTab == 0) NavyPurpleMain else Color.Transparent)
                                        .clickable { selectedTab = 0 }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+ ثبت ورودی پول",
                                        color = if (selectedTab == 0) Color.White else NavyPurpleDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selectedTab == 1) PastelOrangeMain else Color.Transparent)
                                        .clickable { selectedTab = 1 }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "- ثبت پرداختی",
                                        color = if (selectedTab == 1) Color.White else NavyPurpleDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            if (selectedTab == 0) {
                                OutlinedTextField(
                                    value = titleInput,
                                    onValueChange = { titleInput = it },
                                    label = { Text("بابت (نام کالا یا خدمات)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = amountInput,
                                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("مبلغ کل (تومان)") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    OutlinedTextField(
                                        value = profitInput,
                                        onValueChange = { profitInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("سود (تومان)") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("روش دریافت:", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("پوز", "کارت", "نقد", "نسیه").forEach { method ->
                                        val activeCol = if (method == "نسیه") DebtAmber else NavyPurpleMain
                                        MethodChip(
                                            label = method,
                                            selected = incomeMethod == method,
                                            activeColor = activeCol,
                                            onClick = { incomeMethod = method },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                if (incomeMethod == "نسیه") {
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = customerNameInput,
                                            onValueChange = { customerNameInput = it },
                                            label = { Text("نام مشتری (بدهکار)") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = customerPhoneInput,
                                            onValueChange = { customerPhoneInput = it },
                                            label = { Text("شماره تماس") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = titleInput,
                                    onValueChange = { titleInput = it },
                                    label = { Text("نام / بابت پرداختی") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("مبلغ پرداختی (تومان)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("روش پرداخت:", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("کارت", "نقد").forEach { method ->
                                        MethodChip(
                                            label = method,
                                            selected = expenseMethod == method,
                                            activeColor = PastelOrangeMain,
                                            onClick = { expenseMethod = method },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    val amt = amountInput.toLongOrNull() ?: 0L
                                    val prf = profitInput.toLongOrNull() ?: 0L
                                    if (titleInput.isBlank() || amt <= 0L) {
                                        Toast.makeText(context, "لطفاً عنوان و مبلغ معتبر وارد کنید", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (selectedTab == 0 && incomeMethod == "نسیه" && customerNameInput.isBlank()) {
                                        Toast.makeText(context, "برای فروش نسیه نام مشتری را وارد کنید", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val isCredit = (selectedTab == 0 && incomeMethod == "نسیه")
                                    val newEntry = LedgerEntry(
                                        date = selectedDate.format(),
                                        type = if (selectedTab == 0) EntryType.INCOME else EntryType.EXPENSE,
                                        title = titleInput.trim(),
                                        amount = amt,
                                        profit = if (selectedTab == 0) prf else 0L,
                                        paymentMethod = if (selectedTab == 0) incomeMethod else expenseMethod,
                                        customerName = if (isCredit) customerNameInput.trim() else "",
                                        customerPhone = if (isCredit) customerPhoneInput.trim() else "",
                                        isSettled = !isCredit
                                    )
                                    val updated = listOf(newEntry) + entries
                                    entries = updated
                                    LedgerRepository.saveEntries(context, updated)
                                    titleInput = ""
                                    amountInput = ""
                                    profitInput = ""
                                    customerNameInput = ""
                                    customerPhoneInput = ""
                                    Toast.makeText(context, "در برگه  ثبت شد", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedTab == 0) NavyPurpleMain else PastelOrangeMain
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (selectedTab == 0) "ثبت ورودی در " else "ثبت پرداختی در ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تراکنش‌های این برگه ( مورد)",
                            fontWeight = FontWeight.Bold,
                            color = NavyPurpleDark,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "JRweb.ir",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            modifier = Modifier.clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://jrweb.ir")))
                            }
                        )
                    }
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("برگه این روز خالی است. برای دیدن روزهای قبل صفحه را ورق بزنید.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { item ->
                        TransactionRowCard(
                            entry = item,
                            onEdit = { editingEntry = item },
                            onDelete = {
                                val updated = entries.filterNot { it.id == item.id }
                                entries = updated
                                LedgerRepository.saveEntries(context, updated)
                                Toast.makeText(context, "حذف شد", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    editingEntry?.let { entry ->
        var editTitle by remember { mutableStateOf(entry.title) }
        var editAmount by remember { mutableStateOf(entry.amount.toString()) }
        var editProfit by remember { mutableStateOf(entry.profit.toString()) }
        var editDate by remember { mutableStateOf(entry.date) }
        var editMethod by remember { mutableStateOf(entry.paymentMethod) }
        var editCustName by remember { mutableStateOf(entry.customerName) }
        var editCustPhone by remember { mutableStateOf(entry.customerPhone) }

        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text("ویرایش تراکنش", fontWeight = FontWeight.Bold, color = NavyPurpleDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("عنوان / بابت") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDate,
                        onValueChange = { editDate = it },
                        label = { Text("تاریخ شمسی (مثلاً 1405/09/22)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editAmount,
                            onValueChange = { editAmount = it.filter { c -> c.isDigit() } },
                            label = { Text("مبلغ (تومان)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        if (entry.type == EntryType.INCOME) {
                            OutlinedTextField(
                                value = editProfit,
                                onValueChange = { editProfit = it.filter { c -> c.isDigit() } },
                                label = { Text("سود (تومان)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("روش پرداخت:", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    val methods = if (entry.type == EntryType.INCOME) listOf("پوز", "کارت", "نقد", "نسیه") else listOf("کارت", "نقد")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        methods.forEach { m ->
                            MethodChip(
                                label = m,
                                selected = editMethod == m,
                                activeColor = NavyPurpleMain,
                                onClick = { editMethod = m },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (entry.type == EntryType.INCOME && editMethod == "نسیه") {
                        OutlinedTextField(
                            value = editCustName,
                            onValueChange = { editCustName = it },
                            label = { Text("نام مشتری (بدهکار)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editCustPhone,
                            onValueChange = { editCustPhone = it },
                            label = { Text("شماره تماس") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newAmt = editAmount.toLongOrNull() ?: entry.amount
                        val newPrf = editProfit.toLongOrNull() ?: entry.profit
                        val validDate = JalaliDate.parse(editDate)?.format() ?: entry.date
                        val isCredit = (entry.type == EntryType.INCOME && editMethod == "نسیه")

                        val updatedEntry = entry.copy(
                            title = editTitle.trim().ifBlank { entry.title },
                            date = validDate,
                            amount = newAmt,
                            profit = if (entry.type == EntryType.INCOME) newPrf else 0L,
                            paymentMethod = editMethod,
                            customerName = if (isCredit) editCustName.trim() else "",
                            customerPhone = if (isCredit) editCustPhone.trim() else "",
                            isSettled = !isCredit
                        )
                        val updatedList = entries.map { if (it.id == entry.id) updatedEntry else it }
                        entries = updatedList
                        LedgerRepository.saveEntries(context, updatedList)
                        editingEntry = null
                        Toast.makeText(context, "تغییرات ذخیره شد", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPurpleMain)
                ) {
                    Text("ذخیره تغییرات")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    settlingEntry?.let { debt ->
        var settleMethod by remember { mutableStateOf("پوز") }
        AlertDialog(
            onDismissRequest = { settlingEntry = null },
            title = { Text("تسویه حساب دفتری", fontWeight = FontWeight.Bold, color = NavyPurpleDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "تسویه بدهی  به مبلغ  تومان در تاریخ امروز ():",
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("پوز", "کارت", "نقد").forEach { m ->
                            MethodChip(
                                label = m,
                                selected = settleMethod == m,
                                activeColor = IncomeGreen,
                                onClick = { settleMethod = m },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val settled = debt.copy(
                            isSettled = true,
                            paymentMethod = settleMethod,
                            date = todayDate.format(),
                            settledDate = todayDate.format()
                        )
                        val updatedList = entries.map { if (it.id == debt.id) settled else it }
                        entries = updatedList
                        LedgerRepository.saveEntries(context, updatedList)
                        settlingEntry = null
                        Toast.makeText(context, "تسویه شد و به درآمد امروز اضافه گردید", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen)
                ) {
                    Text("تایید تسویه")
                }
            },
            dismissButton = {
                TextButton(onClick = { settlingEntry = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showDatePickerDialog) {
        var yearText by remember { mutableStateOf(selectedDate.year.toString()) }
        var monthText by remember { mutableStateOf(selectedDate.month.toString()) }
        var dayText by remember { mutableStateOf(selectedDate.day.toString()) }

        AlertDialog(
            onDismissRequest = { showDatePickerDialog = false },
            title = { Text("رفتن به برگه تاریخ شمسی", fontWeight = FontWeight.Bold, color = NavyPurpleDark) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { dayText = it.filter { c -> c.isDigit() } },
                        label = { Text("روز") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = monthText,
                        onValueChange = { monthText = it.filter { c -> c.isDigit() } },
                        label = { Text("ماه") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { c -> c.isDigit() } },
                        label = { Text("سال") },
                        modifier = Modifier.weight(1.3f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val y = yearText.toIntOrNull() ?: selectedDate.year
                        val m = (monthText.toIntOrNull() ?: selectedDate.month).coerceIn(1, 12)
                        val d = (dayText.toIntOrNull() ?: selectedDate.day).coerceIn(1, 31)
                        selectedDate = JalaliDate(y, m, d)
                        activeFilter = ReportFilter.DAY
                        showDatePickerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPurpleMain)
                ) {
                    Text("باز کردن برگه")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("ورودی و خروجی اطلاعات", fontWeight = FontWeight.Bold, color = NavyPurpleDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "خروجی فایل پشتیبان (JSON) یا فایل اکسل (CSV) بگیرید، یا فایل پشتیبان قبلی را بازیابی کنید.",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    Button(
                        onClick = {
                            showBackupDialog = false
                            exportJsonLauncher.launch("JRweb-Backup-.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPurpleMain)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("خروجی فایل پشتیبان (JSON)")
                    }
                    Button(
                        onClick = {
                            showBackupDialog = false
                            exportCsvLauncher.launch("JRweb-Excel-.csv")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("خروجی اکسل (CSV)")
                    }
                    OutlinedButton(
                        onClick = {
                            showBackupDialog = false
                            importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = PastelOrangeMain)
                        Spacer(Modifier.width(8.dp))
                        Text("ورودی دیتا (بازیابی فایل پشتیبان)", color = NavyPurpleDark, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("بستن")
                }
            }
        )
    }
}

@Composable
fun SummaryMetricCard(
    title: String,
    amount: Long,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(text = title, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = " ت",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MethodChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) activeColor else BackgroundGray)
            .border(
                width = 1.dp,
                color = if (selected) activeColor else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else NavyPurpleDark,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun TransactionRowCard(
    entry: LedgerEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = entry.type == EntryType.INCOME
    val isUnsettledCredit = isIncome && !entry.isSettled

    val badgeBg = when {
        isUnsettledCredit -> DebtAmberSoft
        isIncome -> IncomeGreenSoft
        else -> ExpenseRedSoft
    }
    val badgeColor = when {
        isUnsettledCredit -> DebtAmber
        isIncome -> IncomeGreen
        else -> ExpenseRed
    }
    val badgeText = when {
        isUnsettledCredit -> "نسیه • "
        isIncome -> "ورودی • "
        else -> "پرداختی • "
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(text = entry.date, fontSize = 11.sp, color = Color.Gray)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = entry.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NavyPurpleDark
                )
                if (isIncome && entry.profit > 0) {
                    Text(
                        text = "سود:  تومان",
                        fontSize = 12.sp,
                        color = PastelOrangeMain,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = " ت",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = badgeColor
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش", tint = NavyPurpleMain, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", tint = Color.Gray, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
