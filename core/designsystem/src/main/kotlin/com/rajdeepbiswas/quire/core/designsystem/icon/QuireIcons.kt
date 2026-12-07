package com.rajdeepbiswas.quire.core.designsystem.icon

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.R
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** One icon set: Lucide (ISC), 1.6 stroke, outlined. Never mix with other sets. */
@JvmInline
value class QuireIcon(@param:DrawableRes val res: Int)

object QuireIcons {
    val Home = QuireIcon(R.drawable.quire_ic_home)
    val Tasks = QuireIcon(R.drawable.quire_ic_tasks)
    val Calendar = QuireIcon(R.drawable.quire_ic_calendar)
    val CalendarDays = QuireIcon(R.drawable.quire_ic_calendar_days)
    val CalendarClock = QuireIcon(R.drawable.quire_ic_calendar_clock)
    val Notes = QuireIcon(R.drawable.quire_ic_notes)
    val Diary = QuireIcon(R.drawable.quire_ic_diary)
    val Search = QuireIcon(R.drawable.quire_ic_search)
    val Alarm = QuireIcon(R.drawable.quire_ic_alarm)
    val Settings = QuireIcon(R.drawable.quire_ic_settings)
    val Account = QuireIcon(R.drawable.quire_ic_account)
    val Add = QuireIcon(R.drawable.quire_ic_plus)
    val Close = QuireIcon(R.drawable.quire_ic_x)
    val Check = QuireIcon(R.drawable.quire_ic_check)
    val ChevronLeft = QuireIcon(R.drawable.quire_ic_chevron_left)
    val ChevronRight = QuireIcon(R.drawable.quire_ic_chevron_right)
    val ChevronDown = QuireIcon(R.drawable.quire_ic_chevron_down)
    val ChevronUp = QuireIcon(R.drawable.quire_ic_chevron_up)
    val More = QuireIcon(R.drawable.quire_ic_more)
    val Clock = QuireIcon(R.drawable.quire_ic_clock)
    val Bell = QuireIcon(R.drawable.quire_ic_bell)
    val BellRing = QuireIcon(R.drawable.quire_ic_bell_ring)
    val Repeat = QuireIcon(R.drawable.quire_ic_repeat)
    val Flag = QuireIcon(R.drawable.quire_ic_flag)
    val Tag = QuireIcon(R.drawable.quire_ic_tag)
    val List = QuireIcon(R.drawable.quire_ic_list)
    val Location = QuireIcon(R.drawable.quire_ic_map_pin)
    val Delete = QuireIcon(R.drawable.quire_ic_delete)
    val Edit = QuireIcon(R.drawable.quire_ic_edit)
    val Lock = QuireIcon(R.drawable.quire_ic_lock)
    val LockOpen = QuireIcon(R.drawable.quire_ic_lock_open)
    val Fingerprint = QuireIcon(R.drawable.quire_ic_fingerprint)
    val Sun = QuireIcon(R.drawable.quire_ic_sun)
    val Moon = QuireIcon(R.drawable.quire_ic_moon)
    val SunMoon = QuireIcon(R.drawable.quire_ic_sun_moon)
    val Sparkles = QuireIcon(R.drawable.quire_ic_sparkles)
    val Undo = QuireIcon(R.drawable.quire_ic_undo)
    val Back = QuireIcon(R.drawable.quire_ic_back)
    val Inbox = QuireIcon(R.drawable.quire_ic_inbox)
    val Circle = QuireIcon(R.drawable.quire_ic_circle)
    val CircleCheck = QuireIcon(R.drawable.quire_ic_circle_check)
    val Drag = QuireIcon(R.drawable.quire_ic_drag)
    val Link = QuireIcon(R.drawable.quire_ic_link)
    val Mention = QuireIcon(R.drawable.quire_ic_mention)
    val Font = QuireIcon(R.drawable.quire_ic_font)
    val Smile = QuireIcon(R.drawable.quire_ic_smile)
    val Filter = QuireIcon(R.drawable.quire_ic_filter)
    val Adjust = QuireIcon(R.drawable.quire_ic_adjust)
    val Cloud = QuireIcon(R.drawable.quire_ic_cloud)
    val CloudOff = QuireIcon(R.drawable.quire_ic_cloud_off)
    val Sync = QuireIcon(R.drawable.quire_ic_sync)
    val Warning = QuireIcon(R.drawable.quire_ic_warning)
    val Info = QuireIcon(R.drawable.quire_ic_info)
    val Share = QuireIcon(R.drawable.quire_ic_share)
    val Download = QuireIcon(R.drawable.quire_ic_download)
    val SignOut = QuireIcon(R.drawable.quire_ic_sign_out)
    val Eye = QuireIcon(R.drawable.quire_ic_eye)
    val EyeOff = QuireIcon(R.drawable.quire_ic_eye_off)
    val Pin = QuireIcon(R.drawable.quire_ic_pin)
    val Description = QuireIcon(R.drawable.quire_ic_description)
}

@Composable
fun QuireIconImage(
    icon: QuireIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = QuireTheme.colors.textPrimary,
    size: Dp = 20.dp,
) {
    Icon(
        painter = painterResource(icon.res),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}
