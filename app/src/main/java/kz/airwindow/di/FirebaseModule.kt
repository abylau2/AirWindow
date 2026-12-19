package kz.airwindow.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kz.airwindow.data.remote.firestore.FirebaseHolder
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseHolder(@ApplicationContext context: Context): FirebaseHolder =
        FirebaseHolder(context)
}
