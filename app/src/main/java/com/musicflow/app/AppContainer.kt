package com.musicflow.app

import android.content.Context
import com.musicflow.app.data.LibraryRepository
import com.musicflow.app.data.LocalAudioRepository
import com.musicflow.app.database.MusicFlowDatabase
import com.musicflow.app.player.UnifiedPlayerController
import com.musicflow.app.settings.PreferencesRepository
import com.musicflow.app.youtube.YouTubeStreamRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val database: MusicFlowDatabase by lazy { MusicFlowDatabase.getInstance(appContext) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database.libraryDao()) }
    val localAudioRepository: LocalAudioRepository by lazy { LocalAudioRepository(appContext) }
    val streamRepository: YouTubeStreamRepository by lazy { YouTubeStreamRepository() }
    val playerController: UnifiedPlayerController by lazy {
        UnifiedPlayerController(
            context = appContext,
            streamRepository = streamRepository,
            libraryRepository = libraryRepository,
            preferencesRepository = preferencesRepository
        )
    }
}
