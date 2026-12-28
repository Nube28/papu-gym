package com.momez.papugym.di

import android.content.Context
import com.momez.papugym.data.local.PapuGymDatabase
import com.momez.papugym.data.remote.ApiClientFactory
import com.momez.papugym.data.remote.ServerConfigStore
import com.momez.papugym.data.repository.GymRepository
import com.momez.papugym.util.RestTimerNotifier

class AppContainer(context: Context) {

    val serverConfigStore: ServerConfigStore = ServerConfigStore(context)
    private val database: PapuGymDatabase = PapuGymDatabase.create(context)
    private val api = ApiClientFactory.create(serverConfigStore)

    val gymRepository: GymRepository = GymRepository(
        dao = database.gymDao(),
        api = api
    )

    val restTimerNotifier: RestTimerNotifier = RestTimerNotifier(context)
}
