package com.meth.music.ui.player

/** One YouTube comment on a song's video. [atMs]: the moment of the song it names ("1:12"), or null. */
data class TalkComment(
    val id: String,
    val author: String,
    val avatar: String?,
    val text: String,
    val likes: String,
    val likeCount: Long,
    val replies: Long,
    val published: String,
    val atMs: Long?,
    /** Written by the video's own channel (the artist). */
    val byArtist: Boolean,
    /** Where its replies start; null without replies. */
    val repliesToken: String? = null,
)

/** A page of comments and the token of the one after it. */
data class TalkPage(val comments: List<TalkComment>, val next: String?)

/**
 * What the world says about the song playing: how many comments, the first page of the top
 * ones, where the newest start, and the moments (timed comments) to show as it plays.
 */
data class SongTalk(
    val count: String?,
    val commentCount: Long,
    val top: TalkPage,
    val newestToken: String?,
    val moments: List<TalkComment>,
)
