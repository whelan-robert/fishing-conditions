package org.fishingconditions.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.presentation.EditSpotViewModel
import org.fishingconditions.presentation.SettingsViewModel
import org.fishingconditions.presentation.SpotDetailViewModel
import org.fishingconditions.presentation.SpotListViewModel
import org.fishingconditions.presentation.SpotMapViewModel
import org.fishingconditions.presentation.StationDiscoveryViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.context.startKoin
import org.koin.core.parameter.parametersOf
import kotlin.reflect.KClass

fun initKoin() {
    startKoin {
        modules(platformModule(), sharedModule)
    }
}

class IosViewModelHolder<T : ViewModel>(
    val viewModel: T,
    private val store: ViewModelStore
) {
    fun clear() {
        store.clear()
    }
}

object SharedViewModels : KoinComponent {
    fun spotListHolder(): IosViewModelHolder<SpotListViewModel> =
        createHolder { get<SpotListViewModel>() }

    fun spotDetailHolder(spotId: String): IosViewModelHolder<SpotDetailViewModel> =
        createHolder { get<SpotDetailViewModel> { parametersOf(spotId) } }

    fun editSpotHolder(spotId: String?): IosViewModelHolder<EditSpotViewModel> =
        createHolder { get<EditSpotViewModel> { parametersOf(spotId) } }

    fun settingsHolder(): IosViewModelHolder<SettingsViewModel> =
        createHolder { get<SettingsViewModel>() }

    fun stationDiscoveryHolder(): IosViewModelHolder<StationDiscoveryViewModel> =
        createHolder { get<StationDiscoveryViewModel>() }

    fun spotMapHolder(spotId: String?): IosViewModelHolder<SpotMapViewModel> =
        createHolder { get<SpotMapViewModel> { parametersOf(spotId) } }

    suspend fun runBackgroundAlertCheck(): List<LocalConditionAlert> =
        get<FishingRepository>().checkFavoriteConditionAlerts(forceRefresh = true)

    suspend fun getPreferences(): UserPreferences =
        get<FishingRepository>().getPreferences()

    suspend fun getFavoritesWidgetJson(maxItems: Int = 3): String =
        get<FishingRepository>().buildFavoritesWidgetJson(maxItems = maxItems)

    private inline fun <reified T : ViewModel> createHolder(
        crossinline factory: () -> T
    ): IosViewModelHolder<T> {
        val store = ViewModelStore()
        val provider = ViewModelProvider.create(
            store = store,
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <VM : ViewModel> create(modelClass: KClass<VM>, extras: CreationExtras): VM =
                    factory() as VM
            }
        )
        return IosViewModelHolder(viewModel = provider[T::class], store = store)
    }
}
