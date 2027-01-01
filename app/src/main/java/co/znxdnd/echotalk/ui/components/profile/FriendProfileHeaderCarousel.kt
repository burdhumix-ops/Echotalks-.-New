package co.znxdnd.echotalk.ui.components.profile

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.visibleCountryFlag
import co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs
import co.znxdnd.echotalk.ui.screens.profile.computeBannerParallaxOffsetPx
import co.znxdnd.echotalk.ui.screens.profile.profileLayerBlur

@Composable
fun FriendProfileHeaderCarousel(
    user: User,
    liveUser: User,
    photoList: List<String>,
    pagerState: PagerState,
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    isScrollInProgress: Boolean,
    presenceState: PresenceState?,
    onDismiss: () -> Unit,
    onOpenAvatarViewer: () -> Unit,
    onOpenPhotoViewer: (Int) -> Unit,
    onSaveToCollection: () -> Unit
) {
    val bannerParallaxPx = computeBannerParallaxOffsetPx(
        if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else 0f
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp)
            .height(390.dp)
            .clip(RoundedCornerShape(28.dp))
    ) {
        val scrollOffsetDp = with(LocalDensity.current) {
            (if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else 240).toDp().value
        }
        val bannerBlurDp = ProfileBlurSpecs.bannerBlurDp(
            scrollOffsetDp = scrollOffsetDp,
            isFastFling = isScrollInProgress
        )
        val bannerLegacyScrim = ProfileBlurSpecs.bannerLegacyScrimAlpha(scrollOffsetDp)

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = bannerParallaxPx }
                .profileLayerBlur(bannerBlurDp.dp)
        ) { page ->
            val currentPhoto = photoList.getOrElse(page) { "" }
            if (currentPhoto.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(
                        data = currentPhoto,
                        width = 400.dp,
                        height = 390.dp
                    ),
                    contentDescription = "${user.name} photo $page",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            if (page == 0 && liveUser.avatarUrl.isNotBlank()) {
                                onOpenAvatarViewer()
                            } else {
                                onOpenPhotoViewer(page)
                            }
                        }
                )
            } else {
                val style = remember(liveUser.id, liveUser.name) {
                    co.znxdnd.echotalk.ui.components.AvatarIdentityGenerator.styleFor(
                        userId = liveUser.id,
                        displayName = liveUser.name
                    )
                }
                val initials = remember(liveUser.name) {
                    co.znxdnd.echotalk.ui.components.AvatarIdentityGenerator.extractInitials(liveUser.name)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(style.startColor, style.midColor, style.endColor)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(style.glowColor.copy(alpha = 0.36f), Color.Transparent),
                                    radius = 520f
                                )
                            )
                    )
                    Text(
                        text = initials.ifBlank { "?" },
                        fontSize = 60.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x99000000),
                            Color.Transparent,
                            Color.Transparent,
                            Color(0xD9000000)
                        )
                    )
                )
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && bannerLegacyScrim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = bannerLegacyScrim))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("profile_close_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresenceChip(state = presenceState)
                val declaredHeaderFlag = visibleCountryFlag(user)
                if (declaredHeaderFlag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x66000000)
                    ) {
                        Text(
                            text = declaredHeaderFlag,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSaveToCollection,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .testTag("profile_save_collection_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = "Save profile to collection",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (photoList.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(photoList.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isSelected) 18.dp else 6.dp,
                        animationSpec = tween(durationMillis = 300),
                        label = "DotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}
