package com.surya.meowsic.data.model

data class MeowsicTrackInfoData(
    val videoId: String,
    val authorName: String,
    val authorChannelId: String?,
    val authorThumbnailUrl: String?,
    val subscribersText: String?,      // e.g., "1.36M subscribers"
    val uploadDateFormatted: String?,  // e.g., "Dec 9, 2024"
    val viewCount: Long?,              // e.g., 12476544L
    val likeCount: Long?,              // e.g., 98144L
    val dislikeCount: Long?,           // e.g., 1854L
    val description: String?           // Full track description
)
