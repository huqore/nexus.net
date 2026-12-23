package net.nexus.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.nexus.app.BuildConfig
import net.nexus.app.MainViewModel
import net.nexus.app.R

/**
 * First-run / signed-out flow (5.0), Material 3 Expressive: 1) welcome + app language, 2) how to
 * sign in (Telegram or the website), 3) website sign-in. Living shapes everywhere: they grow in,
 * turn slowly and every few seconds melt into another number of lobes.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel, initialStep: Int? = null) {
    // The language step shows on first run only; once a language is set the flow starts at sign-in.
    val langSet = remember { AppCompatDelegate.getApplicationLocales().toLanguageTags().isNotBlank() }
    var step by rememberSaveable { mutableIntStateOf(initialStep ?: if (langSet) 1 else 0) }
    BackHandler(enabled = step == 2) { step = 1 }
    val t = NX.md3
    // NEXUS keeps the app's own background behind these screens
    Box(Modifier.fillMaxSize().then(if (NX.nexus) Modifier else Modifier.background(t.surface))) {
        if (!NX.nexus) BackgroundShapes(4, listOf(t.surfaceContainerHigh.copy(alpha = 0.85f), t.surfaceContainerHighest.copy(alpha = 0.62f)))
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (fadeIn(tween(380, delayMillis = 120)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.94f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 1.04f))
            },
            label = "onboarding",
        ) { s ->
            when (s) {
                0 -> LanguageStep { code ->
                    step = 1
                    // recreates the activity in the new language; the saved step brings us back to sign-in
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                }
                1 -> ChoiceStep(
                    onTelegram = { vm.startTelegramAuth() },
                    onSite = { vm.webLoginError.value = null; step = 2 },
                    onLanguage = { step = 0 },
                )
                else -> SiteLoginStep(vm, onBack = { step = 1 })
            }
        }
    }
}

// ------------------------------------------------------------------------------------ living shape

/**
 * A Material shape that grows in after [delayMs], turns at [spinDeg]/s and every [cycleMs] melts
 * into the next of [forms]; [form] (when set) overrides the cycle. Optional tap with a press squish.
 */
@Composable
private fun LivingShape(
    size: Dp,
    forms: List<String>,
    color: Color,
    modifier: Modifier = Modifier,
    form: String? = null,
    spinDeg: Float = 6f,
    cycleMs: Long = 3000,
    delayMs: Long = 0,
    visible: Boolean = true,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit = {},
) {
    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(forms, form) {
        if (form != null || MotionPrefs.reduced) return@LaunchedEffect
        while (true) { delay(cycleMs + (cycleMs * 0.3f * Math.random()).toLong()); idx = (idx + 1) % forms.size }
    }
    val radii = rememberShapeMorph(form ?: forms[idx % forms.size])
    val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val appear = remember { Animatable(if (inspection && visible) 1f else 0f) }
    LaunchedEffect(visible) {
        if (visible) { delay(delayMs); appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 170f)) }
        else appear.animateTo(0f, spring(dampingRatio = 1f, stiffness = 400f))
    }
    val turn = if (MotionPrefs.reduced) 0f else rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween((360f / kotlin.math.abs(spinDeg) * 1000).toInt().coerceAtLeast(1000), easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    ).value * kotlin.math.sign(spinDeg)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 520f), label = "press")
    val fill by animateColorAsState(color, tween(380), label = "shapeColor")
    val path = remember { Path() }
    Box(
        modifier
            .size(size)
            .graphicsLayer { val s = appear.value.coerceAtLeast(0f) * press; scaleX = s; scaleY = s }
            .then(
                if (onClick != null) Modifier
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = visible, onClick = onClick)
                    .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            ButtonShapes.path(path, radii, center.x, center.y, size.toPx() / 2f, rotation = turn)
            drawPath(path, fill)
        }
        content()
    }
}

// ------------------------------------------------------------------------------------- 1. language

@Composable
private fun LanguageStep(onContinue: (String) -> Unit) {
    if (NX.nexus) { NexusLanguageStep(onContinue); return }
    val t = NX.md3
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(56.dp))
        // Not translated on purpose: the language is not chosen yet
        Text("Добро пожаловать", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = t.onSurface, textAlign = TextAlign.Center)
        Text("Welcome", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = t.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.weight(1f))
        // The greeting shape: alternates languages until one is picked
        var wi by remember { mutableIntStateOf(0) }
        LaunchedEffect(picked) { if (picked == null) while (true) { delay(2400); wi = 1 - wi } }
        val word = when (picked) { "ru" -> "Привет"; "en" -> "Hello"; else -> if (wi == 0) "Привет" else "Hello" }
        LivingShape(
            size = 224.dp,
            forms = listOf("cookie6", "cookie8", "cookie5", "flower", "cookie12", "clover4"),
            form = if (picked != null) "sunny" else null,
            color = if (picked != null) t.primary else t.primaryContainer,
            spinDeg = 5f, cycleMs = 2600, delayMs = 250,
        ) {
            AnimatedContent(
                targetState = word,
                transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 3 }) togetherWith (fadeOut(tween(200)) + slideOutVertically { -it / 3 }) },
                label = "hello",
            ) { w ->
                Text(w, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = if (picked != null) t.onPrimary else t.onPrimaryContainer)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Язык приложения · App language", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = t.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        // M3 Expressive connected button group: the chosen one widens and rounds into a pill
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LangButton("Русский", picked == "ru", first = true, Modifier.weight(if (picked == "ru") 1.55f else 1f)) { picked = "ru" }
            LangButton("English", picked == "en", first = false, Modifier.weight(if (picked == "en") 1.55f else 1f)) { picked = "en" }
        }
        Spacer(Modifier.height(24.dp))
        Box(Modifier.height(112.dp), contentAlignment = Alignment.Center) {
            LivingShape(
                size = 96.dp,
                forms = listOf("cookie9", "cookie7", "cookie12", "cookie6"),
                color = t.primaryContainer, spinDeg = 9f, cycleMs = 2400,
                visible = picked != null,
                contentDescription = if (picked == "en") "Continue" else "Продолжить",
                onClick = { picked?.let(onContinue) },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = t.onPrimaryContainer, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LangButton(label: String, selected: Boolean, first: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = NX.md3
    val inner by animateDpAsState(if (selected) 32.dp else 10.dp, spring(dampingRatio = 0.6f, stiffness = 380f), label = "segCorner")
    val bg by animateColorAsState(if (selected) t.primary else t.secondaryContainer, tween(260), label = "segBg")
    val fg by animateColorAsState(if (selected) t.onPrimary else t.onSecondaryContainer, tween(260), label = "segFg")
    val shape = if (first) RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp, topEnd = inner, bottomEnd = inner)
    else RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = 32.dp, bottomEnd = 32.dp)
    Row(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(bg)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = selected) {
            Icon(Icons.Filled.Check, null, tint = fg, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        }
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

// ---------------------------------------------------------------------------------- 2. how to sign in

@Composable
private fun ChoiceStep(onTelegram: () -> Unit, onSite: () -> Unit, onLanguage: () -> Unit) {
    val t = NX.md3
    val ctx = LocalContext.current
    val ru = AppLang.isRu()
    if (NX.nexus) {
        NexusChoiceStep(onTelegram, onSite, onLanguage) { openSite(ctx) }
        return
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("NEXUS", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = t.onSurface)
            Text(".net", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = t.primary)
        }
        Text("VPN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.outline, letterSpacing = 6.sp)
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.onb_how), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = t.onSurfaceVariant)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val w = maxWidth; val h = maxHeight
            val tg = minOf(w * 0.56f, h * 0.48f)
            val site = tg * 0.88f
            LivingShape(
                size = tg, forms = listOf("cookie12", "cookie9", "cookie7", "cookie10"), color = t.primary,
                spinDeg = 6f, cycleMs = 3400, delayMs = 250, contentDescription = stringResource(R.string.tg_auth_btn_login), onClick = onTelegram,
                modifier = Modifier.offset(x = w * 0.33f - tg / 2, y = h * 0.30f - tg / 2),
            ) { ShapeLabel(Icons.AutoMirrored.Filled.Send, stringResource(R.string.onb_tg), t.onPrimary) }
            LivingShape(
                size = site, forms = listOf("flower", "cookie5", "clover8", "cookie6"), color = t.tertiary.copy(alpha = 0.32f).compositeOverSurface(t.surface),
                spinDeg = -5f, cycleMs = 3800, delayMs = 420, contentDescription = stringResource(R.string.login_via_site), onClick = onSite,
                modifier = Modifier.offset(x = w * 0.70f - site / 2, y = h * 0.72f - site / 2),
            ) { ShapeLabel(Icons.Filled.Language, stringResource(R.string.onb_site), t.onSurface) }
            LivingShape(
                size = 44.dp, forms = listOf("cookie4", "cookie6", "cookie5"), color = t.secondaryContainer,
                spinDeg = 14f, cycleMs = 2200, delayMs = 560,
                modifier = Modifier.offset(x = w * 0.16f - 22.dp, y = h * 0.72f - 22.dp),
            )
        }
        TextButton(onClick = {
            openSite(ctx)
        }) { Text(stringResource(R.string.open_site), color = t.primary, fontWeight = FontWeight.SemiBold) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 20.dp)) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(t.surfaceContainerHigh).clickable(onClick = onLanguage).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Language, null, tint = t.onSurface, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (ru) "Русский" else "English", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.onSurface)
            }
            Spacer(Modifier.width(10.dp))
            Text("v${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = t.outline)
        }
    }
}

private fun openSite(ctx: android.content.Context) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(net.nexus.app.data.ApiHosts.siteUrl())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun Color.compositeOverSurface(surface: Color): Color = androidx.compose.ui.graphics.lerp(surface, this.copy(alpha = 1f), this.alpha)

@Composable
private fun ShapeLabel(icon: ImageVector, text: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = color, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(8.dp))
        Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 18.dp))
    }
}

// ------------------------------------------------------------------------------------ 3. website sign-in

@Composable
private fun SiteLoginStep(vm: MainViewModel, onBack: () -> Unit) {
    val t = NX.md3
    val ctx = LocalContext.current
    // Remembered username from the last website sign-in: only the password is left to type
    val remembered = remember { vm.lastWebLogin() }
    var login by rememberSaveable { mutableStateOf(remembered) }
    val passFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { if (remembered.isNotEmpty()) { delay(450); runCatching { passFocus.requestFocus() } } }
    var pass by rememberSaveable { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var loginErr by remember { mutableStateOf(false) }
    var passErr by remember { mutableStateOf(false) }
    val busy by vm.isWebLoggingIn.collectAsStateWithLifecycle()
    val serverErr by vm.webLoginError.collectAsStateWithLifecycle()
    val shakeLogin = remember { Animatable(0f) }
    val shakePass = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    suspend fun Animatable<Float, *>.shake() { for (x in listOf(-14f, 12f, -8f, 5f, 0f)) animateTo(x, tween(55)) }

    // The shape listens to the form: typing a login makes a soft cookie, each password character a new lobe
    val form = when {
        pass.isNotEmpty() -> "cookie" + minOf(4 + pass.length, 14)
        login.isNotEmpty() -> "cookie" + (5 + login.length % 4)
        loginErr || passErr -> "soft_burst"
        else -> "circle"
    }
    val locked = pass.isNotEmpty()
    fun submit() {
        loginErr = login.isBlank(); passErr = pass.isEmpty()
        when {
            loginErr || passErr -> scope.launch {
                if (loginErr) launch { shakeLogin.shake() }
                if (passErr) launch { shakePass.shake() }
            }
            else -> vm.loginWithWebsite(login.trim(), pass) { }
        }
    }
    if (NX.nexus) {
        NexusSiteStep(
            login, { login = it; loginErr = false; vm.webLoginError.value = null }, if (loginErr) stringResource(R.string.onb_err_login) else null, { shakeLogin.value },
            pass, { pass = it; passErr = false; vm.webLoginError.value = null }, if (passErr) stringResource(R.string.onb_err_pass) else serverErr, { shakePass.value }, passFocus,
            busy, ::submit, { openSite(ctx) }, onBack,
        )
        return
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            LivingShape(
                size = 140.dp, forms = listOf("circle"), form = form,
                color = if (locked) t.primaryContainer else t.tertiary.copy(alpha = 0.32f).compositeOverSurface(t.surface),
                spinDeg = 4f, delayMs = 120,
            ) {
                Icon(if (locked) Icons.Filled.Lock else Icons.Filled.Language, null, tint = if (locked) t.onPrimaryContainer else t.onSurface, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.onb_site_title), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = t.onSurface)
            Text(stringResource(R.string.onb_site_sub), fontSize = 14.sp, color = t.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(26.dp))
            NexusField(
                value = login, onValue = { login = it; loginErr = false; vm.webLoginError.value = null },
                label = stringResource(R.string.onb_login), error = loginErr, offsetX = shakeLogin.value,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
            )
            FieldError(if (loginErr) stringResource(R.string.onb_err_login) else null)
            NexusField(
                value = pass, onValue = { pass = it; passErr = false; vm.webLoginError.value = null },
                label = stringResource(R.string.onb_pass), error = passErr || serverErr != null, offsetX = shakePass.value,
                focus = passFocus,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                visual = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, stringResource(R.string.onb_show_pass), tint = t.onSurfaceVariant)
                    }
                },
            )
            FieldError(if (passErr) stringResource(R.string.onb_err_pass) else serverErr)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    openSite(ctx)
                }) { Text(stringResource(R.string.onb_forgot), color = t.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
            Spacer(Modifier.height(4.dp))
            SubmitButton(busy = busy, label = stringResource(R.string.onb_submit), onClick = ::submit)
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.onb_no_acc), color = t.onSurfaceVariant, fontSize = 14.sp)
                TextButton(onClick = {
                    openSite(ctx)
                }) { Text(stringResource(R.string.onb_create), color = t.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
            Spacer(Modifier.height(24.dp))
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp).size(48.dp).clip(CircleShape).background(t.surfaceContainerHigh),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.onb_back), tint = t.onSurface) }
    }
}

/** Filled field with a floating label; focus grows the bottom line into a full outline. */
@Composable
private fun NexusField(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    error: Boolean,
    offsetX: Float,
    keyboard: KeyboardOptions,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    focus: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val t = NX.md3
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // quiet 1dp outline at rest; focus thickens it into a 2dp primary ring (error: red)
    val ring by animateDpAsState(if (focused || error) 2.dp else 1.dp, spring(dampingRatio = 0.8f, stiffness = 500f), label = "fieldRing")
    val ringColor by animateColorAsState(if (error) NX.red else if (focused) t.primary else t.outlineVariant, tween(200), label = "fieldRingColor")
    val shape = RoundedCornerShape(18.dp)
    TextField(
        value = value, onValueChange = onValue, singleLine = true,
        label = { Text(label) },
        trailingIcon = trailing,
        visualTransformation = visual,
        keyboardOptions = keyboard,
        interactionSource = interaction,
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = t.surfaceContainerHigh, unfocusedContainerColor = t.surfaceContainerHigh, errorContainerColor = t.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
            focusedLabelColor = t.primary, unfocusedLabelColor = t.onSurfaceVariant, errorLabelColor = NX.red,
            focusedTextColor = t.onSurface, unfocusedTextColor = t.onSurface, cursorColor = t.primary,
        ),
        isError = error,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .graphicsLayer { translationX = offsetX * density }
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .border(ring, ringColor, shape),
    )
}

@Composable
private fun FieldError(text: String?) {
    Box(Modifier.fillMaxWidth().heightIn(min = 22.dp).padding(start = 18.dp, top = 4.dp)) {
        AnimatedVisibility(visible = text != null, enter = fadeIn(), exit = fadeOut()) {
            Text(text ?: "", color = NX.red, fontSize = 12.sp)
        }
    }
}

/** Pill button; while signing in it shrinks into a spinning, shape-shifting loader. */
@Composable
private fun SubmitButton(busy: Boolean, label: String, onClick: () -> Unit) {
    val t = NX.md3
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width by animateDpAsState(if (busy) 60.dp else maxWidth, spring(dampingRatio = 0.7f, stiffness = 300f), label = "submitW")
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val press by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "submitPress")
        Box(
            Modifier
                .width(width)
                .height(60.dp)
                .graphicsLayer { scaleX = press; scaleY = press }
                .clip(RoundedCornerShape(30.dp))
                .background(if (busy) Color.Transparent else t.primary)
                .clickable(interactionSource = interaction, indication = null, enabled = !busy, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                LivingShape(size = 56.dp, forms = listOf("cookie6", "cookie9", "cookie5", "cookie8"), color = t.primary, spinDeg = 220f, cycleMs = 420)
            } else {
                Text(label, color = t.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
