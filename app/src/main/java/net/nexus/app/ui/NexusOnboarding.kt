package net.nexus.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.nexus.app.BuildConfig
import net.nexus.app.R

/** First run and sign-in in the NEXUS style: the violet mark over the app's own background, two or three plain plates. */

@Composable
private fun Mark(size: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.nx_mark), null, modifier.size(size, size * .771f), contentScale = ContentScale.Fit)

/** One column in the middle; it scrolls when the window is too low for it. */
@Composable
private fun Stage(content: @Composable ColumnScope.(tall: Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        val h = maxHeight
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = h).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) { content(h > 620.dp) }
    }
}

@Composable
private fun Big(text: String, size: Float, modifier: Modifier = Modifier) = Text(
    text, fontFamily = UnboundedFamily, fontSize = size.sp, lineHeight = (size * 1.12f).sp, letterSpacing = (-.045).em,
    color = NX.md3.onSurface, textAlign = TextAlign.Center, modifier = modifier,
)

@Composable
internal fun NexusLanguageStep(onContinue: (String) -> Unit) {
    val t = NX.md3
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(picked) { if (picked == null) while (true) { delay(2400); turn = 1 - turn } }
    val word = when (picked) { "ru" -> "Привет"; "en" -> "Hello"; else -> if (turn == 0) "Привет" else "Hello" }
    Stage { tall ->
        // Not translated on purpose: the language is not chosen yet
        Column(Modifier.padding(top = if (tall) 40.dp else 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Big("Добро пожаловать", 26f)
            Text("Welcome", fontSize = 15.sp, color = t.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Column(Modifier.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Mark(if (tall) 190.dp else 120.dp)
            Spacer(Modifier.height(if (tall) 26.dp else 12.dp))
            AnimatedContent(word, label = "nxHello", transitionSpec = { (slideInVertically(tween(300)) { it / 3 } + fadeIn(tween(260))) togetherWith (slideOutVertically(tween(220)) { -it / 3 } + fadeOut(tween(180))) }) { Big(it, if (tall) 44f else 34f) }
        }
        Column(Modifier.padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Язык приложения · App language", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = t.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            NexusGroup {
                LangRow("Русский", picked == "ru") { picked = "ru" }
                LangRow("English", picked == "en") { picked = "en" }
            }
            Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.BottomCenter) {
                androidx.compose.animation.AnimatedVisibility(picked != null, enter = fadeIn(tween(200)) + scaleIn(spring(.7f, 380f), .94f) + slideInVertically { it / 3 }, exit = fadeOut()) {
                    NexusButton(if (picked == "en") "Continue" else "Продолжить", NexusIcons.ArrowRight, Modifier.fillMaxWidth()) { picked?.let(onContinue) }
                }
            }
        }
    }
}

@Composable
private fun LangRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val k by animateFloatAsState(if (selected) 1f else 0f, spring(.6f, 420f), label = "nxLang")
    Row(
        Modifier.fillMaxWidth().nexusSegment(selected, src).selectable(selected, src, null, role = Role.RadioButton, onClick = onClick).height(66.dp).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = UnboundedFamily, fontSize = 18.sp, letterSpacing = (-.03).em, color = if (selected) t.onPrimaryContainer else t.onSurface, modifier = Modifier.weight(1f))
        Icon(NexusIcons.Check, null, tint = t.onPrimaryContainer, modifier = Modifier.size(24.dp).graphicsLayer { scaleX = k; scaleY = k; alpha = k.coerceIn(0f, 1f) })
    }
}

@Composable
internal fun NexusChoiceStep(onTelegram: () -> Unit, onSite: () -> Unit, onLanguage: () -> Unit, onOpenSite: () -> Unit) {
    val t = NX.md3
    Stage { tall ->
        NexusWordmark(if (tall) 32.sp else 28.sp, Modifier.padding(top = if (tall) 40.dp else 22.dp))
        Mark(if (tall) 210.dp else 130.dp)
        Column(Modifier.padding(bottom = 10.dp)) {
            Big(stringResource(R.string.onb_how), if (tall) 29f else 24f, Modifier.padding(start = 2.dp, bottom = 18.dp))
            WayRow(NexusIcons.Send, stringResource(R.string.tg_auth_btn_login), "@NEXUSnet_robot", main = true, onTelegram)
            Spacer(Modifier.height(10.dp))
            WayRow(NexusIcons.Globe, stringResource(R.string.login_via_site), stringResource(R.string.onb_site_sub), main = false, onSite)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                NexusTextButton(if (AppLang.isRu()) "Русский" else "English", ink = t.onSurface, icon = NexusIcons.Languages, onClick = onLanguage)
                Spacer(Modifier.weight(1f))
                NexusTextButton(stringResource(R.string.open_site), ink = t.onSurface, onClick = onOpenSite)
                Spacer(Modifier.weight(1f))
                Text("v${BuildConfig.VERSION_NAME}", fontSize = 11.5.sp, color = t.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun WayRow(icon: ImageVector, title: String, sub: String, main: Boolean, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val ink = if (main) t.onPrimary else t.onSurface
    val lit = remember(main) { androidx.compose.runtime.mutableFloatStateOf(if (main) 1f else 0f) }
    Row(
        Modifier.fillMaxWidth().nexusCard(26.dp, lit = lit, press = rememberPress(src), main = main, litRadius = if (main) 26.dp else 36.dp)
            .clickable(src, null, role = Role.Button, onClick = onClick).heightIn(min = 78.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (main) ink else t.primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(sub, color = if (main) ink.copy(alpha = .72f) else t.onSurfaceVariant, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(NexusIcons.Next, null, tint = ink.copy(alpha = .7f), modifier = Modifier.padding(start = 8.dp).size(22.dp))
    }
}

@Composable
internal fun NexusSiteStep(
    login: String, onLogin: (String) -> Unit, loginError: String?, loginShift: () -> Float,
    pass: String, onPass: (String) -> Unit, passError: String?, passShift: () -> Float, passFocus: FocusRequester,
    busy: Boolean, onSubmit: () -> Unit, onOpenSite: () -> Unit, onBack: () -> Unit,
) {
    val t = NX.md3
    var show by remember { mutableStateOf(false) }
    Stage { tall ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                NexusIconButton(NexusIcons.ArrowLeft, stringResource(R.string.onb_back), onClick = onBack)
                Mark(if (tall) 140.dp else 92.dp, Modifier.align(Alignment.TopCenter).padding(top = if (tall) 14.dp else 0.dp))
            }
            Big(stringResource(R.string.onb_site_title), 25f, Modifier.padding(top = if (tall) 26.dp else 12.dp))
            Text(stringResource(R.string.onb_site_sub), fontSize = 14.sp, color = t.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = if (tall) 24.dp else 14.dp))
            NexusInput(
                login, onLogin, stringResource(R.string.onb_login), Modifier.graphicsLayer { translationX = loginShift() * density }, error = loginError != null,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
            )
            Note(loginError)
            NexusInput(
                pass, onPass, stringResource(R.string.onb_pass), Modifier.focusRequester(passFocus).graphicsLayer { translationX = passShift() * density }, error = passError != null,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    Box(Modifier.size(54.dp, 64.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { show = !show }, contentAlignment = Alignment.Center) {
                        Icon(if (show) NexusIcons.EyeOff else NexusIcons.Eye, stringResource(R.string.onb_show_pass), tint = t.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    }
                },
            )
            Note(passError)
            NexusButton(stringResource(R.string.onb_submit), null, Modifier.fillMaxWidth(), busy = busy, onClick = onSubmit)
            NexusTextButton(stringResource(R.string.onb_forgot), Modifier.padding(top = 4.dp), onClick = onOpenSite)
        }
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.onb_no_acc), color = t.onSurfaceVariant, fontSize = 14.sp)
            NexusTextButton(stringResource(R.string.onb_create), onClick = onOpenSite)
        }
    }
}

@Composable
private fun Note(text: String?) = Box(Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(start = 20.dp, top = 5.dp, bottom = 3.dp)) {
    if (text != null) Text(text, color = NX.red, fontSize = 13.sp, lineHeight = 16.sp)
}
