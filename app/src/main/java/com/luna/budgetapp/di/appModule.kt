package com.luna.budgetapp.di

import androidx.room.Room
import com.luna.budgetapp.data.datastore.AuthLocalDataSource
import com.luna.budgetapp.data.datastore.SettingsDataStore
import com.luna.budgetapp.data.datastore.authDataStore
import com.luna.budgetapp.data.datastore.settingsDataStore
import com.luna.budgetapp.data.local.AppDatabase
import com.luna.budgetapp.data.local.repository.AuthRepositoryImpl
import com.luna.budgetapp.data.local.repository.CategoryFilterRepositoryImpl
import com.luna.budgetapp.data.local.repository.ExpensePresetRepositoryImpl
import com.luna.budgetapp.data.local.repository.ExpenseRepositoryImpl
import com.luna.budgetapp.data.local.migrations.MIGRATION_1_2
import com.luna.budgetapp.data.local.migrations.MIGRATION_2_3
import com.luna.budgetapp.data.local.repository.SettingsRepositoryImpl
import com.luna.budgetapp.data.remote.source.AuthRemoteDataSource
import com.luna.budgetapp.data.utils.PusherManager
import com.luna.budgetapp.domain.repository.AuthRepository
import com.luna.budgetapp.domain.repository.ExpensePresetRepository
import com.luna.budgetapp.domain.repository.ExpenseRepository
import com.luna.budgetapp.domain.repository.CategoryRepository
import com.luna.budgetapp.domain.repository.SettingsRepository
import com.luna.budgetapp.domain.usecase.AuthUseCases
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.expense.ObserveAllDailyTotalsUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveCategoryTotalsMatchingUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveDailyTotalsInRangeUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveExpenseSummaryUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveSpendingHistoryUseCase
import com.luna.budgetapp.domain.usecase.PresetUseCases
import com.luna.budgetapp.domain.usecase.ProfileUseCases
import com.luna.budgetapp.domain.usecase.SettingsUseCases
import com.luna.budgetapp.domain.usecase.auth.GetTokenUseCase
import com.luna.budgetapp.domain.usecase.category.DeleteCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.GetCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.GetCategoryProfilesUseCase
import com.luna.budgetapp.domain.usecase.category.InitializeCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.ObserveCategoryProfileStateUseCase
import com.luna.budgetapp.domain.usecase.category.SaveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.expense.AddExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.DeleteExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.DeleteLatestExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.EditExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.GetAllExpensesUseCase
import com.luna.budgetapp.domain.usecase.expense.GetCategoryTotalsByDateRange
import com.luna.budgetapp.domain.usecase.expense.GetExpensesByCategoryUseCase
import com.luna.budgetapp.domain.usecase.expense.GetTotalAmountByDateRangeUseCase
import com.luna.budgetapp.domain.usecase.expense.GetExpensesByDateRangeUseCase
import com.luna.budgetapp.domain.usecase.expense.GetExpensesByTypeUseCase
import com.luna.budgetapp.domain.usecase.expense.GetPagingExpensesByDateRangeUseCase
import com.luna.budgetapp.domain.usecase.expensepreset.AddExpensePresetUseCase
import com.luna.budgetapp.domain.usecase.expensepreset.DeleteExpensePresetUseCase
import com.luna.budgetapp.domain.usecase.expensepreset.GetAllExpensePresetsUseCase
import com.luna.budgetapp.domain.usecase.expensepreset.ReorderExpensePresetsUseCase
import com.luna.budgetapp.domain.usecase.expensepreset.UpdateExpensePresetUseCase
import com.luna.budgetapp.domain.usecase.settings.GetActiveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.settings.GetActiveDateFilterUseCase
import com.luna.budgetapp.domain.usecase.settings.GetMigrationStatusUseCase
import com.luna.budgetapp.domain.usecase.settings.SetMigrationCompleteUseCase
import com.luna.budgetapp.domain.usecase.settings.SetActiveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.settings.SetActiveDateFilterUseCase
import com.luna.budgetapp.network.AuthService
import com.luna.budgetapp.network.ExpenseService
import com.luna.budgetapp.network.interceptors.AuthInterceptor
import com.luna.budgetapp.presentation.screen.analysis.AnalysisViewModel
import com.luna.budgetapp.presentation.screen.budget.BudgetViewModel
import com.luna.budgetapp.presentation.screen.budgetdetails.BudgetDetailsViewModel
import com.luna.budgetapp.presentation.screen.expensepreset.ExpensePresetViewModel
import com.luna.budgetapp.presentation.screen.expenselist.ExpenseListViewModel
import com.luna.budgetapp.presentation.screen.auth.AuthViewModel
import com.luna.budgetapp.presentation.screen.migration.MigrationViewModel
import com.luna.budgetapp.data.firebase.migration.DataMigrationRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.luna.budgetapp.data.local.migrations.MIGRATION_3_4
import com.luna.budgetapp.data.local.migrations.MIGRATION_4_5
import com.luna.budgetapp.data.local.migrations.MIGRATION_5_6
import com.luna.budgetapp.data.local.migrations.MIGRATION_6_7
import com.luna.budgetapp.data.local.repository.BudgetRepositoryImpl
import com.luna.budgetapp.domain.repository.BudgetRepository
import com.luna.budgetapp.domain.usecase.BudgetUseCases
import com.luna.budgetapp.domain.usecase.auth.SignInEmailPasswordUseCase
import com.luna.budgetapp.domain.usecase.auth.SignInGoogleUseCase
import com.luna.budgetapp.domain.usecase.auth.SignOutUseCase
import com.luna.budgetapp.domain.usecase.auth.CompleteSignInUseCase
import com.luna.budgetapp.domain.usecase.auth.IsSignedInUseCase
import com.luna.budgetapp.domain.usecase.sync.MigrateLocalDataUseCase
import com.luna.budgetapp.domain.usecase.SyncUseCases
import com.luna.budgetapp.domain.repository.CloudSyncRepository
import com.luna.budgetapp.domain.repository.LocalDataRepository
import com.luna.budgetapp.data.local.repository.LocalDataRepositoryImpl
import com.luna.budgetapp.domain.usecase.auth.SignUpUseCase
import com.luna.budgetapp.domain.usecase.budget.DeleteBudgetUseCase
import com.luna.budgetapp.domain.usecase.budget.GetAllBudgetUseCase
import com.luna.budgetapp.domain.usecase.budget.GetBudgetByIdUseCase
import com.luna.budgetapp.domain.usecase.budget.GetBudgetHistoryUseCase
import com.luna.budgetapp.domain.usecase.budget.SaveBudgetFormUseCase
import com.luna.budgetapp.domain.usecase.budget.SaveBudgetUseCase
import com.luna.budgetapp.domain.usecase.budget.UpdateBudgetUseCase
import com.luna.budgetapp.domain.usecase.expense.GetBudgetByName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

val networkModule = module {
    single<HttpLoggingInterceptor>{
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    single(named("auth")) {
        val localDataSource = get<AuthLocalDataSource>()

        OkHttpClient.Builder()
            .addInterceptor(get<HttpLoggingInterceptor>())
            .addInterceptor(AuthInterceptor { localDataSource.getJwtToken() })
            .build()
    }

    single(named("public")) {
        OkHttpClient.Builder()
            .addInterceptor(get<HttpLoggingInterceptor>())
            .build()
    }

    single {
        Retrofit.Builder()
            .baseUrl("http://10.0.2.2:8080/")
            .addConverterFactory(GsonConverterFactory.create())
    }

    single { get<Retrofit.Builder>().client(get(named("auth"))).build().create(ExpenseService::class.java) }
    single { get<Retrofit.Builder>().client(get(named("public"))).build().create(AuthService::class.java) }
}

val databaseModule = module {
    single {
        Room.databaseBuilder(
            androidContext(), 
            AppDatabase::class.java, 
            "budget_db"
        )
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
        .build()
    }
    single { get<AppDatabase>().expenseDao() }
    single { get<AppDatabase>().expensePresetDao() }
    single { get<AppDatabase>().categoryFilterDao() }
    single { get<AppDatabase>().budgetDao() }
    single { androidContext().authDataStore }
    single { androidContext().settingsDataStore }
}

val servicesModule = module {
    singleOf(::PusherManager)
    single<java.time.Clock> { java.time.Clock.systemDefaultZone() }
}

val appModule = module {
    includes(networkModule, databaseModule, servicesModule)

    // Repositories
    single<ExpenseRepository> { ExpenseRepositoryImpl(get(), get(), get(), get(), get()) }
    single<ExpensePresetRepository> { ExpensePresetRepositoryImpl(get(), get(), get(), get(), get()) }
    single<CategoryRepository> { CategoryFilterRepositoryImpl(get(), get(), get(), get()) }
    single<BudgetRepository> { BudgetRepositoryImpl(get(), get(), get()) }
    singleOf(::AuthRepositoryImpl) { bind<AuthRepository>() }
    singleOf(::SettingsRepositoryImpl) { bind<SettingsRepository>() }
    singleOf(::AuthRemoteDataSource)
    singleOf(::AuthLocalDataSource)
    singleOf(::SettingsDataStore)
    singleOf(::DataMigrationRepository) { bind<CloudSyncRepository>() }
    singleOf(::LocalDataRepositoryImpl) { bind<LocalDataRepository>() }
    single { FirebaseAuth.getInstance() }
    single { FirebaseFirestore.getInstance() }

    // UseCases
    factoryOf(::AddExpenseUseCase)
    factoryOf(::DeleteExpenseUseCase)
    factoryOf(::DeleteLatestExpenseUseCase)
    factoryOf(::GetAllExpensesUseCase)
    factoryOf(::GetExpensesByDateRangeUseCase)
    factoryOf(::GetTotalAmountByDateRangeUseCase)
    factoryOf(::GetExpensesByCategoryUseCase)
    factoryOf(::GetExpensesByTypeUseCase)
    factoryOf(::GetTokenUseCase)
    factoryOf(::GetAllExpensePresetsUseCase)
    factoryOf(::GetCategoryTotalsByDateRange)
    factoryOf(::ObserveSpendingHistoryUseCase)
    factoryOf(::ObserveAllDailyTotalsUseCase)
    factoryOf(::ObserveExpenseSummaryUseCase)
    factoryOf(::ObserveDailyTotalsInRangeUseCase)
    factoryOf(::ObserveCategoryTotalsMatchingUseCase)
    factoryOf(::AddExpensePresetUseCase)
    factoryOf(::UpdateExpensePresetUseCase)
    factoryOf(::ReorderExpensePresetsUseCase)
    factoryOf(::GetPagingExpensesByDateRangeUseCase)
    factoryOf(::DeleteExpensePresetUseCase)
    factoryOf(::GetCategoryProfileUseCase)
    factoryOf(::GetCategoryProfilesUseCase)
    factoryOf(::SaveCategoryProfileUseCase)
    factoryOf(::DeleteCategoryProfileUseCase)
    factoryOf(::InitializeCategoryProfileUseCase)
    factoryOf(::ObserveCategoryProfileStateUseCase)
    factoryOf(::GetActiveCategoryProfileUseCase)
    factoryOf(::SetActiveCategoryProfileUseCase)
    factoryOf(::GetActiveDateFilterUseCase)
    factoryOf(::SetActiveDateFilterUseCase)
    factoryOf(::GetMigrationStatusUseCase)
    factoryOf(::SetMigrationCompleteUseCase)
    factoryOf(::EditExpenseUseCase)
    factoryOf(::SignInGoogleUseCase)
    factoryOf(::SignInEmailPasswordUseCase)
    factoryOf(::SignUpUseCase)
    factoryOf(::SignOutUseCase)
    factoryOf(::IsSignedInUseCase)
    factoryOf(::CompleteSignInUseCase)
    factoryOf(::MigrateLocalDataUseCase)
    factoryOf(::GetBudgetByName)
    factoryOf(::SaveBudgetUseCase)
    factoryOf(::SaveBudgetFormUseCase)
    factoryOf(::GetBudgetByIdUseCase)
    factoryOf(::GetBudgetHistoryUseCase)
    factoryOf(::UpdateBudgetUseCase)
    factoryOf(::GetAllBudgetUseCase)
    factoryOf(::DeleteBudgetUseCase)

    factoryOf(::AuthUseCases)
    factoryOf(::SyncUseCases)
    factoryOf(::ExpenseUseCases)
    factoryOf(::ProfileUseCases)
    factoryOf(::PresetUseCases)
    factoryOf(::SettingsUseCases)
    factoryOf(::BudgetUseCases)

    // ViewModels
    viewModelOf(::AuthViewModel)
    viewModelOf(::MigrationViewModel)
    viewModelOf(::ExpensePresetViewModel)
    viewModelOf(::ExpenseListViewModel)
    viewModelOf(::AnalysisViewModel)
    viewModelOf(::BudgetViewModel)
    viewModelOf(::BudgetDetailsViewModel)
}
