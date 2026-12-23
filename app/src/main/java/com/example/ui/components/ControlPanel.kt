package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.data.AppLanguageManager
import com.example.data.CountryDialCodeHelper
import com.example.data.MusicPlayerEngine
import com.example.data.NumberApiProvider
import com.example.data.Z
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.Btn2FaPurple
import com.example.ui.theme.BtnAutoPpOrange
import com.example.ui.theme.BtnConsoleAmber
import com.example.ui.theme.BtnCookiesBlue
import com.example.ui.theme.BtnDeleteRed
import com.example.ui.theme.BtnFbBlue
import com.example.ui.theme.BtnGetManualBlue
import com.example.ui.theme.BtnLoginCcCyan
import com.example.ui.theme.BtnMbasicIndigo
import com.example.ui.theme.BtnMenuPink
import com.example.ui.theme.BtnPassBlue
import com.example.ui.theme.BtnRangeTeal
import com.example.ui.theme.BtnSaveGreen
import com.example.ui.theme.BtnUidBlue
import com.example.ui.theme.BtnViewSheetPurple
import com.example.ui.theme.LocalRcPalette
@Composable
fun ControlPanel(
    isDesktopMode: Boolean,
    rangeInput: String,
    resultStatus: String,
    otpStatus: String,
    unreadNoticeCount: Int = 0,
    activeProvider: NumberApiProvider = NumberApiProvider.STEX,
    onToggleApiProvider: () -> Unit = {},
    onBackOrRefresh: () -> Unit,
    onOpenNoticesDialog: () -> Unit = {},
    onOpenSpeedDialog: () -> Unit,
    onRangeButtonClick: () -> Unit = {},
    onConsoleButtonClick: () -> Unit = {},
    onFbClick: () -> Unit,
    onMbasicClick: () -> Unit,
    onUidClick: () -> Unit,
    onCookiesClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMenuClick: () -> Unit,
    onPassTap: () -> Unit,
    onPassLongPress: () -> Unit,
    on2FaClick: () -> Unit,
    onAutoPpClick: () -> Unit,
    onDesktopClick: () -> Unit,
    onRangeInputChange: (String) -> Unit,
    onGetManualClick: () -> Unit,
    onOtpStatusClick: () -> Unit,
    onSaveClick: () -> Unit,
    onViewSheetClick: () -> Unit,
    onToggleTheme: () -> Unit,
    onHubLabelClick: () -> Unit,
    onOpenMusicPlayer: () -> Unit = {},
    onPickMusicFiles: () -> Unit = {}
) {
    val palette = LocalRcPalette.current
    val appLang by AppLanguageManager.language.collectAsStateWithLifecycle()
    val s = remember(appLang) { AppLanguageManager.strings(appLang) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val detectedRangeCountry = remember(rangeInput) {
        CountryDialCodeHelper.detectFromPhoneNumber(rangeInput)
    }
    val utc24Clock by produceState(initialValue = formatUtc24Clock()) {
        while (true) {
            value = formatUtc24Clock()
            delay(1000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground)
            .let { if (LocalInFloatingOverlay.current) it else it.statusBarsPadding() }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = Z.APP_TITLE,
                    color = palette.accentCyan,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                Surface(
                    color = Color(0xFF0EA5E9).copy(alpha = 0.18f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "${s.utcLabel}  $utc24Clock",
                        color = Color(0xFF38BDF8),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            TopHeaderMusicSlot(
                onOpenMusicPlayer = onOpenMusicPlayer,
                onPickMusicFiles = onPickMusicFiles
            )
            IconButton(
                onClick = onBackOrRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("btn_refresh_web")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Back or Refresh",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = onOpenNoticesDialog,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("btn_notices_bell")
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Notices",
                        tint = if (unreadNoticeCount > 0) Color(0xFFF59E0B) else palette.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    if (unreadNoticeCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenSpeedDialog,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("btn_speed_gear")
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = "Tools & Automation Speed",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Row 1: FB, Mbasic, UID, Cookies, Delete, Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ActionPill(
                label = "FB",
                color = BtnFbBlue,
                testTag = "btn_fb",
                modifier = Modifier.weight(0.9f),
                onClick = onFbClick
            )
            ActionPill(
                label = "Mbasic",
                color = Color(0xFF0EA5E9),
                testTag = "btn_mbasic",
                modifier = Modifier.weight(1.15f),
                onClick = onMbasicClick
            )
            ActionPill(
                label = "UID",
                color = BtnUidBlue,
                testTag = "btn_uid",
                modifier = Modifier.weight(0.9f),
                onClick = onUidClick
            )
            ActionPill(
                label = s.cookiesBtn,
                color = BtnCookiesBlue,
                testTag = "btn_cookies",
                modifier = Modifier.weight(1.2f),
                onClick = onCookiesClick
            )
            ActionPill(
                label = s.deleteBtn,
                color = BtnDeleteRed,
                testTag = "btn_delete",
                modifier = Modifier.weight(1.1f),
                onClick = onDeleteClick
            )
            ActionPill(
                label = s.menuBtn,
                color = BtnMenuPink,
                testTag = "btn_menu",
                modifier = Modifier.weight(1.05f),
                onClick = onMenuClick
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Row 2: Console, PASS, 2FA, Auto PP, Desktop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ActionPill(
                label = s.consoleBtn,
                color = BtnConsoleAmber,
                testTag = "btn_console",
                modifier = Modifier.weight(1.05f),
                onClick = onConsoleButtonClick
            )
            ActionPill(
                label = "PASS",
                color = BtnPassBlue,
                fontStyle = FontStyle.Italic,
                testTag = "btn_pass",
                modifier = Modifier.weight(0.9f),
                onClick = onPassTap,
                onLongClick = onPassLongPress
            )
            ActionPill(
                label = "2FA",
                color = Btn2FaPurple,
                testTag = "btn_2fa_link",
                modifier = Modifier.weight(0.85f),
                onClick = on2FaClick
            )
            ActionPill(
                label = s.autoPpBtn,
                color = BtnAutoPpOrange,
                testTag = "btn_auto_pp",
                modifier = Modifier.weight(1f),
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onAutoPpClick()
                }
            )
            ActionPill(
                label = if (isDesktopMode) "${s.desktopBtn} ✓" else s.desktopBtn,
                color = if (isDesktopMode) BtnSaveGreen else BtnLoginCcCyan,
                isHighlighted = isDesktopMode,
                testTag = "btn_desktop",
                modifier = Modifier.weight(1.1f),
                onClick = onDesktopClick
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 3: Range input + GET MANUAL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.inputBackground)
                    .border(1.dp, palette.inputBorder, RoundedCornerShape(8.dp))
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (rangeInput.isEmpty()) {
                        Text(
                            text = s.enterRangeHint,
                            color = palette.secondaryText,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = rangeInput,
                        onValueChange = onRangeInputChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(palette.accentCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onGetManualClick() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("et_range")
                    )
                }

                if (detectedRangeCountry != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BtnRangeTeal.copy(alpha = if (palette.isDark) 0.22f else 0.12f))
                            .border(
                                width = 1.dp,
                                color = BtnRangeTeal.copy(alpha = if (palette.isDark) 0.55f else 0.4f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable(onClick = onConsoleButtonClick)
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("range_country_short_name"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = detectedRangeCountry.flag,
                            fontSize = 12.sp
                        )
                        Text(
                            text = detectedRangeCountry.isoCode,
                            color = if (palette.isDark) Color(0xFF5EEAD4) else BtnRangeTeal,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Button(
                onClick = onGetManualClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BtnGetManualBlue,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("btn_fetch_range")
            ) {
                Text(
                    text = s.getManual,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 4: Result Status + OTP Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.inputBackground)
                .border(1.dp, palette.inputBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = resultStatus,
                color = palette.primaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .testTag("tv_result_status")
            )
            Text(
                text = otpStatus,
                color = palette.accentCyan,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable(onClick = onOtpStatusClick)
                    .testTag("tv_otp_status")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 5: SAVE + VIEW SHEET
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSaveClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BtnSaveGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .testTag("btn_sheet_save")
            ) {
                Text(
                    text = s.saveBtn,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = onViewSheetClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BtnViewSheetPurple,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .testTag("btn_sheet_view")
            ) {
                Text(
                    text = s.viewSheetBtn,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionPill(
    label: String,
    color: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    fontStyle: FontStyle = FontStyle.Normal,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .then(
                if (isHighlighted) {
                    Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 2.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = fontStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TopHeaderMusicSlot(
    onOpenMusicPlayer: () -> Unit,
    onPickMusicFiles: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val musicState by MusicPlayerEngine.state.collectAsStateWithLifecycle()
    val thumbnails by MusicPlayerEngine.thumbnails.collectAsStateWithLifecycle()
    val currentThumb = musicState.currentTrack?.let { thumbnails[it.id] }

    HeaderMusicMiniPill(
        musicState = musicState,
        thumbnail = currentThumb,
        onOpenPlayer = onOpenMusicPlayer,
        onTogglePlay = { MusicPlayerEngine.togglePlayPause(context) },
        onNextTrack = { MusicPlayerEngine.playNext(context) },
        onMusicUpClick = onPickMusicFiles
    )
}

private fun formatUtc24Clock(): String {
    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date())
}
