package com.example.meetingnotesummary.di

import com.example.meetingnotesummary.data.remote.engine.DeepgramVoiceEngine
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module binding the default [VoiceIntelligenceEngine] implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class VoiceEngineModule {

    /**
     * Binds [DeepgramVoiceEngine] as the concrete implementation of [VoiceIntelligenceEngine].
     */
    @Binds
    @Singleton
    abstract fun bindVoiceEngine(
        impl: DeepgramVoiceEngine
    ): VoiceIntelligenceEngine
}
