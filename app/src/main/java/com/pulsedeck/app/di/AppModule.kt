package com.pulsedeck.app.di

import android.content.Context
import androidx.room.Room
import com.pulsedeck.app.data.PulseDeckDatabase
import com.pulsedeck.app.data.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): PulseDeckDatabase =
        Room.databaseBuilder(context, PulseDeckDatabase::class.java, "pulsedeck.db").build()

    @Provides
    fun workoutDao(db: PulseDeckDatabase): WorkoutDao = db.workoutDao()

    /** Outlives screens so a running workout survives navigation and configuration changes. */
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
