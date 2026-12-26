package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GlobalGameConfig
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CngGreenDark
import com.example.ui.theme.CngGreenPrimary
import com.example.ui.theme.CngGreenVibrant
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.GoldenYellow
import com.example.ui.theme.GoldenYellowLight
import com.example.ui.theme.MutedMint
import com.example.ui.theme.SurfaceContainer
import com.google.firebase.FirebaseApp

data class ParsedFirebaseConfig(
    val apiKey: String = "",
    val authDomain: String = "",
    val projectId: String = "",
    val storageBucket: String = "",
    val messagingSenderId: String = "",
    val appId: String = "",
)

/**
 * Parses either a raw Firebase Console JS snippet (`const firebaseConfig = { apiKey: "..." }`)
 * or standard JSON (`{"apiKey":"..."}`) cleanly without requiring manual code edits.
 */
fun parseFirebaseConfigSnippet(raw: String): ParsedFirebaseConfig? {
    fun extract(key: String): String {
        val pattern = Regex("""["']?$key["']?\s*:\s*["']([^"'\r\n]+)["']""")
        return pattern.find(raw)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }
    val apiKey = extract("apiKey")
    val projectId = extract("projectId")
    if (apiKey.isBlank() || projectId.isBlank()) return null
    return ParsedFirebaseConfig(
        apiKey = apiKey,
        authDomain = extract("authDomain").ifBlank { "$projectId.firebaseapp.com" },
        projectId = projectId,
        storageBucket = extract("storageBucket").ifBlank { "$projectId.firebasestorage.app" },
        messagingSenderId = extract("messagingSenderId"),
        appId = extract("appId"),
    )
}

private const val SETUP_PREFS = "aai_kicchi_web_setup_prefs"
private const val KEY_RAW_CONFIG = "raw_firebase_config_snippet"

// Exact production-ready Firestore Security Rules mirroring /firestore.rules
const val PRODUCTION_FIRESTORE_RULES: String = """rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    // Global default-deny safety net
    match /{document=**} {
      allow read, write: if false;
    }

    function isSignedIn() {
      return request.auth != null;
    }

    function isOwner(userId) {
      return isSignedIn() && request.auth.uid == userId;
    }

    function isAdmin() {
      return isSignedIn() &&
             request.auth.token.email == 'majedbhuya@gmail.com' &&
             request.auth.token.email_verified == true;
    }

    function isValidId(id) {
      return id is string && id.size() > 0 && id.size() <= 128 && id.matches('^[a-zA-Z0-9_\\-]+$');
    }

    function incoming() {
      return request.resource.data;
    }

    function existing() {
      return resource.data;
    }

    function isValidOutfitId(outfitId) {
      return outfitId in ['default_lungi', 'red_panjabi', 'noakhali_tshirt', 'sunglass_jacket'];
    }

    function isValidStickerSlug(stickerId) {
      return stickerId is string &&
             stickerId.size() > 0 &&
             stickerId.size() <= 48 &&
             stickerId.matches('^[a-zA-Z0-9_\\-]+$');
    }

    function isValidUserProfile(data, userId) {
      return data.userId is string &&
             data.userId == userId &&
             (!('email' in data) || (data.email is string && data.email.size() <= 120)) &&
             (!('displayName' in data) || (data.displayName is string && data.displayName.size() <= 80)) &&
             (!('isBanned' in data) || data.isBanned is bool) &&
             data.takaBalance is int &&
             data.takaBalance >= 0 &&
             data.takaBalance <= 99999999 &&
             data.unlockedOutfits is list &&
             data.unlockedOutfits.size() >= 1 &&
             data.unlockedOutfits.size() <= 10 &&
             data.equippedOutfit is string &&
             isValidOutfitId(data.equippedOutfit) &&
             data.equippedOutfit in data.unlockedOutfits &&
             data.unlockedStickers is list &&
             data.unlockedStickers.size() >= 1 &&
             data.unlockedStickers.size() <= 40 &&
             data.equippedSticker is string &&
             isValidStickerSlug(data.equippedSticker) &&
             data.equippedSticker in data.unlockedStickers &&
             data.createdAt is timestamp &&
             data.createdAt <= request.time &&
             data.updatedAt is timestamp &&
             data.updatedAt <= request.time;
    }

    match /settings/globalConfig {
      allow get: if true;
      allow list: if false;
      allow create, update, delete: if isAdmin();
    }

    match /users/{userId} {
      allow get: if isValidId(userId) && (isOwner(userId) || isAdmin());
      allow list: if isAdmin();

      allow create: if isOwner(userId) &&
                       isValidId(userId) &&
                       (!('isBanned' in incoming()) || incoming().isBanned == false) &&
                       (!('email' in incoming()) || incoming().email == request.auth.token.email) &&
                       isValidUserProfile(incoming(), userId);

      allow update: if isValidId(userId) &&
                       (isAdmin() || isOwner(userId)) &&
                       incoming().userId == existing().userId &&
                       incoming().createdAt == existing().createdAt &&
                       isValidUserProfile(incoming(), userId) &&
                       (
                         isAdmin() ||
                         (isOwner(userId) &&
                           (!('isBanned' in existing()) || existing().isBanned == false) &&
                           incoming().diff(existing()).affectedKeys().hasOnly([
                             'displayName',
                             'takaBalance',
                             'unlockedOutfits',
                             'equippedOutfit',
                             'unlockedStickers',
                             'equippedSticker',
                             'updatedAt'
                           ])
                         )
                       );

      allow delete: if isValidId(userId) && (isOwner(userId) || isAdmin());
    }
  }
}"""

@Composable
fun AdminFirebaseSetupTab(
    config: GlobalGameConfig,
    connectionTestState: String?,
    connectionTestOk: Boolean?,
    isTestingConnection: Boolean,
    onTestConnection: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(SETUP_PREFS, Context.MODE_PRIVATE) }
    var rawSnippet by remember { mutableStateOf(prefs.getString(KEY_RAW_CONFIG, "").orEmpty()) }
    var parseFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val activeProjectId = remember {
        runCatching { FirebaseApp.getInstance().options.projectId.orEmpty() }.getOrDefault("")
    }
    val activeDatabaseId = stringResource(R.string.firestore_database_id)

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            val parsed = parseFirebaseConfigSnippet(rawSnippet)
            val html = buildStandalonePwaHtml(parsed, config, activeProjectId)
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(html.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            Toast.makeText(
                context,
                if (ok) "index.html ডাউনলোড সম্পন্ন হয়েছে!" else "ফাইল সেভ করতে সমস্যা হয়েছে",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        // Active Android Cloud Status Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceContainer,
                border = BorderStroke(1.5.dp, CngGreenVibrant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(22.dp))
                        Text("Firebase সংযোগ স্ট্যাটাস", style = MaterialTheme.typography.titleMedium, color = GoldenYellow)
                    }
                    Text(
                        text = "প্রোজেক্ট: ${activeProjectId.ifBlank { "সংযুক্ত নয়" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispWhite,
                    )
                    Text(
                        text = "ডেটাবেস: ${activeDatabaseId.ifBlank { "ডিফল্ট" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMint,
                    )
                    Text(
                        text = "সুপার এডমিন: $SUPER_ADMIN_EMAIL",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldenYellowLight,
                    )

                    Button(
                        onClick = onTestConnection,
                        enabled = !isTestingConnection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_firebase_connection_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CngGreenPrimary, contentColor = CrispWhite),
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = GoldenYellow)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সংযোগ পরীক্ষা করুন (Test Connection)")
                    }

                    if (connectionTestState != null) {
                        Surface(
                            color = if (connectionTestOk == true) CngGreenDark else BrakeRed.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (connectionTestOk == true) CngGreenVibrant else BrakeRed),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (connectionTestOk == true) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (connectionTestOk == true) CngGreenVibrant else BrakeRed,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(connectionTestState, style = MaterialTheme.typography.labelSmall, color = CrispWhite)
                            }
                        }
                    }
                }
            }
        }

        // No-Code Firebase Snippet Connector (JS object or JSON)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceContainer,
                border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "নো-কোড Firebase কানেক্টর (ওয়েব এক্সপোর্টের জন্য)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = GoldenYellow,
                    )
                    Text(
                        text = "Firebase Console থেকে কপি করা firebaseConfig (JS অবজেক্ট অথবা JSON) এখানে পেস্ট করুন:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMint,
                    )
                    OutlinedTextField(
                        value = rawSnippet,
                        onValueChange = { rawSnippet = it },
                        placeholder = { Text("const firebaseConfig = { apiKey: \"...\", projectId: \"...\" };") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("firebase_config_paste_input"),
                    )
                    Button(
                        onClick = {
                            val parsed = parseFirebaseConfigSnippet(rawSnippet)
                            if (parsed != null) {
                                prefs.edit().putString(KEY_RAW_CONFIG, rawSnippet).apply()
                                parseFeedback = "পার্স ও সেভ সফল! প্রোজেক্ট: ${parsed.projectId}" to true
                            } else {
                                parseFeedback = "সঠিক firebaseConfig পাওয়া যায়নি (apiKey ও projectId আবশ্যক)।" to false
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("parse_save_firebase_config_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                    ) {
                        Text("কনফিগ যাচাই ও সেভ করুন", fontWeight = FontWeight.ExtraBold)
                    }
                    parseFeedback?.let { (msg, ok) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ok) CngGreenVibrant else BrakeRed,
                        )
                    }
                }
            }
        }

        // Offline Cache Status & 1-Click HTML/PWA Package Export
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceContainer,
                border = BorderStroke(1.dp, CngGreenVibrant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = CngGreenVibrant, modifier = Modifier.size(22.dp))
                        Text("অফলাইন প্যাকেজিং ও সোর্স এক্সপোর্ট", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CrispWhite)
                    }
                    Text(
                        text = "এই অ্যান্ড্রয়েড অ্যাপটি ইতিমধ্যেই ১০০% অফলাইনে চলে (লোগো, ফন্ট, ৩ডি ইঞ্জিন ও অডিও অ্যাপের ভেতরেই বান্ডেল করা)। ওয়েব ভার্সন GitHub Pages / Vercel / Netlify-তে আপলোড করতে নিচ থেকে PWA index.html ডাউনলোড করুন।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMint,
                    )
                    OutlinedButton(
                        onClick = { exportHtmlLauncher.launch("index.html") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("download_index_html_button"),
                        border = BorderStroke(1.5.dp, GoldenYellow),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = GoldenYellow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সোর্স কোড ডাউনলোড (Download index.html)", color = GoldenYellowLight, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSecurityRulesTab() {
    val context = LocalContext.current
    var copiedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceContainer,
            border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(20.dp))
                    Text("অটো-জেনারেটেড Firestore সিকিউরিটি রুলস", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldenYellow)
                }
                Text(
                    text = "শুধু $SUPER_ADMIN_EMAIL settings/globalConfig ও সব প্লেয়ার অ্যাকাউন্ট নিয়ন্ত্রণ করতে পারবেন। সাধারণ প্লেয়াররা শুধু নিজের প্রোফাইল দেখতে/আপডেট করতে পারবেন।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMint,
                )
                Button(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("firestore.rules", PRODUCTION_FIRESTORE_RULES))
                        copiedBanner = true
                        Toast.makeText(context, "Firestore Rules কপি হয়েছে!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_security_rules_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (copiedBanner) "কপি সম্পন্ন হয়েছে!" else "রুলস কপি করুন (Copy Rules)", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0A120E),
            border = BorderStroke(1.dp, CngGreenVibrant.copy(alpha = 0.5f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
            ) {
                item {
                    Text(
                        text = PRODUCTION_FIRESTORE_RULES,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFD6F5E3),
                        modifier = Modifier
                            .background(Color.Transparent)
                            .horizontalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}

private fun escapeJsString(input: String): String =
    input.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

private fun buildStandalonePwaHtml(
    parsed: ParsedFirebaseConfig?,
    globalConfig: GlobalGameConfig,
    fallbackProjectId: String,
): String {
    val cfgJson = if (parsed != null) {
        """{
      apiKey: "${escapeJsString(parsed.apiKey)}",
      authDomain: "${escapeJsString(parsed.authDomain)}",
      projectId: "${escapeJsString(parsed.projectId)}",
      storageBucket: "${escapeJsString(parsed.storageBucket)}",
      messagingSenderId: "${escapeJsString(parsed.messagingSenderId)}",
      appId: "${escapeJsString(parsed.appId)}"
    }"""
    } else {
        """{
      apiKey: "",
      authDomain: "${escapeJsString(fallbackProjectId)}.firebaseapp.com",
      projectId: "${escapeJsString(fallbackProjectId)}"
    }"""
    }

    val safeNotice = escapeJsString(globalConfig.noticeText)
    val safeWeather = globalConfig.weatherMode.name

    return """<!DOCTYPE html>
<html lang="bn">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <meta name="theme-color" content="#006A4E" />
  <title>আঁই কিচ্ছি - Aai Kicchi</title>
  <link rel="manifest" href="data:application/manifest+json;charset=utf-8,%7B%22name%22%3A%22Aai%20Kicchi%22%2C%22short_name%22%3A%22Aai%20Kicchi%22%2C%22start_url%22%3A%22.%22%2C%22display%22%3A%22standalone%22%2C%22background_color%22%3A%22%23121A16%22%2C%22theme_color%22%3A%22%23006A4E%22%7D" />
  <link href="https://fonts.googleapis.com/css2?family=Noto+Sans+Bengali:wght@400;700;800&display=swap" rel="stylesheet" />
  <style>
    * { box-sizing: border-box; font-family: 'Noto Sans Bengali', sans-serif; }
    body { margin: 0; background: #121A16; color: #F5FAF7; display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 100vh; padding: 20px; text-align: center; }
    .card { max-width: 460px; width: 100%; background: #1A2721; border: 2px solid #F4B400; border-radius: 24px; padding: 24px; box-shadow: 0 18px 40px rgba(0,0,0,0.45); }
    h1 { color: #F4B400; margin: 0 0 8px; font-size: 36px; }
    .btn { display: inline-block; width: 100%; padding: 14px; margin-top: 12px; border: none; border-radius: 14px; font-size: 16px; font-weight: 800; cursor: pointer; }
    .btn-primary { background: #006A4E; color: #FFFFFF; border: 2px solid #F4B400; }
    .btn-install { background: #F4B400; color: #121A16; display: none; }
    .badge { display: inline-block; background: #004C38; color: #FFEB66; padding: 6px 12px; border-radius: 10px; font-size: 13px; margin: 8px 0; }
  </style>
</head>
<body>
  <div class="card">
    <h1>আঁই কিচ্ছি</h1>
    <div class="badge">Aai Kicchi • Weather: $safeWeather</div>
    <p>${if (safeNotice.isNotBlank()) safeNotice else "নোয়াখালী সিএনজি হাইওয়ে এডিশন (PWA Ready)"}</p>
    <button id="installBtn" class="btn btn-install">অ্যাপ ইনস্টল করুন (Install Aai Kicchi)</button>
    <p style="font-size:12px;color:#A8C2B4;margin-top:16px;">GitHub Pages / Vercel / Netlify ডিপ্লয়ের জন্য প্রস্তুত PWA প্যাকেজ।</p>
  </div>
  <script>
    const firebaseConfig = $cfgJson;
    console.log("Aai Kicchi Firebase Config Loaded:", firebaseConfig.projectId);

    // Self-registering Blob Service Worker for offline caching
    if ("serviceWorker" in navigator) {
      const swCode = `
        const CACHE = "aai-kicchi-v1";
        self.addEventListener("install", e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(["."]))));
        self.addEventListener("fetch", e => e.respondWith(caches.match(e.request).then(r => r || fetch(e.request))));
      `;
      const swUrl = URL.createObjectURL(new Blob([swCode], { type: "application/javascript" }));
      navigator.serviceWorker.register(swUrl).catch(() => {});
    }

    let deferredPrompt;
    window.addEventListener("beforeinstallprompt", (e) => {
      e.preventDefault();
      deferredPrompt = e;
      document.getElementById("installBtn").style.display = "inline-block";
    });
    document.getElementById("installBtn").addEventListener("click", async () => {
      if (!deferredPrompt) return;
      deferredPrompt.prompt();
      await deferredPrompt.userChoice;
      deferredPrompt = null;
      document.getElementById("installBtn").style.display = "none";
    });
  </script>
</body>
</html>"""
}
