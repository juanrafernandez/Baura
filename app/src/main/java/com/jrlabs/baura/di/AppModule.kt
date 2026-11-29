package com.jrlabs.baura.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.jrlabs.baura.app.AppLaunchCoordinator
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.local.OnboardingManager
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.local.SharedPrefsEmailVerifiedMarks
import com.jrlabs.baura.data.remote.PerfumeService
import com.jrlabs.baura.data.remote.AppStartupService
import com.jrlabs.baura.data.remote.FirestoreCatalogRemoteSource
import com.jrlabs.baura.data.remote.BrandService
import com.jrlabs.baura.data.remote.FamilyService
import com.jrlabs.baura.data.remote.PerfumistService
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.QuestionService
import com.jrlabs.baura.data.remote.UserService
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.NotesService
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.remote.RecommendationUpdateService
import com.jrlabs.baura.data.repository.AuthRepository
import com.jrlabs.baura.data.repository.PerfumeRepository
import com.jrlabs.baura.data.repository.ProfileRepository
import com.jrlabs.baura.data.repository.UserRepository
import com.jrlabs.baura.domain.recommendation.UnifiedRecommendationEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt dependency injection module
 * Equivalent to DependencyContainer.swift
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    // MARK: - Firebase

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        return FirebaseFirestore.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage {
        return FirebaseStorage.getInstance()
    }

    // MARK: - Local

    @Provides
    @Singleton
    fun provideCacheManager(
        @ApplicationContext context: Context
    ): CacheManager {
        return CacheManager(context)
    }

    @Provides
    @Singleton
    fun provideMetadataIndexManager(
        cacheManager: CacheManager,
        firestore: FirebaseFirestore
    ): MetadataIndexManager {
        return MetadataIndexManager(cacheManager, FirestoreCatalogRemoteSource(firestore))
    }

    // MARK: - Services

    @Provides
    @Singleton
    fun provideAuthService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore,
        similarityOpinionService: SimilarityOpinionService,
        emailVerifiedMarks: SharedPrefsEmailVerifiedMarks
    ): AuthService {
        return AuthService(auth, firestore, similarityOpinionService, emailVerifiedMarks)
    }

    @Provides
    @Singleton
    fun provideUserService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore
    ): UserService {
        return UserService(auth, firestore)
    }

    @Provides
    @Singleton
    fun providePerfumeService(
        firestore: FirebaseFirestore,
        metadataIndexManager: MetadataIndexManager
    ): PerfumeService {
        return PerfumeService(firestore, metadataIndexManager)
    }

    @Provides
    @Singleton
    fun provideProfileService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore,
        cacheManager: CacheManager
    ): ProfileService {
        return ProfileService(auth, firestore, cacheManager)
    }

    @Provides
    @Singleton
    fun provideQuestionService(
        firestore: FirebaseFirestore,
        cacheManager: CacheManager,
        @ApplicationContext context: Context
    ): QuestionService {
        return QuestionService(firestore, cacheManager, context)
    }

    @Provides
    @Singleton
    fun provideWishlistService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore
    ): WishlistService {
        return WishlistService(auth, firestore)
    }

    @Provides
    @Singleton
    fun provideTriedPerfumeService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore
    ): TriedPerfumeService {
        return TriedPerfumeService(auth, firestore)
    }

    @Provides
    @Singleton
    fun provideNotesService(
        firestore: FirebaseFirestore,
        cacheManager: CacheManager
    ): NotesService {
        return NotesService(firestore, cacheManager)
    }

    @Provides
    @Singleton
    fun providePerfumistService(
        firestore: FirebaseFirestore
    ): PerfumistService {
        return PerfumistService(firestore)
    }

    @Provides
    @Singleton
    fun provideBrandService(
        firestore: FirebaseFirestore
    ): BrandService {
        return BrandService(firestore)
    }

    @Provides
    @Singleton
    fun provideFamilyService(
        firestore: FirebaseFirestore
    ): FamilyService {
        return FamilyService(firestore)
    }

    @Provides
    @Singleton
    fun provideSimilarityOpinionService(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth
    ): SimilarityOpinionService {
        return SimilarityOpinionService(firestore, auth)
    }

    @Provides
    @Singleton
    fun provideAppStartupService(
        cacheManager: CacheManager,
        metadataIndexManager: MetadataIndexManager
    ): AppStartupService {
        return AppStartupService(cacheManager, metadataIndexManager)
    }

    @Provides
    @Singleton
    fun provideRecommendationUpdateService(
        auth: FirebaseAuth,
        firestore: FirebaseFirestore,
        metadataIndexManager: MetadataIndexManager
    ): RecommendationUpdateService {
        return RecommendationUpdateService(auth, firestore, metadataIndexManager)
    }

    // MARK: - Repositories

    @Provides
    @Singleton
    fun provideAuthRepository(
        authService: AuthService
    ): AuthRepository {
        return AuthRepository(authService)
    }

    @Provides
    @Singleton
    fun provideUserRepository(
        userService: UserService
    ): UserRepository {
        return UserRepository(userService)
    }

    @Provides
    @Singleton
    fun providePerfumeRepository(
        perfumeService: PerfumeService,
        metadataIndexManager: MetadataIndexManager
    ): PerfumeRepository {
        return PerfumeRepository(perfumeService, metadataIndexManager)
    }

    @Provides
    @Singleton
    fun provideProfileRepository(
        profileService: ProfileService
    ): ProfileRepository {
        return ProfileRepository(profileService)
    }

    // MARK: - Recommendation Engine

    @Provides
    @Singleton
    fun provideUnifiedRecommendationEngine(
        perfumeRepository: PerfumeRepository
    ): UnifiedRecommendationEngine {
        return UnifiedRecommendationEngine(perfumeRepository)
    }

    // MARK: - Launch Coordinator

    @Provides
    @Singleton
    fun provideOnboardingManager(
        @ApplicationContext context: Context
    ): OnboardingManager {
        return OnboardingManager(context)
    }

    @Provides
    @Singleton
    fun provideAppLaunchCoordinator(
        onboardingManager: OnboardingManager
    ): AppLaunchCoordinator {
        return AppLaunchCoordinator(onboardingManager)
    }
}
