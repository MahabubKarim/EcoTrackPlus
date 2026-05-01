package com.mmk.ecotrackplus.di

import com.mmk.ecotrackplus.data.ai.AiTipsRepositoryImpl
import com.mmk.ecotrackplus.data.carbon.CarbonRepositoryImpl
import com.mmk.ecotrackplus.data.carbon.CarbonRemoteDataSource
import com.mmk.ecotrackplus.data.carbon.CarbonRemoteDataSourceMock
import com.mmk.ecotrackplus.data.habit.HabitRepositoryImpl
import com.mmk.ecotrackplus.data.education.EducationRepositoryImpl
import com.mmk.ecotrackplus.data.community.CommunityRepositoryImpl
import com.mmk.ecotrackplus.data.local.createDatabase
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb
import com.mmk.ecotrackplus.data.network.service.*
import com.mmk.ecotrackplus.domain.carbon.*
import com.mmk.ecotrackplus.domain.habit.*
import com.mmk.ecotrackplus.domain.community.*
import com.mmk.ecotrackplus.domain.education.*
import com.mmk.ecotrackplus.domain.marketplace.*
import com.mmk.ecotrackplus.domain.ai.*
import com.mmk.ecotrackplus.presentation.*
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.dsl.module

/**
 * Koin module for network-related dependencies.
 * Configures the Ktor [HttpClient] with JSON serialization, logging, timeouts, and retries.
 */
val networkModule = module {
    single<Json> {
        Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    }
    single<HttpClient> {
        HttpClient {
            // Install ContentNegotiation for JSON handling.
            install(ContentNegotiation) { json(get()) }
            // Install Logging to monitor network traffic.
            install(Logging) { logger = Logger.DEFAULT; level = LogLevel.INFO }
            // Configure connection and request timeouts.
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
            }
            // Enable automatic retries on server failures.
            install(HttpRequestRetry) {
                retryOnServerErrors(maxRetries = 2)
                exponentialDelay()
            }
        }
    }
    // Register individual API services.
    single { CarbonApiService(get()) }
    single { WeatherApiService(get()) }
    single { NominatimService(get()) }
    single { OverpassService(get()) }
    single { GeminiService(get()) }
}

/**
 * Koin module for the SDG API service.
 */
val sdgApiServiceModule = module {
    single { SdgApiService(get()) }
}

/**
 * Koin module for local database dependencies.
 * Provides the SQLDelight [EcoTrackDb] and specific query interfaces.
 */
val databaseModule = module {
    // DriverFactory is provided by the platform-specific module (Android/iOS).
    single { createDatabase(get()) }   
    // Provide access to specific SQL queries.
    single { get<EcoTrackDb>().carbonEntryQueries }
    single { get<EcoTrackDb>().habitChallengeQueries }
    single { get<EcoTrackDb>().communityQueries }
}

/**
 * Koin module for data repository implementations.
 * Bridges the gap between data sources (local/remote) and the domain layer.
 */
val repositoryModule = module {
    // Use a mock for now; replace with actual Firestore implementation in Phase 2+.
    single<CarbonRemoteDataSource> { CarbonRemoteDataSourceMock() }
    single<CarbonRepository> {
        CarbonRepositoryImpl(db = get(), remoteSource = get(), networkMonitor = get())
    }
    
    // Habit Repository - Phase 3
    single<HabitRepository> {
        HabitRepositoryImpl(queries = get(), json = get())
    }
    
    // Education Repository - Phase 3
    single<EducationRepository> {
        EducationRepositoryImpl(
            queries = get(),
            sdgApiService = get()
        )
    }
    
    // Community Repository - Phase 3
    single<CommunityRepository> {
        CommunityRepositoryImpl(
            queries = get(),
            overpassService = get()
        )
    }

    // AI Tips Repository
    single<AiTipsRepository> {
        AiTipsRepositoryImpl(geminiService = get())
    }
}

/**
 * Koin module for domain layer dependencies, primarily Use Cases.
 * Use Cases are registered as [factory] to provide a new instance per consumer.
 */
val domainModule = module {
    // Carbon Calculator (Real-time precision with API)
    single<CarbonCalculator> { 
        com.mmk.ecotrackplus.data.carbon.AdvancedCarbonCalculator(apiService = get()) 
    }

    // Carbon Use Cases
    factory { LogCarbonActivityUseCase(get(), get()) }
    factory { GetCarbonEntriesUseCase(get()) }
    factory { GetWeeklyReportUseCase(get()) }
    factory { DeleteCarbonEntryUseCase(get()) }
    factory { GetDailyTotalUseCase(get()) }
    factory { MarkEntriesSyncedUseCase(get()) }
    
    // New Carbon Use Cases for Impact Dashboard
    factory { GetUnsyncedEntriesUseCase(get()) }
    factory { GetCategoryBreakdownUseCase(get()) }
    factory { GetMonthlyTotalUseCase(get()) }
    factory { GetImpactReportUseCase(get()) }
    factory { GetActivityTypesUseCase(get()) }

    // Habit & Challenge Use Cases
    factory { JoinChallengeUseCase(get()) }
    factory { CheckInDayUseCase(get()) }
    factory { GetActiveChallengesUseCase(get()) }
    factory { GetAvailableChallengesUseCase(get()) }
    factory { GetBadgesUseCase(get()) }

    // Community & POI Use Cases
    factory { GetEcoLocationsUseCase(get()) }
    factory { GetCommunityEventsUseCase(get()) }
    factory { SubmitEcoLocationUseCase(get()) }
    factory { SearchNearbyLocationsUseCase(get()) }

    // Education Use Cases
    factory { GetArticlesUseCase(get()) }
    factory { GetArticlesByGoalUseCase(get()) }
    factory { GetQuizUseCase(get()) }
    factory { GetQuizzesUseCase(get()) }

    // Marketplace Use Cases
    factory { GetProductsUseCase(get()) }
    factory { SearchProductsUseCase(get()) }

    // AI & Tips Use Cases
    factory { GetEcoTipsUseCase(get()) }
    factory { RefreshAiTipsUseCase(get()) }
}

/**
 * Koin module for presentation layer dependencies.
 * Provides [ScreenModel]s for Voyager screens.
 */
val viewModelModule = module {
    factory { (userId: String) ->
        CarbonTrackerViewModel(
            userId = userId,
            getEntries = get(),
            logActivity = get(),
            deleteEntry = get(),
            getDailyTotal = get(),
            getWeekly = get(),
            getCategoryBreakdown = get(),
            getActivityTypes = get(),
            getEcoTips = get(),
            refreshAiTips = get(),
            weatherService = get(),
            nominatimService = get(),
        )
    }
    factory { (userId: String) ->
        CommunityViewModel(
            userId = userId,
            getEcoLocations = get(),
            getCommunityEvents = get(),
            submitEcoLocation = get(),
            searchNearby = get(),
            nominatimService = get(),
        )
    }
}

/**
 * Consolidated list of all modules used in the shared KMP module.
 * Platforms (Android/iOS) add their own specific modules (like DriverFactory) to this list.
 */
val sharedModules = listOf(
    networkModule,
    databaseModule,
    repositoryModule,
    domainModule,
    viewModelModule,
    sdgApiServiceModule
)
