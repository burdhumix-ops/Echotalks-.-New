package co.znxdnd.echotalk.data.discover

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DiscoverReason(
    val code: String = "",
    val value: String? = null,
    val count: Int? = null
)

@Serializable
data class DiscoverCard(
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    val reasons: List<DiscoverReason> = emptyList(),
    val kind: String = "match"
)

@Serializable
data class DiscoverDeckResponse(
    val enabled: Boolean = true,
    val reason: String? = null,
    val cards: List<DiscoverCard> = emptyList()
)

@Serializable
data class DiscoverHiddenPerson(
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("hidden_at") val hiddenAt: String? = null
)

@Serializable
data class AppSettingsResponse(
    @SerialName("discover_enabled") val discoverEnabled: Boolean = true
)
