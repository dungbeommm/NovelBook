package com.novel.book.app

/**
 * Shared notification/action constants for ReadingPlaybackService and ReaderActivity.
 */
object ReadingMediaNotifier {
    const val CHANNEL_ID = "novelreader_media"
    const val NOTIF_ID = 42
    const val ACTION_PLAY = "com.novel.book.app.PLAY"
    const val ACTION_PAUSE = "com.novel.book.app.PAUSE"
    const val ACTION_STOP = "com.novel.book.app.STOP"
    const val ACTION_NEXT = "com.novel.book.app.NEXT"
    const val ACTION_PREV = "com.novel.book.app.PREV"
}
