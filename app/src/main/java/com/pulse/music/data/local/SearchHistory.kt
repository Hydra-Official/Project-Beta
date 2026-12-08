package com.pulse.music.data.local

import android.content.Context
import android.content.SharedPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import javax.inject.Singleton

interface SearchHistory {
    val queries: StateFlow<List<String>>

    fun record(query: String)
    fun remove(query: String)
}

@Module
@InstallIn(SingletonComponent::class)
object SearchHistoryModule {
    @Provides
    @Singleton
    fun provideSearchHistory(@ApplicationContext context: Context, json: Json): SearchHistory =
        PreferencesSearchHistory(context.getSharedPreferences("search_history", Context.MODE_PRIVATE), json)
}

private class PreferencesSearchHistory(
    private val preferences: SharedPreferences,
    private val json: Json,
) : SearchHistory {
    private val savedQueries = MutableStateFlow(
        try {
            json.decodeFromString<List<String>>(preferences.getString(KEY_QUERIES, "[]") ?: "[]")
        } catch (_: SerializationException) {
            emptyList()
        },
    )
    override val queries = savedQueries.asStateFlow()

    @Synchronized
    override fun record(query: String) {
        val recent = query.trim().replace(WHITESPACE, " ").take(MAX_QUERY_LENGTH).trimEnd()
        if (recent.isEmpty()) return
        val olderQueries = savedQueries.value.filterNot { it.equals(recent, ignoreCase = true) }
        update((listOf(recent) + olderQueries).take(MAX_RECENT_QUERIES))
    }

    @Synchronized
    override fun remove(query: String) {
        update(savedQueries.value - query)
    }

    private fun update(queries: List<String>) {
        if (queries == savedQueries.value) return
        preferences.edit().putString(KEY_QUERIES, json.encodeToString(queries)).apply()
        savedQueries.value = queries
    }

    private companion object {
        const val KEY_QUERIES = "queries"
        const val MAX_RECENT_QUERIES = 10
        const val MAX_QUERY_LENGTH = 160
        val WHITESPACE = Regex("\\s+")
    }
}
