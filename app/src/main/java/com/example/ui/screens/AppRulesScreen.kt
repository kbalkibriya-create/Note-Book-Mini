package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DAnimation
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.*

private data class FlowRuleStep(
    val stepNo: String,
    val titleBn: String,
    val titleEn: String,
    val descBn: String,
    val descEn: String,
    val tipBn: String,
    val tipEn: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color
)

/**
 * Illustrated App Rules & Visual Flow Guide screen inside Settings,
 * showing users step-by-step how every NoteBook Mini feature works using 3D icons & connector flow art.
 */
@Composable
fun AppRulesScreen(
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.isBn

    val steps = listOf(
        FlowRuleStep(
            "1",
            "ব্যালেন্স দেখুন / লুকান (Tap Privacy)",
            "Tap to Show or Hide Balance",
            "ড্যাশবোর্ডের ব্যালেন্সের ওপর একবার ট্যাপ করলেই আপনার ব্যালেন্স লুকিয়ে যাবে বা আবার দেখা যাবে।",
            "Tap directly on the hero balance amount anytime to quickly hide or reveal your financial balance.",
            "চোখের আইকন বা সংখ্যার ওপর ট্যাপ করুন",
            "Tap the amount or eye icon",
            Icons.Filled.Visibility,
            Color(0xFF38BDF8),
            Color(0xFF0369A1)
        ),
        FlowRuleStep(
            "2",
            "আয় ও ৩ মাসের খরচ (গত • এই • আগামী)",
            "Income & 3-Month Expenses",
            "আয়-ব্যয় যোগ করুন। ড্যাশবোর্ড বা খরচের তালিকা থেকে গত মাস, এই মাস এবং আগামী মাসের পরিকল্পিত খরচ যোগ, এডিট ও ডিলিট করুন।",
            "Record income and manage Previous, Current, and Upcoming month expenses directly from the Dashboard or Expense tabs.",
            "যেকোনো লেনদেন চেপে ধরলে (Hold) Add/Edit/Delete মেনু আসবে",
            "Long-press any item to Add, Edit, or Delete",
            Icons.Filled.CalendarMonth,
            Color(0xFFFB7185),
            Color(0xFFBE123C)
        ),
        FlowRuleStep(
            "3",
            "খরচের খাত ও ৪২+ আইকন ম্যানেজার",
            "Expense Category & Icon Manager",
            "Settings → খরচের খাত থেকে নতুন খাত যোগ, এডিট বা ডিলিট করুন। ৪২+ আধুনিক আইকন ও রঙ বেছে নিন। কোনো ডুপ্লিকেট খাত যোগ হয় না।",
            "Add, edit, or delete expense categories with 42+ icons and 12 colors. Duplicate category names are automatically blocked.",
            "বাংলা বা ইংরেজি দুই ভাষাতেই ডুপ্লিকেট চেক হয়",
            "Duplicate protection checks both languages",
            Icons.Filled.Category,
            Color(0xFFFB923C),
            Color(0xFFC2410C)
        ),
        FlowRuleStep(
            "4",
            "অটো মার্কেট কারেন্সি রেট",
            "Auto Market Currency Rates",
            "ইন্টারনেট থাকলে বিশ্ববাজারের লাইভ কারেন্সি রেট স্বয়ংক্রিয়ভাবে আপডেট হয়। অফলাইনে থাকলে শেষ সংরক্ষিত রেট ব্যবহার হয়।",
            "Live FX rates update automatically when online and seamlessly fall back to cached rates when offline.",
            "কারেন্সি স্ক্রিন থেকে ম্যানুয়াল রেটও দিতে পারবেন",
            "You can also enter manual rate snapshots anytime",
            Icons.Filled.CurrencyExchange,
            RoyalBlueBright,
            RoyalBlue
        ),
        FlowRuleStep(
            "5",
            "বাজেট সীমা ও অফলাইন পুশ নোটিফিকেশন",
            "Budgets & Offline Push Notifications",
            "মাসিক বাজেট সীমা ও সতর্কতা শতাংশ (৫০%–১০০%) সেট করুন। খরচ সীমা ছুঁলেই অফলাইন নোটিফিকেশন ও অ্যানিমেটেড সতর্কবার্তা পাবেন।",
            "Set monthly budget limits and alert thresholds (50%–100%). Receive instant offline alerts when spending nears or exceeds limits.",
            "Reminders স্ক্রিন থেকে Test Notification পাঠিয়ে যাচাই করুন",
            "Verify alerts with Send Test Notification",
            Icons.Filled.NotificationsActive,
            GoldLight,
            GoldDeep
        ),
        FlowRuleStep(
            "6",
            "নিরাপত্তা লক (PIN • Face • Biometric)",
            "Smart Security (PIN, Face & Biometric)",
            "সেটিংস থেকে যেকোনো সময় PIN, ফিঙ্গারপ্রিন্ট বা ফেস লক যোগ অথবা রিমুভ করুন। ৪–৫ বার ভুল হলে অটো সুইচ কাজ করে।",
            "Add or remove PIN, Fingerprint, and Face Lock anytime in Settings. Auto-switches after 4–5 failed tries.",
            "PIN + Biometric বা PIN + Face একসাথে ব্যবহার করা যায়",
            "Combine PIN with Fingerprint or Face Lock",
            Icons.Filled.Security,
            Color(0xFF818CF8),
            Color(0xFF3730A3)
        ),
        FlowRuleStep(
            "7",
            "খোঁজা, ফিল্টার, A4 PDF ও ব্যাকআপ",
            "Search, Filter, A4 PDF & Backup",
            "লেনদেন ও নোট তালিকায় কাস্টম তারিখ, খাত ও টাকার পরিমাণ দিয়ে ফিল্টার ও সর্ট করুন। A4 PDF, JSON, CSV বা ZIP ব্যাকআপ সংরক্ষণ করুন।",
            "Search, sort, and filter by custom date range, category, or amount. Export corporate A4 PDFs, JSON, CSV, or ZIP backups.",
            "Google Play Store নিরাপদ ও আধুনিক প্রাইভেসি নীতিমালা অনুসরণ করে",
            "Built to follow Google Play Store safety standards",
            Icons.Filled.PictureAsPdf,
            Color(0xFF34D399),
            Color(0xFF047857)
        )
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(
                title = if (isBn) "ব্যবহারের নিয়মাবলি (Rules)" else "App Rules & Visual Flow",
                onBack = onBack
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp)
        ) {
            // Hero Flow Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(DeepNavy, RoyalBlue, RoyalBlueBright)))
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon3DBadge(
                            icon = Icons.Filled.AutoStories,
                            topColor = GoldLight,
                            bottomColor = GoldDeep,
                            size = 54.dp,
                            iconSize = 27.dp,
                            cornerRadius = 17.dp,
                            liveAnimation = Icon3DAnimation.FLOAT
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isBn) "NoteBook Mini কাজের ধাপ" else "How NoteBook Mini Works",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (isBn) "সহজ ৭ ধাপে আপনার সম্পূর্ণ আয়-ব্যয়, বাজেট ও নোট পরিচালনা করুন।"
                                else "Follow this 7-step visual flow to master your personal accounting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Visual Connected Flow Steps
            itemsIndexed(steps) { idx, step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Vertical Flow Art Node + Connector Line
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon3DBadge(
                                icon = step.icon,
                                topColor = step.topColor,
                                bottomColor = step.bottomColor,
                                contentDescription = if (isBn) step.titleBn else step.titleEn,
                                size = 46.dp,
                                iconSize = 22.dp,
                                cornerRadius = 15.dp,
                                liveAnimation = Icon3DAnimation.BREATHE,
                                animPhaseOffsetMs = idx * 200
                            )
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(GoldAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    step.stepNo,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DeepNavy
                                )
                            }
                        }
                        if (idx < steps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(78.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(step.bottomColor.copy(alpha = 0.85f), steps[idx + 1].topColor.copy(alpha = 0.7f))
                                        ),
                                        RoundedCornerShape(50)
                                    )
                            )
                        }
                    }

                    // Step Glass Detail Box
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 14.dp),
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isBn) step.titleBn else step.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) step.descBn else step.descEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = step.bottomColor.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.TipsAndUpdates, contentDescription = null, tint = step.bottomColor, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (isBn) step.tipBn else step.tipEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = step.bottomColor,
                                        fontWeight = FontWeight.SemiBold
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
