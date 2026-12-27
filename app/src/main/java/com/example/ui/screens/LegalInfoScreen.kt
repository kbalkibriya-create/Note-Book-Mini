package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright

private data class FaqItem(val qBn: String, val aBn: String, val qEn: String, val aEn: String)

@Composable
fun LegalInfoScreen(
    onCopied: (String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.isBn
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = if (isBn) listOf("সম্পর্কে", "গোপনীয়তা", "শর্তাবলী", "FAQ")
    else listOf("About", "Privacy", "Terms", "FAQ")

    val faqs = remember {
        listOf(
            FaqItem(
                "NoteBook Mini কি সম্পূর্ণ অফলাইনে চলে?",
                "হ্যাঁ। কোনো ইন্টারনেট সংযোগ, লগইন বা ক্লাউড অ্যাকাউন্ট ছাড়াই অ্যাপের প্রতিটি ফিচার ১০০% অফলাইনে কাজ করে।",
                "Does NoteBook Mini work completely offline?",
                "Yes. Every feature works 100% offline with no internet connection, login, or cloud account required."
            ),
            FaqItem(
                "আমার হিসাব ও ছবি কোথায় সংরক্ষিত হয়?",
                "আপনার সব আয়-ব্যয়, বাসা ভাড়া, বাজার, বিল, ধার, নোট ও রসিদের ছবি শুধুমাত্র আপনার ডিভাইসের নিরাপদ প্রাইভেট স্টোরেজে (Room Database) সংরক্ষিত থাকে।",
                "Where are my records and receipt photos stored?",
                "All transactions, rent, market, bills, loans, notes, and receipts stay strictly in your device's private Room Database and app storage."
            ),
            FaqItem(
                "PIN এবং Biometric লক কীভাবে কাজ করে?",
                "সেটিংস → নিরাপত্তা থেকে আপনি ৪টি মোড বেছে নিতে পারবেন: বন্ধ (OFF), শুধু PIN, শুধু Biometric, অথবা PIN + Biometric একসাথে।",
                "How do PIN and Biometric lock modes work?",
                "In Settings → Security, choose any of 4 modes: OFF, PIN only, Biometric only, or combined PIN + Biometric."
            ),
            FaqItem(
                "নিজের গ্যালারির ছবি ব্যাকগ্রাউন্ডে সেট করা যায়?",
                "হ্যাঁ! সেটিংস → থিম ও ব্যাকগ্রাউন্ড → ফটো থেকে যেকোনো ছবি নির্বাচন করুন এবং ব্লার স্লাইডার ও গ্লাস ওপাসিটি নিজের মতো সেট করুন।",
                "Can I set my own photo as blurred app background?",
                "Yes! Go to Settings → Theme & Background → Photo to pick an image via the zero-permission Photo Picker and adjust Blur & Glass Opacity sliders."
            ),
            FaqItem(
                "ফোন পরিবর্তন করলে ডেটা কীভাবে নেব?",
                "সেটিংস → ব্যাকআপ ও রিস্টোর থেকে সম্পূর্ণ ডেটা ও ছবি একটি ZIP ফাইলে ব্যাকআপ নিন এবং নতুন ফোনে রিস্টোর করুন।",
                "How do I move my data to a new phone?",
                "Use Settings → Backup & Restore to export all database records and receipt images into a checksum-verified ZIP file and restore it on the new device."
            ),
            FaqItem(
                "একই সাথে বাংলা ও ইংরেজি বা অন্য মুদ্রা ব্যবহার করা যাবে?",
                "হ্যাঁ। ডিফল্ট ভাষা বাংলা ও মুদ্রা ৳ BDT, তবে সেটিংস থেকে যেকোনো সময় English এবং বিশ্বের ১৫০+ ISO 4217 মুদ্রায় পরিবর্তন করা যায়।",
                "Can I switch language and currency later?",
                "Yes. Bangla and ৳ BDT are default, and you can switch to English and 150+ ISO 4217 currencies anytime in Settings."
            ),
            FaqItem(
                "হিসাবের নির্ভুলতা কীভাবে নিশ্চিত করা হয়?",
                "সব আর্থিক হিসাব পূর্ণসংখ্যা minor-unit (যেমন পয়সা/সেন্ট) এবং BigDecimal ব্যবহার করে করা হয়—ফ্লোটিং-পয়েন্ট ভুলের কোনো সুযোগ নেই।",
                "How is financial accuracy guaranteed?",
                "All calculations use exact minor-unit integers and BigDecimal arithmetic—never floating-point rounding."
            )
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(
                title = if (isBn) "অ্যাপ তথ্য ও সহায়তা" else "About, Legal & FAQ",
                onBack = onBack
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.weight(1f).testTag("legal_tab_$idx")
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> { // About
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.logo_notebook_mini),
                                    contentDescription = "NoteBook Mini Logo",
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(2.dp, GoldAccent, RoundedCornerShape(22.dp))
                                )
                                Text("NoteBook Mini", fontFamily = PlusJakartaFamily, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                                Surface(shape = RoundedCornerShape(50), color = GoldAccent) {
                                    Text(
                                        "Version 2.0.1 • Glass Edition",
                                        fontFamily = PlusJakartaFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0A1628),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = if (isBn)
                                        "NoteBook Mini হলো আপনার সম্পূর্ণ অফলাইন ব্যক্তিগত হিসাব-খাতা, আয়-ব্যয় ব্যবস্থাপক, বাসা ভাড়া, বাজার খরচ, বিল, ধার-দেনা, সঞ্চয়, বাজেট ও ডিজিটাল নোটবুক অ্যাপ। কোনো বিজ্ঞাপন নেই, কোনো লগইন নেই, কোনো ক্লাউড সার্ভার নেই — আপনার সব তথ্য আপনার ফোনেই সম্পূর্ণ সুরক্ষিত।"
                                    else
                                        "NoteBook Mini is a 100% offline personal accounting suite, income & expense manager, rent ledger, bill tracker, market list, loan book, savings planner, budget guard, and digital notebook. Zero ads, zero login, zero cloud dependency — your records always stay safe on your device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (isBn) "v2.0.1 নতুন আপডেট সমূহ" else "What's New in v2.0.1",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val highlights = if (isBn) listOf(
                                    "সম্পূর্ণ iOS গ্লাসমরফিজম ও ফ্লোটিং ব্লার ডক ডিজাইন",
                                    "রঙ (গ্রেডিয়েন্ট), টেক্সচার ও নিজস্ব গ্যালারি ফটো ব্যাকগ্রাউন্ড",
                                    "লাইভ ব্লার ইন্টেনসিটি ও গ্লাস ওপাসিটি কন্ট্রোল",
                                    "৪-মোড নিরাপত্তা: বন্ধ, শুধু PIN, শুধু Biometric এবং PIN + Biometric",
                                    "সকল ড্যাশবোর্ড ও হাব আইটেমে 3D গ্লসি আইকন",
                                    "উন্নত বাংলা (Hind Siliguri) ও ইংরেজি (Plus Jakarta Sans) ফন্ট"
                                ) else listOf(
                                    "Full iOS glassmorphism UI with floating frosted pill dock",
                                    "Color gradients, procedural textures, & custom photo wallpaper",
                                    "Live blur intensity & glass card opacity sliders",
                                    "4-mode security: OFF, PIN, Biometric, & PIN + Biometric",
                                    "3D glossy squircle icons across dashboard & hisab hub",
                                    "Refined bilingual typography (Hind Siliguri + Plus Jakarta Sans)"
                                )
                                highlights.forEach { line ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = RoyalBlueBright, modifier = Modifier.size(18.dp))
                                        Text(line, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        DeveloperInfoCard(onCopied = onCopied)
                    }
                }

                1 -> { // Privacy Policy
                    item {
                        PolicyCard(
                            title = if (isBn) "১. সম্পূর্ণ অফলাইন গোপনীয়তা" else "1. Zero-Server Offline Privacy",
                            body = if (isBn) "NoteBook Mini আপনার কোনো ব্যক্তিগত বা আর্থিক তথ্য কোনো সার্ভারে পাঠায় না। কোনো অ্যাকাউন্ট, ট্র্যাকার, অ্যানালিটিক্স বা বিজ্ঞাপন SDK নেই।"
                            else "NoteBook Mini never transmits personal or financial data to any server. There are no accounts, trackers, analytics SDKs, or ads."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "২. লোকাল ডেটা ও ছবি" else "2. Local Data & Photos",
                            body = if (isBn) "সমস্ত লেনদেন, নোট, রসিদ এবং কাস্টম ব্যাকগ্রাউন্ড ছবি শুধুমাত্র আপনার ডিভাইসের অ্যাপ-প্রাইভেট স্টোরেজে থাকে। গ্যালারি থেকে ছবি বাছাই করতে নিরাপদ অ্যান্ড্রয়েড Photo Picker ব্যবহার করা হয়।"
                            else "All transactions, notes, receipts, and custom wallpaper photos remain inside your device's app-private storage. Photos are chosen via Android's zero-permission Photo Picker."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "৩. নিরাপত্তা ও এনক্রিপশন" else "3. Security & PIN Hashing",
                            body = if (isBn) "আপনার ৪-সংখ্যার PIN সরাসরি সংরক্ষণ করা হয় না; এটি salted PBKDF2-HMAC-SHA256 হ্যাশ হিসেবে নিরাপদে রাখা হয়। বায়োমেট্রিক অথেনটিকেশন সম্পূর্ণ অ্যান্ড্রয়েড সিস্টেমের মাধ্যমে পরিচালিত হয়।"
                            else "Your 4-digit PIN is never stored in plain text; it uses salted PBKDF2-HMAC-SHA256 hashing. Biometric verification is handled strictly by the Android OS."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "৪. অনুমতি সমূহ (Permissions)" else "4. Permissions Used",
                            body = if (isBn) "• Camera: রসিদের ছবি তোলার জন্য।\n• Notifications: বিল ও ভাড়ার রিমাইন্ডারের জন্য।\n• Biometric: ফিঙ্গারপ্রিন্ট আনলকের জন্য।"
                            else "• Camera: To capture receipt photos.\n• Notifications: For local bill & rent reminders.\n• Biometric: For fingerprint/biometric app unlock."
                        )
                    }
                }

                2 -> { // Terms & Conditions
                    item {
                        PolicyCard(
                            title = if (isBn) "১. ব্যবহারের শর্ত" else "1. Personal Use License",
                            body = if (isBn) "NoteBook Mini ব্যক্তিগত ও পারিবারিক অফলাইন হিসাব সংরক্ষণের জন্য তৈরি। এটি কোনো ব্যাংকিং, লোন প্রদানকারী বা কর-পরামর্শ সেবা নয়।"
                            else "NoteBook Mini is designed for personal and household offline accounting. It is not a banking, lending, or certified tax advisory service."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "২. ব্যাকআপের দায়িত্ব" else "2. User Backup Responsibility",
                            body = if (isBn) "যেহেতু কোনো ক্লাউড সার্ভার নেই, তাই ফোন পরিবর্তন বা অ্যাপ আনইনস্টল করার আগে নিয়মিত ZIP ব্যাকআপ নিয়ে নিরাপদ স্থানে সংরক্ষণ করার অনুরোধ করা হচ্ছে।"
                            else "Because there is no cloud server, please regularly export a ZIP backup from Backup & Restore before uninstalling the app or switching devices."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "৩. নির্ভুলতা ও দায়বদ্ধতা" else "3. Accuracy & Disclaimer",
                            body = if (isBn) "আমরা exact minor-unit গাণিতিক হিসাব নিশ্চিত করি, তবে ব্যবহারকারীর ভুল ইনপুট বা ম্যানুয়াল মুদ্রা বিনিময় হারের জন্য HK IT LAB দায়ী থাকবে না।"
                            else "While calculations use exact minor-unit math, HK IT LAB is not responsible for manual entry errors or user-entered exchange rates."
                        )
                    }
                    item {
                        PolicyCard(
                            title = if (isBn) "৪. যোগাযোগ ও সহায়তা" else "4. Support & Contact",
                            body = if (isBn) "যেকোনো প্রশ্ন বা পরামর্শের জন্য নিচের ডেভেলপার নম্বরে যোগাযোগ করুন।"
                            else "For questions, bug reports, or feedback, please reach out using the developer contact below."
                        )
                    }
                    item {
                        DeveloperInfoCard(onCopied = onCopied)
                    }
                }

                else -> { // FAQ
                    itemsIndexed(faqs) { index, item ->
                        var expanded by remember { mutableStateOf(index == 0) }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            onClick = { expanded = !expanded }
                        ) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon3DBadge(
                                        icon = Icons.Filled.HelpOutline,
                                        topColor = RoyalBlueBright,
                                        bottomColor = RoyalBlue,
                                        size = 32.dp,
                                        iconSize = 17.dp,
                                        cornerRadius = 10.dp,
                                        iconTint = GoldLight
                                    )
                                    Text(
                                        text = if (isBn) item.qBn else item.qEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = if (isBn) item.aBn else item.aEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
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

@Composable
private fun PolicyCard(title: String, body: String) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
