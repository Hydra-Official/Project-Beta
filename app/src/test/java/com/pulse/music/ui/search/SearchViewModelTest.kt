package com.pulse.music.ui.search

import app.cash.turbine.test
import com.pulse.music.data.local.SearchHistory
import com.pulse.music.data.repository.ArtistDetails
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.CollectionDetails
import com.pulse.music.data.repository.HomeFeed
import com.pulse.music.data.repository.SearchResults
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `debounces search and only adds the completed query to history`() = runTest(testDispatcher) {
        val fakeRepo = FakeCatalogRepository()
        val history = FakeSearchHistory()
        val viewModel = SearchViewModel(fakeRepo, history)

        viewModel.uiState.test {
            val initial = awaitItem()
            assertEquals("", initial.query)
            assertFalse(initial.isSearching)

            viewModel.onQueryChange("lo")
            advanceTimeBy(100)
            viewModel.onQueryChange("lofi")
            advanceUntilIdle()

            val finalState = expectMostRecentItem()
            assertEquals("lofi", finalState.query)
            assertFalse(finalState.isSearching)
            assertEquals(1, finalState.results.tracks.size)
            assertEquals(listOf("lofi"), fakeRepo.recordedQueries)
            assertEquals(listOf("lofi"), finalState.recentQueries)

            viewModel.selectFilter(SearchFilter.TRACKS)
            advanceUntilIdle()
            assertEquals(SearchFilter.TRACKS, expectMostRecentItem().selectedFilter)

            viewModel.clearQuery()
            advanceUntilIdle()
            val cleared = expectMostRecentItem()
            assertEquals("", cleared.query)
            assertTrue(cleared.results.tracks.isEmpty())
            assertEquals(listOf("lofi"), cleared.recentQueries)

            viewModel.removeRecentQuery("lofi")
            advanceUntilIdle()
            assertTrue(expectMostRecentItem().recentQueries.isEmpty())

            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeSearchHistory : SearchHistory {
        override val queries = MutableStateFlow<List<String>>(emptyList())

        override fun record(query: String) {
            queries.value = listOf(query) + queries.value
        }

        override fun remove(query: String) {
            queries.value = queries.value - query
        }
    }

    private class FakeCatalogRepository : CatalogRepository {
        val recordedQueries = mutableListOf<String>()

        override suspend fun getHomeFeed(genre: String?): Result<HomeFeed> = Result.success(HomeFeed())

        override suspend fun search(query: String): SearchResults {
            recordedQueries += query
            return SearchResults(
                tracks = listOf(
                    Track(
                        id = "youtube-music:abc123DEF45",
                        title = "Rainy Window $query",
                        artistName = "Chillhop Lab",
                        streamUrl = "pulsemusic://catalog/abc123DEF45",
                        source = TrackSource.ONLINE,
                    ),
                ),
            )
        }

        override suspend fun getCollectionDetails(
            collectionId: String,
        ): Result<CollectionDetails> = Result.failure(UnsupportedOperationException())

        override suspend fun getArtistDetails(
            artistId: String,
        ): Result<ArtistDetails> = Result.failure(UnsupportedOperationException())
    }
}
