package org.fishingconditions.di

import org.fishingconditions.data.local.AppDatabase
import org.fishingconditions.data.remote.ChsIwlsClient
import org.fishingconditions.data.remote.NoaaCoopsClient
import org.fishingconditions.data.remote.NoaaNdbcClient
import org.fishingconditions.data.remote.NwsAlertsClient
import org.fishingconditions.data.remote.OpenMeteoClient
import org.fishingconditions.data.remote.UsgsWaterClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.engine.AstronomyEngine
import org.fishingconditions.domain.engine.ConditionAlertEvaluator
import org.fishingconditions.domain.engine.ConditionEvaluator
import org.fishingconditions.domain.engine.HarmonicTidePredictor
import org.fishingconditions.presentation.EditSpotViewModel
import org.fishingconditions.presentation.SettingsViewModel
import org.fishingconditions.presentation.SpotDetailViewModel
import org.fishingconditions.presentation.SpotListViewModel
import org.fishingconditions.presentation.SpotMapViewModel
import org.fishingconditions.presentation.StationDiscoveryViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

expect fun platformModule(): Module

val sharedModule = module {
    single { createSharedJson() }
    single { createHttpClient(get()) }

    single { OpenMeteoClient(get()) }
    single { NoaaCoopsClient(get()) }
    single { NoaaNdbcClient(get()) }
    single { ChsIwlsClient(get()) }
    single { UsgsWaterClient(get()) }
    single { NwsAlertsClient(get()) }

    single { AstronomyEngine() }
    single { HarmonicTidePredictor() }
    single { ConditionEvaluator() }
    single { ConditionAlertEvaluator() }

    single { get<AppDatabase>().spotDao() }
    single { get<AppDatabase>().conditionCacheDao() }
    single { get<AppDatabase>().preferencesDao() }
    single { get<AppDatabase>().alertDispatchDao() }

    single {
        FishingRepository(
            spotDao = get(),
            cacheDao = get(),
            preferencesDao = get(),
            alertDispatchDao = get(),
            openMeteoClient = get(),
            noaaCoopsClient = get(),
            noaaNdbcClient = get(),
            chsIwlsClient = get(),
            usgsWaterClient = get(),
            nwsAlertsClient = get(),
            astronomyEngine = get(),
            harmonicTidePredictor = get(),
            conditionEvaluator = get(),
            conditionAlertEvaluator = get(),
            json = get()
        )
    }

    viewModel { SpotListViewModel(get()) }
    viewModel { (spotId: String) -> SpotDetailViewModel(get(), spotId) }
    viewModel { (spotId: String?) -> EditSpotViewModel(get(), spotId) }
    viewModel { SettingsViewModel(get()) }
    viewModel { StationDiscoveryViewModel(get()) }
    viewModel { (spotId: String?) -> SpotMapViewModel(get(), spotId) }
}
