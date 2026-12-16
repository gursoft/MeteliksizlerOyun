package com.meteliksizler.oyun.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.RegisterResult
import com.meteliksizler.oyun.ui.components.BrandBackground
import com.meteliksizler.oyun.ui.components.BrandLogo
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.theme.Brand
import com.meteliksizler.oyun.platform.showToast
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.LocalApp

@Composable
fun SplashScreen(onReady: (loggedIn: Boolean) -> Unit) {
    val app = LocalApp.current
    LaunchedEffect(Unit) {
        if (app.session.token.isNullOrBlank()) { onReady(false); return@LaunchedEffect }
        try {
            app.auth = app.api.bootstrap()
            onReady(true)
        } catch (e: ApiException) {
            if (e.status == 401 || e.status == 403) { app.logout(); onReady(false) }
            else onReady(app.auth != null || !app.session.token.isNullOrBlank())
        }
    }
    BrandBackground {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo()
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(color = Brand.Gold, strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun AuthCard(content: @Composable () -> Unit) {
    BrandBackground {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BrandLogo()
            Spacer(Modifier.height(10.dp))
            Text(
                "101 Okey, gerçek rakipler. Webde ve telefonda aynı masa.",
                color = Brand.Muted,
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(26.dp))
            Column(
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .background(Brand.Surface.copy(alpha = 0.92f), RoundedCornerShape(22.dp))
                    .border(1.dp, Brand.Line, RoundedCornerShape(22.dp))
                    .padding(22.dp),
            ) { content() }
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    ime: ImeAction,
    onIme: () -> Unit,
    password: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
        keyboardActions = KeyboardActions(onAny = { onIme() }),
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Şifreyi göster")
                }
            }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Brand.Gold,
            unfocusedBorderColor = Color(0xFF35584A),
            focusedLabelColor = Brand.Gold,
            cursorColor = Brand.Gold,
        ),
    )
}

@Composable
private fun ErrorBox(text: String?) {
    if (text.isNullOrBlank()) return
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .background(Brand.Danger.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .border(1.dp, Brand.Danger.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) { Text(text, color = Color(0xFFFFC9C5), fontSize = 14.sp) }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onRegister: () -> Unit, onForgotPassword: () -> Unit = {}, onVerifyEmail: (String) -> Unit = {}) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var email by rememberSaveable { mutableStateOf(app.session.lastEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (loading) return
        if (email.isBlank() || password.isBlank()) { error = "E-posta ve şifre gerekli."; return }
        if (!accepted) { error = TERMS_REQUIRED; return }
        focus.clearFocus()
        loading = true; error = null
        scope.launch {
            try {
                app.auth = app.api.login(email.trim(), password)
                onLoggedIn()
            } catch (e: ApiException) {
                if (e.code == "email_unverified") {
                    showToast(e.message, long = true)
                    onVerifyEmail(e.email ?: email.trim())
                    return@launch
                }
                error = e.message
            } finally { loading = false }
        }
    }

    AuthCard {
        Text("Oyuna giriş yap", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Cream)
        Spacer(Modifier.height(4.dp))
        Text("Web hesabınla aynı bilgileri kullan.", color = Brand.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        ErrorBox(error)
        AuthField(email, { email = it }, "E-posta", KeyboardType.Email, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) })
        Spacer(Modifier.height(12.dp))
        AuthField(password, { password = it }, "Şifre", KeyboardType.Password, ImeAction.Done, { submit() }, password = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onForgotPassword) { Text("Şifremi unuttum", color = Brand.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
        TermsConsent(accepted) { accepted = it }
        Spacer(Modifier.height(8.dp))
        GoldButton("Giriş Yap", onClick = { submit() }, modifier = Modifier.fillMaxWidth(), loading = loading)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Hesabın yok mu?", color = Brand.Muted, fontSize = 14.sp)
            TextButton(onClick = onRegister) { Text("Üye ol", color = Brand.Gold, fontWeight = FontWeight.Bold) }
        }
    }
}

private const val TERMS_URL = "https://meteliksizler.com/page.php?slug=kullanim-sartlari"
private const val TERMS_REQUIRED = "Devam etmek için Kullanım Şartları'nı kabul etmelisiniz."

/**
 * Giriş ve kayıttan önce kullanım şartlarının (EULA) kabulü. App Store kuralı 1.2:
 * uygunsuz içeriğe ve taciz eden kullanıcılara tolerans gösterilmediği açıkça belirtilir.
 */
@Composable
private fun TermsConsent(checked: Boolean, onChange: (Boolean) -> Unit) {
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = checked,
            onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(checkedColor = Brand.Gold, uncheckedColor = Brand.Muted, checkmarkColor = Color.Black),
        )
        Column(Modifier.weight(1f).padding(top = 4.dp)) {
            Text(
                "Kullanım Şartları'nı okudum ve kabul ediyorum. Uygunsuz içeriğe, hakarete ve taciz eden kullanıcılara " +
                    "tolerans gösterilmez; bu tür hesaplar kapatılır.",
                color = Brand.Cream, fontSize = 13.sp,
            )
            TextButton(onClick = { uri.openUri(TERMS_URL) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("Kullanım Şartları'nı oku", color = Brand.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onBack: () -> Unit, onVerifyEmail: (String) -> Unit = {}) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (loading) return
        error = when {
            !accepted -> TERMS_REQUIRED
            username.trim().length !in 3..30 -> "Kullanıcı adı 3-30 karakter olmalıdır."
            !EMAIL_REGEX.matches(email.trim()) -> "Geçerli bir e-posta adresi yazın."
            password.length < 8 -> "Şifre en az 8 karakter olmalıdır."
            password != confirm -> "Şifreler eşleşmiyor."
            else -> null
        }
        if (error != null) return
        focus.clearFocus()
        loading = true
        scope.launch {
            try {
                when (val result = app.api.register(username.trim(), email.trim(), password, confirm)) {
                    is RegisterResult.LoggedIn -> { app.auth = result.auth; onRegistered() }
                    is RegisterResult.VerificationRequired -> {
                        showToast(result.message, long = true)
                        onVerifyEmail(result.email)
                    }
                }
            } catch (e: ApiException) {
                error = e.message
            } finally { loading = false }
        }
    }

    AuthCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hesabını oluştur", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Cream, modifier = Modifier.weight(1f))
            Pill("Ücretsiz")
        }
        Spacer(Modifier.height(4.dp))
        Text("Yeni hesaplara hoş geldin coin bonusu verilir.", color = Brand.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        ErrorBox(error)
        AuthField(username, { username = it.take(30) }, "Kullanıcı adı", KeyboardType.Text, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) })
        Spacer(Modifier.height(12.dp))
        AuthField(email, { email = it }, "E-posta", KeyboardType.Email, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) })
        Spacer(Modifier.height(12.dp))
        AuthField(password, { password = it }, "Şifre (en az 8 karakter)", KeyboardType.Password, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) }, password = true)
        Spacer(Modifier.height(12.dp))
        AuthField(confirm, { confirm = it }, "Şifre tekrar", KeyboardType.Password, ImeAction.Done, { submit() }, password = true)
        Spacer(Modifier.height(12.dp))
        TermsConsent(accepted) { accepted = it }
        Spacer(Modifier.height(12.dp))
        GoldButton("Kayıt Ol", onClick = { submit() }, modifier = Modifier.fillMaxWidth(), loading = loading)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Zaten hesabın var mı?", color = Brand.Muted, fontSize = 14.sp)
            TextButton(onClick = onBack) { Text("Giriş yap", color = Brand.Gold, fontWeight = FontWeight.Bold) }
        }
    }
}


/**
 * Şifremi unuttum: 1) e-posta → 6 haneli kod gönderilir, 2) kod + yeni şifre.
 * Kod 15 dakika geçerlidir; şifre değişince bütün açık oturumlar kapanır.
 */
@Composable
fun ForgotPasswordScreen(onDone: () -> Unit, onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var email by rememberSaveable { mutableStateOf(app.session.lastEmail) }
    var codeSent by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    fun requestCode() {
        if (loading) return
        if (!EMAIL_REGEX.matches(email.trim())) { error = "Geçerli bir e-posta adresi yazın."; return }
        focus.clearFocus()
        loading = true; error = null
        scope.launch {
            try {
                info = app.api.requestPasswordReset(email.trim())
                codeSent = true
            } catch (e: ApiException) {
                error = e.message
            } finally { loading = false }
        }
    }

    fun confirmReset() {
        if (loading) return
        error = when {
            !EMAIL_REGEX.matches(email.trim()) -> "Geçerli bir e-posta adresi yazın."
            code.length != 6 -> "E-postanıza gelen 6 haneli kodu yazın."
            password.length < 8 -> "Şifre en az 8 karakter olmalıdır."
            password != confirm -> "Şifreler eşleşmiyor."
            else -> null
        }
        if (error != null) return
        focus.clearFocus()
        loading = true
        scope.launch {
            try {
                val message = app.api.confirmPasswordReset(email.trim(), code, password, confirm)
                app.session.lastEmail = email.trim()
                showToast(message.ifBlank { "Şifreniz değiştirildi. Yeni şifrenizle giriş yapabilirsiniz." }, long = true)
                onDone()
            } catch (e: ApiException) {
                error = e.message
            } finally { loading = false }
        }
    }

    AuthCard {
        Text(if (codeSent) "Yeni şifre belirle" else "Şifremi unuttum", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Cream)
        Spacer(Modifier.height(4.dp))
        Text(
            if (codeSent) "E-postana gelen 6 haneli kodu ve yeni şifreni yaz."
            else "Hesabına kayıtlı e-posta adresini yaz; 6 haneli doğrulama kodu gönderelim.",
            color = Brand.Muted, fontSize = 14.sp,
        )
        Spacer(Modifier.height(18.dp))
        ErrorBox(error)
        if (codeSent && info != null) {
            Text(info!!, color = Brand.Success, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
        }
        AuthField(email, { email = it }, "E-posta", KeyboardType.Email, if (codeSent) ImeAction.Next else ImeAction.Done, {
            if (codeSent) focus.moveFocus(FocusDirection.Down) else requestCode()
        })
        if (!codeSent) {
            Spacer(Modifier.height(20.dp))
            GoldButton("Kod Gönder", onClick = { requestCode() }, modifier = Modifier.fillMaxWidth(), loading = loading)
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { codeSent = true; error = null }, modifier = Modifier.fillMaxWidth()) {
                Text("Kodum zaten geldi", color = Brand.Gold, fontWeight = FontWeight.Bold)
            }
        } else {
            Spacer(Modifier.height(12.dp))
            AuthField(code, { v -> code = v.filter { it.isDigit() }.take(6) }, "6 haneli kod", KeyboardType.NumberPassword, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) })
            Spacer(Modifier.height(12.dp))
            AuthField(password, { password = it }, "Yeni şifre (en az 8 karakter)", KeyboardType.Password, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) }, password = true)
            Spacer(Modifier.height(12.dp))
            AuthField(confirm, { confirm = it }, "Yeni şifre tekrar", KeyboardType.Password, ImeAction.Done, { confirmReset() }, password = true)
            Spacer(Modifier.height(20.dp))
            GoldButton("Şifreyi Değiştir", onClick = { confirmReset() }, modifier = Modifier.fillMaxWidth(), loading = loading)
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { codeSent = false; code = ""; error = null; info = null }, modifier = Modifier.fillMaxWidth()) {
                Text("Kod gelmedi mi? Yeni kod iste", color = Brand.Gold, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Şifreni hatırladın mı?", color = Brand.Muted, fontSize = 14.sp)
            TextButton(onClick = onBack) { Text("Giriş yap", color = Brand.Gold, fontWeight = FontWeight.Bold) }
        }
    }
}

/**
 * Üyelik aktivasyonu: e-postaya gelen 6 haneli kod girilir, doğrulanınca oturum açılır.
 */
@Composable
fun VerifyEmailScreen(initialEmail: String, onVerified: () -> Unit, onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var code by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var resending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    fun verify() {
        if (loading) return
        error = when {
            !EMAIL_REGEX.matches(email.trim()) -> "Geçerli bir e-posta adresi yazın."
            code.length != 6 -> "E-postanıza gelen 6 haneli kodu yazın."
            else -> null
        }
        if (error != null) return
        focus.clearFocus()
        loading = true
        scope.launch {
            try {
                app.auth = app.api.verifyEmail(email.trim(), code)
                showToast("E-posta adresiniz doğrulandı. Hoş geldiniz!")
                onVerified()
            } catch (e: ApiException) {
                error = e.message
            } finally { loading = false }
        }
    }

    fun resend() {
        if (resending) return
        if (!EMAIL_REGEX.matches(email.trim())) { error = "Geçerli bir e-posta adresi yazın."; return }
        resending = true; error = null
        scope.launch {
            try {
                info = app.api.resendVerification(email.trim())
            } catch (e: ApiException) {
                error = e.message
            } finally { resending = false }
        }
    }

    AuthCard {
        Text("E-postanı doğrula", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Cream)
        Spacer(Modifier.height(4.dp))
        Text("Hesabını etkinleştirmek için e-postana gelen 6 haneli kodu yaz. Spam klasörünü de kontrol et.", color = Brand.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        ErrorBox(error)
        info?.let {
            Text(it, color = Brand.Success, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
        }
        AuthField(email, { email = it }, "E-posta", KeyboardType.Email, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) })
        Spacer(Modifier.height(12.dp))
        AuthField(code, { v -> code = v.filter { it.isDigit() }.take(6) }, "6 haneli kod", KeyboardType.NumberPassword, ImeAction.Done, { verify() })
        Spacer(Modifier.height(20.dp))
        GoldButton("Hesabımı Etkinleştir", onClick = { verify() }, modifier = Modifier.fillMaxWidth(), loading = loading)
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { resend() }, modifier = Modifier.fillMaxWidth(), enabled = !resending) {
            Text(if (resending) "Gönderiliyor…" else "Kodu tekrar gönder", color = Brand.Gold, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Farklı hesapla mı gireceksin?", color = Brand.Muted, fontSize = 14.sp)
            TextButton(onClick = onBack) { Text("Giriş yap", color = Brand.Gold, fontWeight = FontWeight.Bold) }
        }
    }
}

/** android.util.Patterns.EMAIL_ADDRESS ile aynı desen. */
private val EMAIL_REGEX = Regex("[a-zA-Z0-9+._%\\-]{1,256}@[a-zA-Z0-9][a-zA-Z0-9\\-]{0,64}(\\.[a-zA-Z0-9][a-zA-Z0-9\\-]{0,25})+")
