package com.novel.book.app.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsFill
import top.yukonga.miuix.kmp.icon.symbol.ThemeCategories
import top.yukonga.miuix.kmp.icon.symbol.MicFill
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.BackupFill
import top.yukonga.miuix.kmp.icon.symbol.StoreFill
import top.yukonga.miuix.kmp.icon.symbol.UpdateFill
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.InfoFill
import top.yukonga.miuix.kmp.icon.symbol.TextExtraction
import top.yukonga.miuix.kmp.icon.symbol.DrawerListHandle
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddBookmark
import top.yukonga.miuix.kmp.icon.symbol.Ai
import top.yukonga.miuix.kmp.icon.symbol.AllSdCardData
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.Music
import top.yukonga.miuix.kmp.icon.symbol.SkipNextFill
import top.yukonga.miuix.kmp.icon.symbol.SkipPreviousFill
import top.yukonga.miuix.kmp.icon.symbol.PauseFill
import top.yukonga.miuix.kmp.icon.symbol.PlayFill
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Compass
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Cycle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Earphones
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.ErrorBold
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.HtmlViewer
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.JumpNext
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.MyDevice
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Movie
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.icon.symbol.PageDown
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Phone
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.PlaybackSpeed
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Read
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Export
import top.yukonga.miuix.kmp.icon.symbol.RemoveCircle
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.SpeedConversion
import top.yukonga.miuix.kmp.icon.symbol.SubtractSmall
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Sleep
import top.yukonga.miuix.kmp.icon.symbol.TimeLapse
import top.yukonga.miuix.kmp.icon.symbol.Sort
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.ThirdPartyAppsData
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.icon.symbol.ViewInDocumentViewer
import top.yukonga.miuix.kmp.icon.symbol.Speaker
import top.yukonga.miuix.kmp.icon.symbol.VolumeHigh
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.CopyEditPoint
import top.yukonga.miuix.kmp.icon.symbol.Album

/** Static snapshots of Miuix Symbols for navigation and other ImageVector APIs. */
internal object ReaderIcons {
    val AddCircle by lazy { MiuixIcons.Symbol.AddCircle.toImageVector() }
    val CopyEditPoint by lazy { MiuixIcons.Symbol.CopyEditPoint.toImageVector() }
    val Album by lazy { MiuixIcons.Symbol.Album.toImageVector() }
    val ContactsFill by lazy { MiuixIcons.Symbol.ContactsFill.toImageVector() }
    val ThemeCategories by lazy { MiuixIcons.Symbol.ThemeCategories.toImageVector() }
    val MicFill by lazy { MiuixIcons.Symbol.MicFill.toImageVector() }
    val FolderFill by lazy { MiuixIcons.Symbol.FolderFill.toImageVector() }
    val BackupFill by lazy { MiuixIcons.Symbol.BackupFill.toImageVector() }
    val StoreFill by lazy { MiuixIcons.Symbol.StoreFill.toImageVector() }
    val UpdateFill by lazy { MiuixIcons.Symbol.UpdateFill.toImageVector() }
    val NotesFill by lazy { MiuixIcons.Symbol.NotesFill.toImageVector() }
    val InfoFill by lazy { MiuixIcons.Symbol.InfoFill.toImageVector() }
    val TextExtraction by lazy { MiuixIcons.Symbol.TextExtraction.toImageVector() }
    val Activity by lazy { MiuixIcons.Symbol.Activity.toImageVector() }
    val Add by lazy { MiuixIcons.Symbol.Add.toImageVector() }
    val AddBookmark by lazy { MiuixIcons.Symbol.AddBookmark.toImageVector() }
    val Ai by lazy { MiuixIcons.Symbol.Ai.toImageVector() }
    val AllSdCardData by lazy { MiuixIcons.Symbol.AllSdCardData.toImageVector() }
    val AppSettings by lazy { MiuixIcons.Symbol.SettingsFill.toImageVector() }
    val ArrowDown by lazy { MiuixIcons.Symbol.ArrowDown.toImageVector() }
    val AuthenticityCheck by lazy { MiuixIcons.Symbol.AuthenticityCheck.toImageVector() }
    val Back by lazy { MiuixIcons.Symbol.Back.toImageVector() }
    val Audio by lazy { MiuixIcons.Symbol.Audio.toImageVector() }
    val DrawerListHandle by lazy { MiuixIcons.Symbol.DrawerListHandle.toImageVector() }
    val Music1 by lazy {
        val note = MiuixIcons.Symbol.Music.toImageVector()
        // Keep the outer silhouette of the Miuix note for the filled navigation glyph.
        val path = (note.root[0] as? VectorPath)?.pathData ?: return@lazy note
        val end = path.indexOf(PathNode.Close)
        if (end < 1) return@lazy note
        ImageVector.Builder("FilledMusic", note.defaultWidth, note.defaultHeight,
            note.viewportWidth, note.viewportHeight).apply {
            addPath(path.subList(0, end + 1), fill = SolidColor(Color.Black))
        }.build()
    }
    val MusicNext by lazy { MiuixIcons.Symbol.SkipNextFill.toImageVector() }
    val MusicPrevious by lazy { MiuixIcons.Symbol.SkipPreviousFill.toImageVector() }
    val MusicPause by lazy { MiuixIcons.Symbol.PauseFill.toImageVector() }
    val MusicPlay by lazy { MiuixIcons.Symbol.PlayFill.toImageVector() }
    val TimeLapse by lazy { MiuixIcons.Symbol.TimeLapse.toImageVector() }
    val Book by lazy { MiuixIcons.Symbol.Book.toImageVector() }
    val ChevronBackward by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val ChevronForward by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
    val Close1 by lazy { MiuixIcons.Symbol.Close.toImageVector() }
    val CloudFill by lazy { MiuixIcons.Symbol.CloudFill.toImageVector() }
    val Compass by lazy { MiuixIcons.Symbol.Compass.toImageVector() }
    val Computer by lazy { MiuixIcons.Symbol.Computer.toImageVector() }
    val Copy by lazy { MiuixIcons.Symbol.Copy.toImageVector() }
    val Cycle by lazy { MiuixIcons.Symbol.Cycle.toImageVector() }
    val Delete by lazy { MiuixIcons.Symbol.Delete.toImageVector() }
    val DigitalStatistics by lazy { MiuixIcons.Symbol.DigitalStatistics.toImageVector() }
    val Document by lazy { MiuixIcons.Symbol.Document.toImageVector() }
    val Download by lazy { MiuixIcons.Symbol.Download.toImageVector() }
    val Earphones by lazy { MiuixIcons.Symbol.Earphones.toImageVector() }
    val Edit by lazy { MiuixIcons.Symbol.Edit.toImageVector() }
    val Error1 by lazy { MiuixIcons.Symbol.ErrorBold.toImageVector() }
    val ExpandLess by lazy { MiuixIcons.Symbol.ExpandLess.toImageVector() }
    val ExpandMore1 by lazy { MiuixIcons.Symbol.ExpandMore.toImageVector() }
    val Folder by lazy { MiuixIcons.Symbol.Folder.toImageVector() }
    val Forward by lazy { MiuixIcons.Symbol.Forward.toImageVector() }
    val Hide by lazy { MiuixIcons.Symbol.Hide.toImageVector() }
    val HomeScreen by lazy { MiuixIcons.Symbol.HomeFill.toImageVector() }
    val HtmlViewer by lazy { MiuixIcons.Symbol.HtmlViewer.toImageVector() }
    val Import by lazy { MiuixIcons.Symbol.Import.toImageVector() }
    val Info by lazy { MiuixIcons.Symbol.Info.toImageVector() }
    val JumpNext by lazy { MiuixIcons.Symbol.JumpNext.toImageVector() }
    val JumpPrevious by lazy { MiuixIcons.Symbol.JumpPrevious.toImageVector() }
    // The rc04 Jump symbols point in the opposite directions in LTR.
    val PreviousPlayback get() = JumpNext
    val NextPlayback get() = JumpPrevious
    val Key by lazy { MiuixIcons.Symbol.Key.toImageVector() }
    val Device by lazy { MiuixIcons.Symbol.MyDevice.toImageVector() }
    val Link by lazy { MiuixIcons.Symbol.Link.toImageVector() }
    val ListView by lazy { MiuixIcons.Symbol.ListView.toImageVector() }
    val Lock by lazy { MiuixIcons.Symbol.Lock.toImageVector() }
    val Microphone by lazy { MiuixIcons.Symbol.MicFill.toImageVector() }
    val More by lazy { MiuixIcons.Symbol.More.toImageVector() }
    val Movie by lazy { MiuixIcons.Symbol.Movie.toImageVector() }
    val Notes by lazy { MiuixIcons.Symbol.Notes.toImageVector() }
    val Ok by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
    val OpenWithOtherApp by lazy { MiuixIcons.Symbol.OpenWithOtherApp.toImageVector() }
    val PageDown by lazy { MiuixIcons.Symbol.PageDown.toImageVector() }
    val Paste by lazy { MiuixIcons.Symbol.Paste.toImageVector() }
    val Pause by lazy { MiuixIcons.Symbol.Pause.toImageVector() }
    val Phone by lazy { MiuixIcons.Symbol.Phone.toImageVector() }
    val Photos by lazy { MiuixIcons.Symbol.Photos.toImageVector() }
    val Play by lazy { MiuixIcons.Symbol.Play.toImageVector() }
    val PlayFill get() = MusicPlay
    val VolumeHigh by lazy { MiuixIcons.Symbol.VolumeHigh.toImageVector() }
    val PlaybackSpeed by lazy { MiuixIcons.Symbol.PlaybackSpeed.toImageVector() }
    val PlaybackSpeedFill by lazy {
        // Miuix 0.9.5-rc07 has two outer triangles followed by their two cutouts.
        val symbol = PlaybackSpeed
        val path = (symbol.root[0] as? VectorPath)?.pathData ?: return@lazy symbol
        val contours = path.indices.filter { path[it] == PathNode.Close }
        if (contours.size != 4) return@lazy symbol
        ImageVector.Builder("PlaybackSpeedFill", symbol.defaultWidth, symbol.defaultHeight,
            symbol.viewportWidth, symbol.viewportHeight).apply {
            addPath(path.take(contours[1] + 1), fill = SolidColor(Color.Black))
        }.build()
    }
    val Playlist by lazy { MiuixIcons.Symbol.Playlist.toImageVector() }
    val Read by lazy { MiuixIcons.Symbol.Read.toImageVector() }
    val Recent by lazy { MiuixIcons.Symbol.Recent.toImageVector() }
    val Refresh by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
    val EditSubtitle by lazy { MiuixIcons.Symbol.EditSubtitle.toImageVector() }
    val Remove2 by lazy { MiuixIcons.Symbol.RemoveCircle.toImageVector() }
    val Remove1 by lazy { MiuixIcons.Symbol.Export.toImageVector() }
    val SpeedConversion by lazy { MiuixIcons.Symbol.SpeedConversion.toImageVector() }
    val Minus by lazy { MiuixIcons.Symbol.SubtractSmall.toImageVector() }
    val Reset by lazy { MiuixIcons.Symbol.Reset.toImageVector() }
    val RotateLeft by lazy { MiuixIcons.Symbol.RotateLeft.toImageVector() }
    val Save by lazy { MiuixIcons.Symbol.Save.toImageVector() }
    val Search by lazy { MiuixIcons.Symbol.Search.toImageVector() }
    val Settings by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
    val Share by lazy { MiuixIcons.Symbol.Share.toImageVector() }
    val Show by lazy { MiuixIcons.Symbol.Show.toImageVector() }
    val Sleep by lazy { MiuixIcons.Symbol.Sleep.toImageVector() }
    val Sort1 by lazy { MiuixIcons.Symbol.Sort.toImageVector() }
    val SoundWave by lazy { MiuixIcons.Symbol.SoundWave.toImageVector() }
    val Theme by lazy { MiuixIcons.Symbol.Theme.toImageVector() }
    val ThirdPartyAppsData by lazy { MiuixIcons.Symbol.ThirdPartyAppsData.toImageVector() }
    val Timer by lazy { MiuixIcons.Symbol.Timer.toImageVector() }
    val Tune by lazy { MiuixIcons.Symbol.Tune.toImageVector() }
    val UploadCloud by lazy { MiuixIcons.Symbol.UploadCloud.toImageVector() }
    val ViewInDocumentViewer by lazy { MiuixIcons.Symbol.ViewInDocumentViewer.toImageVector() }
    val Speaker by lazy { MiuixIcons.Symbol.Speaker.toImageVector() }
    val VolumeUp by lazy { MiuixIcons.Symbol.VolumeUp.toImageVector() }
}
